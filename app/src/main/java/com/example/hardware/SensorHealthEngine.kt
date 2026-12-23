package com.example.hardware

import kotlin.math.abs

enum class SensorHealthStatus(val labelTh: String) {
    WAITING("รอค่า"),
    OK("ปกติ"),
    WARN("ควรตรวจ"),
    FAULT("ผิดปกติ")
}

data class SensorCheckItem(
    val id: String,
    val name: String,
    val pidLabel: String,
    val valueText: String,
    val rangeHint: String,
    val status: SensorHealthStatus,
    val adviceTh: String
)

enum class TpsVerdict(val titleTh: String) {
    IDLE("พร้อมทดสอบ TPS"),
    WAITING_DATA("รอค่า TPS จริงจากรถ"),
    RECORDING("กำลังเก็บกราฟ TPS"),
    PASS("TPS ปกติ"),
    WARN("ควรตรวจเช็ค TPS"),
    FAIL("สงสัย TPS เสีย / สะดุด")
}

data class TpsSamplePoint(
    val tpsPct: Float,
    val isJumpAnomaly: Boolean = false,
    val isDropoutAnomaly: Boolean = false
)

data class TpsSweepState(
    val isRecording: Boolean = false,
    val samples: List<TpsSamplePoint> = emptyList(),
    val minPct: Float? = null,
    val maxPct: Float? = null,
    val jumpCount: Int = 0,
    val dropoutCount: Int = 0,
    val verdict: TpsVerdict = TpsVerdict.IDLE,
    val detailTh: String = "บิดกุญแจ ON (ยังไม่สตาร์ท) กดเริ่มเทสแล้วค่อย ๆ บิดคันเร่ง 0→100% และปล่อยกลับช้า ๆ"
)

data class SensorHealthSummary(
    val items: List<SensorCheckItem>,
    val okCount: Int,
    val warnCount: Int,
    val faultCount: Int,
    val waitingCount: Int
)

/**
 * Real-telemetry sensor diagnostics and TPS sweep analyzer.
 * Uses only actual live [LiveTelemetry] and [DtcCode] values; never fabricates readings.
 */
object SensorHealthEngine {

    const val MAX_TPS_SAMPLES = 180
    private const val JUMP_THRESHOLD_PCT = 22f
    private const val DROPOUT_PREV_MIN_PCT = 15f
    private const val DROPOUT_LOW_PCT = 1.0f
    private const val CLOSED_TPS_MAX_OK = 3.5f
    private const val WOT_TPS_MIN_OK = 88f

    fun recordTpsSample(current: TpsSweepState, rawPct: Float): TpsSweepState {
        val pct = rawPct.coerceIn(0f, 100f)
        val prev = current.samples.lastOrNull()?.tpsPct

        val isDropout = prev != null && prev >= DROPOUT_PREV_MIN_PCT && pct <= DROPOUT_LOW_PCT
        val isJump = prev != null && !isDropout && abs(pct - prev) >= JUMP_THRESHOLD_PCT

        val nextSamples = (current.samples + TpsSamplePoint(
            tpsPct = pct,
            isJumpAnomaly = isJump,
            isDropoutAnomaly = isDropout
        )).takeLast(MAX_TPS_SAMPLES)

        val nextMin = current.minPct?.let { minOf(it, pct) } ?: pct
        val nextMax = current.maxPct?.let { maxOf(it, pct) } ?: pct
        val nextDropouts = current.dropoutCount + if (isDropout) 1 else 0
        val nextJumps = current.jumpCount + if (isJump) 1 else 0

        val liveDetail = when {
            nextDropouts > 0 -> "พบสัญญาณหล่นลงใกล้ 0% จำนวน $nextDropouts ครั้ง! ลองบิดช้า ๆ อีกรอบเพื่อยืนยันจุดขาด"
            nextJumps > 0 -> "พบค่ากระโดดแรง $nextJumps ครั้ง — กดหยุดเพื่อดูสรุปผล"
            else -> "เก็บแล้ว ${nextSamples.size} จุด · ช่วง ${String.format("%.1f", nextMin)}% – ${String.format("%.1f", nextMax)}%"
        }

        return current.copy(
            samples = nextSamples,
            minPct = nextMin,
            maxPct = nextMax,
            jumpCount = nextJumps,
            dropoutCount = nextDropouts,
            verdict = TpsVerdict.RECORDING,
            detailTh = liveDetail
        )
    }

