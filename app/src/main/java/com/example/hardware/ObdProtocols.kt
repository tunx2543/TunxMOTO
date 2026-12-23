package com.example.hardware

import com.example.domain.EcuMapEngine

/**
 * Real OBD-II (SAE J1979 / ISO 15765-4) PID decoders, Honda Keihin/Shindengen K-Line DLC packet
 * builders, Thai DTC dictionary, and authentic motorcycle connector pinout guides.
 */
object ObdProtocols {

    const val HONDA_KLINE_BAUD = 10400
    val HONDA_WAKEUP_CMD = listOf(0xFE, 0x04, 0x72, 0x8C)
    val HONDA_INIT_CMD = listOf(0x72, 0x05, 0x00, 0xF0, 0x99)

    /** Builds a valid Honda DLC table query: 72 05 71 [tableId] [checksum] */
    fun buildHondaTableQuery(tableId: Int): List<Int> {
        val header = listOf(0x72, 0x05, 0x71, tableId and 0xFF)
        val cs = EcuMapEngine.calculateKLineChecksum(header)
        return header + cs
    }

    /** Known USB-Serial chipset Vendor IDs supported via Android USB Host OTG. */
    fun describeUsbChip(vendorId: Int): String = when (vendorId) {
        0x0403 -> "FTDI (แนะนำสำหรับ K-Line)"
        0x1A86 -> "CH340 / CH341 USB-Serial"
        0x10C4 -> "Silicon Labs CP210x"
        0x067B -> "Prolific PL2303"
        0x2341, 0x2A03 -> "Arduino / Custom K-Line Bridge"
        else -> "USB Serial / OBD Adapter"
    }

    private val elmStatusTokenRegex = Regex(
        """\b(NO DATA|UNABLE TO CONNECT|BUS INIT:?|BUS ERROR|CAN ERROR|BUFFER FULL|FB ERROR|DATA ERROR|ACT ALERT|LV RESET|STOPPED|SEARCHING\.{0,3}|ERROR|OK)\b""",
        RegexOption.IGNORE_CASE
    )
    private val isoTpFramePrefixRegex = Regex("""(?:^|\s)[0-9A-Fa-f]+:""")
    private val hexTokenRegex = Regex("""^[0-9A-Fa-f]+$""")

    /** Returns true if an ELM327 response is an adapter/bus error rather than ECU data. */
    fun isElmErrorResponse(raw: String): Boolean {
        val upper = raw.uppercase()
        return upper.contains("UNABLE TO CONNECT") ||
            upper.contains("CAN ERROR") ||
            upper.contains("BUS ERROR") ||
            upper.contains("FB ERROR") ||
            upper.contains("BUFFER FULL") ||
            upper.contains("DATA ERROR") ||
            upper.trim() == "ERROR" ||
            upper.trim() == "?"
    }

    /** Returns true when ECU explicitly answered NO DATA (not a valid empty DTC list if bus failed). */
    fun isNoDataResponse(raw: String): Boolean = raw.contains("NO DATA", ignoreCase = true)

    /**
     * Cleans ELM327 ASCII responses like "41 0C 1A F8", "410C1AF8\r>",
     * echoed commands "010C 41 0C 1A F8", and ISO-TP multi-frame CAN output
     * "014\r0:4902014D4C48\r1:4B463132333435" into byte values without nibble shifts.
     */
    fun parseHexResponse(raw: String): List<Int> {
        val sanitized = raw
            .replace(">", " ")
            .replace("?", " ")
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(elmStatusTokenRegex, " ")
            .replace(isoTpFramePrefixRegex, " ")
            .trim()
        if (sanitized.isEmpty()) return emptyList()

        val tokens = sanitized.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        val result = mutableListOf<Int>()
        for (token in tokens) {
            if (!hexTokenRegex.matches(token)) continue
            // Skip odd-length ISO-TP CAN frame length headers like "014" (length 3)
            if (token.length < 2 || token.length % 2 != 0) continue
            for (i in token.indices step 2) {
                token.substring(i, i + 2).toIntOrNull(16)?.let { result.add(it) }
            }
        }
        return if (result.size >= 2) result else emptyList()
    }

