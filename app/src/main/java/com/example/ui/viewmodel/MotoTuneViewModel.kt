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
import com.example.domain.ModelYearVariant
import com.example.domain.PartCatalogItem
import com.example.domain.RiskItem
import com.example.domain.SimulationResult
import com.example.domain.SpeedTestConditions
import com.example.domain.SpeedTestResult
import com.example.domain.SpeedTestSimulator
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

enum class TestMode {
    DYNO,
    SPEED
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

data class SpeedLiveState(
    val isRunning: Boolean = false,
    val hasCompletedRun: Boolean = false,
    val liveTimeSec: Float? = null,
    val liveSpeedKmh: Float = 0f,
    val liveDistanceM: Float = 0f,
    val liveRpm: Int = 2500,
    val liveGear: Int = 1,
    val liveAccelG: Float = 0f
)

data class MotoTuneUiState(
    val activeTab: MainTab = MainTab.TUNE,
    val testMode: TestMode = TestMode.DYNO,
    val config: EngineConfig = EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125),
    val simulation: SimulationResult = EnginePhysicsCalculator.calculate(
        EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125)
    ),
    val speedConditions: SpeedTestConditions = SpeedTestSimulator.defaultConditionsFor(EnginePlatforms.WAVE_125),
    val speedResult: SpeedTestResult = SpeedTestSimulator.simulate(
        EnginePhysicsCalculator.calculate(EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125)),
        SpeedTestSimulator.defaultConditionsFor(EnginePlatforms.WAVE_125)
    ),
    val speedLive: SpeedLiveState = SpeedLiveState(),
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
    private var speedJob: Job? = null

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectTestMode(mode: TestMode) {
        _uiState.update { it.copy(testMode = mode) }
    }

    fun selectPlatform(platform: EnginePlatform) {
        stopAllRuns()
        val resolved = EnginePlatforms.resolve(platform.id, platform.modelYearId)
        val stockConfig = EnginePlatforms.stockConfigFor(resolved)
        val sim = EnginePhysicsCalculator.calculate(stockConfig)
        val cond = SpeedTestSimulator.defaultConditionsFor(resolved)
        val speedRes = SpeedTestSimulator.simulate(sim, cond)
        _uiState.update {
            it.copy(
                config = stockConfig,
                simulation = sim,
                speedConditions = cond,
                speedResult = speedRes,
                speedLive = SpeedLiveState(),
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

    fun selectModelYear(variant: ModelYearVariant) {
        val currentId = _uiState.value.config.platformId
        val resolved = EnginePlatforms.resolve(currentId, variant.id)
        stopAllRuns()
        val stockConfig = EnginePlatforms.stockConfigFor(resolved)
        val sim = EnginePhysicsCalculator.calculate(stockConfig)
        val cond = SpeedTestSimulator.defaultConditionsFor(resolved)
        val speedRes = SpeedTestSimulator.simulate(sim, cond)
        _uiState.update {
            it.copy(
                config = stockConfig,
                simulation = sim,
                speedConditions = cond,
                speedResult = speedRes,
                speedLive = SpeedLiveState(),
                assembledPartIds = emptySet(),
                dynoState = DynoRunState(liveTempC = if (resolved.isLiquidCooled) 82f else 94f),
                activeBuildLabel = "ปี ${variant.yearRange} · ${variant.partPrefix}"
            )
        }
        emitMessage("เลือกปีรถ ${variant.yearRange} (${variant.partPrefix})")
    }

    fun applyCatalogPart(part: PartCatalogItem) {
        val transform = part.applyToConfig ?: return
        stopAllRuns()
        _uiState.update { state ->
            val updated = transform(state.config)
            val sim = EnginePhysicsCalculator.calculate(updated)
            val speedRes = SpeedTestSimulator.simulate(sim, state.speedConditions)
            state.copy(
                config = updated,
                simulation = sim,
                speedResult = speedRes,
                speedLive = SpeedLiveState(),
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
        stopAllRuns()
        _uiState.update { state ->
            val updated = transform(state.config)
            val sim = EnginePhysicsCalculator.calculate(updated)
            val speedRes = SpeedTestSimulator.simulate(sim, state.speedConditions)
            state.copy(
                config = updated,
                simulation = sim,
                speedResult = speedRes,
                speedLive = SpeedLiveState(),
                dynoState = state.dynoState.copy(
                    sweepRpm = null,
                    hasCompletedRun = false,
                    triggeredAlert = null
                ),
                activeBuildLabel = "สเปกปรับแต่งเอง"
            )
        }
    }

    fun updateSpeedConditions(transform: (SpeedTestConditions) -> SpeedTestConditions) {
        stopSpeedRun()
        _uiState.update { state ->
            val nextCond = transform(state.speedConditions)
            val nextSpeed = SpeedTestSimulator.simulate(state.simulation, nextCond)
            state.copy(
                speedConditions = nextCond,
                speedResult = nextSpeed,
                speedLive = SpeedLiveState()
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
        stopAllRuns()
        _uiState.update { state ->
            val fixed = action.apply(state.config)
            val sim = EnginePhysicsCalculator.calculate(fixed)
            val speedRes = SpeedTestSimulator.simulate(sim, state.speedConditions)
            state.copy(
                config = fixed,
                simulation = sim,
                speedResult = speedRes,
                speedLive = SpeedLiveState(),
                dynoState = DynoRunState(liveTempC = if (sim.platform.isLiquidCooled) 84f else 96f)
            )
        }
        emitMessage("แก้ไขแล้ว: ${action.label}")
    }

    fun loadPreset(preset: TuningPreset) {
        stopAllRuns()
        val sim = EnginePhysicsCalculator.calculate(preset.config)
        val cond = SpeedTestSimulator.defaultConditionsFor(sim.platform)
        val speedRes = SpeedTestSimulator.simulate(sim, cond)
        _uiState.update {
            it.copy(
                config = preset.config,
                simulation = sim,
                speedConditions = cond,
                speedResult = speedRes,
                speedLive = SpeedLiveState(),
                assembledPartIds = emptySet(),
                dynoState = DynoRunState(liveTempC = if (sim.platform.isLiquidCooled) 82f else 94f),
                activeBuildLabel = preset.title,
                activeTab = MainTab.TUNE
            )
        }
        emitMessage("โหลดสเปก \"${preset.title}\" เรียบร้อย")
    }

    fun loadSavedBuild(build: SavedBuildEntity) {
        stopAllRuns()
        val cfg = build.toEngineConfig()
        val sim = EnginePhysicsCalculator.calculate(cfg)
        val cond = SpeedTestSimulator.defaultConditionsFor(sim.platform)
        val speedRes = SpeedTestSimulator.simulate(sim, cond)
        _uiState.update {
            it.copy(
                config = cfg,
                simulation = sim,
                speedConditions = cond,
                speedResult = speedRes,
                speedLive = SpeedLiveState(),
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
        stopAllRuns()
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
                delay(70L)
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

    fun startSpeedRun() {
        stopAllRuns()
        val result = _uiState.value.speedResult
        val samples = result.samples
        if (samples.isEmpty()) return

        speedJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    speedLive = SpeedLiveState(
                        isRunning = true,
                        hasCompletedRun = false,
                        liveTimeSec = 0f,
                        liveSpeedKmh = 0f,
                        liveDistanceM = 0f,
                        liveRpm = samples.first().rpm,
                        liveGear = samples.first().gear,
                        liveAccelG = samples.first().accelG
                    )
                )
            }

            val stepDelayMs = (4200L / samples.size).coerceIn(22L, 65L)
            for (s in samples) {
                _uiState.update {
                    it.copy(
                        speedLive = SpeedLiveState(
                            isRunning = true,
                            hasCompletedRun = false,
                            liveTimeSec = s.timeSec,
                            liveSpeedKmh = s.speedKmh,
                            liveDistanceM = s.distanceM,
                            liveRpm = s.rpm,
                            liveGear = s.gear,
                            liveAccelG = s.accelG
                        )
                    )
                }
                delay(stepDelayMs)
            }

            _uiState.update {
                it.copy(
                    speedLive = SpeedLiveState(
                        isRunning = false,
                        hasCompletedRun = true,
                        liveTimeSec = null,
                        liveSpeedKmh = result.topSpeedKmh,
                        liveDistanceM = samples.last().distanceM,
                        liveRpm = result.topSpeedRpm,
                        liveGear = result.topSpeedGear,
                        liveAccelG = 0f
                    )
                )
            }
            _snackbarMessage.emit(
                "จบการเทสความเร็ว! ท็อปสปีด ${String.format("%.1f", result.topSpeedKmh)} km/h · 400ม. ${String.format("%.2f", result.time400mSec)}s"
            )
        }
    }

    fun stopDynoRun() {
        dynoJob?.cancel()
        dynoJob = null
        _uiState.update { state ->
            if (state.dynoState.isRunning) {
                state.copy(dynoState = state.dynoState.copy(isRunning = false, sweepRpm = null))
            } else state
        }
    }

    fun stopSpeedRun() {
        speedJob?.cancel()
        speedJob = null
        _uiState.update { state ->
            if (state.speedLive.isRunning) {
                state.copy(speedLive = state.speedLive.copy(isRunning = false, liveTimeSec = null))
            } else state
        }
    }

    private fun stopAllRuns() {
        stopDynoRun()
        stopSpeedRun()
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