    fun finalizeTpsSweep(current: TpsSweepState): TpsSweepState {
        val stopped = current.copy(isRecording = false)
        if (stopped.samples.isEmpty()) {
            return stopped.copy(
                verdict = TpsVerdict.WAITING_DATA,
                detailTh = "ยังไม่ได้รับค่า TPS (PID 0111) — ตรวจสอบการเชื่อมต่อและรุ่นรถว่ารองรับ OBD2"
            )
        }
        val minV = stopped.minPct ?: 0f
        val maxV = stopped.maxPct ?: 0f
        val span = maxV - minV

        if (stopped.dropoutCount > 0) {
            return stopped.copy(
                verdict = TpsVerdict.FAIL,
                detailTh = "พบสัญญาณ TPS ขาดหาย/หล่นวูบ ${stopped.dropoutCount} ครั้ง (จุดสีแดงบนกราฟ) — แผ่นคาร์บอนใน TPS น่าจะสึก ควรเช็คปลั๊กหรือเปลี่ยนเซ็นเซอร์"
            )
        }
        if (stopped.jumpCount >= 3) {
            return stopped.copy(
                verdict = TpsVerdict.FAIL,
                detailTh = "พบค่ากระโดดผิดปกติ ${stopped.jumpCount} ครั้ง — อาจเกิดจากหน้าสัมผัส TPS สกปรก/สึกหรือสายสัญญาณหลวม"
            )
        }

        val issues = mutableListOf<String>()
        if (span < 10f) {
            issues.add("กราฟแทบไม่ขยับ (ช่วง ${String.format("%.1f", span)}%) — ลองบิดคันเร่งให้สุดแล้วปล่อยกลับ")
        } else {
            if (minV > CLOSED_TPS_MAX_OK) {
                issues.add("ค่าปิดคันเร่งสูง (${String.format("%.1f", minV)}%) ควรรีเซ็ต TPS/เช็คสายคันเร่งค้าง")
            }
            if (maxV < WOT_TPS_MIN_OK) {
                issues.add("เปิดสุดได้แค่ ${String.format("%.1f", maxV)}% (ควร ≥ 88%) เช็คระยะฟรีสายคันเร่งหรือ TPS")
            }
        }
        if (stopped.jumpCount in 1..2) {
            issues.add("พบจุดสะดุดเล็กน้อย ${stopped.jumpCount} ครั้ง (อาจมาจากการบิดเร็วเกินไป ลองเทสช้า ๆ ซ้ำ)")
        }

        return if (issues.isEmpty()) {
            stopped.copy(
                verdict = TpsVerdict.PASS,
                detailTh = "ไล่ค่าเนียนดี (${String.format("%.1f", minV)}% → ${String.format("%.1f", maxV)}%) ไม่พบสัญญาณขาดหายหรือจุดกระโดด"
            )
        } else {
            stopped.copy(
                verdict = TpsVerdict.WARN,
                detailTh = issues.joinToString(" · ")
            )
        }
    }

