package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.GarageRepository
import com.example.data.SavedBuildEntity
import com.example.data.TuningPreset
import com.example.domain.EngineConfig
import com.example.domain.EnginePhysicsCalculator
import com.example.domain.EnginePlatform
import com.example.domain.EnginePlatforms
import com.example.domain.RiskItem
import com.example.domain.SimulationResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class MainTab {
    TUNE,
    PARTS,
    ASSEMBLY,
    DYNO,
    GARAGE
}

data class DynoRunState(
    val isRunning: Boolean = false,
    val hasCompletedRun: Boolean = false,
    val liveRpm: Int = 2500,
    val liveHp: Float = 0f,
    val liveTorqueNm: Float = 0f,
    val liveTempC: Float = 86f,
    val liveAfr: Float = 13.8f,
    val livePistonSpeedMs: Float = 0f,
    val sweepRpm: Int? = null,
    val triggeredAlert: String? = null
)

data class MotoTuneUiState(
    val activeTab: MainTab = MainTab.TUNE,
    val config: EngineConfig = EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125),
    val simulation: SimulationResult = EnginePhysicsCalculator.calculate(
        EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125)
    ),
    val assembledPartIds: Set<String> = emptySet(),
    val dynoState: DynoRunState = DynoRunState(),
    val activeBuildLabel: String = "${EnginePlatforms.WAVE_125.yearLabel} เดิมโรงงาน"
)

