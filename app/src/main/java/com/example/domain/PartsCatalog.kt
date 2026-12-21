package com.example.domain

enum class PartCategory(val label: String) {
    ALL("ทั้งหมด"),
    PISTON_CYL("ลูกสูบ/เสื้อ"),
    CRANK_ROD("ข้อเหวี่ยง/ก้าน"),
    HEAD_VALVE("ฝาสูบ/วาล์ว"),
    CAM_SPRING("แคม/สปริง"),
    FUEL_ECU("ลิ้นเร่ง/หัวฉีด"),
    DRIVE_EXHAUST("ชาม/คลัตช์/ท่อ")
}

enum class FitmentType(val label: String) {
    DIRECT_FIT("ตรงรุ่น 100%"),
    CROSS_MODEL("ใช้ข้ามรุ่นได้"),
    MINOR_MOD("ต้องแปลง/จูนเพิ่ม")
}

data class PartCatalogItem(
    val id: String,
    val name: String,
    val partCode: String,
    val brandOrType: String,
    val category: PartCategory,
    val fitmentType: FitmentType,
    val specDetail: String,
    val compatibleVariantIds: List<String>,
    val crossCompatibleModels: List<String>,
    val mechanicNote: String,
    val applyToConfig: ((EngineConfig) -> EngineConfig)? = null
)

