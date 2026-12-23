package com.example.hardware

import kotlin.math.abs

/**
 * Pure diagnostic helpers for advanced Bluetooth OBD2 (ELM327) workflows:
 * - Readiness & distance-since-clear used-bike verdict (0101 / 0131 / 0121)
 * - Real-time Fuel Trim & O2 sensor drift watcher
 * - Real OBD Speed (010D) acceleration timer (0-60 / 0-80 / 0-100 km/h)
 * - ECU Identity (Mode 09 VIN / Calibration ID)
 */
data class ReadinessInfo(
    val milOn: Boolean = false,
    val dtcCount: Int = 0,
    val misfireReady: Boolean? = null,
    val fuelReady: Boolean? = null,
    val componentsReady: Boolean? = null,
    val catalystReady: Boolean? = null,
    val o2Ready: Boolean? = null,
    val distanceSinceClearKm: Int? = null,
    val distanceWithMilKm: Int? = null,
    val checkedAtMs: Long = 0L
) {
    val hasData: Boolean
        get() = checkedAtMs > 0L || distanceSinceClearKm != null || distanceWithMilKm != null

    val pendingMonitorCount: Int
        get() = listOf(misfireReady, fuelReady, componentsReady, catalystReady, o2Ready)
            .count { it == false }

    val verdictTh: String
        get() = when {
            !hasData -> "รออ่านสถานะ"
            milOn -> "ไฟเครื่องโชว์อยู่ ($dtcCount โค้ด)"
            distanceSinceClearKm != null && distanceSinceClearKm < 50 ->
                "เพิ่งลบโค้ดมา (${distanceSinceClearKm} กม. — ระวัง!)"
            pendingMonitorCount > 0 ->
                "ระบบยังเช็คไม่ครบ ($pendingMonitorCount รายการ)"
            else -> "พร้อมใช้งานปกติ"
        }

    val isSuspicious: Boolean
        get() = milOn || (distanceSinceClearKm != null && distanceSinceClearKm < 50) || pendingMonitorCount > 0
}

data class VehicleInfo(
    val vin: String? = null,
    val calibrationId: String? = null,
    val rawSummary: String = ""
) {
    val hasData: Boolean get() = !vin.isNullOrBlank() || !calibrationId.isNullOrBlank()
}

data class TrimWatchState(
    val totalTrimHistory: List<Float> = emptyList(),
    val o2History: List<Float> = emptyList(),
    val warningTitleTh: String? = null,
    val warningDetailTh: String? = null,
    val suggestedSymptom: String? = null
) {
    val hasWarning: Boolean get() = warningTitleTh != null
}

enum class AccelTimerPhase(val labelTh: String) {
    IDLE("พร้อมตั้งเวลา"),
    ARMED("พร้อมออกตัว (>2 km/h)"),
    RUNNING("กำลังจับเวลา..."),
    DONE("จับเวลาเสร็จสิ้น")
}

data class ObdAccelTimerState(
    val phase: AccelTimerPhase = AccelTimerPhase.IDLE,
    val startMs: Long = 0L,
    val currentSpeedKmh: Int = 0,
    val peakSpeedKmh: Int = 0,
    val time0To60Sec: Float? = null,
    val time0To80Sec: Float? = null,
    val time0To100Sec: Float? = null,
    val elapsedSec: Float = 0f
) {
    val isActive: Boolean
        get() = phase == AccelTimerPhase.ARMED || phase == AccelTimerPhase.RUNNING
}

object ObdAdvancedEngine {

    private const val MAX_TRIM_SAMPLES = 10
    private const val MAX_O2_SAMPLES = 10

