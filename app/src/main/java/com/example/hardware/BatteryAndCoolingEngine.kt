package com.example.hardware

/**
 * Real-time Battery Crank/Charge Test (0142) and Cooling Fan Cut-In / Overheat Tracker.
 * Strictly processes actual OBD2 voltage & ECT readings — never synthesizes fake data.
 */
enum class BatteryVerdict(val titleTh: String) {
    IDLE("รอเริ่มทดสอบ"),
    RECORDING("กำลังเก็บค่าไฟ 0142..."),
    PASS("แบตและระบบชาร์จปกติ"),
    WARN("ควรเฝ้าระวัง / ใกล้เสื่อม"),
    FAIL("พบความผิดปกติ"),
    INSUFFICIENT("ข้อมูลยังไม่พอ")
}

data class BatteryTestState(
    val isRecording: Boolean = false,
    val samplesVolts: List<Float> = emptyList(),
    val preStartVolts: Float? = null,
    val crankMinVolts: Float? = null,
    val peakChargeVolts: Float? = null,
    val latestVolts: Float? = null,
    val verdict: BatteryVerdict = BatteryVerdict.IDLE,
    val detailTh: String = "เปิดกุญแจ ON (ยังไม่สตาร์ท) → กดเริ่มเทส → กดสตาร์ทเครื่อง → เร่งเบาๆ ~3,000 RPM แล้วกดหยุด"
)

data class CoolingFanTrackerState(
    val peakEctC: Float? = null,
    val minEctAfterPeakC: Float? = null,
    val estimatedFanCutInC: Float? = null,
    val isOverheating: Boolean = false,
    val statusTh: String = "รอข้อมูลอุณหภูมิเครื่องจริง (PID 0105)"
)

data class FreezeFrameSnapshot(
    val rpm: Int? = null,
    val tpsPct: Float? = null,
    val ectC: Float? = null,
    val mapKpa: Int? = null,
    val stftPct: Float? = null,
    val speedKmh: Int? = null,
    val rawSummary: String = ""
) {
    val hasAnyData: Boolean
        get() = rpm != null || tpsPct != null || ectC != null ||
            mapKpa != null || stftPct != null || speedKmh != null
}

object BatteryAndCoolingEngine {

    private const val MAX_SAMPLES = 240
    const val OVERHEAT_WARN_C = 102f
    const val OVERHEAT_CRITICAL_C = 105f

    fun recordBatterySample(current: BatteryTestState, volts: Float): BatteryTestState {
        if (!current.isRecording || !volts.isFinite() || volts <= 0f || volts > 25f) return current
        val nextSamples = (current.samplesVolts + volts).takeLast(MAX_SAMPLES)
        val nextPreStart = current.preStartVolts ?: volts
        val nextCrankMin = if (current.crankMinVolts == null || volts < current.crankMinVolts) volts else current.crankMinVolts
        val nextPeakCharge = if (current.peakChargeVolts == null || volts > current.peakChargeVolts) volts else current.peakChargeVolts
        return current.copy(
            samplesVolts = nextSamples,
            preStartVolts = nextPreStart,
            crankMinVolts = nextCrankMin,
            peakChargeVolts = nextPeakCharge,
            latestVolts = volts,
            verdict = BatteryVerdict.RECORDING,
            detailTh = String.format(
                "เก็บแล้ว %d จุด · ต่ำสุด %.2fV · สูงสุด %.2fV (เร่งเครื่อง ~3,000 RPM เพื่อดูไฟชาร์จ)",
                nextSamples.size,
                nextCrankMin,
                nextPeakCharge
            )
        )
    }

