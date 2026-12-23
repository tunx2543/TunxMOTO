package com.example.hardware

import com.example.domain.EcuCalibration
import com.example.domain.EcuMapEngine
import com.example.domain.EcuMapType
import kotlin.math.roundToInt

data class DataLogFrame(
    val elapsedSec: Float,
    val rpm: Int?,
    val tpsPct: Float?,
    val ectC: Float?,
    val iatC: Float?,
    val mapKpa: Int?,
    val speedKmh: Int?,
    val timingDeg: Float?,
    val batteryVolts: Float?,
    val o2Volts: Float?,
    val stftPct: Float? = null,
    val ltftPct: Float? = null,
    val afr: Float? = null,
    val fuelRateLh: Float? = null,
    val kmPerL: Float? = null
)

enum class SafetyGateLevel {
    IDLE,
    SAFE,
    WARNING,
    CRITICAL_LOCK
}

data class SafetyGateStatus(
    val level: SafetyGateLevel,
    val title: String,
    val detail: String,
    val blockWriteActions: Boolean
)

/**
 * Real-telemetry datalog CSV serializer/parser, ECU Safety Gate evaluator, and CSV map importer.
 */
object DataloggerEngine {

    const val MAX_REPLAY_CSV_BYTES = 2 * 1024 * 1024 // 2 MB cap
    const val MIN_WARNING_VOLTS = 12.4f
    const val MIN_SAFE_VOLTS = 11.8f
    const val MAX_WARNING_ECT_C = 98f
    const val MAX_CRITICAL_ECT_C = 105f

    /**
     * Populates estimated L/h and km/L on a live [LiveTelemetry] snapshot using real ECU sensor data.
     * Prefers direct OBD PID 015E (fuel rate) when available; otherwise derives a Speed-Density
     * estimate from real RPM, MAP, IAT, and the bike's displacement. Never invents data when offline.
     */
    fun enrichFuelMetrics(
        telemetry: LiveTelemetry,
        displacementCc: Float,
        stoichAfr: Float = 14.2f
    ): LiveTelemetry {
        val directLh = telemetry.fuelRateLh?.takeIf { it > 0.02f }
        val estLh = if (directLh != null) {
            directLh
        } else {
            val rpm = telemetry.rpm ?: 0
            val map = telemetry.mapKpa ?: 0
            if (rpm > 300 && map > 10 && displacementCc > 40f) {
                val iatK = (telemetry.iatC ?: 30f) + 273.15f
                val airDensityGPerL = map / (0.28705f * iatK) // ideal gas law
                val dispL = displacementCc / 1000f
                val ve = (0.68f + (telemetry.tpsPct ?: 15f) * 0.0022f).coerceIn(0.62f, 0.94f)
                val airFlowGPerSec = dispL * (rpm / 120f) * ve * airDensityGPerL // 4-stroke intake every 2 revs
                val trimFactor = 1f + ((telemetry.stftPct ?: 0f) + (telemetry.ltftPct ?: 0f)) / 100f
                val effAfr = (telemetry.commandedAfr ?: stoichAfr).coerceIn(8.5f, 18.0f)
                ((airFlowGPerSec * 3600f * trimFactor) / (effAfr * 740f)).coerceIn(0.05f, 25f)
            } else null
        }

        val speed = telemetry.speedKmh
        val kmPerL = if (estLh != null && estLh > 0.05f && speed != null && speed > 0) {
            (speed / estLh).coerceIn(0.5f, 150f)
        } else null

        return telemetry.copy(
            estimatedFuelRateLh = estLh,
            estimatedKmPerL = kmPerL
        )
    }

