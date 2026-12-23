package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.GarageRepository
import com.example.data.SavedBuildEntity
import com.example.data.TuningPreset
import com.example.domain.EcuCalibration
import com.example.domain.EcuLoadStrategy
import com.example.domain.EcuMapEngine
import com.example.domain.EcuMapType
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
import com.example.hardware.ConnectionState
import com.example.hardware.ConnectionTransport
import com.example.hardware.DiagnosticSessionState
import com.example.hardware.HardwareDeviceItem
import com.example.hardware.LiveDiagnosticClient
import com.example.hardware.LiveTelemetry
import com.example.hardware.ObdProtocols
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class MainTab {
    DIAG,
    XRAY,
    TUNE,
    DYNO,
    CARE
}

enum class DiagSubTab {
    LIVE,
    CHECKS,
    TOOLS
}

enum class TuneSubTab {
    ENGINE,
    PARTS,
    ASSEMBLY
}

enum class CareSubTab {
    SERVICE,
    FUEL,
    GARAGE
}

enum class TestMode {
    DYNO,
    SPEED,
    REAL_GPS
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
    val activeTab: MainTab = MainTab.DIAG,
    val diagSubTab: DiagSubTab = DiagSubTab.LIVE,
    val tuneSubTab: TuneSubTab = TuneSubTab.ENGINE,
    val careSubTab: CareSubTab = CareSubTab.SERVICE,
    val testMode: TestMode = TestMode.DYNO,
    val config: EngineConfig = EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125),
    val ecuBaseline: EcuCalibration = EcuMapEngine.defaultCalibration(
        EnginePlatforms.WAVE_125,
        EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125),
        enabled = false
    ),
    val ecuCalibration: EcuCalibration = EcuMapEngine.defaultCalibration(
        EnginePlatforms.WAVE_125,
        EnginePlatforms.stockConfigFor(EnginePlatforms.WAVE_125),
        enabled = false
    ),
    val ecuLockedCells: Set<String> = emptySet(),
    val ecuUndoCount: Int = 0,
    val ecuRedoCount: Int = 0,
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
    val liveDiagnostic: DiagnosticSessionState = DiagnosticSessionState(),
    val aiFaultState: com.example.ai.AiFaultUiState = com.example.ai.AiFaultUiState.Idle,
    val gpsState: com.example.hardware.GpsSessionState = com.example.hardware.GpsSessionState(),
    val activeBuildLabel: String = "${EnginePlatforms.WAVE_125.yearLabel} เดิมโรงงาน"
)