class MotoTuneViewModel(
    private val repository: GarageRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MotoTuneUiState())
    val uiState: StateFlow<MotoTuneUiState> = _uiState.asStateFlow()

    val savedBuilds: StateFlow<List<SavedBuildEntity>> = repository.savedBuilds
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val presets: List<TuningPreset> = repository.presets

    private val _snackbarMessage = MutableSharedFlow<String>()
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private var dynoJob: Job? = null

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectPlatform(platform: EnginePlatform) {
        stopDynoRun()
        val resolved = EnginePlatforms.resolve(platform.id, platform.modelYearId)
        val stockConfig = EnginePlatforms.stockConfigFor(resolved)
        val sim = EnginePhysicsCalculator.calculate(stockConfig)
        _uiState.update {
            it.copy(
                config = stockConfig,
                simulation = sim,
                assembledPartIds = emptySet(),
                dynoState = DynoRunState(liveTempC = if (resolved.isLiquidCooled) 82f else 94f),
                activeBuildLabel = "${resolved.yearLabel} · ${resolved.partPrefix}"
            )
        }
        emitMessage("เปลี่ยนเป็น ${resolved.name} ปี ${resolved.yearLabel}")
    }

    fun selectPlatformById(platformId: String) {
        selectPlatform(EnginePlatforms.byId(platformId))
    }

    fun selectModelYear(variant: com.example.domain.ModelYearVariant) {
        val currentId = _uiState.value.config.platformId
        val resolved = EnginePlatforms.resolve(currentId, variant.id)
        stopDynoRun()
        val stockConfig = EnginePlatforms.stockConfigFor(resolved)
        val sim = EnginePhysicsCalculator.calculate(stockConfig)
        _uiState.update {
            it.copy(
                config = stockConfig,
                simulation = sim,
                assembledPartIds = emptySet(),
                dynoState = DynoRunState(liveTempC = if (resolved.isLiquidCooled) 82f else 94f),
                activeBuildLabel = "ปี ${variant.yearRange} · ${variant.partPrefix}"
            )
        }
        emitMessage("เลือกปีรถ ${variant.yearRange} (${variant.partPrefix})")
    }

    fun applyCatalogPart(part: com.example.domain.PartCatalogItem) {
        val transform = part.applyToConfig ?: return
        stopDynoRun()
        _uiState.update { state ->
            val updated = transform(state.config)
            val sim = EnginePhysicsCalculator.calculate(updated)
            state.copy(
                config = updated,
                simulation = sim,
                activeTab = MainTab.TUNE,
                activeBuildLabel = "ลองใส่: ${part.name}"
            )
        }
        emitMessage("ใส่ \"${part.name}\" เข้าสเปกเครื่องแล้ว")
    }

    fun notifyCopiedPartCode(code: String) {
        emitMessage("คัดลอกรหัส $code แล้ว")
    }

    fun updateConfig(transform: (EngineConfig) -> EngineConfig) {
        stopDynoRun()
        _uiState.update { state ->
            val updated = transform(state.config)
            val sim = EnginePhysicsCalculator.calculate(updated)
            state.copy(
                config = updated,
                simulation = sim,
                dynoState = state.dynoState.copy(
                    sweepRpm = null,
                    hasCompletedRun = false,
                    triggeredAlert = null
                ),
                activeBuildLabel = "สเปกปรับแต่งเอง"
            )
        }
    }

    fun resetToStock() {
        val currentPlatform = _uiState.value.simulation.platform
        selectPlatform(currentPlatform)
    }

    fun toggleAssemblyPart(partId: String) {
        _uiState.update { state ->
            val next = if (partId in state.assembledPartIds) {
                state.assembledPartIds - partId
            } else {
                state.assembledPartIds + partId
            }
            state.copy(assembledPartIds = next)
        }
    }

    fun markAllAssembled() {
        _uiState.update { state ->
            val allIds = state.simulation.assemblySteps.map { it.partId }.toSet()
            state.copy(assembledPartIds = allIds)
        }
        emitMessage("ยืนยันการประกอบครบทั้ง 7 ขั้นตอนแล้ว")
    }

    fun clearAssemblyChecklist() {
        _uiState.update { it.copy(assembledPartIds = emptySet()) }
    }

    fun applyAutoFix(risk: RiskItem) {
        val action = risk.autoFix ?: return
        stopDynoRun()
        _uiState.update { state ->
            val fixed = action.apply(state.config)
            val sim = EnginePhysicsCalculator.calculate(fixed)
            state.copy(
                config = fixed,
                simulation = sim,
                dynoState = DynoRunState(liveTempC = if (sim.platform.isLiquidCooled) 84f else 96f)
            )
        }
        emitMessage("แก้ไขแล้ว: ${action.label}")
    }

    fun loadPreset(preset: TuningPreset) {
        stopDynoRun()
        val sim = EnginePhysicsCalculator.calculate(preset.config)
        _uiState.update {
            it.copy(
                config = preset.config,
                simulation = sim,
                assembledPartIds = emptySet(),
                dynoState = DynoRunState(liveTempC = if (sim.platform.isLiquidCooled) 82f else 94f),
                activeBuildLabel = preset.title,
                activeTab = MainTab.TUNE
            )
        }
        emitMessage("โหลดสเปก \"${preset.title}\" เรียบร้อย")
    }

    fun loadSavedBuild(build: SavedBuildEntity) {
        stopDynoRun()
        val cfg = build.toEngineConfig()
        val sim = EnginePhysicsCalculator.calculate(cfg)
        _uiState.update {
            it.copy(
                config = cfg,
                simulation = sim,
                assembledPartIds = emptySet(),
                dynoState = DynoRunState(liveTempC = if (sim.platform.isLiquidCooled) 82f else 94f),
                activeBuildLabel = build.name,
                activeTab = MainTab.TUNE
            )
        }
        emitMessage("โหลดสเปกที่บันทึก \"${build.name}\"")
    }

    fun saveCurrentBuild(name: String, note: String) {
        val state = _uiState.value
        val cleanName = name.ifBlank {
            "${state.simulation.platform.name} ${String.format("%.0f", state.config.boreMm)}mm"
        }
        val entity = SavedBuildEntity.fromConfig(
            name = cleanName,
            note = note,
            config = state.config,
            peakHp = state.simulation.peakHp,
            displacementCc = state.simulation.displacementCc,
            safetyScore = state.simulation.safetyScore
        )
        viewModelScope.launch {
            repository.saveBuild(entity)
            _uiState.update { it.copy(activeBuildLabel = cleanName) }
            _snackbarMessage.emit("บันทึกสเปก \"$cleanName\" ลงอู่เรียบร้อย")
        }
    }

    fun deleteBuild(id: Int) {
        viewModelScope.launch {
            repository.deleteBuild(id)
            _snackbarMessage.emit("ลบสเปกออกจากอู่แล้ว")
        }
    }

    fun startDynoRun() {
        stopDynoRun()
        val sim = _uiState.value.simulation
        val curve = sim.dynoCurve
        if (curve.isEmpty()) return

        dynoJob = viewModelScope.launch {
            val alertMsg = sim.dynoAlertMessage
            val alertRpm = sim.dynoAlertRpm

            _uiState.update {
                it.copy(
                    dynoState = DynoRunState(
                        isRunning = true,
                        hasCompletedRun = false,
                        liveRpm = curve.first().rpm,
                        sweepRpm = curve.first().rpm
                    )
                )
            }

            // Smooth sweep up through dyno curve
            for (point in curve) {
                val hitAlert = alertMsg != null && alertRpm != null && point.rpm >= alertRpm
                _uiState.update {
                    it.copy(
                        dynoState = it.dynoState.copy(
                            isRunning = true,
                            liveRpm = point.rpm,
                            liveHp = point.tunedHp,
                            liveTorqueNm = point.tunedTorqueNm,
                            liveTempC = point.engineTempC,
                            liveAfr = point.estimatedAfr,
                            livePistonSpeedMs = point.pistonSpeedMs,
                            sweepRpm = point.rpm,
                            triggeredAlert = if (hitAlert) alertMsg else it.dynoState.triggeredAlert
                        )
                    )
                }
                delay(75L)
            }

            val peakPoint = curve.minByOrNull { abs(it.rpm - sim.peakHpRpm) } ?: curve.last()
            _uiState.update {
                it.copy(
                    dynoState = it.dynoState.copy(
                        isRunning = false,
                        hasCompletedRun = true,
                        liveRpm = sim.peakHpRpm,
                        liveHp = sim.peakHp,
                        liveTorqueNm = peakPoint.tunedTorqueNm,
                        liveTempC = sim.estimatedPeakTempC,
                        liveAfr = sim.estimatedAfrWot,
                        livePistonSpeedMs = sim.meanPistonSpeedMs,
                        sweepRpm = null,
                        triggeredAlert = alertMsg
                    )
                )
            }

            if (alertMsg != null) {
                _snackbarMessage.emit("ทดสอบไดโนเสร็จสิ้น — พบจุดเตือน: $alertMsg")
            } else {
                _snackbarMessage.emit("ทดสอบไดโนผ่านฉลุย! พีค ${String.format("%.1f", sim.peakHp)} HP")
            }
        }
    }

    fun stopDynoRun() {
        dynoJob?.cancel()
        dynoJob = null
        _uiState.update { state ->
            if (state.dynoState.isRunning) {
                state.copy(dynoState = state.dynoState.copy(isRunning = false, sweepRpm = null))
            } else {
                state
            }
        }
    }

    private fun emitMessage(msg: String) {
        viewModelScope.launch {
            _snackbarMessage.emit(msg)
        }
    }

    class Factory(private val repository: GarageRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MotoTuneViewModel(repository) as T
        }
    }
}