    /** Evaluates real live battery voltage and engine temperature to gate risky diagnostic actions. */
    fun evaluateSafetyGate(telemetry: LiveTelemetry, isConnected: Boolean): SafetyGateStatus {
        if (!isConnected) {
            return SafetyGateStatus(
                level = SafetyGateLevel.IDLE,
                title = "รอตรวจสภาพรถจริง",
                detail = "เมื่อเชื่อมต่อแล้ว ระบบจะเฝ้าระวังแรงดันแบต (≥ 12.4V) และความร้อนเครื่อง (< 105°C) อัตโนมัติ",
                blockWriteActions = false
            )
        }
        val volts = telemetry.batteryVolts
        val ect = telemetry.ectC
        if (volts != null && volts < MIN_SAFE_VOLTS) {
            return SafetyGateStatus(
                level = SafetyGateLevel.CRITICAL_LOCK,
                title = "ล็อกความปลอดภัย! ไฟแบตต่ำวิกฤต (${String.format("%.2f", volts)}V)",
                detail = "ต่ำกว่า 11.8V ระบบบล็อกคำสั่งลบโค้ด/Init ชั่วคราว กรุณาคีบเครื่องชาร์จให้ถึง ≥ 12.4V ก่อน",
                blockWriteActions = true
            )
        }
        if (ect != null && ect >= MAX_CRITICAL_ECT_C) {
            return SafetyGateStatus(
                level = SafetyGateLevel.CRITICAL_LOCK,
                title = "เตือนวิกฤต! เครื่องร้อนจัด (${ect.roundToInt()}°C)",
                detail = "อุณหภูมิ ≥ 105°C กรุณาดับเครื่องพักให้เย็นลงก่อนอ่าน/ลบโค้ดหรือจูนต่อ",
                blockWriteActions = true
            )
        }
        if (volts != null && volts < MIN_WARNING_VOLTS) {
            return SafetyGateStatus(
                level = SafetyGateLevel.WARNING,
                title = "ควรระวัง: ไฟแบตเริ่มอ่อน (${String.format("%.2f", volts)}V)",
                detail = "แนะนำเสียบเครื่องชาร์จประคองไฟให้อยู่ช่วง 12.4–13.5V เพื่อความเสถียรของสัญญาณ",
                blockWriteActions = false
            )
        }
        if (ect != null && ect >= MAX_WARNING_ECT_C) {
            return SafetyGateStatus(
                level = SafetyGateLevel.WARNING,
                title = "ควรระวัง: อุณหภูมิสูง (${ect.roundToInt()}°C)",
                detail = "ใกล้จุดร้อนจัด พัดลมหม้อน้ำหรือระบบระบายควรทำงานปกติ",
                blockWriteActions = false
            )
        }
        return SafetyGateStatus(
            level = SafetyGateLevel.SAFE,
            title = "ระบบความปลอดภัยพร้อมใช้งาน",
            detail = buildString {
                append(volts?.let { "แบต ${String.format("%.2f", it)}V ปกติ" } ?: "รอค่าไฟแบต (PID 42)")
                append(" · ")
                append(ect?.let { "ความร้อน ${it.roundToInt()}°C ปกติ" } ?: "รอค่าความร้อน (PID 05)")
            },
            blockWriteActions = false
        )
    }