    /** Finds a response frame starting with [responseHeader] (skipping an optional echoed request). */
    private fun extractFrame(bytes: List<Int>, responseHeader: Int, expectedPid: Int? = null): List<Int>? {
        val requestHeader = responseHeader - 0x40
        val startIdx = if (requestHeader in 0x01..0x0F && bytes.size >= 2 && bytes[0] == requestHeader) {
            if (responseHeader == 0x43 || responseHeader == 0x47 || responseHeader == 0x4A) 1 else 2
        } else {
            0
        }
        for (i in startIdx until bytes.size) {
            if (bytes[i] == responseHeader) {
                if (expectedPid == null || (i + 1 < bytes.size && bytes[i + 1] == expectedPid)) {
                    return bytes.subList(i, bytes.size)
                }
            }
        }
        return null
    }

    /** Applies an OBD-II Mode 01 response string onto the current LiveTelemetry snapshot. */
    fun applyMode01Response(
        current: LiveTelemetry,
        raw: String,
        stoichAfr: Float = 14.2f
    ): LiveTelemetry {
        if (isElmErrorResponse(raw) || isNoDataResponse(raw)) return current
        val bytes = extractFrame(parseHexResponse(raw), 0x41) ?: return current
        if (bytes.size < 3) return current
        val pid = bytes[1]
        val now = System.currentTimeMillis()
        return when (pid) {
            0x0C -> if (bytes.size >= 4) {
                val rpm = ((bytes[2] * 256) + bytes[3]) / 4
                current.copy(rpm = rpm, updatedAtMs = now, rawLastResponse = raw.trim())
            } else current
            0x11 -> {
                val tps = (bytes[2] * 100f) / 255f
                current.copy(tpsPct = tps, updatedAtMs = now, rawLastResponse = raw.trim())
            }
            0x05 -> {
                val ect = bytes[2] - 40f
                current.copy(ectC = ect, updatedAtMs = now, rawLastResponse = raw.trim())
            }
            0x0F -> {
                val iat = bytes[2] - 40f
                current.copy(iatC = iat, updatedAtMs = now, rawLastResponse = raw.trim())
            }
            0x0B -> {
                current.copy(mapKpa = bytes[2], updatedAtMs = now, rawLastResponse = raw.trim())
            }
            0x0D -> {
                current.copy(speedKmh = bytes[2], updatedAtMs = now, rawLastResponse = raw.trim())
            }
            0x0E -> {
                val deg = (bytes[2] / 2f) - 64f
                current.copy(timingAdvanceDeg = deg, updatedAtMs = now, rawLastResponse = raw.trim())
            }
            0x06 -> {
                val stft = ((bytes[2] - 128) * 100f) / 128f
                current.copy(stftPct = stft, updatedAtMs = now, rawLastResponse = raw.trim())
            }
            0x07 -> {
                val ltft = ((bytes[2] - 128) * 100f) / 128f
                current.copy(ltftPct = ltft, updatedAtMs = now, rawLastResponse = raw.trim())
            }
            0x14 -> {
                val o2v = bytes[2] / 200f
                current.copy(o2Volts = o2v, updatedAtMs = now, rawLastResponse = raw.trim())
            }
            0x42 -> if (bytes.size >= 4) {
                val v = ((bytes[2] * 256) + bytes[3]) / 1000f
                current.copy(batteryVolts = v, updatedAtMs = now, rawLastResponse = raw.trim())
            } else current
            0x44 -> if (bytes.size >= 4) {
                val lambda = ((bytes[2] * 256) + bytes[3]) / 32768f
                val afr = lambda * stoichAfr
                current.copy(
                    lambdaRatio = lambda,
                    commandedAfr = afr,
                    updatedAtMs = now,
                    rawLastResponse = raw.trim()
                )
            } else current
            0x5E -> if (bytes.size >= 4) {
                val lh = ((bytes[2] * 256) + bytes[3]) / 20f
                current.copy(fuelRateLh = lh, updatedAtMs = now, rawLastResponse = raw.trim())
            } else current
            else -> current
        }
    }

