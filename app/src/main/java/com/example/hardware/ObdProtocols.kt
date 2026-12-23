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

    /** Cleans ELM327 ASCII responses like "41 0C 1A F8" or "410C1AF8\r>" into byte values. */
    fun parseHexResponse(raw: String): List<Int> {
        val clean = raw.replace(">", "")
            .replace("SEARCHING...", "", ignoreCase = true)
            .replace(Regex("[^0-9A-Fa-f]"), "")
        if (clean.length < 4) return emptyList()
        return clean.chunked(2)
            .mapNotNull { chunk ->
                if (chunk.length == 2) chunk.toIntOrNull(16) else null
            }
    }

    /** Applies an OBD-II Mode 01 response string onto the current LiveTelemetry snapshot. */
    fun applyMode01Response(
        current: LiveTelemetry,
        raw: String,
        stoichAfr: Float = 14.2f
    ): LiveTelemetry {
        val bytes = parseHexResponse(raw)
        if (bytes.size < 3 || bytes[0] != 0x41) return current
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

    /** Parses OBD-II Mode 03 response bytes into standardized DTC codes. */
    fun parseDtcResponse(raw: String): List<DtcCode> {
        val bytes = parseHexResponse(raw)
        if (bytes.isEmpty() || bytes[0] != 0x43) return emptyList()
        val data = bytes.drop(1)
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
        return result
    }

    fun lookupDtc(code: String): DtcCode = DTC_DICTIONARY[code] ?: DtcCode(
        code = code,
        milBlink = null,
        titleTh = "รหัสความผิดปกติ $code",
        causeHintTh = "ตรวจสอบปลั๊กเซ็นเซอร์ สายไฟ และคู่มือซ่อมเฉพาะรุ่น"
    )

    val DTC_DICTIONARY: Map<String, DtcCode> = mapOf(
        "P0105" to DtcCode("P0105", "MIL 1", "เซ็นเซอร์แรงดันไอดี MAP ผิดปกติ", "เช็คสายไฟปลั๊กเรือนลิ้นเร่ง/ตัว MAP และรั่วอากาศท่อไอดี"),
        "P0110" to DtcCode("P0110", "MIL 9", "เซ็นเซอร์อุณหภูมิอากาศไอดี IAT", "เช็คปลั๊ก IAT ในกรองอากาศหรือเรือนลิ้นเร่ง"),
        "P0115" to DtcCode("P0115", "MIL 7", "เซ็นเซอร์อุณหภูมิน้ำ/น้ำมันเครื่อง ECT", "เช็คความต้านทานเซ็นเซอร์อุณหภูมิและน้ำหล่อเย็น"),
        "P0120" to DtcCode("P0120", "MIL 8", "เซ็นเซอร์ตำแหน่งลิ้นเร่ง TPS", "เช็คโวลต์เดินเบา TPS (~0.45–0.55V) และปลั๊กหลวม"),
        "P0130" to DtcCode("P0130", "MIL 21", "เซ็นเซอร์ออกซิเจน O2 / Lambda", "เช็คสาย O2 ใกล้คอท่อไอเสีย หรือจูนน้ำมันบาง/หนาเกินขีด"),
        "P0201" to DtcCode("P0201", "MIL 12", "วงจรหัวฉีดน้ำมัน #1 ขัดข้อง", "เช็คความต้านทานคอยล์หัวฉีด (~10–14 Ω) และปลั๊ก"),
        "P0335" to DtcCode("P0335", "MIL 52", "เซ็นเซอร์เพลาข้อเหวี่ยง CKP", "เช็คปลั๊กมัดข้าวต้ม / คราบโลหะติดหัวเซ็นเซอร์"),
        "P0560" to DtcCode("P0560", null, "แรงดันระบบไฟแบตเตอรี่ผิดปกติ", "เช็คแผ่นชาร์จ แบตเตอรี่ และจุดกราวด์หลัก (ควรนิ่ง ~12.4–14.4V)")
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