    fun exportLogCsv(frames: List<DataLogFrame>): String {
        val sb = StringBuilder()
        sb.appendLine("# MotoTune Real Telemetry Datalog")
        sb.appendLine("time_s,rpm,tps_pct,ect_c,iat_c,map_kpa,speed_kmh,timing_btdc,battery_v,o2_v,stft_pct,ltft_pct,afr,fuel_lh,km_l")
        frames.forEach { f ->
            sb.appendLine(
                listOf(
                    String.format("%.2f", f.elapsedSec),
                    f.rpm?.toString() ?: "",
                    f.tpsPct?.let { String.format("%.1f", it) } ?: "",
                    f.ectC?.let { String.format("%.1f", it) } ?: "",
                    f.iatC?.let { String.format("%.1f", it) } ?: "",
                    f.mapKpa?.toString() ?: "",
                    f.speedKmh?.toString() ?: "",
                    f.timingDeg?.let { String.format("%.1f", it) } ?: "",
                    f.batteryVolts?.let { String.format("%.2f", it) } ?: "",
                    f.o2Volts?.let { String.format("%.3f", it) } ?: "",
                    f.stftPct?.let { String.format("%.1f", it) } ?: "",
                    f.ltftPct?.let { String.format("%.1f", it) } ?: "",
                    f.afr?.let { String.format("%.2f", it) } ?: "",
                    f.fuelRateLh?.let { String.format("%.2f", it) } ?: "",
                    f.kmPerL?.let { String.format("%.1f", it) } ?: ""
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun parseLogCsv(csvText: String): List<DataLogFrame> {
        val frames = mutableListOf<DataLogFrame>()
        csvText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("time_s") }
            .forEach { line ->
                val cols = line.split(",")
                if (cols.size >= 4) {
                    val elapsed = cols[0].toFloatOrNull() ?: return@forEach
                    frames.add(
                        DataLogFrame(
                            elapsedSec = elapsed,
                            rpm = cols.getOrNull(1)?.toIntOrNull(),
                            tpsPct = cols.getOrNull(2)?.toFloatOrNull(),
                            ectC = cols.getOrNull(3)?.toFloatOrNull(),
                            iatC = cols.getOrNull(4)?.toFloatOrNull(),
                            mapKpa = cols.getOrNull(5)?.toIntOrNull(),
                            speedKmh = cols.getOrNull(6)?.toIntOrNull(),
                            timingDeg = cols.getOrNull(7)?.toFloatOrNull(),
                            batteryVolts = cols.getOrNull(8)?.toFloatOrNull(),
                            o2Volts = cols.getOrNull(9)?.toFloatOrNull(),
                            stftPct = cols.getOrNull(10)?.toFloatOrNull(),
                            ltftPct = cols.getOrNull(11)?.toFloatOrNull(),
                            afr = cols.getOrNull(12)?.toFloatOrNull(),
                            fuelRateLh = cols.getOrNull(13)?.toFloatOrNull(),
                            kmPerL = cols.getOrNull(14)?.toFloatOrNull()
                        )
                    )
                }
            }
        return frames
    }

    /**
     * Parses a MotoTune / TunerPro / Excel CSV matrix into an ECU map grid,
     * preserving any locked cells in [lockedCells].
     */
    fun importMapFromCsv(
        csvText: String,
        targetType: EcuMapType,
        current: EcuCalibration,
        lockedCells: Set<String>
    ): Result<List<List<Float>>> {
        val dataLines = csvText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toList()
        if (dataLines.size < 2) {
            return Result.failure(IllegalArgumentException("ไฟล์ CSV ไม่มีตารางข้อมูลที่อ่านได้"))
        }

        // First non-comment line is RPM header; following lines are load rows
        val rows = dataLines.drop(1)
        val expectedRows = current.loadAxis.size
        val expectedCols = current.rpmAxis.size
        val parsed = mutableListOf<List<Float>>()

        for (line in rows) {
            val parts = line.split(",").map { it.trim() }
            if (parts.size < 2) continue
            val values = parts.drop(1).mapNotNull { it.toFloatOrNull() }
            if (values.isNotEmpty()) {
                parsed.add(values)
            }
        }
        if (parsed.isEmpty()) {
            return Result.failure(IllegalArgumentException("ไม่พบตัวเลขในตาราง CSV กรุณาเช็คฟอร์แมตคั่นด้วยเครื่องหมาย ,"))
        }

        val baseGrid = when (targetType) {
            EcuMapType.FUEL_VE -> current.fuelVeMap
            EcuMapType.IGNITION_BTDC -> current.ignitionMap
            EcuMapType.TARGET_AFR -> current.targetAfrMap
        }

        val merged = List(expectedRows) { r ->
            List(expectedCols) { c ->
                val lockKey = EcuMapEngine.cellLockKey(targetType, r, c)
                if (lockKey in lockedCells) {
                    baseGrid[r][c]
                } else {
                    val v = parsed.getOrNull(r)?.getOrNull(c) ?: baseGrid[r][c]
                    (((v.coerceIn(targetType.minValue, targetType.maxValue)) * 10f).roundToInt()) / 10f
                }
            }
        }
        return Result.success(merged)
    }
}