    /** Parses OBD-II Mode 03 (0x43), Mode 07 Pending (0x47), or Mode 0A Permanent (0x4A) DTCs. */
    fun parseDtcResponse(raw: String): List<DtcCode> = parseDtcResponseForMode(raw, 0x43)

    fun parseDtcResponseForMode(raw: String, responseHeader: Int): List<DtcCode> {
        if (isElmErrorResponse(raw) || isNoDataResponse(raw)) return emptyList()
        val frame = extractFrame(parseHexResponse(raw), responseHeader) ?: return emptyList()
        val data = frame.drop(1)
        val result = mutableListOf<DtcCode>()
        var i = 0
        while (i + 1 < data.size) {
            val b1 = data[i]
            val b2 = data[i + 1]
            if (b1 == 0 && b2 == 0) break
            val typeChar = when ((b1 shr 6) and 0x03) {
                0 -> 'P'
                1 -> 'C'
                2 -> 'B'
                else -> 'U'
            }
            val code = String.format("%c%d%X%02X", typeChar, (b1 shr 4) and 0x03, b1 and 0x0F, b2)
            result.add(lookupDtc(code))
            i += 2
        }
        return result.distinctBy { it.code }
    }

    /** Decodes Mode 01 supported PID bitmask responses (0100, 0120, 0140) into integer PID IDs. */
    fun parseSupportedPids(raw: String): Set<Int> {
        if (isElmErrorResponse(raw) || isNoDataResponse(raw)) return emptySet()
        val bytes = extractFrame(parseHexResponse(raw), 0x41) ?: return emptySet()
        if (bytes.size < 6) return emptySet()
        val basePid = bytes[1]
        if (basePid != 0x00 && basePid != 0x20 && basePid != 0x40) return emptySet()
        val supported = mutableSetOf<Int>()
        for (byteIndex in 0 until 4) {
            val value = bytes[2 + byteIndex]
            for (bit in 0 until 8) {
                if ((value and (1 shl (7 - bit))) != 0) {
                    supported.add(basePid + (byteIndex * 8) + bit + 1)
                }
            }
        }
        return supported
    }

    /** Decodes Mode 01 PID 01 (Monitor status since DTCs cleared). */
    fun parseReadiness0101(current: ReadinessInfo, raw: String): ReadinessInfo {
        if (isElmErrorResponse(raw) || isNoDataResponse(raw)) return current
        val bytes = extractFrame(parseHexResponse(raw), 0x41, 0x01) ?: return current
        if (bytes.size < 6) return current
        val a = bytes[2]
        val b = bytes[3]
        val c = bytes[4]
        val d = bytes[5]
        val milOn = (a and 0x80) != 0
        val dtcCount = a and 0x7F
        // Byte B: bit0..2 supported, bit4..6 incomplete (1 = NOT complete)
        val misfireReady = if ((b and 0x01) != 0) (b and 0x10) == 0 else null
        val fuelReady = if ((b and 0x02) != 0) (b and 0x20) == 0 else null
        val componentsReady = if ((b and 0x04) != 0) (b and 0x40) == 0 else null
        // Byte C supported, Byte D incomplete (spark ignition)
        val catalystReady = if ((c and 0x01) != 0) (d and 0x01) == 0 else null
        val o2Ready = if ((c and 0x20) != 0) (d and 0x20) == 0 else null
        return current.copy(
            milOn = milOn,
            dtcCount = dtcCount,
            misfireReady = misfireReady,
            fuelReady = fuelReady,
            componentsReady = componentsReady,
            catalystReady = catalystReady,
            o2Ready = o2Ready,
            checkedAtMs = System.currentTimeMillis()
        )
    }

    /** Decodes Mode 01 PID 21 (distance with MIL on) and PID 31 (distance since DTC cleared). */
    fun applyDistance0121Or0131(current: ReadinessInfo, raw: String): ReadinessInfo {
        if (isElmErrorResponse(raw) || isNoDataResponse(raw)) return current
        val bytes = extractFrame(parseHexResponse(raw), 0x41) ?: return current
        if (bytes.size < 4) return current
        val km = (bytes[2] * 256) + bytes[3]
        return when (bytes[1]) {
            0x21 -> current.copy(distanceWithMilKm = km, checkedAtMs = System.currentTimeMillis())
            0x31 -> current.copy(distanceSinceClearKm = km, checkedAtMs = System.currentTimeMillis())
            else -> current
        }
    }

