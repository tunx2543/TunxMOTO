package com.example.ai

/**
 * Exact normalized (x, y) hotspot coordinates mapped to
 * res/drawable/img_scooter_xray_1798003462481.jpg (PCX-style scooter facing LEFT).
 */
data class XrayHotspot(
    val id: String,
    val labelTh: String,
    val shortLabel: String,
    val x: Float,
    val y: Float,
    val relatedDtcPrefixes: List<String>,
    val inspectSummaryTh: String
)

object XrayHotspots {
    val ALL: List<XrayHotspot> = listOf(
        XrayHotspot(
            id = "battery_ecu",
            labelTh = "แบตเตอรี่ / รีเลย์ / กล่อง ECU",
            shortLabel = "แบต/ECU",
            x = 0.34f,
            y = 0.28f,
            relatedDtcPrefixes = listOf("P0560", "P060", "U0100", "U0001"),
            inspectSummaryTh = "วัดแรงดันแบตขณะดับเครื่อง (ควร ≥ 12.4V) ขณะสตาร์ท (ไม่ควรต่ำกว่า 9.6V) และตรวจฟิวส์/ปลั๊ก ECU ใต้แฟริ่งหน้า"
        ),
        XrayHotspot(
            id = "front_brake",
            labelTh = "เบรกหน้า / ดิสก์ / ผ้าเบรก",
            shortLabel = "เบรกหน้า",
            x = 0.29f,
            y = 0.67f,
            relatedDtcPrefixes = listOf("C00", "C1"),
            inspectSummaryTh = "เช็คความหนาผ้าเบรก (ไม่ต่ำกว่า 1 มม.) อาการเบรกติด/จานร้อนผิดปกติ น้ำมันเบรก DOT4 และเซ็นเซอร์ล้อ ABS"
        ),
        XrayHotspot(
            id = "radiator_ect",
            labelTh = "หม้อน้ำ / เซ็นเซอร์อุณหภูมิ ECT",
            shortLabel = "หม้อน้ำ/ECT",
            x = 0.38f,
            y = 0.60f,
            relatedDtcPrefixes = listOf("P0115", "P0116", "P0117", "P0118", "P0125"),
            inspectSummaryTh = "เช็คระดับน้ำหล่อเย็นในหม้อพัก ครีบหม้อน้ำตัน/ล้ม วาล์วน้ำ และค่าสด ECT (P0115 / MIL 7)"
        ),
        XrayHotspot(
            id = "cooling_fan",
            labelTh = "พัดลมหม้อน้ำ",
            shortLabel = "พัดลม",
            x = 0.44f,
            y = 0.61f,
            relatedDtcPrefixes = listOf("P0480", "P0481"),
            inspectSummaryTh = "สังเกตอุณหภูมิตัดต่อพัดลม (ปกติ ~98–103°C) หากความร้อนทะลุ 105°C แล้วยังไม่หมุนให้ตรวจรีเลย์และมอเตอร์พัดลม"
        ),
        XrayHotspot(
            id = "exhaust_o2",
            labelTh = "ท่อไอเสีย / เซ็นเซอร์ O2",
            shortLabel = "ท่อ/O2",
            x = 0.45f,
            y = 0.72f,
            relatedDtcPrefixes = listOf("P0130", "P0131", "P0132", "P0134", "P0171", "P0172"),
            inspectSummaryTh = "ตรวจรอยรั่วคอท่อไอเสีย ค่าสัญญาณ O2 (ควรแกว่ง 0.1–0.9V) และค่าชดเชย STFT/LTFT ว่าบางหรือหนาเกินไป"
        ),
        XrayHotspot(
            id = "ckp_stator",
            labelTh = "CKP / มัดไฟ / แผ่นชาร์จ",
            shortLabel = "CKP/ชาร์จ",
            x = 0.51f,
            y = 0.68f,
            relatedDtcPrefixes = listOf("P0335", "P0336", "P0340"),
            inspectSummaryTh = "ตรวจปลั๊กมัดข้าวต้มละลาย คราบผงโลหะติดหัวเซ็นเซอร์ CKP และแรงดันชาร์จที่รอบ 3,000 RPM (ควร 13.6–14.5V)"
        ),
        XrayHotspot(
            id = "engine_topend",
            labelTh = "ลูกสูบ / วาล์ว / ฝาสูบ",
            shortLabel = "เสื้อ/วาล์ว",
            x = 0.53f,
            y = 0.54f,
            relatedDtcPrefixes = listOf("P0300", "P0301", "P0302"),
            inspectSummaryTh = "เช็คระยะห่างวาล์ว (Valve Clearance) กำลังอัดกระบอกสูบ อาการควันขาว/กินน้ำมันเครื่อง หรือเสียงเขก"
        ),
        XrayHotspot(
            id = "spark_coil",
            labelTh = "หัวเทียน / ปลั๊กหัวเทียน / คอยล์จุดระเบิด",
            shortLabel = "หัวเทียน/คอยล์",
            x = 0.55f,
            y = 0.46f,
            relatedDtcPrefixes = listOf("P0351", "P0352", "P0300", "P0301"),
            inspectSummaryTh = "ถอดดูสีเขี้ยวหัวเทียน (น้ำตาลอ่อน=ปกติ, ขาวจัด=บาง, ดำเปียก=หนา) ระยะห่างเขี้ยว และปลั๊กหัวเทียน/คอยล์รั่วลงกราวด์"
        ),
        XrayHotspot(
            id = "tps_injector",
            labelTh = "TPS / เรือนลิ้นเร่ง / หัวฉีด",
            shortLabel = "TPS/หัวฉีด",
            x = 0.58f,
            y = 0.50f,
            relatedDtcPrefixes = listOf("P0120", "P0121", "P0122", "P0123", "P0201", "P0261", "P0262", "P0505"),
            inspectSummaryTh = "รันเทสกวาด TPS 0→100% หาจุดกระตุก/บอด ล้างเรือนลิ้นเร่ง/IACV และตรวจอัตราจ่าย/ความต้านทานหัวฉีด (~10–14 Ω)"
        ),
        XrayHotspot(
            id = "map_iat_airbox",
            labelTh = "MAP / IAT / หม้อกรองอากาศ",
            shortLabel = "MAP/กรองอากาศ",
            x = 0.65f,
            y = 0.44f,
            relatedDtcPrefixes = listOf("P0105", "P0106", "P0107", "P0108", "P0110", "P0112", "P0113"),
            inspectSummaryTh = "ตรวจไส้กรองอากาศอุดตัน คอท่อไอดีรั่ว และค่าสด MAP (เดินเบา ~28–42 kPa) / IAT (ใกล้เคียงอุณหภูมิอากาศจริง)"
        ),
        XrayHotspot(
            id = "fuel_pump_tank",
            labelTh = "ถังน้ำมัน / ปั๊มติ๊ก / กรองน้ำมัน",
            shortLabel = "ปั๊มติ๊ก/ถัง",
            x = 0.68f,
            y = 0.40f,
            relatedDtcPrefixes = listOf("P0230", "P0231", "P0232", "P0460", "P0171"),
            inspectSummaryTh = "ฟังเสียงปั๊มติ๊กทำงานตอนบิดกุญแจ ON วัดแรงดันน้ำมัน (~2.9–3.2 bar) และเช็คกรองเบนซินอุดตันหากบิดแล้ววูบ"
        ),
        XrayHotspot(
            id = "cvt_drivetrain",
            labelTh = "ชุดข้าง CVT (สายพาน / เม็ด / คลัตช์)",
            shortLabel = "ชุดข้าง CVT",
            x = 0.66f,
            y = 0.68f,
            relatedDtcPrefixes = listOf("P0700", "P0500"),
            inspectSummaryTh = "เปิดฝาแคร้งตรวจรอยร้าวสายพาน หน้าเม็ดสึกเป็นเหลี่ยม จาระบีชามหลัง ก้อนคลัตช์ไหม้ และทำความสะอาดฝุ่นคลัตช์"
        )
    )

    val ALL_IDS: List<String> = ALL.map { it.id }

    fun byId(id: String): XrayHotspot? = ALL.firstOrNull { it.id == id }

    fun hotspotIdsForDtc(code: String): List<String> {
        val upper = code.uppercase()
        return ALL.filter { spot ->
            spot.relatedDtcPrefixes.any { prefix -> upper.startsWith(prefix) }
        }.map { it.id }
    }

    val SYMPTOM_CHIPS: List<String> = listOf(
        "บิดสะดุด/วูบ",
        "เดินเบาดับ",
        "สตาร์ทติดยาก",
        "ความร้อนขึ้นสูง",
        "กินน้ำมันผิดปกติ",
        "ออกตัวสั่น",
        "ไฟเครื่องโชว์",
        "แบตหมดไว/ชาร์จไม่เข้า"
    )
}