    fun evaluateSensors(
        telemetry: LiveTelemetry,
        dtcCodes: List<DtcCode>,
        tpsSweep: TpsSweepState
    ): SensorHealthSummary {
        val dtcByCode = dtcCodes.associateBy { it.code.uppercase() }

        fun hasDtc(code: String) = dtcByCode[code]

        val items = buildList {
            // 1. TPS (0111)
            val tpsDtc = hasDtc("P0120")
            val tpsVal = telemetry.tpsPct
            add(
                when {
                    tpsDtc != null -> SensorCheckItem(
                        id = "tps",
                        name = "เซ็นเซอร์คันเร่ง TPS",
                        pidLabel = "0111",
                        valueText = tpsVal?.let { String.format("%.1f%%", it) } ?: "โค้ดเสีย",
                        rangeHint = "0–100% ไล่เนียน",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "พบโค้ด ${tpsDtc.code}: ${tpsDtc.causeHintTh}"
                    )
                    tpsSweep.verdict == TpsVerdict.FAIL -> SensorCheckItem(
                        id = "tps",
                        name = "เซ็นเซอร์คันเร่ง TPS",
                        pidLabel = "0111",
                        valueText = tpsVal?.let { String.format("%.1f%%", it) } ?: "—",
                        rangeHint = "0–100% ไล่เนียน",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = tpsSweep.detailTh
                    )
                    tpsSweep.verdict == TpsVerdict.WARN -> SensorCheckItem(
                        id = "tps",
                        name = "เซ็นเซอร์คันเร่ง TPS",
                        pidLabel = "0111",
                        valueText = tpsVal?.let { String.format("%.1f%%", it) } ?: "—",
                        rangeHint = "0–100% ไล่เนียน",
                        status = SensorHealthStatus.WARN,
                        adviceTh = tpsSweep.detailTh
                    )
                    tpsVal == null -> SensorCheckItem(
                        id = "tps",
                        name = "เซ็นเซอร์คันเร่ง TPS",
                        pidLabel = "0111",
                        valueText = "—",
                        rangeHint = "0–100% ไล่เนียน",
                        status = SensorHealthStatus.WAITING,
                        adviceTh = "กดเริ่มอ่านสดหรือเริ่มเทส TPS เพื่อตรวจการไล่ค่า"
                    )
                    tpsVal < 0f || tpsVal > 102f -> SensorCheckItem(
                        id = "tps",
                        name = "เซ็นเซอร์คันเร่ง TPS",
                        pidLabel = "0111",
                        valueText = String.format("%.1f%%", tpsVal),
                        rangeHint = "0–100%",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "ค่าออกนอกช่วงปกติ — เช็คปลั๊กและสายไฟ TPS"
                    )
                    else -> SensorCheckItem(
                        id = "tps",
                        name = "เซ็นเซอร์คันเร่ง TPS",
                        pidLabel = "0111",
                        valueText = String.format("%.1f%%", tpsVal),
                        rangeHint = "ปิด 0–3% · สุด ≥88%",
                        status = SensorHealthStatus.OK,
                        adviceTh = if (tpsSweep.verdict == TpsVerdict.PASS) "ผ่านการเทสกวาด 0→100% แล้ว" else "อ่านค่าปกติ — แนะนำกดเทสกวาด TPS เพื่อหาจุดสะดุด"
                    )
                }
            )

            // 2. MAP (010B)
            val mapDtc = hasDtc("P0105")
            val map = telemetry.mapKpa
            val rpm = telemetry.rpm ?: 0
            add(
                when {
                    mapDtc != null -> SensorCheckItem(
                        id = "map",
                        name = "แรงดันไอดี MAP",
                        pidLabel = "010B",
                        valueText = map?.let { "$it kPa" } ?: "โค้ดเสีย",
                        rangeHint = "ดับเครื่อง ~95–105 kPa",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "พบโค้ด ${mapDtc.code}: ${mapDtc.causeHintTh}"
                    )
                    map == null -> SensorCheckItem(
                        id = "map",
                        name = "แรงดันไอดี MAP",
                        pidLabel = "010B",
                        valueText = "—",
                        rangeHint = "เดินเบา 25–65 kPa",
                        status = SensorHealthStatus.WAITING,
                        adviceTh = "รอค่าจากกล่อง ECU"
                    )
                    map < 10 || map > 120 -> SensorCheckItem(
                        id = "map",
                        name = "แรงดันไอดี MAP",
                        pidLabel = "010B",
                        valueText = "$map kPa",
                        rangeHint = "10–115 kPa",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "ค่าผิดช่วงมาก — สงสัยเซ็นเซอร์ MAP หรือสายไฟช็อต/ขาด"
                    )
                    rpm == 0 && map !in 88..108 -> SensorCheckItem(
                        id = "map",
                        name = "แรงดันไอดี MAP",
                        pidLabel = "010B",
                        valueText = "$map kPa",
                        rangeHint = "ดับเครื่อง 88–108 kPa",
                        status = SensorHealthStatus.WARN,
                        adviceTh = "ยังไม่สตาร์ทแต่แรงดันไม่ใกล้บรรยากาศ (~101 kPa) — ควรเทียบตัวใหม่"
                    )
                    else -> SensorCheckItem(
                        id = "map",
                        name = "แรงดันไอดี MAP",
                        pidLabel = "010B",
                        valueText = "$map kPa",
                        rangeHint = if (rpm == 0) "ดับเครื่อง 88–108 kPa" else "เดินเบา 25–65 kPa",
                        status = SensorHealthStatus.OK,
                        adviceTh = "แรงดันไอดีอยู่ในช่วงปกติ"
                    )
                }
            )

            // 3. ECT (0105)
            val ectDtc = hasDtc("P0115")
            val ect = telemetry.ectC
            add(
                when {
                    ectDtc != null -> SensorCheckItem(
                        id = "ect",
                        name = "อุณหภูมิเครื่อง ECT",
                        pidLabel = "0105",
                        valueText = ect?.let { String.format("%.0f°C", it) } ?: "โค้ดเสีย",
                        rangeHint = "ใช้งาน 70–97°C",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "พบโค้ด ${ectDtc.code}: ${ectDtc.causeHintTh}"
                    )
                    ect == null -> SensorCheckItem(
                        id = "ect",
                        name = "อุณหภูมิเครื่อง ECT",
                        pidLabel = "0105",
                        valueText = "—",
                        rangeHint = "ใช้งาน 70–97°C",
                        status = SensorHealthStatus.WAITING,
                        adviceTh = "รอค่าจากกล่อง ECU"
                    )
                    ect <= -30f || ect >= 140f -> SensorCheckItem(
                        id = "ect",
                        name = "อุณหภูมิเครื่อง ECT",
                        pidLabel = "0105",
                        valueText = String.format("%.0f°C", ect),
                        rangeHint = "-10–120°C",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "ค่าสุดขอบ (-40°C/+140°C) — มักเกิดจากปลั๊กหลุด/สายขาดหรือช็อตลงกราวด์"
                    )
                    ect >= 105f -> SensorCheckItem(
                        id = "ect",
                        name = "อุณหภูมิเครื่อง ECT",
                        pidLabel = "0105",
                        valueText = String.format("%.0f°C", ect),
                        rangeHint = "ใช้งาน 70–97°C",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "เครื่องร้อนจัด! เช็คระดับน้ำหล่อเย็น พัดลมหม้อน้ำ และวาล์วน้ำ"
                    )
                    ect >= 98f -> SensorCheckItem(
                        id = "ect",
                        name = "อุณหภูมิเครื่อง ECT",
                        pidLabel = "0105",
                        valueText = String.format("%.0f°C", ect),
                        rangeHint = "ใช้งาน 70–97°C",
                        status = SensorHealthStatus.WARN,
                        adviceTh = "ความร้อนเริ่มสูง สังเกตพัดลมทำงานหรือไม่"
                    )
                    else -> SensorCheckItem(
                        id = "ect",
                        name = "อุณหภูมิเครื่อง ECT",
                        pidLabel = "0105",
                        valueText = String.format("%.0f°C", ect),
                        rangeHint = "ใช้งาน 70–97°C",
                        status = SensorHealthStatus.OK,
                        adviceTh = if (ect < 70f) "เครื่องยังเย็น/กำลังอุ่นเครื่อง (เซ็นเซอร์อ่านปกติ)" else "อุณหภูมิทำงานปกติ"
                    )
                }
            )

            // 4. IAT (010F)
            val iatDtc = hasDtc("P0110")
            val iat = telemetry.iatC
            add(
                when {
                    iatDtc != null -> SensorCheckItem(
                        id = "iat",
                        name = "อากาศไอดี IAT",
                        pidLabel = "010F",
                        valueText = iat?.let { String.format("%.0f°C", it) } ?: "โค้ดเสีย",
                        rangeHint = "10–65°C",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "พบโค้ด ${iatDtc.code}: ${iatDtc.causeHintTh}"
                    )
                    iat == null -> SensorCheckItem(
                        id = "iat",
                        name = "อากาศไอดี IAT",
                        pidLabel = "010F",
                        valueText = "—",
                        rangeHint = "10–65°C",
                        status = SensorHealthStatus.WAITING,
                        adviceTh = "รอค่าจากกล่อง ECU"
                    )
                    iat <= -30f || iat >= 100f -> SensorCheckItem(
                        id = "iat",
                        name = "อากาศไอดี IAT",
                        pidLabel = "010F",
                        valueText = String.format("%.0f°C", iat),
                        rangeHint = "10–65°C",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "ค่าผิดช่วงมาก — เช็คปลั๊ก IAT ในกรองอากาศ/เรือนลิ้นเร่ง"
                    )
                    iat >= 66f -> SensorCheckItem(
                        id = "iat",
                        name = "อากาศไอดี IAT",
                        pidLabel = "010F",
                        valueText = String.format("%.0f°C", iat),
                        rangeHint = "10–65°C",
                        status = SensorHealthStatus.WARN,
                        adviceTh = "อากาศไอดีร้อนจัด (Heat soak) อาจทำให้กำลังเครื่องตก"
                    )
                    else -> SensorCheckItem(
                        id = "iat",
                        name = "อากาศไอดี IAT",
                        pidLabel = "010F",
                        valueText = String.format("%.0f°C", iat),
                        rangeHint = "10–65°C",
                        status = SensorHealthStatus.OK,
                        adviceTh = "อุณหภูมิอากาศไอดีปกติ"
                    )
                }
            )

            // 5. Battery / Charging (0142)
            val battDtc = hasDtc("P0560")
            val volts = telemetry.batteryVolts
            add(
                when {
                    battDtc != null -> SensorCheckItem(
                        id = "battery",
                        name = "แบตเตอรี่ / ระบบชาร์จ",
                        pidLabel = "0142",
                        valueText = volts?.let { String.format("%.2fV", it) } ?: "โค้ดเสีย",
                        rangeHint = "12.4–14.8V",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "พบโค้ด ${battDtc.code}: ${battDtc.causeHintTh}"
                    )
                    volts == null -> SensorCheckItem(
                        id = "battery",
                        name = "แบตเตอรี่ / ระบบชาร์จ",
                        pidLabel = "0142",
                        valueText = "—",
                        rangeHint = "12.4–14.8V",
                        status = SensorHealthStatus.WAITING,
                        adviceTh = "รอค่าแรงดันไฟจากกล่อง ECU"
                    )
                    volts < 11.8f -> SensorCheckItem(
                        id = "battery",
                        name = "แบตเตอรี่ / ระบบชาร์จ",
                        pidLabel = "0142",
                        valueText = String.format("%.2fV", volts),
                        rangeHint = "12.4–14.8V",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "ไฟแบตต่ำมาก — เช็คแบตเสื่อมหรือแรงดันตกจากสายกันย้อน"
                    )
                    volts > 15.0f -> SensorCheckItem(
                        id = "battery",
                        name = "แบตเตอรี่ / ระบบชาร์จ",
                        pidLabel = "0142",
                        valueText = String.format("%.2fV", volts),
                        rangeHint = "12.4–14.8V",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "ไฟชาร์จเกิน! สงสัยแผ่นชาร์จ/เรกกูเลเตอร์เสีย ระวังกล่องพัง"
                    )
                    volts < 12.4f -> SensorCheckItem(
                        id = "battery",
                        name = "แบตเตอรี่ / ระบบชาร์จ",
                        pidLabel = "0142",
                        valueText = String.format("%.2fV", volts),
                        rangeHint = "12.4–14.8V",
                        status = SensorHealthStatus.WARN,
                        adviceTh = "ไฟเริ่มอ่อน (หากใช้สายกันย้อนไดโอดธรรมดา อาจอ่านต่ำกว่าจริง ~0.6V)"
                    )
                    else -> SensorCheckItem(
                        id = "battery",
                        name = "แบตเตอรี่ / ระบบชาร์จ",
                        pidLabel = "0142",
                        valueText = String.format("%.2fV", volts),
                        rangeHint = "12.4–14.8V",
                        status = SensorHealthStatus.OK,
                        adviceTh = "แรงดันไฟและระบบชาร์จปกติ"
                    )
                }
            )

            // 6. O2 Sensor (0114)
            val o2Dtc = hasDtc("P0130")
            val o2 = telemetry.o2Volts
            add(
                when {
                    o2Dtc != null -> SensorCheckItem(
                        id = "o2",
                        name = "เซ็นเซอร์ออกซิเจน O2",
                        pidLabel = "0114",
                        valueText = o2?.let { String.format("%.2fV", it) } ?: "โค้ดเสีย",
                        rangeHint = "0.10–0.90V",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "พบโค้ด ${o2Dtc.code}: ${o2Dtc.causeHintTh}"
                    )
                    o2 == null -> SensorCheckItem(
                        id = "o2",
                        name = "เซ็นเซอร์ออกซิเจน O2",
                        pidLabel = "0114",
                        valueText = "—",
                        rangeHint = "0.10–0.90V",
                        status = SensorHealthStatus.WAITING,
                        adviceTh = "รอค่า O2 (บางรุ่นใช้เป็น Wideband/ไม่ส่ง PID 0114)"
                    )
                    o2 < 0.03f || o2 > 1.05f -> SensorCheckItem(
                        id = "o2",
                        name = "เซ็นเซอร์ออกซิเจน O2",
                        pidLabel = "0114",
                        valueText = String.format("%.2fV", o2),
                        rangeHint = "0.10–0.90V",
                        status = SensorHealthStatus.WARN,
                        adviceTh = if (o2 < 0.03f) "สัญญาณบาง/ค้างต่ำ — เช็คท่อรั่วหรือสาย O2" else "แรงดันสูงผิดปกติ — เช็คสาย O2 ช็อตหรือน้ำมันหนามาก"
                    )
                    else -> SensorCheckItem(
                        id = "o2",
                        name = "เซ็นเซอร์ออกซิเจน O2",
                        pidLabel = "0114",
                        valueText = String.format("%.2fV", o2),
                        rangeHint = "0.10–0.90V",
                        status = SensorHealthStatus.OK,
                        adviceTh = "แรงดัน O2 อยู่ในช่วงทำงานปกติ"
                    )
                }
            )

            // 7. Fuel Trims (0106 / 0107)
            val stft = telemetry.stftPct
            val ltft = telemetry.ltftPct
            val trimValue = if (stft != null || ltft != null) {
                "S ${stft?.let { String.format("%+.1f", it) } ?: "—"} / L ${ltft?.let { String.format("%+.1f", it) } ?: "—"}"
            } else "—"
            val maxTrimAbs = listOfNotNull(stft?.let(::abs), ltft?.let(::abs)).maxOrNull()
            add(
                when {
                    maxTrimAbs == null -> SensorCheckItem(
                        id = "trim",
                        name = "ชดเชยน้ำมัน STFT/LTFT",
                        pidLabel = "0106/07",
                        valueText = trimValue,
                        rangeHint = "±5% ปกติ",
                        status = SensorHealthStatus.WAITING,
                        adviceTh = "รอค่า (ใช้ตรวจหัวฉีดตัน, ปั๊มติ๊กอ่อน หรือรั่วอากาศ)"
                    )
                    maxTrimAbs >= 10f -> SensorCheckItem(
                        id = "trim",
                        name = "ชดเชยน้ำมัน STFT/LTFT",
                        pidLabel = "0106/07",
                        valueText = trimValue,
                        rangeHint = "±5% ปกติ",
                        status = SensorHealthStatus.FAULT,
                        adviceTh = "ชดเชยเกิน ±10% — ค่า (+) มากเช็ครั่วไอดี/ปั๊มติ๊ก/หัวฉีดตัน · ค่า (-) มากเช็คหัวฉีดรั่ว/กรองตัน"
                    )
                    maxTrimAbs >= 5f -> SensorCheckItem(
                        id = "trim",
                        name = "ชดเชยน้ำมัน STFT/LTFT",
                        pidLabel = "0106/07",
                        valueText = trimValue,
                        rangeHint = "±5% ปกติ",
                        status = SensorHealthStatus.WARN,
                        adviceTh = "กล่องเริ่มชดเชยน้ำมันพอสมควร — ควรเช็คกรองอากาศ/หัวฉีด"
                    )
                    else -> SensorCheckItem(
                        id = "trim",
                        name = "ชดเชยน้ำมัน STFT/LTFT",
                        pidLabel = "0106/07",
                        valueText = trimValue,
                        rangeHint = "±5% ปกติ",
                        status = SensorHealthStatus.OK,
                        adviceTh = "การจ่ายน้ำมันสมดุลปกติ"
                    )
                }
            )
        }

        return SensorHealthSummary(
            items = items,
            okCount = items.count { it.status == SensorHealthStatus.OK },
            warnCount = items.count { it.status == SensorHealthStatus.WARN },
            faultCount = items.count { it.status == SensorHealthStatus.FAULT },
            waitingCount = items.count { it.status == SensorHealthStatus.WAITING }
        )
    }
}