    /** Extracts printable ASCII from ELM327 Mode 09 multi-frame responses (e.g., 0902 VIN, 0904 CalID). */
    fun parseMode09Ascii(raw: String, expectedPid: Int): String? {
        if (isElmErrorResponse(raw) || isNoDataResponse(raw)) return null
        val frame = extractFrame(parseHexResponse(raw), 0x49, expectedPid) ?: return null
        if (frame.size < 4) return null
        val payload = frame.drop(3) // skip 49, pid, frame/count byte
        val chars = payload.mapNotNull { b ->
            if (b in 0x20..0x7E) b.toChar() else null
        }.joinToString("").trim()
        return chars.takeIf { it.length >= 4 }
    }

    fun lookupDtc(code: String): DtcCode = DTC_DICTIONARY[code] ?: DtcCode(
        code = code,
        milBlink = null,
        titleTh = "รหัสความผิดปกติ $code",
        causeHintTh = "ตรวจสอบปลั๊กเซ็นเซอร์ สายไฟ และคู่มือซ่อมเฉพาะรุ่น"
    )

    /** Parses an OBD-II Mode 02 Freeze Frame response string onto an existing snapshot. */
    fun applyMode02Response(current: FreezeFrameSnapshot, raw: String): FreezeFrameSnapshot {
        if (isElmErrorResponse(raw) || isNoDataResponse(raw)) return current
        val bytes = extractFrame(parseHexResponse(raw), 0x42) ?: return current
        if (bytes.size < 4) return current
        val pid = bytes[1]
        // Frame byte is bytes[2] (usually 0x00), data starts at bytes[3]
        return when (pid) {
            0x0C -> if (bytes.size >= 5) {
                current.copy(rpm = ((bytes[3] * 256) + bytes[4]) / 4)
            } else current
            0x11 -> current.copy(tpsPct = (bytes[3] * 100f) / 255f)
            0x05 -> current.copy(ectC = bytes[3] - 40f)
            0x0B -> current.copy(mapKpa = bytes[3])
            0x06 -> current.copy(stftPct = ((bytes[3] - 128) * 100f) / 128f)
            0x0D -> current.copy(speedKmh = bytes[3])
            else -> current
        }
    }