    fun finalizeBatteryTest(current: BatteryTestState): BatteryTestState {
        if (current.samplesVolts.size < 5) {
            return current.copy(
                isRecording = false,
                verdict = BatteryVerdict.INSUFFICIENT,
                detailTh = "ได้ข้อมูลน้อยเกินไป (${current.samplesVolts.size} จุด) กรุณาต่อสาย OBD2 และกดสตาร์ทระหว่างบันทึก"
            )
        }
        val restV = current.preStartVolts ?: current.samplesVolts.first()
        val dipV = current.crankMinVolts ?: current.samplesVolts.min()
        val chargeV = current.peakChargeVolts ?: current.samplesVolts.max()

        val issues = mutableListOf<String>()
        var severe = false

        when {
            restV < 11.8f -> {
                issues.add(String.format("ไฟก่อนสตาร์ทต่ำมาก (%.2fV — แบตอ่อน/เสื่อม)", restV))
                severe = true
            }
            restV < 12.2f -> issues.add(String.format("ไฟก่อนสตาร์ทค่อนข้างต่ำ (%.2fV — ควรชาร์จไฟเพิ่ม)", restV))
        }

        // Only evaluate crank dip if voltage noticeably dropped during starter motor load
        val sawCrankDip = dipV < restV - 0.6f
        if (sawCrankDip) {
            when {
                dipV < 9.2f -> {
                    issues.add(String.format("ไฟตกตอนสตาร์ทเหลือ %.2fV (เสี่ยงแบตเสื่อม/เซลล์ล้ม)", dipV))
                    severe = true
                }
                dipV < 10.0f -> issues.add(String.format("ไฟตกตอนสตาร์ทเหลือ %.2fV (เริ่มเสื่อม)", dipV))
            }
        }

        when {
            chargeV > 15.0f -> {
                issues.add(String.format("ไฟชาร์จสูงเกิน (%.2fV — ตรวจแผ่นชาร์จ! เสี่ยงกล่อง/แบตพัง)", chargeV))
                severe = true
            }
            chargeV < 13.0f -> {
                issues.add(String.format("ไฟชาร์จต่ำ (%.2fV — ตรวจมัดไฟ/แผ่นชาร์จ)", chargeV))
                if (chargeV < 12.5f) severe = true
            }
        }

        val verdict = when {
            severe -> BatteryVerdict.FAIL
            issues.isNotEmpty() -> BatteryVerdict.WARN
            else -> BatteryVerdict.PASS
        }
        val detail = if (issues.isEmpty()) {
            String.format(
                "ไฟพัก %.2fV · ต่ำสุดตอนสตาร์ท %.2fV · ไฟชาร์จสูงสุด %.2fV — สุขภาพแบตและระบบชาร์จดี",
                restV, dipV, chargeV
            )
        } else {
            issues.joinToString(" • ")
        }
        return current.copy(
            isRecording = false,
            verdict = verdict,
            detailTh = detail
        )
    }

    fun updateCoolingTracker(
        current: CoolingFanTrackerState,
        ectC: Float?
    ): CoolingFanTrackerState {
        if (ectC == null || !ectC.isFinite()) return current
        val nextPeak = if (current.peakEctC == null || ectC > current.peakEctC) ectC else current.peakEctC
        var nextFanCutIn = current.estimatedFanCutInC
        var nextMinAfterPeak = current.minEctAfterPeakC

        if (nextPeak >= 95f) {
            if (nextMinAfterPeak == null || ectC < nextMinAfterPeak) {
                nextMinAfterPeak = ectC
            }
            // If temperature drops by >= 2°C from a hot peak (>= 95°C), fan likely cut in near peak.
            if (nextPeak - ectC >= 2.0f && nextFanCutIn == null) {
                nextFanCutIn = nextPeak
            }
        }

        val overheat = ectC >= OVERHEAT_WARN_C
        val status = when {
            ectC >= OVERHEAT_CRITICAL_C ->
                String.format("อันตราย! ความร้อนสูง %.0f°C — รีบจอดพักและตรวจพัดลม/น้ำหล่อเย็น", ectC)
            ectC >= OVERHEAT_WARN_C ->
                String.format("เตือนความร้อน %.0f°C — สังเกตว่าพัดลมหม้อน้ำทำงานหรือไม่", ectC)
            nextFanCutIn != null ->
                String.format("จับจังหวะพัดลมตัดต่อได้ใกล้ ~%.0f°C (พีค %.0f°C · ปัจจุบัน %.0f°C)", nextFanCutIn, nextPeak, ectC)
            ectC >= 95f ->
                String.format("กำลังเฝ้าจุดตัดพัดลม... (พีค %.0f°C · ปัจจุบัน %.0f°C)", nextPeak, ectC)
            else ->
                String.format("อุณหภูมิปกติ %.0f°C (พีค %.0f°C)", ectC, nextPeak)
        }
        return CoolingFanTrackerState(
            peakEctC = nextPeak,
            minEctAfterPeakC = nextMinAfterPeak,
            estimatedFanCutInC = nextFanCutIn,
            isOverheating = overheat,
            statusTh = status
        )
    }
}