class MotoTuneViewModel(
    private val repository: GarageRepository,
    private val diagnosticClient: LiveDiagnosticClient? = null,
    private val gpsTracker: com.example.hardware.RealGpsTracker? = null
) : ViewModel() {

    private val gpsDragEngine = com.example.hardware.GpsDragEngine()
    private val aiFaultRepository by lazy { com.example.ai.AiFaultDiagnosisRepository() }
    private var aiDiagnosisJob: Job? = null

    private val _uiState = MutableStateFlow(MotoTuneUiState())
    val uiState: StateFlow<MotoTuneUiState> = _uiState.asStateFlow()

    val savedBuilds: StateFlow<List<SavedBuildEntity>> = repository.savedBuilds
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val presets: List<TuningPreset> = repository.presets

    private val _snackbarMessage = MutableSharedFlow<String>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private var dynoJob: Job? = null
    private var speedJob: Job? = null
    private var obdPollJob: Job? = null
    private var replayJob: Job? = null
    private var recordStartMs: Long = 0L

    private val ecuUndoStack = ArrayDeque<EcuCalibration>()
    private val ecuRedoStack = ArrayDeque<EcuCalibration>()
    private val maxUndoDepth = 25

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectDiagSubTab(subTab: DiagSubTab) {
        _uiState.update { it.copy(diagSubTab = subTab) }
    }

    fun selectTuneSubTab(subTab: TuneSubTab) {
        _uiState.update { it.copy(tuneSubTab = subTab) }
    }

    fun selectCareSubTab(subTab: CareSubTab) {
        _uiState.update { it.copy(careSubTab = subTab) }
    }

    fun selectTestMode(mode: TestMode) {
        _uiState.update { it.copy(testMode = mode) }
    }

    fun selectPlatform(platform: EnginePlatform) {
        stopAllRuns()
        val resolved = EnginePlatforms.resolve(platform.id, platform.modelYearId)
        val stockConfig = EnginePlatforms.stockConfigFor(resolved)
        val ecu = EcuMapEngine.defaultCalibration(resolved, stockConfig, enabled = false)
        val sim = EnginePhysicsCalculator.calculate(stockConfig, ecu)
        val cond = SpeedTestSimulator.defaultConditionsFor(resolved)
        val speedRes = SpeedTestSimulator.simulate(sim, cond)
        ecuUndoStack.clear()
        ecuRedoStack.clear()
        _uiState.update {
            it.copy(
                config = stockConfig,
                ecuBaseline = ecu,
                ecuCalibration = ecu,
                ecuLockedCells = emptySet(),
                ecuUndoCount = 0,
                ecuRedoCount = 0,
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
        val ecu = EcuMapEngine.defaultCalibration(resolved, stockConfig, enabled = false)
        val sim = EnginePhysicsCalculator.calculate(stockConfig, ecu)
        val cond = SpeedTestSimulator.defaultConditionsFor(resolved)
        val speedRes = SpeedTestSimulator.simulate(sim, cond)
        ecuUndoStack.clear()
        ecuRedoStack.clear()
        _uiState.update {
            it.copy(
                config = stockConfig,
                ecuBaseline = ecu,
                ecuCalibration = ecu,
                ecuLockedCells = emptySet(),
                ecuUndoCount = 0,
                ecuRedoCount = 0,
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
            val sim = EnginePhysicsCalculator.calculate(updated, state.ecuCalibration)
            val speedRes = SpeedTestSimulator.simulate(sim, state.speedConditions)
            state.copy(
                config = updated,
                simulation = sim,
                speedResult = speedRes,
                speedLive = SpeedLiveState(),
                activeTab = MainTab.TUNE,
                tuneSubTab = TuneSubTab.ENGINE,
                activeBuildLabel = "ลองใส่: ${part.name}"
            )
        }
        emitMessage("ใส่ \"${part.name}\" เข้าสเปกเครื่องแล้ว")
    }

    fun notifyCopiedPartCode(code: String) {
        emitMessage("คัดลอกรหัส $code แล้ว")
    }

    fun notifyMessage(msg: String) {
        emitMessage(msg)
    }

    fun updateConfig(transform: (EngineConfig) -> EngineConfig) {
        stopAllRuns()
        _uiState.update { state ->
            val updated = transform(state.config)
            val sim = EnginePhysicsCalculator.calculate(updated, state.ecuCalibration)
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

    // --- ECU Studio actions ---

    fun toggleEcuEnabled(enabled: Boolean) {
        updateEcuCalibration { it.copy(enabled = enabled) }
        emitMessage(if (enabled) "เปิดใช้ตารางจูน ECU Studio ร่วมกับไดโนแล้ว" else "ปิดใช้ตารางจูน (กลับค่าคำนวณมาตรฐาน)")
    }

    fun selectEcuLoadStrategy(strategy: EcuLoadStrategy) {
        updateEcuCalibration {
            it.copy(
                loadStrategy = strategy,
                loadAxis = EcuMapEngine.loadAxisFor(strategy)
            )
        }
    }

    fun updateEcuCell(mapType: EcuMapType, row: Int, col: Int, value: Float) {
        if (EcuMapEngine.cellLockKey(mapType, row, col) in _uiState.value.ecuLockedCells) {
            emitMessage("ช่องนี้ถูกล็อกไว้ — กดปลดล็อกก่อนแก้ไข")
            return
        }
        updateEcuCalibration(recordUndo = true) { ecu ->
            when (mapType) {
                EcuMapType.FUEL_VE -> ecu.copy(
                    enabled = true,
                    fuelVeMap = EcuMapEngine.updateCell(ecu.fuelVeMap, row, col, value, mapType.minValue, mapType.maxValue)
                )
                EcuMapType.IGNITION_BTDC -> ecu.copy(
                    enabled = true,
                    ignitionMap = EcuMapEngine.updateCell(ecu.ignitionMap, row, col, value, mapType.minValue, mapType.maxValue)
                )
                EcuMapType.TARGET_AFR -> ecu.copy(
                    enabled = true,
                    targetAfrMap = EcuMapEngine.updateCell(ecu.targetAfrMap, row, col, value, mapType.minValue, mapType.maxValue)
                )
            }
        }
    }

    fun toggleEcuCellLock(mapType: EcuMapType, row: Int, col: Int) {
        val key = EcuMapEngine.cellLockKey(mapType, row, col)
        _uiState.update { state ->
            val next = if (key in state.ecuLockedCells) state.ecuLockedCells - key else state.ecuLockedCells + key
            state.copy(ecuLockedCells = next)
        }
    }

    fun clearAllEcuLocks() {
        _uiState.update { it.copy(ecuLockedCells = emptySet()) }
        emitMessage("ปลดล็อกทุกช่องในตารางแล้ว")
    }

    fun undoEcu() {
        if (ecuUndoStack.isEmpty()) return
        val previous = ecuUndoStack.removeLast()
        ecuRedoStack.addLast(_uiState.value.ecuCalibration)
        applyEcuSnapshot(previous)
        emitMessage("ย้อนกลับค่าตาราง ECU แล้ว")
    }

    fun redoEcu() {
        if (ecuRedoStack.isEmpty()) return
        val next = ecuRedoStack.removeLast()
        ecuUndoStack.addLast(_uiState.value.ecuCalibration)
        applyEcuSnapshot(next)
        emitMessage("ทำซ้ำค่าตาราง ECU แล้ว")
    }

    fun autoTuneEcu() {
        val state = _uiState.value
        val tuned = EcuMapEngine.autoTuneFuelMap(
            state.ecuCalibration,
            state.simulation.platform,
            state.config,
            state.ecuLockedCells
        )
        updateEcuCalibration(recordUndo = true) { tuned }
        emitMessage("Auto-Tune รอบที่ ${tuned.autoTuneIterations} สำเร็จ (เคารพช่องที่ล็อกไว้)")
    }

    fun smoothEcuMap(mapType: EcuMapType) {
        val locks = _uiState.value.ecuLockedCells
        updateEcuCalibration(recordUndo = true) { ecu ->
            when (mapType) {
                EcuMapType.FUEL_VE -> ecu.copy(
                    enabled = true,
                    fuelVeMap = EcuMapEngine.smoothMap(ecu.fuelVeMap, mapType.minValue, mapType.maxValue, mapType, locks)
                )
                EcuMapType.IGNITION_BTDC -> ecu.copy(
                    enabled = true,
                    ignitionMap = EcuMapEngine.smoothMap(ecu.ignitionMap, mapType.minValue, mapType.maxValue, mapType, locks)
                )
                EcuMapType.TARGET_AFR -> ecu.copy(
                    enabled = true,
                    targetAfrMap = EcuMapEngine.smoothMap(ecu.targetAfrMap, mapType.minValue, mapType.maxValue, mapType, locks)
                )
            }
        }
        emitMessage("เกลี่ยตาราง ${mapType.shortLabel} (3×3) เรียบร้อย")
    }

    fun trimEcuMap(mapType: EcuMapType, delta: Float) {
        val locks = _uiState.value.ecuLockedCells
        updateEcuCalibration(recordUndo = true) { ecu ->
            when (mapType) {
                EcuMapType.FUEL_VE -> ecu.copy(
                    enabled = true,
                    fuelVeMap = EcuMapEngine.offsetGrid(ecu.fuelVeMap, delta, mapType.minValue, mapType.maxValue, mapType, locks)
                )
                EcuMapType.IGNITION_BTDC -> ecu.copy(
                    enabled = true,
                    ignitionMap = EcuMapEngine.offsetGrid(ecu.ignitionMap, delta, mapType.minValue, mapType.maxValue, mapType, locks)
                )
                EcuMapType.TARGET_AFR -> ecu.copy(
                    enabled = true,
                    targetAfrMap = EcuMapEngine.offsetGrid(ecu.targetAfrMap, delta, mapType.minValue, mapType.maxValue, mapType, locks)
                )
            }
        }
    }

    fun importEcuCsv(mapType: EcuMapType, csvText: String) {
        val state = _uiState.value
        val result = com.example.hardware.DataloggerEngine.importMapFromCsv(
            csvText = csvText,
            targetType = mapType,
            current = state.ecuCalibration,
            lockedCells = state.ecuLockedCells
        )
        result.onSuccess { mergedGrid ->
            updateEcuCalibration(recordUndo = true) { ecu ->
                when (mapType) {
                    EcuMapType.FUEL_VE -> ecu.copy(enabled = true, fuelVeMap = mergedGrid)
                    EcuMapType.IGNITION_BTDC -> ecu.copy(enabled = true, ignitionMap = mergedGrid)
                    EcuMapType.TARGET_AFR -> ecu.copy(enabled = true, targetAfrMap = mergedGrid)
                }
            }
            emitMessage("นำเข้าตาราง ${mapType.shortLabel} จาก CSV สำเร็จ")
        }.onFailure { err ->
            emitMessage(err.message ?: "อ่านไฟล์ CSV ไม่สำเร็จ")
        }
    }

    fun resetEcuMap() {
        val state = _uiState.value
        val fresh = EcuMapEngine.defaultCalibration(state.simulation.platform, state.config, enabled = state.ecuCalibration.enabled)
        updateEcuCalibration(recordUndo = true) { fresh }
        _uiState.update { it.copy(ecuBaseline = fresh) }
        emitMessage("รีเซ็ตตาราง ECU ตามสเปกเครื่องปัจจุบันแล้ว")
    }

    fun updateEcuCalibration(
        recordUndo: Boolean = false,
        transform: (EcuCalibration) -> EcuCalibration
    ) {
        stopAllRuns()
        val prev = _uiState.value.ecuCalibration
        val nextEcu = transform(prev)
        if (recordUndo && nextEcu != prev) {
            ecuUndoStack.addLast(prev)
            if (ecuUndoStack.size > maxUndoDepth) ecuUndoStack.removeFirst()
            ecuRedoStack.clear()
        }
        applyEcuSnapshot(nextEcu)
    }

    private fun applyEcuSnapshot(nextEcu: EcuCalibration) {
        _uiState.update { state ->
            val sim = EnginePhysicsCalculator.calculate(state.config, nextEcu)
            val speedRes = SpeedTestSimulator.simulate(sim, state.speedConditions)
            state.copy(
                ecuCalibration = nextEcu,
                ecuUndoCount = ecuUndoStack.size,
                ecuRedoCount = ecuRedoStack.size,
                simulation = sim,
                speedResult = speedRes,
                speedLive = SpeedLiveState(),
                dynoState = state.dynoState.copy(sweepRpm = null, hasCompletedRun = false, triggeredAlert = null)
            )
        }
    }

    fun buildEcuCsv(mapType: EcuMapType): String {
        val s = _uiState.value
        return EcuMapEngine.toCsv(s.ecuCalibration, mapType, s.simulation.platform)
    }

    // --- Real Hardware OBD2 / K-Line Diagnostics ---

    fun selectDiagnosticTransport(transport: ConnectionTransport) {
        disconnectDiagnostic()
        _uiState.update {
            it.copy(
                liveDiagnostic = DiagnosticSessionState(
                    transport = transport,
                    statusMessage = if (transport == ConnectionTransport.USB_OTG_FTDI)
                        "เสียบสาย USB-OTG + FTDI K-Line แล้วกด \"สแกนอุปกรณ์จริง\""
                    else "จับคู่ Bluetooth OBD2 (ELM327) ในตั้งค่ามือถือ แล้วกด \"สแกนอุปกรณ์จริง\""
                )
            )
        }
    }

    fun scanDiagnosticDevices() {
        val client = diagnosticClient ?: run {
            emitMessage("ไม่พบโมดูลสื่อสารฮาร์ดแวร์")
            return
        }
        val transport = _uiState.value.liveDiagnostic.transport
        if (transport == ConnectionTransport.USB_OTG_FTDI) {
            val found = client.scanUsbDevices()
            _uiState.update {
                it.copy(
                    liveDiagnostic = it.liveDiagnostic.copy(
                        devices = found,
                        statusMessage = if (found.isEmpty())
                            "ไม่พบสาย USB-OTG — กรุณาเสียบสาย FTDI/CH340/K-Line แล้วลองสแกนอีกครั้ง"
                        else "พบอุปกรณ์ USB ${found.size} รายการ แตะชื่ออุปกรณ์เพื่อเชื่อมต่อ"
                    )
                )
            }
        } else {
            val result = client.scanPairedBluetoothDevices()
            result.onSuccess { list ->
                _uiState.update {
                    it.copy(
                        liveDiagnostic = it.liveDiagnostic.copy(
                            devices = list,
                            statusMessage = if (list.isEmpty())
                                "ไม่พบอุปกรณ์ Bluetooth ที่จับคู่ — กรุณาจับคู่อแดปเตอร์ OBD2 ในหน้าตั้งค่า Android ก่อน"
                            else "พบอุปกรณ์ที่จับคู่ ${list.size} รายการ แตะชื่อเพื่อเชื่อมต่อ"
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        liveDiagnostic = it.liveDiagnostic.copy(
                            devices = emptyList(),
                            connectionState = ConnectionState.ERROR,
                            statusMessage = err.message ?: "เปิด Bluetooth ไม่สำเร็จ"
                        )
                    )
                }
            }
        }
    }

    fun connectDiagnosticDevice(device: HardwareDeviceItem) {
        val client = diagnosticClient ?: return
        obdPollJob?.cancel()
        _uiState.update {
            it.copy(
                liveDiagnostic = it.liveDiagnostic.copy(
                    connectionState = ConnectionState.CONNECTING,
                    statusMessage = "กำลังเชื่อมต่อไปยัง ${device.name}..."
                )
            )
        }
        viewModelScope.launch {
            val logAppender: (String) -> Unit = { line ->
                _uiState.update { s ->
                    s.copy(liveDiagnostic = s.liveDiagnostic.copy(protocolLog = (s.liveDiagnostic.protocolLog + line).takeLast(12)))
                }
            }
            val res = if (device.transport == ConnectionTransport.USB_OTG_FTDI) {
                client.connectUsb(device, logAppender)
            } else {
                val mac = device.macAddress
                if (mac.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            liveDiagnostic = it.liveDiagnostic.copy(
                                connectionState = ConnectionState.ERROR,
                                statusMessage = "ไม่พบที่อยู่ MAC ของอุปกรณ์ Bluetooth กรุณาสแกนใหม่"
                            )
                        )
                    }
                    emitMessage("ไม่พบที่อยู่ MAC ของอุปกรณ์ Bluetooth กรุณาสแกนใหม่")
                    return@launch
                }
                client.connectBluetooth(mac, logAppender)
            }
            res.onSuccess {
                _uiState.update {
                    it.copy(
                        liveDiagnostic = it.liveDiagnostic.copy(
                            connectionState = ConnectionState.CONNECTED,
                            connectedDeviceName = device.name,
                            statusMessage = "เชื่อมต่อ ${device.name} สำเร็จ — กด \"เริ่มอ่านสด\" หรือ \"อ่านโค้ดเสีย\""
                        )
                    )
                }
                emitMessage("เชื่อมต่อ ${device.name} สำเร็จ!")
                // Auto-detect supported PIDs (0100 / 0120 / 0140) right after connecting
                runCatching {
                    val found = client.detectSupportedPids()
                    if (found.isNotEmpty()) {
                        _uiState.update { s ->
                            s.copy(
                                liveDiagnostic = s.liveDiagnostic.copy(
                                    supportedPids = found,
                                    pidsDetected = true,
                                    protocolLog = (s.liveDiagnostic.protocolLog + "PID Scan → รองรับ ${found.size} PID").takeLast(12)
                                )
                            )
                        }
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        liveDiagnostic = it.liveDiagnostic.copy(
                            connectionState = ConnectionState.ERROR,
                            connectedDeviceName = null,
                            statusMessage = err.message ?: "เชื่อมต่อไม่สำเร็จ"
                        )
                    )
                }
            }
        }
    }

    fun disconnectDiagnostic() {
        obdPollJob?.cancel()
        obdPollJob = null
        diagnosticClient?.disconnect()
        _uiState.update {
            it.copy(
                liveDiagnostic = it.liveDiagnostic.copy(
                    connectionState = ConnectionState.DISCONNECTED,
                    connectedDeviceName = null,
                    isPolling = false,
                    isRecordingLog = false,
                    telemetry = LiveTelemetry(),
                    safetyGate = com.example.hardware.DataloggerEngine.evaluateSafetyGate(LiveTelemetry(), isConnected = false),
                    tpsSweep = com.example.hardware.TpsSweepState(),
                    batteryTest = com.example.hardware.BatteryTestState(),
                    coolingTracker = com.example.hardware.CoolingFanTrackerState(),
                    supportedPids = emptySet(),
                    pidsDetected = false,
                    pendingDtcCodes = emptyList(),
                    permanentDtcCodes = emptyList(),
                    readiness = com.example.hardware.ReadinessInfo(),
                    vehicleInfo = com.example.hardware.VehicleInfo(),
                    trimWatch = com.example.hardware.TrimWatchState(),
                    accelTimer = com.example.hardware.ObdAccelTimerState(),
                    statusMessage = "ตัดการเชื่อมต่อแล้ว"
                )
            )
        }
    }

    fun toggleObdPolling() {
        val client = diagnosticClient ?: run {
            emitMessage("ไม่พบโมดูลสื่อสารฮาร์ดแวร์")
            return
        }
        if (_uiState.value.liveDiagnostic.isPolling) {
            obdPollJob?.cancel()
            obdPollJob = null
            _uiState.update { s ->
                val nextSweep = if (s.liveDiagnostic.tpsSweep.isRecording) {
                    com.example.hardware.SensorHealthEngine.finalizeTpsSweep(s.liveDiagnostic.tpsSweep)
                } else s.liveDiagnostic.tpsSweep
                val nextBattery = if (s.liveDiagnostic.batteryTest.isRecording) {
                    com.example.hardware.BatteryAndCoolingEngine.finalizeBatteryTest(s.liveDiagnostic.batteryTest)
                } else s.liveDiagnostic.batteryTest
                s.copy(
                    liveDiagnostic = s.liveDiagnostic.copy(
                        isPolling = false,
                        tpsSweep = nextSweep,
                        batteryTest = nextBattery
                    )
                )
            }
            return
        }
        if (!client.isConnected()) {
            emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ก่อนเริ่มอ่านค่าสด")
            return
        }
        _uiState.update { it.copy(liveDiagnostic = it.liveDiagnostic.copy(isPolling = true)) }
        obdPollJob = viewModelScope.launch {
            val allPids = listOf(
                "010C" to 0x0C, "0111" to 0x11, "0105" to 0x05, "010F" to 0x0F,
                "010B" to 0x0B, "010D" to 0x0D, "010E" to 0x0E, "0142" to 0x42,
                "0114" to 0x14, "0106" to 0x06, "0107" to 0x07, "0144" to 0x44,
                "015E" to 0x5E
            )
            var pidIndex = 0
            while (isActive && client.isConnected()) {
                val diagNow = _uiState.value.liveDiagnostic
                val fastTpsMode = diagNow.tpsSweep.isRecording
                val fastBatteryMode = diagNow.batteryTest.isRecording
                val fastAccelMode = diagNow.accelTimer.isActive
                val activePids = if (diagNow.pidsDetected && diagNow.supportedPids.isNotEmpty()) {
                    allPids.filter { it.second in diagNow.supportedPids }.map { it.first }
                        .ifEmpty { allPids.map { it.first } }
                } else {
                    allPids.map { it.first }
                }
                val pid = when {
                    fastTpsMode -> "0111"
                    fastBatteryMode -> "0142"
                    fastAccelMode -> "010D"
                    else -> {
                        val p = activePids[pidIndex % activePids.size]
                        pidIndex++
                        p
                    }
                }
                val raw = try {
                    client.queryMode01(pid)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleObdFailure(e)
                    break
                }
                if (ObdProtocols.isElmErrorResponse(raw)) {
                    _uiState.update { s ->
                        s.copy(
                            liveDiagnostic = s.liveDiagnostic.copy(
                                protocolLog = (s.liveDiagnostic.protocolLog + "PID $pid ← $raw").takeLast(12)
                            )
                        )
                    }
                } else if (raw.isNotBlank()) {
                    _uiState.update { s ->
                        val stoichAfr = s.config.fuelType.stoichAfr
                        val parsedTel = ObdProtocols.applyMode01Response(
                            current = s.liveDiagnostic.telemetry,
                            raw = raw,
                            stoichAfr = stoichAfr
                        )
                        val nextTel = com.example.hardware.DataloggerEngine.enrichFuelMetrics(
                            telemetry = parsedTel,
                            displacementCc = s.simulation.displacementCc,
                            stoichAfr = stoichAfr
                        )
                        val nextGate = com.example.hardware.DataloggerEngine.evaluateSafetyGate(nextTel, isConnected = true)
                        val nextSweep = if (pid == "0111" && s.liveDiagnostic.tpsSweep.isRecording && nextTel.tpsPct != null) {
                            com.example.hardware.SensorHealthEngine.recordTpsSample(
                                current = s.liveDiagnostic.tpsSweep,
                                rawPct = nextTel.tpsPct
                            )
                        } else {
                            s.liveDiagnostic.tpsSweep
                        }
                        val nextBattery = if (pid == "0142" && s.liveDiagnostic.batteryTest.isRecording && nextTel.batteryVolts != null) {
                            com.example.hardware.BatteryAndCoolingEngine.recordBatterySample(
                                current = s.liveDiagnostic.batteryTest,
                                volts = nextTel.batteryVolts
                            )
                        } else {
                            s.liveDiagnostic.batteryTest
                        }
                        val nextCooling = if (pid == "0105" && nextTel.ectC != null) {
                            com.example.hardware.BatteryAndCoolingEngine.updateCoolingTracker(
                                current = s.liveDiagnostic.coolingTracker,
                                ectC = nextTel.ectC
                            )
                        } else {
                            s.liveDiagnostic.coolingTracker
                        }
                        val nextTrimWatch = if (pid == "0106" || pid == "0107" || pid == "0114") {
                            com.example.hardware.ObdAdvancedEngine.updateTrimWatch(
                                current = s.liveDiagnostic.trimWatch,
                                stftPct = nextTel.stftPct,
                                ltftPct = nextTel.ltftPct,
                                o2Volts = nextTel.o2Volts,
                                rpm = nextTel.rpm
                            )
                        } else {
                            s.liveDiagnostic.trimWatch
                        }
                        val nextAccel = if (pid == "010D" && nextTel.speedKmh != null) {
                            com.example.hardware.ObdAdvancedEngine.onAccelSpeedSample(
                                current = s.liveDiagnostic.accelTimer,
                                speedKmh = nextTel.speedKmh,
                                nowMs = System.currentTimeMillis()
                            )
                        } else {
                            s.liveDiagnostic.accelTimer
                        }
                        val nextFrames = if (s.liveDiagnostic.isRecordingLog && nextTel.hasAnyData) {
                            val elapsed = ((System.currentTimeMillis() - recordStartMs).coerceAtLeast(0L)) / 1000f
                            val frame = com.example.hardware.DataLogFrame(
                                elapsedSec = elapsed,
                                rpm = nextTel.rpm,
                                tpsPct = nextTel.tpsPct,
                                ectC = nextTel.ectC,
                                iatC = nextTel.iatC,
                                mapKpa = nextTel.mapKpa,
                                speedKmh = nextTel.speedKmh,
                                timingDeg = nextTel.timingAdvanceDeg,
                                batteryVolts = nextTel.batteryVolts,
                                o2Volts = nextTel.o2Volts,
                                stftPct = nextTel.stftPct,
                                ltftPct = nextTel.ltftPct,
                                afr = nextTel.commandedAfr,
                                fuelRateLh = nextTel.fuelRateLh ?: nextTel.estimatedFuelRateLh,
                                kmPerL = nextTel.estimatedKmPerL
                            )
                            (s.liveDiagnostic.recordedFrames + frame).takeLast(1200)
                        } else s.liveDiagnostic.recordedFrames
                        s.copy(
                            liveDiagnostic = s.liveDiagnostic.copy(
                                telemetry = nextTel,
                                safetyGate = nextGate,
                                tpsSweep = nextSweep,
                                batteryTest = nextBattery,
                                coolingTracker = nextCooling,
                                trimWatch = nextTrimWatch,
                                accelTimer = nextAccel,
                                recordedFrames = nextFrames
                            )
                        )
                    }
                }
                delay(if (fastTpsMode || fastBatteryMode || fastAccelMode) 75L else 120L)
            }
            _uiState.update { it.copy(liveDiagnostic = it.liveDiagnostic.copy(isPolling = false)) }
        }
    }

    fun startTpsSweep() {
        val client = diagnosticClient
        if (client == null || !client.isConnected()) {
            emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ OBD2 ก่อนเริ่มเทส TPS")
            return
        }
        _uiState.update {
            it.copy(
                liveDiagnostic = it.liveDiagnostic.copy(
                    tpsSweep = com.example.hardware.TpsSweepState(
                        isRecording = true,
                        verdict = com.example.hardware.TpsVerdict.RECORDING,
                        detailTh = "กำลังอ่าน TPS แบบไวพิเศษ — ค่อย ๆ บิดคันเร่ง 0→100% แล้วปล่อยกลับช้า ๆ"
                    )
                )
            )
        }
        if (!_uiState.value.liveDiagnostic.isPolling) {
            toggleObdPolling()
        }
        emitMessage("เริ่มเทสกวาด TPS แล้ว ค่อย ๆ บิดคันเร่ง 0→100% แล้วกดหยุดเพื่อดูผล")
    }

    fun stopTpsSweep() {
        val current = _uiState.value.liveDiagnostic.tpsSweep
        val result = com.example.hardware.SensorHealthEngine.finalizeTpsSweep(current)
        _uiState.update { it.copy(liveDiagnostic = it.liveDiagnostic.copy(tpsSweep = result)) }
        emitMessage("สรุปผลเทส TPS: ${result.verdict.titleTh}")
    }

    fun resetTpsSweep() {
        _uiState.update {
            it.copy(
                liveDiagnostic = it.liveDiagnostic.copy(
                    tpsSweep = com.example.hardware.TpsSweepState()
                )
            )
        }
    }

    fun startBatteryTest() {
        val client = diagnosticClient
        if (client == null || !client.isConnected()) {
            emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ OBD2 ก่อนเริ่มเทสแบตเตอรี่")
            return
        }
        _uiState.update {
            it.copy(
                liveDiagnostic = it.liveDiagnostic.copy(
                    batteryTest = com.example.hardware.BatteryTestState(
                        isRecording = true,
                        verdict = com.example.hardware.BatteryVerdict.RECORDING,
                        detailTh = "กำลังอ่านแรงดัน 0142 แบบไว — กดสตาร์ทแล้วเร่งเครื่อง ~3,000 RPM จากนั้นกดหยุด"
                    )
                )
            )
        }
        if (!_uiState.value.liveDiagnostic.isPolling) {
            toggleObdPolling()
        }
        emitMessage("เริ่มบันทึกแรงดันแบต/ชาร์จแล้ว")
    }

    fun stopBatteryTest() {
        val finalized = com.example.hardware.BatteryAndCoolingEngine.finalizeBatteryTest(
            _uiState.value.liveDiagnostic.batteryTest
        )
        _uiState.update { it.copy(liveDiagnostic = it.liveDiagnostic.copy(batteryTest = finalized)) }
        emitMessage("สรุปผลแบต/ชาร์จ: ${finalized.verdict.titleTh}")
    }

    fun resetBatteryTest() {
        _uiState.update {
            it.copy(liveDiagnostic = it.liveDiagnostic.copy(batteryTest = com.example.hardware.BatteryTestState()))
        }
    }

    fun readFreezeFrame() {
        val client = diagnosticClient ?: run {
            emitMessage("ไม่พบโมดูลสื่อสารฮาร์ดแวร์")
            return
        }
        if (!client.isConnected()) {
            emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ OBD2 ก่อนอ่าน Freeze Frame")
            return
        }
        viewModelScope.launch {
            try {
                val ff = client.readFreezeFrame()
                _uiState.update { s ->
                    s.copy(
                        liveDiagnostic = s.liveDiagnostic.copy(
                            freezeFrame = ff,
                            protocolLog = (s.liveDiagnostic.protocolLog + "Mode 02 → ${if (ff.hasAnyData) "OK" else "No Data"}").takeLast(12)
                        )
                    )
                }
                emitMessage(if (ff.hasAnyData) "อ่านข้อมูล Freeze Frame สำเร็จ" else "ไม่พบข้อมูล Freeze Frame ในกล่อง ECU")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleObdFailure(e)
            }
        }
    }

    fun buildShareableDiagnosticReport(): String {
        val s = _uiState.value
        val p = s.simulation.platform
        return ObdProtocols.buildDiagnosticReportText(p.name, p.yearLabel, s.liveDiagnostic)
    }

    fun runAiFaultDiagnosis(selectedSymptoms: List<String>, customNote: String) {
        aiDiagnosisJob?.cancel()
        val s = _uiState.value
        val platform = s.simulation.platform
        val report = ObdProtocols.buildDiagnosticReportText(platform.name, platform.yearLabel, s.liveDiagnostic)
        val prompt = buildString {
            appendLine("กรุณาวิเคราะห์อาการเสียของรถมอเตอร์ไซค์คันนี้อย่างละเอียดและระบุ hotspotId ที่แม่นยำ:")
            appendLine("รุ่นรถ: ${platform.name} (${platform.yearLabel}) · ซีซีปรับแต่งปัจจุบัน: ${String.format("%.1f", s.simulation.displacementCc)} cc")
            appendLine("อาการที่ผู้ใช้เลือก: ${if (selectedSymptoms.isEmpty()) "ไม่ได้เลือก" else selectedSymptoms.joinToString(", ")}")
            appendLine("คำอธิบายเพิ่มเติมจากผู้ใช้: ${customNote.ifBlank { "ไม่มี" }}")
            appendLine()
            appendLine("ข้อมูลตรวจเช็คจากแอพ (ถ้ามี — อย่าแต่งค่าที่ขึ้นเป็น —):")
            appendLine(report)
        }
        _uiState.update { it.copy(aiFaultState = com.example.ai.AiFaultUiState.Loading("กำลังเตรียมข้อมูลส่งวิเคราะห์...")) }
        aiDiagnosisJob = viewModelScope.launch {
            val res = aiFaultRepository.diagnose(prompt) { statusMsg ->
                _uiState.update { it.copy(aiFaultState = com.example.ai.AiFaultUiState.Loading(statusMsg)) }
            }
            res.onSuccess { diagnosis ->
                _uiState.update { it.copy(aiFaultState = com.example.ai.AiFaultUiState.Success(diagnosis)) }
                emitMessage("AI วิเคราะห์จุดเสียเสร็จสิ้น (${diagnosis.predictions.size} ตำแหน่ง)")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        aiFaultState = com.example.ai.AiFaultUiState.Error(
                            err.message ?: "วิเคราะห์อาการเสียด้วย AI ไม่สำเร็จ"
                        )
                    )
                }
            }
        }
    }

    fun toggleLogRecording() {
        val current = _uiState.value.liveDiagnostic
        if (current.isRecordingLog) {
            _uiState.update { it.copy(liveDiagnostic = it.liveDiagnostic.copy(isRecordingLog = false)) }
            emitMessage("หยุดบันทึก Log แล้ว (${current.recordedFrames.size} เฟรม)")
        } else {
            val client = diagnosticClient
            if (client == null || !client.isConnected()) {
                emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ OBD2 ก่อนเริ่มอัด Log")
                return
            }
            recordStartMs = System.currentTimeMillis()
            _uiState.update { it.copy(liveDiagnostic = it.liveDiagnostic.copy(isRecordingLog = true)) }
            if (!current.isPolling) {
                toggleObdPolling()
            }
            emitMessage("เริ่มบันทึกค่าจริงลง Datalogger แล้ว")
        }
    }

    fun clearRecordedLog() {
        _uiState.update { it.copy(liveDiagnostic = it.liveDiagnostic.copy(recordedFrames = emptyList(), isRecordingLog = false)) }
        emitMessage("ล้างข้อมูล Log ที่บันทึกไว้แล้ว")
    }

    fun buildDatalogCsv(): String = com.example.hardware.DataloggerEngine.exportLogCsv(_uiState.value.liveDiagnostic.recordedFrames)

    fun loadReplayCsv(fileName: String, csvText: String) {
        replayJob?.cancel()
        val frames = com.example.hardware.DataloggerEngine.parseLogCsv(csvText)
        if (frames.isEmpty()) {
            emitMessage("ไม่พบเฟรมข้อมูลในไฟล์ Log CSV")
            return
        }
        _uiState.update {
            it.copy(
                liveDiagnostic = it.liveDiagnostic.copy(
                    replayFrames = frames,
                    replayIndex = 0,
                    isReplaying = false,
                    replayFileName = fileName
                )
            )
        }
        emitMessage("โหลดไฟล์ Log \"$fileName\" (${frames.size} เฟรม) พร้อม Replay บน Heatmap")
    }

    fun seekReplayIndex(index: Int) {
        val maxIdx = _uiState.value.liveDiagnostic.replayFrames.lastIndex.coerceAtLeast(0)
        _uiState.update {
            it.copy(liveDiagnostic = it.liveDiagnostic.copy(replayIndex = index.coerceIn(0, maxIdx)))
        }
    }

    fun toggleReplayPlayback() {
        val session = _uiState.value.liveDiagnostic
        if (session.replayFrames.isEmpty()) return
        if (session.isReplaying) {
            replayJob?.cancel()
            replayJob = null
            _uiState.update { it.copy(liveDiagnostic = it.liveDiagnostic.copy(isReplaying = false)) }
            return
        }
        _uiState.update { it.copy(liveDiagnostic = it.liveDiagnostic.copy(isReplaying = true)) }
        replayJob = viewModelScope.launch {
            var idx = _uiState.value.liveDiagnostic.replayIndex
            val frames = _uiState.value.liveDiagnostic.replayFrames
            while (isActive && idx < frames.size) {
                _uiState.update { it.copy(liveDiagnostic = it.liveDiagnostic.copy(replayIndex = idx)) }
                delay(180L)
                idx++
            }
            _uiState.update { it.copy(liveDiagnostic = it.liveDiagnostic.copy(isReplaying = false)) }
        }
    }

    fun readDtcCodes() {
        val client = diagnosticClient ?: run {
            emitMessage("ไม่พบโมดูลสื่อสารฮาร์ดแวร์")
            return
        }
        if (!client.isConnected()) {
            emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ OBD2 ก่อนอ่านโค้ดเสีย")
            return
        }
        viewModelScope.launch {
            try {
                val codes = client.readDtcCodes()
                _uiState.update { s ->
                    s.copy(
                        liveDiagnostic = s.liveDiagnostic.copy(
                            dtcCodes = codes,
                            protocolLog = (s.liveDiagnostic.protocolLog + "DTC Read → ${codes.size} code(s)").takeLast(12)
                        )
                    )
                }
                emitMessage(if (codes.isEmpty()) "ไม่พบโค้ดผิดปกติ (0 DTC)" else "พบโค้ดผิดปกติ ${codes.size} รายการ")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleObdFailure(e)
            }
        }
    }

    fun clearDtcCodes() {
        if (_uiState.value.liveDiagnostic.safetyGate.blockWriteActions) {
            emitMessage("Safety Gate บล็อกคำสั่งลบโค้ด — กรุณาตรวจไฟแบตและความร้อนเครื่องก่อน")
            return
        }
        val client = diagnosticClient ?: run {
            emitMessage("ไม่พบโมดูลสื่อสารฮาร์ดแวร์")
            return
        }
        if (!client.isConnected()) {
            emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ OBD2 ก่อนลบโค้ดเสีย")
            return
        }
        viewModelScope.launch {
            try {
                client.clearDtcCodes().onSuccess { raw ->
                    _uiState.update { s ->
                        s.copy(
                            liveDiagnostic = s.liveDiagnostic.copy(
                                dtcCodes = emptyList(),
                                pendingDtcCodes = emptyList(),
                                protocolLog = (s.liveDiagnostic.protocolLog + "DTC Clear ← $raw").takeLast(12)
                            )
                        )
                    }
                    emitMessage("ส่งคำสั่งลบโค้ดเสีย (Mode 04) แล้ว (โค้ด Permanent 0A จะหายหลังวิ่งครบเงื่อนไข ECU)")
                }.onFailure { err ->
                    handleObdFailure(err)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleObdFailure(e)
            }
        }
    }

    fun scanSupportedPids() {
        val client = diagnosticClient ?: run {
            emitMessage("ไม่พบโมดูลสื่อสารฮาร์ดแวร์")
            return
        }
        if (!client.isConnected()) {
            emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ OBD2 ก่อนสแกน PID ที่รองรับ")
            return
        }
        viewModelScope.launch {
            try {
                val found = client.detectSupportedPids()
                _uiState.update { s ->
                    s.copy(
                        liveDiagnostic = s.liveDiagnostic.copy(
                            supportedPids = found,
                            pidsDetected = true,
                            protocolLog = (s.liveDiagnostic.protocolLog + "PID Scan (0100/20/40) → ${found.size} PID").takeLast(12)
                        )
                    )
                }
                emitMessage(
                    if (found.isEmpty()) "กล่อง ECU ไม่ตอบกลับรายการ PID ที่รองรับ"
                    else "สแกนพบ PID ที่รถรองรับ ${found.size} รายการ"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleObdFailure(e)
            }
        }
    }

    fun readExtendedDtcs() {
        val client = diagnosticClient ?: run {
            emitMessage("ไม่พบโมดูลสื่อสารฮาร์ดแวร์")
            return
        }
        if (!client.isConnected()) {
            emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ OBD2 ก่อนอ่านโค้ด 07 / 0A")
            return
        }
        viewModelScope.launch {
            try {
                val confirmed = client.readDtcCodes()
                val pending = client.readPendingDtcCodes()
                val permanent = client.readPermanentDtcCodes()
                _uiState.update { s ->
                    s.copy(
                        liveDiagnostic = s.liveDiagnostic.copy(
                            dtcCodes = confirmed,
                            pendingDtcCodes = pending,
                            permanentDtcCodes = permanent,
                            protocolLog = (s.liveDiagnostic.protocolLog +
                                "DTC 03/07/0A → ${confirmed.size}/${pending.size}/${permanent.size}").takeLast(12)
                        )
                    )
                }
                emitMessage("อ่านโค้ดครบ: ปัจจุบัน ${confirmed.size} · Pending ${pending.size} · Permanent ${permanent.size}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleObdFailure(e)
            }
        }
    }

    fun readReadinessInfo() {
        val client = diagnosticClient ?: run {
            emitMessage("ไม่พบโมดูลสื่อสารฮาร์ดแวร์")
            return
        }
        if (!client.isConnected()) {
            emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ OBD2 ก่อนอ่านสถานะเช็ครถมือสอง")
            return
        }
        viewModelScope.launch {
            try {
                val info = client.readReadinessInfo()
                _uiState.update { s ->
                    s.copy(
                        liveDiagnostic = s.liveDiagnostic.copy(
                            readiness = info,
                            protocolLog = (s.liveDiagnostic.protocolLog + "Readiness 0101/0131 → ${info.verdictTh}").takeLast(12)
                        )
                    )
                }
                emitMessage("เช็ครถมือสอง: ${info.verdictTh}")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleObdFailure(e)
            }
        }
    }

    fun readVehicleInfo() {
        val client = diagnosticClient ?: run {
            emitMessage("ไม่พบโมดูลสื่อสารฮาร์ดแวร์")
            return
        }
        if (!client.isConnected()) {
            emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ OBD2 ก่อนอ่านข้อมูลกล่อง ECU")
            return
        }
        viewModelScope.launch {
            try {
                val info = client.readVehicleInfo()
                _uiState.update { s ->
                    s.copy(
                        liveDiagnostic = s.liveDiagnostic.copy(
                            vehicleInfo = info,
                            protocolLog = (s.liveDiagnostic.protocolLog +
                                "Mode 09 → VIN:${info.vin ?: "—"} CalID:${info.calibrationId ?: "—"}").takeLast(12)
                        )
                    )
                }
                emitMessage(
                    if (info.hasData) "อ่านข้อมูลกล่อง ECU (Mode 09) สำเร็จ"
                    else "กล่อง ECU รุ่นนี้ไม่ส่งค่า VIN / Cal ID ผ่าน Mode 09"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleObdFailure(e)
            }
        }
    }

    fun armObdAccelTimer() {
        val client = diagnosticClient
        if (client == null || !client.isConnected()) {
            emitMessage("กรุณาเชื่อมต่ออแดปเตอร์ OBD2 ก่อนตั้งเวลาจับอัตราเร่ง")
            return
        }
        _uiState.update { s ->
            s.copy(
                liveDiagnostic = s.liveDiagnostic.copy(
                    accelTimer = com.example.hardware.ObdAccelTimerState(
                        phase = com.example.hardware.AccelTimerPhase.ARMED
                    )
                )
            )
        }
        if (!_uiState.value.liveDiagnostic.isPolling) {
            toggleObdPolling()
        }
        emitMessage("ตั้งเวลาจับอัตราเร่งแล้ว — ออกตัวเมื่อพร้อม (เริ่มจับอัตโนมัติเกิน 2 km/h)")
    }

    fun resetObdAccelTimer() {
        _uiState.update { s ->
            s.copy(
                liveDiagnostic = s.liveDiagnostic.copy(
                    accelTimer = com.example.hardware.ObdAccelTimerState()
                )
            )
        }
    }

    fun sendHondaKlineInit() {
        if (_uiState.value.liveDiagnostic.safetyGate.blockWriteActions) {
            emitMessage("Safety Gate บล็อกคำสั่ง Init — กรุณาตรวจไฟแบตและความร้อนเครื่องก่อน")
            return
        }
        val client = diagnosticClient ?: run {
            emitMessage("ไม่พบโมดูลสื่อสารฮาร์ดแวร์")
            return
        }
        if (!client.isConnected()) {
            emitMessage("กรุณาเสียบสาย USB-OTG FTDI และเชื่อมต่อก่อนส่งคำสั่ง K-Line")
            return
        }
        viewModelScope.launch {
            val res = client.sendHondaKlineInit { line ->
                _uiState.update { s ->
                    s.copy(liveDiagnostic = s.liveDiagnostic.copy(protocolLog = (s.liveDiagnostic.protocolLog + line).takeLast(12)))
                }
            }
            res.onSuccess { msg -> emitMessage("K-Line: $msg") }
                .onFailure { err -> handleObdFailure(err) }
        }
    }

    private fun handleObdFailure(err: Throwable) {
        val msg = err.message ?: "สื่อสารกับอแดปเตอร์ OBD2 ไม่สำเร็จ"
        val stillConnected = diagnosticClient?.isConnected() == true
        if (!stillConnected) {
            obdPollJob?.cancel()
            obdPollJob = null
            _uiState.update { s ->
                s.copy(
                    liveDiagnostic = s.liveDiagnostic.copy(
                        connectionState = ConnectionState.ERROR,
                        connectedDeviceName = null,
                        isPolling = false,
                        isRecordingLog = false,
                        statusMessage = msg,
                        protocolLog = (s.liveDiagnostic.protocolLog + "ERR ← $msg").takeLast(12)
                    )
                )
            }
        } else {
            _uiState.update { s ->
                s.copy(
                    liveDiagnostic = s.liveDiagnostic.copy(
                        protocolLog = (s.liveDiagnostic.protocolLog + "ERR ← $msg").takeLast(12)
                    )
                )
            }
        }
        emitMessage(msg)
    }

    // --- Existing Speed / Build / Dyno Logic ---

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
            val sim = EnginePhysicsCalculator.calculate(fixed, state.ecuCalibration)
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
        val platform = EnginePlatforms.resolve(preset.config.platformId, preset.config.modelYearId)
        val ecu = EcuMapEngine.defaultCalibration(platform, preset.config, enabled = false)
        val sim = EnginePhysicsCalculator.calculate(preset.config, ecu)
        val cond = SpeedTestSimulator.defaultConditionsFor(sim.platform)
        val speedRes = SpeedTestSimulator.simulate(sim, cond)
        ecuUndoStack.clear()
        ecuRedoStack.clear()
        _uiState.update {
            it.copy(
                config = preset.config,
                ecuBaseline = ecu,
                ecuCalibration = ecu,
                ecuLockedCells = emptySet(),
                ecuUndoCount = 0,
                ecuRedoCount = 0,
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
        val platform = EnginePlatforms.resolve(cfg.platformId, cfg.modelYearId)
        val ecu = EcuMapEngine.defaultCalibration(platform, cfg, enabled = false)
        val sim = EnginePhysicsCalculator.calculate(cfg, ecu)
        val cond = SpeedTestSimulator.defaultConditionsFor(sim.platform)
        val speedRes = SpeedTestSimulator.simulate(sim, cond)
        ecuUndoStack.clear()
        ecuRedoStack.clear()
        _uiState.update {
            it.copy(
                config = cfg,
                ecuBaseline = ecu,
                ecuCalibration = ecu,
                ecuLockedCells = emptySet(),
                ecuUndoCount = 0,
                ecuRedoCount = 0,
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
            emitMessage("บันทึกสเปก \"$cleanName\" ลงอู่เรียบร้อย")
        }
    }

    fun deleteBuild(id: Int) {
        viewModelScope.launch {
            repository.deleteBuild(id)
            emitMessage("ลบสเปกออกจากอู่แล้ว")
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
                emitMessage("ทดสอบไดโนเสร็จสิ้น — พบจุดเตือน: $alertMsg")
            } else {
                emitMessage("ทดสอบไดโนผ่านฉลุย! พีค ${String.format("%.1f", sim.peakHp)} HP")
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
            emitMessage(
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
        _snackbarMessage.tryEmit(msg)
    }

    // --- Real Road GPS Speed & Drag Tracker ---

    fun startRealGps() {
        val tracker = gpsTracker ?: run {
            emitMessage("ไม่พบโมดูล GPS บนอุปกรณ์นี้")
            return
        }
        gpsDragEngine.startTracking()
        _uiState.update { it.copy(gpsState = gpsDragEngine.state) }
        val result = tracker.start(
            onFix = { fix ->
                val updated = gpsDragEngine.onFix(fix)
                _uiState.update { it.copy(gpsState = updated) }
            },
            onProviderState = { msg ->
                _uiState.update { s ->
                    s.copy(gpsState = s.gpsState.copy(statusMessage = msg))
                }
            }
        )
        result.onFailure { err ->
            val msg = err.message ?: "เปิด GPS ไม่สำเร็จ"
            gpsDragEngine.markError(msg)
            _uiState.update { it.copy(gpsState = gpsDragEngine.state) }
            emitMessage(msg)
        }
    }

    fun stopRealGps() {
        gpsTracker?.stop()
        gpsDragEngine.stopTracking()
        _uiState.update { it.copy(gpsState = gpsDragEngine.state) }
        emitMessage("หยุดจับสัญญาณ GPS แล้ว")
    }

    fun armRealGpsLaunch() {
        if (!_uiState.value.gpsState.isTracking) return
        gpsDragEngine.armLaunch()
        _uiState.update { it.copy(gpsState = gpsDragEngine.state) }
        emitMessage("พร้อมออกตัว! บิดออกตัวเกิน 2.5 km/h เพื่อจับเวลาอัตโนมัติ")
    }

    fun buildRealGpsCsv(): String {
        val s = _uiState.value
        return com.example.hardware.GpsDragEngine.exportCsv(
            s.gpsState,
            "${s.simulation.platform.name} (${s.simulation.platform.yearLabel})"
        )
    }

    override fun onCleared() {
        obdPollJob?.cancel()
        replayJob?.cancel()
        gpsTracker?.stop()
        diagnosticClient?.disconnect()
        super.onCleared()
    }

    class Factory(
        private val repository: GarageRepository,
        private val diagnosticClient: LiveDiagnosticClient? = null,
        private val gpsTracker: com.example.hardware.RealGpsTracker? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MotoTuneViewModel(repository, diagnosticClient, gpsTracker) as T
        }
    }
}