    /** Formats a shareable Thai diagnostic summary suitable for LINE / mechanic hand-off. */
    fun buildDiagnosticReportText(
        bikeName: String,
        yearLabel: String,
        session: DiagnosticSessionState
    ): String = buildString {
        val t = session.telemetry
        appendLine("=== รายงานตรวจเช็ครถ MotoTune ===")
        appendLine("รุ่นรถ: $bikeName ($yearLabel)")
        appendLine("การเชื่อมต่อ: ${session.connectedDeviceName ?: "ไม่ได้เชื่อมต่อ OBD2"}")
        appendLine()
        appendLine("[ค่าเซ็นเซอร์ล่าสุด]")
        appendLine("• RPM: ${t.rpm?.toString() ?: "—"} | ความเร็ว: ${t.speedKmh?.toString() ?: "—"} km/h")
        appendLine("• TPS: ${t.tpsPct?.let { String.format("%.1f%%", it) } ?: "—"} | MAP: ${t.mapKpa?.let { "$it kPa" } ?: "—"}")
        appendLine("• ECT: ${t.ectC?.let { String.format("%.0f°C", it) } ?: "—"} | IAT: ${t.iatC?.let { String.format("%.0f°C", it) } ?: "—"}")
        appendLine("• แบต: ${t.batteryVolts?.let { String.format("%.2fV", it) } ?: "—"} | O2: ${t.o2Volts?.let { String.format("%.2fV", it) } ?: "—"}")
        appendLine("• STFT/LTFT: ${t.stftPct?.let { String.format("%+.1f%%", it) } ?: "—"} / ${t.ltftPct?.let { String.format("%+.1f%%", it) } ?: "—"}")
        appendLine("• AFR: ${t.commandedAfr?.let { String.format("%.1f", it) } ?: "—"} | ประหยัดสด: ${t.estimatedKmPerL?.let { String.format("%.1f km/L", it) } ?: "—"}")
        appendLine()
        appendLine("[ผลเทสแบต/ชาร์จ & ความร้อน]")
        appendLine("• แบต/ชาร์จ: ${session.batteryTest.verdict.titleTh} (${session.batteryTest.detailTh})")
        appendLine("• ระบบระบายความร้อน: ${session.coolingTracker.statusTh}")
        if (session.tpsSweep.verdict != TpsVerdict.IDLE) {
            appendLine("• เทส TPS Sweep: ${session.tpsSweep.verdict.titleTh} (${session.tpsSweep.detailTh})")
        }
        appendLine()
        if (session.freezeFrame.hasAnyData) {
            val ff = session.freezeFrame
            appendLine("[Freeze Frame Mode 02 (จังหวะไฟโชว์)]")
            appendLine("• RPM: ${ff.rpm ?: "—"} | TPS: ${ff.tpsPct?.let { String.format("%.1f%%", it) } ?: "—"} | ECT: ${ff.ectC?.let { String.format("%.0f°C", it) } ?: "—"} | MAP: ${ff.mapKpa ?: "—"} kPa | STFT: ${ff.stftPct?.let { String.format("%+.1f%%", it) } ?: "—"} | Speed: ${ff.speedKmh ?: "—"} km/h")
            appendLine()
        }
        if (session.vehicleInfo.hasData) {
            appendLine("[ข้อมูลกล่อง ECU (Mode 09)]")
            session.vehicleInfo.vin?.let { appendLine("• VIN: $it") }
            session.vehicleInfo.calibrationId?.let { appendLine("• Cal ID: $it") }
            appendLine()
        }
        if (session.readiness.hasData) {
            val r = session.readiness
            appendLine("[สถานะเช็ครถมือสอง (0101 / 0131)]")
            appendLine("• สถานะ: ${r.verdictTh}")
            r.distanceSinceClearKm?.let { appendLine("• วิ่งหลังลบโค้ดล่าสุด: $it กม.") }
            r.distanceWithMilKm?.let { appendLine("• วิ่งขณะไฟโชว์: $it กม.") }
            appendLine()
        }
        appendLine("[โค้ดผิดปกติ DTC (${session.dtcCodes.size})]")
        if (session.dtcCodes.isEmpty()) {
            appendLine("• ไม่พบโค้ดผิดปกติ")
        } else {
            session.dtcCodes.forEach { dtc ->
                appendLine("• ${dtc.code}${dtc.milBlink?.let { " ($it)" } ?: ""} — ${dtc.titleTh}")
                appendLine("  แนวทางเช็ค: ${dtc.causeHintTh}")
            }
        }
        if (session.pendingDtcCodes.isNotEmpty()) {
            appendLine("[โค้ดกำลังจะเกิด Pending Mode 07 (${session.pendingDtcCodes.size})]")
            session.pendingDtcCodes.forEach { appendLine("• ${it.code} — ${it.titleTh}") }
        }
        if (session.permanentDtcCodes.isNotEmpty()) {
            appendLine("[โค้ดถาวร Permanent Mode 0A (${session.permanentDtcCodes.size})]")
            session.permanentDtcCodes.forEach { appendLine("• ${it.code} — ${it.titleTh}") }
        }
    }