    fun updateTrimWatch(
        current: TrimWatchState,
        stftPct: Float?,
        ltftPct: Float?,
        o2Volts: Float?,
        rpm: Int?
    ): TrimWatchState {
        val nextTrimHist = if (stftPct != null || ltftPct != null) {
            val total = (stftPct ?: 0f) + (ltftPct ?: 0f)
            (current.totalTrimHistory + total).takeLast(MAX_TRIM_SAMPLES)
        } else current.totalTrimHistory

        val nextO2Hist = if (o2Volts != null && (rpm ?: 0) >= 1200) {
            (current.o2History + o2Volts).takeLast(MAX_O2_SAMPLES)
        } else current.o2History

        var warnTitle: String? = null
        var warnDetail: String? = null
        var symptom: String? = null

        if (nextTrimHist.size >= 5) {
            val avgTrim = nextTrimHist.takeLast(5).average().toFloat()
            if (abs(avgTrim) >= 15f) {
                if (avgTrim > 0f) {
                    warnTitle = String.format("น้ำมันบางต่อเนื่อง (Trim %+.1f%%)", avgTrim)
                    warnDetail = "กล่องต้องชดเชยจ่ายน้ำมันเพิ่มมาก — ตรวจคอไอดีรั่ว ปั๊มติ๊ก หรือหัวฉีดตัน"
                    symptom = "บิดสะดุด/วูบ"
                } else {
                    warnTitle = String.format("น้ำมันหนาต่อเนื่อง (Trim %+.1f%%)", avgTrim)
                    warnDetail = "กล่องต้องลดน้ำมันต่อเนื่อง — ตรวจกรองอากาศตัน หัวฉีดรั่ว หรือ ECT เพี้ยน"
                    symptom = "กินน้ำมันผิดปกติ"
                }
            }
        }

        if (warnTitle == null && nextO2Hist.size >= 8) {
            val recent = nextO2Hist.takeLast(8)
            val span = (recent.max() - recent.min())
            if (span < 0.04f) {
                warnTitle = String.format("สัญญาณ O2 นิ่งผิดปกติ (%.2fV)", recent.last())
                warnDetail = "ปกติขณะเดินเบาอุ่นเครื่องควรแกว่ง 0.1–0.9V — ตรวจปลั๊ก/สายเซ็นเซอร์ O2"
                symptom = "ไฟเครื่องโชว์"
            }
        }

        return TrimWatchState(
            totalTrimHistory = nextTrimHist,
            o2History = nextO2Hist,
            warningTitleTh = warnTitle,
            warningDetailTh = warnDetail,
            suggestedSymptom = symptom
        )
    }

    fun onAccelSpeedSample(
        current: ObdAccelTimerState,
        speedKmh: Int,
        nowMs: Long
    ): ObdAccelTimerState {
        if (current.phase == AccelTimerPhase.IDLE || current.phase == AccelTimerPhase.DONE) {
            return current.copy(currentSpeedKmh = speedKmh)
        }
        if (current.phase == AccelTimerPhase.ARMED) {
            return if (speedKmh > 2) {
                current.copy(
                    phase = AccelTimerPhase.RUNNING,
                    startMs = nowMs,
                    currentSpeedKmh = speedKmh,
                    peakSpeedKmh = speedKmh,
                    elapsedSec = 0f
                )
            } else {
                current.copy(currentSpeedKmh = speedKmh)
            }
        }
        val elapsed = ((nowMs - current.startMs).coerceAtLeast(0L)) / 1000f
        val peak = maxOf(current.peakSpeedKmh, speedKmh)
        val t60 = current.time0To60Sec ?: if (speedKmh >= 60) elapsed else null
        val t80 = current.time0To80Sec ?: if (speedKmh >= 80) elapsed else null
        val t100 = current.time0To100Sec ?: if (speedKmh >= 100) elapsed else null
        val completed = t100 != null || (t60 != null && speedKmh < peak - 10)
        return current.copy(
            phase = if (completed) AccelTimerPhase.DONE else AccelTimerPhase.RUNNING,
            currentSpeedKmh = speedKmh,
            peakSpeedKmh = peak,
            time0To60Sec = t60,
            time0To80Sec = t80,
            time0To100Sec = t100,
            elapsedSec = elapsed
        )
    }
}
