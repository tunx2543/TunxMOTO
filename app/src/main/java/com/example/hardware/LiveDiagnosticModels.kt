package com.example.hardware

enum class ConnectionTransport(
    val label: String,
    val shortLabel: String,
    val detail: String
) {
    USB_OTG_FTDI(
        "USB-OTG (FTDI / K-Line)",
        "USB-OTG",
        "ต่อตรงด้วยสาย OTG + ชิป FT232RL/CH340 + วงจร L9637D (เสถียรสุด)"
    ),
    BLUETOOTH_SPP(
        "Bluetooth (ELM327 / OBD2)",
        "Bluetooth",
        "เชื่อมต่ออแดปเตอร์ OBD2 6-pin หรือกล่องอ่านโค้ดที่จับคู่ไว้แล้ว"
    )
}

enum class ConnectionState(val label: String) {
    DISCONNECTED("ยังไม่ได้เชื่อมต่อ"),
    CONNECTING("กำลังเชื่อมต่อ..."),
    CONNECTED("เชื่อมต่อรถจริงแล้ว"),
    ERROR("เชื่อมต่อไม่สำเร็จ")
}

data class HardwareDeviceItem(
    val id: String,
    val name: String,
    val detail: String,
    val transport: ConnectionTransport,
    val vendorId: Int = 0,
    val productId: Int = 0,
    val macAddress: String? = null
)

data class LiveTelemetry(
    val rpm: Int? = null,
    val tpsPct: Float? = null,
    val ectC: Float? = null,
    val iatC: Float? = null,
    val mapKpa: Int? = null,
    val speedKmh: Int? = null,
    val timingAdvanceDeg: Float? = null,
    val batteryVolts: Float? = null,
    val o2Volts: Float? = null,
    val stftPct: Float? = null,
    val ltftPct: Float? = null,
    val lambdaRatio: Float? = null,
    val commandedAfr: Float? = null,
    val fuelRateLh: Float? = null,
    val estimatedFuelRateLh: Float? = null,
    val estimatedKmPerL: Float? = null,
    val updatedAtMs: Long = 0L,
    val rawLastResponse: String = ""
) {
    val hasAnyData: Boolean
        get() = rpm != null || tpsPct != null || ectC != null ||
            iatC != null || mapKpa != null || speedKmh != null ||
            timingAdvanceDeg != null || batteryVolts != null || o2Volts != null ||
            stftPct != null || ltftPct != null || lambdaRatio != null || fuelRateLh != null
}

data class DtcCode(
    val code: String,
    val milBlink: String?,
    val titleTh: String,
    val causeHintTh: String
)

data class PinoutEntry(
    val pinNumber: String,
    val label: String,
    val colorHint: String,
    val description: String
)

data class ConnectorPinoutGuide(
    val id: String,
    val title: String,
    val protocolBadge: String,
    val bikesCovered: String,
    val baudInfo: String,
    val pins: List<PinoutEntry>,
    val safetyNote: String
)

data class DiagnosticSessionState(
    val transport: ConnectionTransport = ConnectionTransport.USB_OTG_FTDI,
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val statusMessage: String = "กรุณาเสียบสาย USB-OTG หรือจับคู่อุปกรณ์ Bluetooth OBD2 เพื่ออ่านค่าจริง",
    val devices: List<HardwareDeviceItem> = emptyList(),
    val connectedDeviceName: String? = null,
    val telemetry: LiveTelemetry = LiveTelemetry(),
    val dtcCodes: List<DtcCode> = emptyList(),
    val protocolLog: List<String> = emptyList(),
    val isPolling: Boolean = false,
    val isRecordingLog: Boolean = false,
    val recordedFrames: List<DataLogFrame> = emptyList(),
    val replayFrames: List<DataLogFrame> = emptyList(),
    val replayIndex: Int = 0,
    val isReplaying: Boolean = false,
    val replayFileName: String? = null,
    val safetyGate: SafetyGateStatus = SafetyGateStatus(
        level = SafetyGateLevel.IDLE,
        title = "รอตรวจสภาพรถจริง",
        detail = "เมื่อเชื่อมต่อแล้ว ระบบจะเฝ้าระวังแรงดันแบต (≥ 12.4V) และความร้อนเครื่อง (< 105°C) อัตโนมัติ",
        blockWriteActions = false
    ),
    val tpsSweep: TpsSweepState = TpsSweepState(),
    val batteryTest: BatteryTestState = BatteryTestState(),
    val coolingTracker: CoolingFanTrackerState = CoolingFanTrackerState(),
    val freezeFrame: FreezeFrameSnapshot = FreezeFrameSnapshot(),
    val supportedPids: Set<Int> = emptySet(),
    val pidsDetected: Boolean = false,
    val pendingDtcCodes: List<DtcCode> = emptyList(),
    val permanentDtcCodes: List<DtcCode> = emptyList(),
    val readiness: ReadinessInfo = ReadinessInfo(),
    val vehicleInfo: VehicleInfo = VehicleInfo(),
    val trimWatch: TrimWatchState = TrimWatchState(),
    val accelTimer: ObdAccelTimerState = ObdAccelTimerState()
)