    val DTC_DICTIONARY: Map<String, DtcCode> = mapOf(
        "P0105" to DtcCode("P0105", "MIL 1", "เซ็นเซอร์แรงดันไอดี MAP ผิดปกติ", "เช็คสายไฟปลั๊กเรือนลิ้นเร่ง/ตัว MAP และรั่วอากาศท่อไอดี"),
        "P0106" to DtcCode("P0106", "MIL 1", "ช่วงสัญญาณ MAP ไม่สมเหตุสมผล", "เช็คท่อร่วมไอดีรั่ว ไส้กรองอากาศตัน หรือตัว MAP เสื่อม"),
        "P0107" to DtcCode("P0107", "MIL 1", "แรงดันสัญญาณ MAP ต่ำเกิน", "เช็คสายไฟ MAP ขาด/ช็อตลงกราวด์ หรือไฟเลี้ยง 5V หาย"),
        "P0108" to DtcCode("P0108", "MIL 1", "แรงดันสัญญาณ MAP สูงเกิน", "เช็คกราวด์ MAP หลุดหรือปลั๊กหลวม"),
        "P0110" to DtcCode("P0110", "MIL 9", "เซ็นเซอร์อุณหภูมิอากาศไอดี IAT", "เช็คปลั๊ก IAT ในกรองอากาศหรือเรือนลิ้นเร่ง"),
        "P0112" to DtcCode("P0112", "MIL 9", "สัญญาณ IAT ต่ำเกิน (ลัดวงจร)", "เช็คสายไฟ IAT ช็อตลงกราวด์หรือเซ็นเซอร์เสีย"),
        "P0113" to DtcCode("P0113", "MIL 9", "สัญญาณ IAT สูงเกิน (วงจรเปิด)", "เช็คปลั๊ก IAT หลุดหรือสายไฟขาด"),
        "P0115" to DtcCode("P0115", "MIL 7", "เซ็นเซอร์อุณหภูมิน้ำ/น้ำมันเครื่อง ECT", "เช็คความต้านทานเซ็นเซอร์อุณหภูมิและน้ำหล่อเย็น"),
        "P0117" to DtcCode("P0117", "MIL 7", "สัญญาณ ECT ต่ำเกิน (ร้อนจัด/ช็อต)", "เช็คสายไฟ ECT ช็อตลงกราวด์และระดับน้ำหล่อเย็น"),
        "P0118" to DtcCode("P0118", "MIL 7", "สัญญาณ ECT สูงเกิน (ปลั๊กหลุด/ขาด)", "เช็คปลั๊กเซ็นเซอร์อุณหภูมิเสื้อสูบหลวมหรือสายขาด"),
        "P0120" to DtcCode("P0120", "MIL 8", "เซ็นเซอร์ตำแหน่งลิ้นเร่ง TPS", "เช็คโวลต์เดินเบา TPS (~0.45–0.55V) และปลั๊กหลวม"),
        "P0121" to DtcCode("P0121", "MIL 8", "สัญญาณ TPS ไม่สอดคล้องกับรอบ", "รันเทส TPS Sweep เพื่อหาจุดบอด/กระตุกของแผ่นความต้านทาน"),
        "P0122" to DtcCode("P0122", "MIL 8", "แรงดัน TPS ต่ำเกิน", "เช็คสายไฟ TPS ขาดลงกราวด์หรือไฟ 5V จากกล่องหาย"),
        "P0123" to DtcCode("P0123", "MIL 8", "แรงดัน TPS สูงเกิน", "เช็คสายกราวด์ TPS หลุดหรือปรับตัวเร่งตึงเกิน"),
        "P0130" to DtcCode("P0130", "MIL 21", "เซ็นเซอร์ออกซิเจน O2 / Lambda", "เช็คสาย O2 ใกล้คอท่อไอเสีย หรือจูนน้ำมันบาง/หนาเกินขีด"),
        "P0131" to DtcCode("P0131", "MIL 21", "สัญญาณ O2 ต่ำค้าง (บาง/ช็อต)", "เช็คคอท่อรั่ว ปั๊มติ๊กอ่อน หัวฉีดตัน หรือสาย O2 ช็อต"),
        "P0132" to DtcCode("P0132", "MIL 21", "สัญญาณ O2 สูงค้าง (หนา)", "เช็คกรองอากาศตัน หัวฉีดรั่ว หรือแรงดันน้ำมันสูงเกิน"),
        "P0134" to DtcCode("P0134", "MIL 21", "ไม่พบสัญญาณตอบสนองจาก O2", "เช็คปลั๊ก O2 หลวม/สายไหม้โดนท่อไอเสีย"),
        "P0171" to DtcCode("P0171", "MIL 21", "ส่วนผสมน้ำมันบางเกินขีด (Lean)", "เช็คท่อไอดีรั่ว ปั๊มติ๊กตก กรองเบนซิน/หัวฉีดตัน"),
        "P0172" to DtcCode("P0172", "MIL 21", "ส่วนผสมน้ำมันหนาเกินขีด (Rich)", "เช็คกรองอากาศอุดตัน หัวฉีดหยด/รั่ว หรือเซ็นเซอร์ ECT เพี้ยน"),
        "P0201" to DtcCode("P0201", "MIL 12", "วงจรหัวฉีดน้ำมัน #1 ขัดข้อง", "เช็คความต้านทานคอยล์หัวฉีด (~10–14 Ω) และปลั๊ก"),
        "P0230" to DtcCode("P0230", "MIL 19", "วงจรรีเลย์/ปั๊มติ๊กขัดข้อง", "เช็คฟิวส์ รีเลย์ปั๊มติ๊ก และเสียงปั๊มทำงานตอนบิดกุญแจ ON"),
        "P0300" to DtcCode("P0300", null, "จุดระเบิดพลาดหลายจังหวะ (Misfire)", "เช็คหัวเทียน คอยล์จุดระเบิด ระยะห่างวาล์ว และกำลังอัด"),
        "P0301" to DtcCode("P0301", null, "จุดระเบิดพลาดสูบ #1", "เปลี่ยน/ตรวจเขี้ยวหัวเทียน เช็คปลั๊กหัวเทียนและคอยล์"),
        "P0335" to DtcCode("P0335", "MIL 52", "เซ็นเซอร์เพลาข้อเหวี่ยง CKP", "เช็คปลั๊กมัดข้าวต้ม / คราบโลหะติดหัวเซ็นเซอร์"),
        "P0351" to DtcCode("P0351", null, "วงจรคอยล์จุดระเบิด #1 ขัดข้อง", "เช็คสายไฟเลี้ยงคอยล์ กราวด์ และความต้านทานขดลวดคอยล์"),
        "P0460" to DtcCode("P0460", null, "วงจรลูกลอยวัดระดับน้ำมัน", "เช็คปลั๊กลูกลอยในถังน้ำมันและขั้วไฟ"),
        "P0480" to DtcCode("P0480", null, "วงจรรีเลย์พัดลมหม้อน้ำขัดข้อง", "เช็ครีเลย์ ฟิวส์พัดลม และขั้วมอเตอร์พัดลม"),
        "P0500" to DtcCode("P0500", "MIL 11", "เซ็นเซอร์ความเร็วรถ VSS ขัดข้อง", "เช็คสาย/เซ็นเซอร์ความเร็วล้อหลังหรือเฟืองท้าย"),
        "P0505" to DtcCode("P0505", "MIL 29", "ระบบเดินเบา IACV / ISC ขัดข้อง", "ล้างเรือนลิ้นเร่ง ช่องทางเดินอากาศ IACV และรีเซ็ตเดินเบา"),
        "P0560" to DtcCode("P0560", null, "แรงดันระบบไฟแบตเตอรี่ผิดปกติ", "เช็คแผ่นชาร์จ แบตเตอรี่ และจุดกราวด์หลัก (ควรนิ่ง ~12.4–14.4V)"),
        "P0601" to DtcCode("P0601", "MIL 33", "หน่วยความจำ/EEPROM กล่อง ECU ผิดพลาด", "ตรวจสอบแรงดันไฟแบตตอนสตาร์ทและรีเช็คปลั๊กกล่อง ECU"),
        "U0100" to DtcCode("U0100", null, "ขาดการสื่อสาร CAN กับกล่อง ECM/ECU", "เช็คสายคู่ CAN-H/CAN-L และฟิวส์ระบบไฟหลัก")
    )