object PartsCatalog {
    val ALL_PARTS: List<PartCatalogItem> = listOf(
        // ================= WAVE 110i =================
        PartCatalogItem(
            id = "w110_piston_oem_k03",
            name = "ลูกสูบแท้เดิม 50.0mm (สลัก 13)",
            partCode = "13101-K03-H10",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "ขนาด 50.0 mm · สลัก 13 mm · STD",
            compatibleVariantIds = listOf("w110_2011_2018", "w110_2019_2020"),
            crossCompatibleModels = listOf("Wave 110i (11–20)", "Super Cub (13–20)", "Dream 110i"),
            mechanicNote = "ใช้สลับข้ามปี 2021+ (K1M) ไม่ได้ เพราะรุ่นใหม่เป็นลูก 47mm ชักยาว"
        ),
        PartCatalogItem(
            id = "w110_piston_53_kaze",
            name = "ลูกสูบ Kaze 53mm หลบวาล์ว",
            partCode = "13001-1474 (KAZE-53)",
            brandOrType = "สเต็ปยอดนิยม / เทียบแต่ง",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.CROSS_MODEL,
            specDetail = "ขนาด 53.0 mm · สลัก 13 mm · หัวหลบวาล์ว",
            compatibleVariantIds = listOf("w110_2011_2018", "w110_2019_2020", "w125_2012_2017", "w125_2018_2022"),
            crossCompatibleModels = listOf("Wave 110i (11–20)", "Wave 125i ปลาวาฬ/LED", "Dream Super Cub"),
            mechanicNote = "ต้องคว้านปลอกเดิมเป็น 53mm และเช็คระยะหลบวาล์วเมื่อใส่แคมแต่ง",
            applyToConfig = { it.copy(boreMm = 53.0f, pistonType = PistonType.HI_COMP_CAST) }
        ),
        PartCatalogItem(
            id = "w110_piston_k1m_2021",
            name = "ลูกสูบแท้เดิม Smart Engine 47.0mm",
            partCode = "13101-K1M-T00",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "ขนาด 47.0 mm · สลัก 13 mm · ชัก 63.1 mm",
            compatibleVariantIds = listOf("w110_2021_2025"),
            crossCompatibleModels = listOf("Wave 110i (2021–25)", "Super Cub (2021–25)"),
            mechanicNote = "บล็อกชักยาวเฉพาะปี 2021+ ใช้เสื้อ/ลูก K03 ตัวเก่าไม่ได้"
        ),
        PartCatalogItem(
            id = "w110_piston_50_k2j_swap",
            name = "ลูกสูบ 50mm (ข้ามรุ่นจาก Wave 125i K2J)",
            partCode = "13101-K2J-T00",
            brandOrType = "Honda OEM ข้ามรุ่น",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.CROSS_MODEL,
            specDetail = "ขนาด 50.0 mm · สลัก 13 mm · ชัก 63.1 mm",
            compatibleVariantIds = listOf("w110_2021_2025", "w125_2023_2025"),
            crossCompatibleModels = listOf("Wave 125i (23–25)", "Wave 110i (21–25) คว้านปลอก"),
            mechanicNote = "สเต็ปอัพ 124cc ยอดนิยมสำหรับ Wave 110i ปี 2021+ ช่วงชัก 63.1mm ตรงกันเป๊ะ!",
            applyToConfig = { it.copy(boreMm = 50.0f, pistonType = PistonType.STOCK_CAST) }
        ),
        PartCatalogItem(
            id = "w110_injector_6j",
            name = "หัวฉีดแต่ง 6 รู J / 125–150cc",
            partCode = "16450-KVB-S51 / 6J-140",
            brandOrType = "Keihin OEM / เทียบซิ่ง",
            category = PartCategory.FUEL_ECU,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "อัตราจ่าย ~140 cc/min · ปลั๊กเล็ก 6 รู",
            compatibleVariantIds = listOf("w110_2011_2018", "w110_2019_2020", "w110_2021_2025", "w125_2012_2017", "w125_2018_2022"),
            crossCompatibleModels = listOf("Wave 110i (ทุกปี)", "Wave 125i (12–22)", "Click 110i"),
            mechanicNote = "เหมาะกับสเต็ปลูก 53mm หรือไล่น้ำมัน E20 ควรรีแมพน้ำมันให้พอดี",
            applyToConfig = { it.copy(injectorCc = 140f) }
        ),
        PartCatalogItem(
            id = "w110_cam_s1",
            name = "แคมชาร์ฟสเต็ปสตรีท (S1)",
            partCode = "14100-K03-RACE1",
            brandOrType = "Aftermarket CNC",
            category = PartCategory.CAM_SPRING,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "ระยะยก 6.6 mm · 232° · ไม่ต้องหลบวาล์วลึก",
            compatibleVariantIds = listOf("w110_2011_2018", "w110_2019_2020"),
            crossCompatibleModels = listOf("Wave 110i (11–20)", "Super Cub (13–20)"),
            mechanicNote = "ตั้งระยะห่างวาล์ว ไอดี 0.08 / ไอเสีย 0.12 mm ไม่เหมาะกับปี 2021+ (K1M)",
            applyToConfig = { it.copy(camProfile = CamProfile.STREET) }
        ),

        // ================= WAVE 125i =================
        PartCatalogItem(
            id = "w125_piston_oem_kyz",
            name = "ลูกสูบแท้เดิม 52.4mm ปลาวาฬ/LED",
            partCode = "13101-KYZ-900",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "ขนาด 52.4 mm · สลัก 13 mm · 2 วาล์ว",
            compatibleVariantIds = listOf("w125_2012_2017", "w125_2018_2022"),
            crossCompatibleModels = listOf("Wave 125i ปลาวาฬ (12–17)", "Wave 125i LED (18–22)", "MSX 125"),
            mechanicNote = "ใช้ร่วมกับ MSX 125 / Grom รุ่นเก่าได้ ห้ามนำไปใส่ปี 2023+ (K2J)"
        ),
        PartCatalogItem(
            id = "w125_cyl_56_kit",
            name = "ชุดเสื้อสูบ+ลูกฟอร์จ 56mm (สลัก 13)",
            partCode = "CYL-K73-56FG",
            brandOrType = "Racing Kit",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "ขนาด 56.0 mm · ฟอร์จแบน · ปลอกสูบ 61mm",
            compatibleVariantIds = listOf("w125_2012_2017", "w125_2018_2022"),
            crossCompatibleModels = listOf("Wave 125i ปลาวาฬ", "Wave 125i LED", "MSX 125 (แปลงปลั๊ก)"),
            mechanicNote = "บางรุ่นปลอก 61mm ลงแคร้งเดิมได้พอดี หรือคว้านเปิดแคร้งเผื่อ 0.1mm",
            applyToConfig = { it.copy(boreMm = 56.0f, pistonType = PistonType.FORGED_FLAT) }
        ),
        PartCatalogItem(
            id = "w125_crank_k73_s3",
            name = "ข้อเหวี่ยงแต่งชัก 3mm + ก้านฟอร์จ",
            partCode = "CRK-K73-S3F",
            brandOrType = "Racing Forged",
            category = PartCategory.CRANK_ROD,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "ชักรวม 60.9 mm (+3) · ก้านฟอร์จ +3mm",
            compatibleVariantIds = listOf("w125_2012_2017", "w125_2018_2022"),
            crossCompatibleModels = listOf("Wave 125i (12–22)", "MSX 125"),
            mechanicNote = "แนะนำรองประเก็นตีนเสื้อ 1.0–1.5mm เพื่อคุมระยะหลบวาล์วและกำลังอัด",
            applyToConfig = { it.copy(addedStrokeMm = 3.0f, rodType = RodType.FORGED_LONG_3, headSpacerMm = 1.0f) }
        ),
        PartCatalogItem(
            id = "w125_tb_28",
            name = "เรือนลิ้นเร่งแต่ง 28mm (คอเดิม/คอโต)",
            partCode = "TB-KYZ-28MM",
            brandOrType = "Keihin Style / CNC",
            category = PartCategory.FUEL_ECU,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "ปากลิ้น 28 mm · เซนเซอร์ TPS ตรงรุ่น",
            compatibleVariantIds = listOf("w125_2012_2017", "w125_2018_2022", "w125_2023_2025"),
            crossCompatibleModels = listOf("Wave 125i (12–22)", "MSX 125", "PCX 160 (ปากเดิม)"),
            mechanicNote = "ควรใส่คู่กับหัวฉีด 160–180cc และรีแมพกล่อง",
            applyToConfig = { it.copy(throttleBodyMm = 28.0f) }
        ),
        PartCatalogItem(
            id = "w125_piston_oem_k2j",
            name = "ลูกสูบแท้เดิม Wave 125i (2023+ K2J)",
            partCode = "13101-K2J-T00",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "ขนาด 50.0 mm · สลัก 13 mm · ชัก 63.1 mm",
            compatibleVariantIds = listOf("w125_2023_2025"),
            crossCompatibleModels = listOf("Wave 125i (2023–25)", "Giorno+ / Lead 125 (เช็คหลบวาล์ว)"),
            mechanicNote = "⚠️ ไม่เหมือนรุ่นปลาวาฬ K73 ที่เป็น 52.4×57.9mm ห้ามสั่งผิดปี!"
        ),

        // ================= PCX 150 (2014–2020) =================
        PartCatalogItem(
            id = "pcx150_piston_oem_k36",
            name = "ลูกสูบแท้เดิม PCX 150 (57.3mm)",
            partCode = "13101-K36-T00",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "ขนาด 57.3 mm · สลัก 14 mm · 2 วาล์ว",
            compatibleVariantIds = listOf("pcx150_2014_2017", "pcx150_2018_2020"),
            crossCompatibleModels = listOf("PCX 150 (14–20)", "Click 150i (K59)", "ADV 150"),
            mechanicNote = "⚠️ ใส่ข้ามกับ PCX 160 (K1Z) ไม่ได้ เพราะ 160 เป็นลูก 60mm แบบ 4 วาล์ว"
        ),
        PartCatalogItem(
            id = "pcx150_belt_k36",
            name = "สายพานแท้ PCX 150 โฉม LED (2014–17)",
            partCode = "23100-K36-J01",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.DRIVE_EXHAUST,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "สายพาน V-Belt ความยาวเฉพาะโฉม K36",
            compatibleVariantIds = listOf("pcx150_2014_2017"),
            crossCompatibleModels = listOf("PCX 150 (2014–17)", "Click 125/150i (เช็ครหัสสายพาน)"),
            mechanicNote = "⚠️ ความยาวต่างจาก PCX 150 ปี 2018–20 (K97) ห้ามใส่สลับปี"
        ),
        PartCatalogItem(
            id = "pcx150_belt_k97",
            name = "สายพานแท้ PCX 150 Digital (2018–20)",
            partCode = "23100-K97-T01",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.DRIVE_EXHAUST,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "สายพาน V-Belt ยาวขึ้นรับแคร้งใหม่ K97",
            compatibleVariantIds = listOf("pcx150_2018_2020"),
            crossCompatibleModels = listOf("PCX 150 (2018–20)", "ADV 150 (บางล็อตใช้ K97)"),
            mechanicNote = "หากแปลงชามแต่ง K97 สามารถไล่เม็ดปรับรอบปลายได้ชัดเจน"
        ),
        PartCatalogItem(
            id = "pcx150_inj_k97",
            name = "หัวฉีด PCX 150 / Click 150i (155cc)",
            partCode = "16450-K97-T01",
            brandOrType = "Keihin OEM",
            category = PartCategory.FUEL_ECU,
            fitmentType = FitmentType.CROSS_MODEL,
            specDetail = "อัตราจ่าย 155 cc/min · ปลั๊กทรง B",
            compatibleVariantIds = listOf("pcx150_2014_2017", "pcx150_2018_2020"),
            crossCompatibleModels = listOf("PCX 150 (14–20)", "Click 150i", "ADV 150", "CBR150 (เช็คปลั๊ก)"),
            mechanicNote = "ถ้าอัพลูกโต 59–61mm แนะนำขยับเป็นหัวฉีด 190–220cc แทน"
        ),
        PartCatalogItem(
            id = "pcx150_kit_60",
            name = "ชุดเสื้อ+ลูกฟอร์จ 60mm PCX 150 (2V)",
            partCode = "KIT-K97-60FG",
            brandOrType = "Racing Bore-Up Kit",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "ขนาด 60.0 mm · สลัก 14 mm · ~164 cc",
            compatibleVariantIds = listOf("pcx150_2014_2017", "pcx150_2018_2020"),
            crossCompatibleModels = listOf("PCX 150 (14–20)", "Click 150i", "ADV 150"),
            mechanicNote = "ควรคู่กับแคมทัวริ่ง หัวฉีด 180cc และรีแมพกล่องเพิ่มน้ำมัน",
            applyToConfig = { it.copy(boreMm = 60.0f, pistonType = PistonType.FORGED_FLAT, injectorCc = 180f) }
        ),

        // ================= PCX 160 / Click 160 (2021–2025) =================
        PartCatalogItem(
            id = "pcx160_piston_oem_k1z",
            name = "ลูกสูบแท้เดิม eSP+ 4V (60.0mm)",
            partCode = "13101-K1Z-T00",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "ขนาด 60.0 mm · สลัก 14 mm · หลบ 4 วาล์ว",
            compatibleVariantIds = listOf("pcx160_2021_2023", "pcx160_2024_2025"),
            crossCompatibleModels = listOf("PCX 160 (21–25)", "Click 160 (K2S)", "ADV 160 (K0W)"),
            mechanicNote = "⚠️ ห้ามนำไปใส่ PCX 150 (K36/K97) เพราะจำนวนวาล์วและเบ้าหัวลูกไม่ตรงกัน"
        ),
        PartCatalogItem(
            id = "pcx160_belt_k1z",
            name = "สายพานแท้ PCX 160 / ADV 160",
            partCode = "23100-K1Z-J01",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.DRIVE_EXHAUST,
            fitmentType = FitmentType.CROSS_MODEL,
            specDetail = "สายพาน Double-Cog eSP+ ทนแรงบิดสูง",
            compatibleVariantIds = listOf("pcx160_2021_2023", "pcx160_2024_2025"),
            crossCompatibleModels = listOf("PCX 160 (21–25)", "ADV 160", "Click 160 (เช็ครหัส K2S)"),
            mechanicNote = "เปลี่ยนทุก 24,000 กม. หรือเร็วขึ้นหากอัพลูก 63mm+"
        ),
        PartCatalogItem(
            id = "pcx160_kit_63",
            name = "ชุดเสื้อ+ลูกฟอร์จ 63mm eSP+ 4V",
            partCode = "KIT-K1Z-63FG",
            brandOrType = "Racing Bore-Up Kit",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "ขนาด 63.0 mm · สลัก 14 mm · ~173 cc",
            compatibleVariantIds = listOf("pcx160_2021_2023", "pcx160_2024_2025"),
            crossCompatibleModels = listOf("PCX 160 (21–25)", "Click 160", "ADV 160"),
            mechanicNote = "แนะนำหัวฉีด 240–260cc + กล่องแต่ง Standalone หรือรีแมพ + หม้อน้ำแต่ง",
            applyToConfig = { it.copy(boreMm = 63.0f, pistonType = PistonType.FORGED_DOME, injectorCc = 240f, throttleBodyMm = 32f) }
        ),
        PartCatalogItem(
            id = "pcx160_tb_32",
            name = "เรือนลิ้นเร่งแต่ง 32mm (K1Z eSP+)",
            partCode = "TB-K1Z-32CNC",
            brandOrType = "CNC Performance",
            category = PartCategory.FUEL_ECU,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "ปาก 32 mm · รูยึดคอหรีด K1Z ตรงรุ่น",
            compatibleVariantIds = listOf("pcx160_2021_2023", "pcx160_2024_2025"),
            crossCompatibleModels = listOf("PCX 160 (21–25)", "Click 160", "ADV 160"),
            mechanicNote = "ควรใส่กับสเต็ปลูก 62–66mm เพื่อไม่ให้รอบต้นวอด",
            applyToConfig = { it.copy(throttleBodyMm = 32.0f) }
        ),
        PartCatalogItem(
            id = "pcx160_inj_240",
            name = "หัวฉีดแต่ง 240cc / E85 (eSP+)",
            partCode = "INJ-K1Z-240E85",
            brandOrType = "10-Hole Racing",
            category = PartCategory.FUEL_ECU,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "อัตราจ่าย 240 cc/min · รองรับ E85",
            compatibleVariantIds = listOf("pcx160_2021_2023", "pcx160_2024_2025", "pcx150_2018_2020"),
            crossCompatibleModels = listOf("PCX 160", "Click 160", "ADV 160", "PCX 150 K97"),
            mechanicNote = "ต้องจูน AFR ใหม่ทุกครั้งหลังเปลี่ยนหัวฉีดโต",
            applyToConfig = { it.copy(injectorCc = 240f, fuelType = FuelType.E85) }
        ),

        // ================= AEROX / NMAX 155 =================
        PartCatalogItem(
            id = "aerox_piston_b65",
            name = "ลูกสูบแท้เดิม Aerox Gen 1 (10.5:1)",
            partCode = "B65-E1631-00",
            brandOrType = "Yamaha แท้ศูนย์",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "ขนาด 58.0 mm · สลัก 14 mm · หัวแบน",
            compatibleVariantIds = listOf("aerox_2017_2020"),
            crossCompatibleModels = listOf("Aerox 155 (17–20)", "NMAX 155 (16–19)", "Lexi 125 (แปลง)"),
            mechanicNote = "หัวลูกเตี้ยกว่าโฉม 2021+ (BBP) สามารถเอาลูก BBP มาใส่เพิ่มกำลังอัดได้"
        ),
        PartCatalogItem(
            id = "aerox_piston_bbp",
            name = "ลูกสูบแท้เดิม Aerox/NMAX Connected (11.6:1)",
            partCode = "B6H-E1631-00",
            brandOrType = "Yamaha แท้ศูนย์",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.CROSS_MODEL,
            specDetail = "ขนาด 58.0 mm · สลัก 14 mm · กำลังอัด 11.6:1",
            compatibleVariantIds = listOf("aerox_2021_2025", "aerox_2017_2020"),
            crossCompatibleModels = listOf("Aerox 155 (17–25)", "NMAX 155 (20–25)", "WR155R / R15 V3"),
            mechanicNote = "ลูกตระกูล 155 VVA แชร์ขนาดสลัก 14mm กับ R15 V3/MT-15 ได้ (เช็คระยะหลบวาล์ว)",
            applyToConfig = { it.copy(pistonType = PistonType.HI_COMP_CAST) }
        ),
        PartCatalogItem(
            id = "aerox_kit_63",
            name = "ชุดเสื้อเซรามิก+ลูกฟอร์จ 63mm VVA",
            partCode = "KIT-B6H-63CER",
            brandOrType = "Ceramic Racing Kit",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "ขนาด 63.0 mm · ~183 cc · หลบวาล์ว 4V",
            compatibleVariantIds = listOf("aerox_2017_2020", "aerox_2021_2025"),
            crossCompatibleModels = listOf("Aerox 155 (17–25)", "NMAX 155", "R15 V3 / XSR 155"),
            mechanicNote = "แนะนำหม้อน้ำอลูมิเนียมใหญ่และหัวฉีด 220–240cc",
            applyToConfig = { it.copy(boreMm = 63.0f, pistonType = PistonType.FORGED_FLAT, injectorCc = 220f, coolingType = CoolingType.BIG_RADIATOR) }
        ),
        PartCatalogItem(
            id = "aerox_belt_b6h",
            name = "สายพานแท้ Aerox / NMAX 155 VVA",
            partCode = "B6H-E7641-00",
            brandOrType = "Yamaha แท้ศูนย์",
            category = PartCategory.DRIVE_EXHAUST,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "สายพาน V-Belt B6H/B65 ตรงรุ่น",
            compatibleVariantIds = listOf("aerox_2017_2020", "aerox_2021_2025"),
            crossCompatibleModels = listOf("Aerox 155 (17–25)", "NMAX 155 (20–25)"),
            mechanicNote = "รุ่น 2020+ (B6H) แนะนำเช็คความกว้างสายพานก่อนขูดชามใหม่"
        ),

        // ================= CBR150R =================
        PartCatalogItem(
            id = "cbr_piston_kpp",
            name = "ลูกสูบแท้ CBR150R โฉมลูกโต (63.5mm)",
            partCode = "13101-KPP-T00",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "ขนาด 63.5 mm · สลัก 15 mm · ชัก 47.2 mm",
            compatibleVariantIds = listOf("cbr150_2010_2015"),
            crossCompatibleModels = listOf("CBR150R (10–15)", "CBR150 คาร์บู (KPP รุ่นเก่า)"),
            mechanicNote = "⚠️ สลัก 15mm! ไม่สามารถใส่สลับกับรุ่นปี 2016+ (K45/K56) ที่เป็นสลัก 14mm ได้"
        ),
        PartCatalogItem(
            id = "cbr_piston_k56",
            name = "ลูกสูบแท้ CBR150R 2016+ (57.3mm)",
            partCode = "13101-K56-N00",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.CROSS_MODEL,
            specDetail = "ขนาด 57.3 mm · สลัก 14 mm · ชัก 57.8 mm",
            compatibleVariantIds = listOf("cbr150_2016_2025"),
            crossCompatibleModels = listOf("CBR150R (16–25)", "CB150R", "Supra GTR150 / Winner"),
            mechanicNote = "พื้นฐาน K56 แชร์อะไหล่กับกลุ่ม CB150R / Winner X ได้หลายชิ้น"
        ),
        PartCatalogItem(
            id = "cbr_spring_ti",
            name = "สปริงวาล์วคู่ + รีเทนเนอร์ไทเทเนียม DOHC",
            partCode = "VSP-K56-TI4V",
            brandOrType = "Track Spec",
            category = PartCategory.CAM_SPRING,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "กันวาล์วลอยได้ถึง ~14,000 RPM · 4 วาล์ว",
            compatibleVariantIds = listOf("cbr150_2010_2015", "cbr150_2016_2025"),
            crossCompatibleModels = listOf("CBR150R (ทุกปี)", "CB150R", "Sonic แปลงฝา CBR"),
            mechanicNote = "จำเป็นมากหากปลดรอบกล่องแต่งเกิน 12,000 RPM",
            applyToConfig = { it.copy(valveSpringType = ValveSpringType.TITANIUM_DUAL) }
        ),

        // ================= FORZA 350 =================
        PartCatalogItem(
            id = "forza_piston_k1b",
            name = "ลูกสูบแท้เดิม Forza 350 (77.0mm)",
            partCode = "13101-K1B-T00",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.DIRECT_FIT,
            specDetail = "ขนาด 77.0 mm · สลัก 16 mm · eSP+ 4V",
            compatibleVariantIds = listOf("forza350_2020_2022", "forza350_2023_2025"),
            crossCompatibleModels = listOf("Forza 350 (20–25)", "ADV 350 (K2K)"),
            mechanicNote = "ทั้งปี 2020–22 และ 2023–25 ใช้ชุดลูกสูบและเสื้อสูบรหัส K1B เหมือนกัน"
        ),
        PartCatalogItem(
            id = "forza_belt_k1b",
            name = "สายพานแท้ Forza 350 / ADV 350",
            partCode = "23100-K1B-T01",
            brandOrType = "Honda แท้เบิกศูนย์",
            category = PartCategory.DRIVE_EXHAUST,
            fitmentType = FitmentType.CROSS_MODEL,
            specDetail = "สายพาน Double-Cog ทนแรงบิด 330cc",
            compatibleVariantIds = listOf("forza350_2020_2022", "forza350_2023_2025"),
            crossCompatibleModels = listOf("Forza 350 (20–25)", "ADV 350"),
            mechanicNote = "แนะนำเช็คความสึกหรอทุก 18,000–24,000 กม. โดยเฉพาะสายทัวริ่งความเร็วสูง"
        ),
        PartCatalogItem(
            id = "forza_exhaust_full",
            name = "ท่อฟูลไทเทเนียม Forza 350 (คอโต)",
            partCode = "EXH-K1B-TI-FULL",
            brandOrType = "Performance Full System",
            category = PartCategory.DRIVE_EXHAUST,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "คอสแตนเลส/ไทเทฯ รองรับ 330–400cc",
            compatibleVariantIds = listOf("forza350_2020_2022", "forza350_2023_2025"),
            crossCompatibleModels = listOf("Forza 350 (20–25)", "ADV 350 (แปลงขายึด)"),
            mechanicNote = "ใส่แล้วแนะนำรีแมพน้ำมันและอัพชามคลัตช์แต่งรับแรงบิดช่วงกลาง",
            applyToConfig = { it.copy(exhaustType = ExhaustType.TITANIUM_FULL) }
        ),
        PartCatalogItem(
            id = "forza_kit_81",
            name = "ชุดเสื้อ+ลูกฟอร์จ 81mm Forza 350",
            partCode = "KIT-K1B-81FG",
            brandOrType = "Big Bore Kit",
            category = PartCategory.PISTON_CYL,
            fitmentType = FitmentType.MINOR_MOD,
            specDetail = "ขนาด 81.0 mm · ~364 cc · สลัก 16 mm",
            compatibleVariantIds = listOf("forza350_2020_2022", "forza350_2023_2025"),
            crossCompatibleModels = listOf("Forza 350 (20–25)", "ADV 350"),
            mechanicNote = "ต้องเพิ่มหัวฉีด ~340cc, รีแมพกล่อง และชุดชามแต่งกันรอบอั้น",
            applyToConfig = { it.copy(boreMm = 81.0f, pistonType = PistonType.FORGED_FLAT, injectorCc = 340f) }
        )
    )

    fun partsForVariant(variantId: String): List<PartCatalogItem> =
        ALL_PARTS.filter { variantId in it.compatibleVariantIds }
}