    val PINOUT_GUIDES: List<ConnectorPinoutGuide> = listOf(
        ConnectorPinoutGuide(
            id = "honda_dlc_4pin",
            title = "Honda DLC 4-pin (ปลั๊กแดง)",
            protocolBadge = "K-Line · 10,400 bps",
            bikesCovered = "Wave 110i / 125i, PCX 150, Click 125i/150i, CBR150R รุ่นเก่า",
            baudInfo = "8N1 · Wake-up: Low 70ms → High 120ms → FE 04 72 8C",
            pins = listOf(
                PinoutEntry("1", "K-Line (Signal)", "น้ำตาล / เขียวแถบ", "สายข้อมูล 12V เดี่ยว ต่อผ่าน L9637D เข้า TX/RX ของ FTDI"),
                PinoutEntry("2", "GND (กราวด์)", "เขียว", "กราวด์ตัวถัง/แบตขั้วลบ"),
                PinoutEntry("3", "SCS (Service)", "น้ำเงิน/เขียว", "ลัดลงกราวด์เฉพาะตอนรีเซ็ตไฟโชว์/อ่านไฟกะพริบ"),
                PinoutEntry("4", "+12V IG", "ดำ / น้ำตาล", "ไฟบวกผ่านสวิตช์กุญแจสำหรับเลี้ยงวงจร Transceiver")
            ),
            safetyNote = "ใช้ชิป FTDI แท้ (FT232RL/RQ) พร้อมวงจรป้องกันไฟย้อน ห้ามต่อ 12V เข้าขา RX/TX TTL โดยตรง"
        ),
        ConnectorPinoutGuide(
            id = "euro5_obd2_6pin",
            title = "Euro 5 OBD2 6-pin (ISO 19689)",
            protocolBadge = "CAN-Bus · UDS",
            bikesCovered = "PCX 160 (K1Z), Forza 350, ADV 160/350, Wave รุ่นใหม่ Euro 5",
            baudInfo = "ISO 15765-4 (500 kbps CAN) · UDS ISO 14229",
            pins = listOf(
                PinoutEntry("1", "+12V Battery", "แดง/ดำ", "ไฟเลี้ยง 12V สำหรับอแดปเตอร์ OBD2 / ELM327"),
                PinoutEntry("2", "GND", "เขียว/ดำ", "กราวด์สัญญาณและตัวถัง"),
                PinoutEntry("3", "CAN High", "น้ำเงิน/ขาว", "สายคู่บิดเกลียวสัญญาณหลัก CAN-H"),
                PinoutEntry("4", "CAN Low", "เขียว/แดง", "สายคู่บิดเกลียวสัญญาณหลัก CAN-L"),
                PinoutEntry("5–6", "OEM Line / K-Line", "เฉพาะรุ่น", "อาจเป็น K-Line สำรองหรือสายวินิจฉัยเฉพาะค่าย")
            ),
            safetyNote = "อ่านค่าสดและลบโค้ดได้อย่างปลอดภัยผ่าน ELM327 คุณภาพดี แต่การแฟลชต้องผ่าน SecurityAccess ($27 Seed/Key) และแก้ ROM Checksum"
        ),
        ConnectorPinoutGuide(
            id = "yamaha_diag",
            title = "Yamaha 3-pin / 4-pin / OBD2",
            protocolBadge = "K-Line / CAN",
            bikesCovered = "Aerox 155 / NMAX 155 (V1 B65 · V2 Connected BBP)",
            baudInfo = "V1: K-Line Serial · V2 (2021+): CAN-Bus / OBD2",
            pins = listOf(
                PinoutEntry("1", "+12V IG", "น้ำตาล/แดง", "ไฟบวกหลังสวิตช์กุญแจ"),
                PinoutEntry("2", "GND", "ดำ", "กราวด์ตัวถัง"),
                PinoutEntry("3", "K-Line / CAN-H", "ฟ้า/ขาว", "รุ่น B65 ใช้ K-Line, รุ่น BBP ใช้สาย CAN คู่")
            ),
            safetyNote = "ก่อนเชื่อมต่อทุกครั้งตรวจสอบแรงดันแบต ≥ 12.4V ปิดไฟหน้า/อุปกรณ์กินไฟส่วนเกิน"
        )
    )
}
