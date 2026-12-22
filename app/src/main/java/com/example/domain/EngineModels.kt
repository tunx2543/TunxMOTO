package com.example.domain

enum class PistonType(
    val label: String,
    val shortLabel: String,
    val domeCcOffset: Float,
    val maxSafeSpeedMs: Float,
    val strengthRating: Float,
    val description: String
) {
    STOCK_CAST(
        "ลูกเดิมโรงงาน (หล่อ)",
        "เดิมโรงงาน",
        0.0f,
        20.5f,
        1.0f,
        "ทรงเว้า/เดิมโรงงาน เน้นความทนทาน นุ่ม เงียบ ใช้งานทั่วไป"
    ),
    FLAT_TOP_OEM(
        "ลูกหัวเรียบทรงเดิม",
        "หัวเรียบ",
        0.45f,
        21.5f,
        1.12f,
        "หัวเรียบเนียนทรงเดิม เผาไหม้สะอาด เพิ่มกำลังอัดนิดๆ ขี่ลื่นและทนทาน"
    ),
    HI_COMP_CAST(
        "ลูกหัวนูนหล่อ (High Comp)",
        "หัวนูนหล่อ",
        1.8f,
        21.0f,
        1.05f,
        "เพิ่มกำลังอัดชัดเจน ตอบสนองคันเร่งไวขึ้น เหมาะกับสายสตรีท"
    ),
    FORGED_FLAT(
        "ลูกฟอร์จหัวเรียบ/แบน",
        "ฟอร์จเรียบ",
        0.65f,
        24.8f,
        1.46f,
        "ฟอร์จน้ำหนักเบา หัวเรียบ เหนียว ทนรอบสูงและความร้อนได้ดีมาก"
    ),
    FORGED_DOME(
        "ลูกฟอร์จหัวนูนแข่ง",
        "ฟอร์จนูน",
        2.4f,
        25.2f,
        1.52f,
        "กำลังอัดสูงพิเศษ เหมาะกับน้ำมัน E85 / ออกเทน 100+ และสนามแข่ง"
    )
}

enum class RodType(
    val label: String,
    val shortLabel: String,
    val addedLengthMm: Float,
    val maxSafePowerFactor: Float,
    val maxSafeRpmBonus: Int,
    val description: String
) {
    STOCK("ก้านเดิมโรงงาน", "เดิม", 0f, 1.45f, 0, "เหมาะกับลูกโตไม่มากและชักเดิม"),
    FORGED_STD("ก้านฟอร์จยาวเดิม", "ฟอร์จเดิม", 0f, 2.8f, 1400, "เหนียวขึ้นมาก รองรับแรงกระแทกสูง"),
    FORGED_LONG_3("ก้านฟอร์จ +3mm", "ฟอร์จ+3", 3f, 3.2f, 1700, "ลดแรงเสียดทานข้างกระบอกสูบสำหรับชักยืด"),
    FORGED_LONG_5("ก้านฟอร์จ +5mm", "ฟอร์จ+5", 5f, 3.5f, 1900, "องศาก้านสวยมากสำหรับชัก 5-9mm")
}

enum class PortingLevel(
    val label: String,
    val shortLabel: String,
    val veBonus: Float,
    val peakRpmShift: Int,
    val valveOverlapBonus: Float
) {
    STOCK("พอร์ตเดิม", "เดิม", 0.0f, 0, 0f),
    STREET_MATCH("เปิดพอร์ตสตรีท", "สตรีท", 0.045f, 350, 0.2f),
    RACE_CNC("ขัดพอร์ต CNC สนาม", "CNC สนาม", 0.095f, 800, 0.5f)
}

enum class ValveSpringType(
    val label: String,
    val shortLabel: String,
    val floatRpmLimitBonus: Int,
    val frictionLossPct: Float
) {
    STOCK("สปริงเดิม", "เดิม", 0, 0.0f),
    STIFF("สปริงวาล์วแต่ง", "แข็งแต่ง", 1800, 0.008f),
    TITANIUM_DUAL("สปริงคู่ + รีเทนเนอร์ไทเทเนียม", "ไทเทเนียม", 3200, 0.012f)
}

enum class CamProfile(
    val label: String,
    val shortLabel: String,
    val liftMm: Float,
    val durationDeg: Int,
    val veBonus: Float,
    val lowEndFactor: Float,
    val peakRpmShift: Int,
    val description: String
) {
    STOCK("แคมเดิม (S0)", "S0 เดิม", 5.8f, 212, 0.0f, 1.0f, 0, "กำลังมาดีรอบต้น-กลาง ประหยัดน้ำมัน"),
    STREET("แคมสตรีท (S1)", "S1 สตรีท", 6.6f, 232, 0.055f, 0.96f, 550, "ขี่สนุกในเมือง ดึงกลางถึงปลาย"),
    TOURING("แคมทัวริ่ง (S2)", "S2 ทัวริ่ง", 7.3f, 248, 0.095f, 0.91f, 1050, "ไหลปลายดีขึ้น เหมาะกับลูกโต+ชัก"),
    RACE("แคมสนาม (S3)", "S3 สนาม", 8.2f, 268, 0.145f, 0.81f, 1750, "รอบสูงแรงมาก ต้นจะรอรอบเล็กน้อย"),
    DRAG("แคมดราก (S4)", "S4 ดราก", 9.0f, 286, 0.185f, 0.70f, 2400, "จัดสุดช่วงปลาย ต้องมีวาล์วโต+สปริงแข็ง")
}

enum class FuelType(
    val label: String,
    val shortLabel: String,
    val octane: Int,
    val stoichAfr: Float,
    val fuelDemandMultiplier: Float,
    val powerMultiplier: Float,
    val coolingBonus: Float
) {
    GAS_91("แก๊สโซฮอล์ 91", "91", 91, 14.3f, 1.02f, 0.985f, 0.0f),
    GAS_95("แก๊สโซฮอล์ 95", "95", 95, 14.2f, 1.04f, 1.0f, 0.0f),
    E20("แก๊สโซฮอล์ E20", "E20", 98, 13.4f, 1.09f, 1.025f, 0.03f),
    E85("น้ำมัน E85", "E85", 105, 9.8f, 1.34f, 1.068f, 0.10f),
    RACE_100("ออกเทน 100+ เรซซิ่ง", "100+", 106, 13.8f, 1.06f, 1.055f, 0.06f)
}

enum class EcuType(
    val label: String,
    val shortLabel: String,
    val canTuneAfr: Boolean,
    val maxSupportedRpm: Int,
    val timingBonus: Float
) {
    STOCK("กล่องเดิม (ล็อกรอบ)", "เดิม", false, 0, 0.0f),
    REMAP("รีแมพกล่องเดิม", "รีแมพ", true, 1600, 0.04f),
    STANDALONE("กล่องแต่ง Standalone", "กล่องแต่ง", true, 4200, 0.075f)
}

enum class ExhaustType(
    val label: String,
    val shortLabel: String,
    val flowCapacityCc: Float,
    val veBonus: Float,
    val peakRpmShift: Int,
    val lowEndPenalty: Float
) {
    STOCK("ท่อเดิมโรงงาน", "เดิม", 160f, 0.0f, 0, 0.0f),
    MUFFLER_MOD("ท่อผ่าหมก / คอเลส", "ผ่าหมก", 215f, 0.04f, 350, 0.01f),
    OPEN_RACE("ท่อสูตรคอโตสนาม", "คอโต", 310f, 0.085f, 900, 0.045f),
    TITANIUM_FULL("ท่อไทเทเนียมฟูลซิสเต็ม", "ไทเทฯ", 420f, 0.115f, 1150, 0.055f)
}

enum class CoolingType(
    val label: String,
    val shortLabel: String,
    val thermalCapacityFactor: Float
) {
    STOCK("ระบายเดิมโรงงาน", "เดิม", 1.0f),
    OIL_COOLER("เพิ่มออยคูลเลอร์", "ออยคูลเลอร์", 1.32f),
    BIG_RADIATOR("หม้อน้ำ/ออยแต่งอลูมิเนียม", "แต่งใหญ่", 1.65f)
}

enum class ClutchType(
    val label: String,
    val shortLabel: String,
    val torqueCapacityMultiplier: Float
) {
    STOCK("คลัตช์เดิมโรงงาน", "เดิม", 1.35f),
    HEAVY_SPRING("สปริงคลัตช์แต่ง + ผ้าคาร์บอน", "สปริงแต่ง", 2.0f),
    RACING_MULTI("คลัตช์แข่ง/ชามแต่งเต็มชุด", "ชุดแข่ง", 3.1f)
}

data class ModelYearVariant(
    val id: String,
    val yearRange: String,
    val generationLabel: String,
    val chassisCode: String,
    val partPrefix: String,
    val coolingLabel: String,
    val isLiquidCooled: Boolean,
    val valvesCount: Int,
    val stockBoreMm: Float,
    val maxBoreMm: Float,
    val stockCaseMaxSleeveOdMm: Float,
    val maxSleeveOdWithBoreMm: Float,
    val stockStrokeMm: Float,
    val stockRodLengthMm: Float,
    val stockCompressionRatio: Float,
    val stockPeakHp: Float,
    val stockPeakHpRpm: Int,
    val stockRedlineRpm: Int,
    val stockIntakeValveMm: Float,
    val stockThrottleBodyMm: Float,
    val stockInjectorCc: Float,
    val pinDiameterMm: Int,
    val highlightNote: String
)

data class DrivetrainSpec(
    val isCvt: Boolean,
    val primaryRatio: Float,
    val gearRatios: List<Float>,
    val stockFrontSprocket: Int,
    val stockRearSprocket: Int,
    val tireCircumferenceM: Float,
    val baseCdA: Float
)

data class EnginePlatform(
    val id: String,
    val name: String,
    val brand: String,
    val coolingLabel: String,
    val isLiquidCooled: Boolean,
    val valvesCount: Int,
    val stockBoreMm: Float,
    val maxBoreMm: Float,
    val stockCaseMaxSleeveOdMm: Float,
    val maxSleeveOdWithBoreMm: Float,
    val stockStrokeMm: Float,
    val stockRodLengthMm: Float,
    val stockCompressionRatio: Float,
    val stockPeakHp: Float,
    val stockPeakHpRpm: Int,
    val stockRedlineRpm: Int,
    val stockIntakeValveMm: Float,
    val stockThrottleBodyMm: Float,
    val stockInjectorCc: Float,
    val bikeDryWeightKg: Float,
    val drivetrainLossPct: Float,
    val defaultFuel: FuelType,
    val baseFuelEconomyKmL: Float,
    val shortSummary: String,
    val yearLabel: String = "",
    val generationLabel: String = "",
    val partPrefix: String = "",
    val pinDiameterMm: Int = 13,
    val highlightNote: String = "",
    val modelYearId: String = "",
    val variants: List<ModelYearVariant> = emptyList(),
    val drivetrain: DrivetrainSpec = DrivetrainSpec(
        isCvt = false,
        primaryRatio = 3.35f,
        gearRatios = listOf(2.50f, 1.55f, 1.15f, 0.92f),
        stockFrontSprocket = 14,
        stockRearSprocket = 36,
        tireCircumferenceM = 1.78f,
        baseCdA = 0.44f
    )
) {
    val stockDisplacementCc: Float
        get() = (Math.PI * (stockBoreMm / 20.0) * (stockBoreMm / 20.0) * (stockStrokeMm / 10.0)).toFloat()

    fun applyVariant(variantId: String?): EnginePlatform {
        val v = variants.firstOrNull { it.id == variantId } ?: variants.lastOrNull() ?: return this
        return copy(
            coolingLabel = v.coolingLabel,
            isLiquidCooled = v.isLiquidCooled,
            valvesCount = v.valvesCount,
            stockBoreMm = v.stockBoreMm,
            maxBoreMm = v.maxBoreMm,
            stockCaseMaxSleeveOdMm = v.stockCaseMaxSleeveOdMm,
            maxSleeveOdWithBoreMm = v.maxSleeveOdWithBoreMm,
            stockStrokeMm = v.stockStrokeMm,
            stockRodLengthMm = v.stockRodLengthMm,
            stockCompressionRatio = v.stockCompressionRatio,
            stockPeakHp = v.stockPeakHp,
            stockPeakHpRpm = v.stockPeakHpRpm,
            stockRedlineRpm = v.stockRedlineRpm,
            stockIntakeValveMm = v.stockIntakeValveMm,
            stockThrottleBodyMm = v.stockThrottleBodyMm,
            stockInjectorCc = v.stockInjectorCc,
            yearLabel = v.yearRange,
            generationLabel = v.generationLabel,
            partPrefix = v.partPrefix,
            pinDiameterMm = v.pinDiameterMm,
            highlightNote = v.highlightNote,
            modelYearId = v.id
        )
    }
}

data class EngineConfig(
    val platformId: String = EnginePlatforms.WAVE_125.id,
    val modelYearId: String = EnginePlatforms.WAVE_125.variants.first().id,
    val boreMm: Float = EnginePlatforms.WAVE_125.stockBoreMm,
    val addedStrokeMm: Float = 0f,
    val pistonType: PistonType = PistonType.STOCK_CAST,
    val rodType: RodType = RodType.STOCK,
    val addedValveMm: Float = 0f,
    val portingLevel: PortingLevel = PortingLevel.STOCK,
    val valveSpringType: ValveSpringType = ValveSpringType.STOCK,
    val camProfile: CamProfile = CamProfile.STOCK,
    val throttleBodyMm: Float = EnginePlatforms.WAVE_125.stockThrottleBodyMm,
    val injectorCc: Float = EnginePlatforms.WAVE_125.stockInjectorCc,
    val fuelType: FuelType = FuelType.GAS_95,
    val ecuType: EcuType = EcuType.STOCK,
    val rpmLimiter: Int = EnginePlatforms.WAVE_125.stockRedlineRpm,
    val exhaustType: ExhaustType = ExhaustType.STOCK,
    val coolingType: CoolingType = CoolingType.STOCK,
    val clutchType: ClutchType = ClutchType.STOCK,
    val headSpacerMm: Float = 0f
)

enum class RiskSeverity(val label: String, val sortOrder: Int) {
    CRITICAL("วิกฤต", 0),
    WARNING("ควรระวัง", 1),
    INFO("แนะนำ", 2),
    SAFE("ปกติ", 3)
}

enum class RiskCategory(val label: String) {
    CLEARANCE("ระยะเคลียร์แรนซ์"),
    STRESS("ความแข็งแรงกลไก"),
    FUEL_AIR("น้ำมันและอากาศ"),
    THERMAL("ความร้อนและหล่อลื่น"),
    VALVETRAIN("ชุดวาล์วและแคม"),
    DRIVETRAIN("คลัตช์และไอเสีย")
}

data class AutoFixAction(
    val label: String,
    val apply: (EngineConfig) -> EngineConfig
)

data class RiskItem(
    val id: String,
    val title: String,
    val category: RiskCategory,
    val severity: RiskSeverity,
    val metricValue: String,
    val explanation: String,
    val recommendation: String,
    val autoFix: AutoFixAction? = null
)

data class DynoPoint(
    val rpm: Int,
    val tunedHp: Float,
    val tunedTorqueNm: Float,
    val stockHp: Float,
    val stockTorqueNm: Float,
    val estimatedAfr: Float,
    val pistonSpeedMs: Float,
    val engineTempC: Float
)

enum class AssemblyStatus(val label: String) {
    FIT("เข้ากันได้พอดี"),
    MOD_REQUIRED("ต้องแปลง/กลึงเพิ่ม"),
    CONFLICT("ติดขัด/เสี่ยงพัง!")
}

data class AssemblyStep(
    val stepIndex: Int,
    val partId: String,
    val title: String,
    val subtitle: String,
    val partSummary: String,
    val status: AssemblyStatus,
    val clearanceNote: String,
    val torqueSpec: String,
    val warningTip: String
)

data class SimulationResult(
    val platform: EnginePlatform,
    val config: EngineConfig,
    val stockDisplacementCc: Float,
    val displacementCc: Float,
    val totalStrokeMm: Float,
    val rodLengthMm: Float,
    val boreToStrokeRatio: Float,
    val rodToStrokeRatio: Float,
    val sleeveWallMm: Float,
    val staticCompressionRatio: Float,
    val dynamicCompressionRatio: Float,
    val pistonToValveClearanceMm: Float,
    val meanPistonSpeedMs: Float,
    val injectorDutyCyclePct: Float,
    val estimatedAfrWot: Float,
    val estimatedPeakTempC: Float,
    val stockPeakHp: Float,
    val peakHp: Float,
    val peakHpRpm: Int,
    val hpGainPct: Float,
    val stockPeakTorqueNm: Float,
    val peakTorqueNm: Float,
    val peakTorqueRpm: Int,
    val torqueGainPct: Float,
    val zeroToHundredSec: Float,
    val estimatedTopSpeedKmh: Float,
    val estimatedFuelEconomyKmL: Float,
    val safetyScore: Int,
    val durabilityScore: Int,
    val compatibilityRating: String,
    val risks: List<RiskItem>,
    val dynoCurve: List<DynoPoint>,
    val assemblySteps: List<AssemblyStep>,
    val dynoAlertMessage: String?,
    val dynoAlertRpm: Int?,
    val ecuImpact: EcuImpactAnalysis? = null
) {
    val criticalCount: Int get() = risks.count { it.severity == RiskSeverity.CRITICAL }
    val warningCount: Int get() = risks.count { it.severity == RiskSeverity.WARNING }
    val safeCount: Int get() = risks.count { it.severity == RiskSeverity.SAFE }
    val hasCriticalRisk: Boolean get() = criticalCount > 0
}

object EnginePlatforms {
    val WAVE_110 = EnginePlatform(
        id = "wave_110i",
        name = "Wave 110i",
        brand = "Honda",
        coolingLabel = "ระบายอากาศ",
        isLiquidCooled = false,
        valvesCount = 2,
        stockBoreMm = 50.0f,
        maxBoreMm = 58.0f,
        stockCaseMaxSleeveOdMm = 55.5f,
        maxSleeveOdWithBoreMm = 63.0f,
        stockStrokeMm = 55.6f,
        stockRodLengthMm = 94.0f,
        stockCompressionRatio = 9.3f,
        stockPeakHp = 8.9f,
        stockPeakHpRpm = 7500,
        stockRedlineRpm = 9000,
        stockIntakeValveMm = 23.0f,
        stockThrottleBodyMm = 24.0f,
        stockInjectorCc = 110f,
        bikeDryWeightKg = 98f,
        drivetrainLossPct = 0.14f,
        defaultFuel = FuelType.GAS_95,
        baseFuelEconomyKmL = 62f,
        shortSummary = "2 วาล์ว แยกปี 50×55.6 และ 47×63.1",
        drivetrain = DrivetrainSpec(
            isCvt = false,
            primaryRatio = 4.059f,
            gearRatios = listOf(2.615f, 1.555f, 1.136f, 0.916f),
            stockFrontSprocket = 14,
            stockRearSprocket = 37,
            tireCircumferenceM = 1.78f,
            baseCdA = 0.37f
        ),
        variants = listOf(
            ModelYearVariant(
                id = "w110_2011_2018",
                yearRange = "2011–2018",
                generationLabel = "Gen 1/2 (ไฟหน้าฮาโลเจน)",
                chassisCode = "JA14/JA16",
                partPrefix = "K03 / KWW",
                coolingLabel = "ระบายอากาศ",
                isLiquidCooled = false,
                valvesCount = 2,
                stockBoreMm = 50.0f,
                maxBoreMm = 58.0f,
                stockCaseMaxSleeveOdMm = 55.5f,
                maxSleeveOdWithBoreMm = 63.0f,
                stockStrokeMm = 55.6f,
                stockRodLengthMm = 94.0f,
                stockCompressionRatio = 9.3f,
                stockPeakHp = 8.9f,
                stockPeakHpRpm = 7500,
                stockRedlineRpm = 9000,
                stockIntakeValveMm = 23.0f,
                stockThrottleBodyMm = 24.0f,
                stockInjectorCc = 110f,
                pinDiameterMm = 13,
                highlightNote = "เสื้อสูบสลัก 13mm ใช้อะไหล่กลุ่ม K03/KWW ร่วมกันได้เยอะ"
            ),
            ModelYearVariant(
                id = "w110_2019_2020",
                yearRange = "2019–2020",
                generationLabel = "LED โฉมเก่า (เครื่องเดิม)",
                chassisCode = "JA26",
                partPrefix = "K58",
                coolingLabel = "ระบายอากาศ",
                isLiquidCooled = false,
                valvesCount = 2,
                stockBoreMm = 50.0f,
                maxBoreMm = 58.0f,
                stockCaseMaxSleeveOdMm = 55.5f,
                maxSleeveOdWithBoreMm = 63.0f,
                stockStrokeMm = 55.6f,
                stockRodLengthMm = 94.0f,
                stockCompressionRatio = 9.3f,
                stockPeakHp = 9.1f,
                stockPeakHpRpm = 7500,
                stockRedlineRpm = 9200,
                stockIntakeValveMm = 23.0f,
                stockThrottleBodyMm = 24.0f,
                stockInjectorCc = 115f,
                pinDiameterMm = 13,
                highlightNote = "พื้นฐานเครื่องเหมือนปี 2011–18 แต่ปลั๊กไฟและเรือนลิ้นบางรุ่นต่างกัน"
            ),
            ModelYearVariant(
                id = "w110_2021_2025",
                yearRange = "2021–2025",
                generationLabel = "Honda Smart Engine (ชักยาว)",
                chassisCode = "JA56/JA60",
                partPrefix = "K1M",
                coolingLabel = "ระบายอากาศ eSP-Base",
                isLiquidCooled = false,
                valvesCount = 2,
                stockBoreMm = 47.0f,
                maxBoreMm = 56.0f,
                stockCaseMaxSleeveOdMm = 53.5f,
                maxSleeveOdWithBoreMm = 61.5f,
                stockStrokeMm = 63.1f,
                stockRodLengthMm = 102.0f,
                stockCompressionRatio = 10.0f,
                stockPeakHp = 9.3f,
                stockPeakHpRpm = 7500,
                stockRedlineRpm = 9200,
                stockIntakeValveMm = 23.5f,
                stockThrottleBodyMm = 24.0f,
                stockInjectorCc = 115f,
                pinDiameterMm = 13,
                highlightNote = "เปลี่ยนบล็อกเครื่องใหม่! ลูกเล็ก 47mm ชักยาว 63.1mm ห้ามนำเสื้อ/ลูก K03 มาสลับตรงๆ"
            )
        )
    ).let { it.applyVariant(it.variants.first().id) }

    val WAVE_125 = EnginePlatform(
        id = "wave_125i",
        name = "Wave 125i",
        brand = "Honda",
        coolingLabel = "ระบายอากาศ",
        isLiquidCooled = false,
        valvesCount = 2,
        stockBoreMm = 52.4f,
        maxBoreMm = 66.0f,
        stockCaseMaxSleeveOdMm = 61.0f,
        maxSleeveOdWithBoreMm = 71.0f,
        stockStrokeMm = 57.9f,
        stockRodLengthMm = 100.0f,
        stockCompressionRatio = 9.3f,
        stockPeakHp = 9.5f,
        stockPeakHpRpm = 7500,
        stockRedlineRpm = 9200,
        stockIntakeValveMm = 24.5f,
        stockThrottleBodyMm = 24.0f,
        stockInjectorCc = 125f,
        bikeDryWeightKg = 107f,
        drivetrainLossPct = 0.14f,
        defaultFuel = FuelType.GAS_95,
        baseFuelEconomyKmL = 58f,
        shortSummary = "2 วาล์ว ปลาวาฬ / LED / ชักยาว 2023+",
        drivetrain = DrivetrainSpec(
            isCvt = false,
            primaryRatio = 3.350f,
            gearRatios = listOf(2.500f, 1.550f, 1.150f, 0.923f),
            stockFrontSprocket = 14,
            stockRearSprocket = 36,
            tireCircumferenceM = 1.79f,
            baseCdA = 0.38f
        ),
        variants = listOf(
            ModelYearVariant(
                id = "w125_2012_2017",
                yearRange = "2012–2017",
                generationLabel = "ปลาวาฬ (บังลมใหญ่)",
                chassisCode = "JA12",
                partPrefix = "KYZ / K73",
                coolingLabel = "ระบายอากาศ",
                isLiquidCooled = false,
                valvesCount = 2,
                stockBoreMm = 52.4f,
                maxBoreMm = 66.0f,
                stockCaseMaxSleeveOdMm = 61.0f,
                maxSleeveOdWithBoreMm = 71.0f,
                stockStrokeMm = 57.9f,
                stockRodLengthMm = 100.0f,
                stockCompressionRatio = 9.3f,
                stockPeakHp = 9.5f,
                stockPeakHpRpm = 7500,
                stockRedlineRpm = 9200,
                stockIntakeValveMm = 24.5f,
                stockThrottleBodyMm = 24.0f,
                stockInjectorCc = 125f,
                pinDiameterMm = 13,
                highlightNote = "บล็อกยอดฮิต ของแต่งตลาดเพียบ รองรับ 53–66mm"
            ),
            ModelYearVariant(
                id = "w125_2018_2022",
                yearRange = "2018–2022",
                generationLabel = "LED (ไมล์ดิจิทัล)",
                chassisCode = "JA21",
                partPrefix = "K73-T60",
                coolingLabel = "ระบายอากาศ",
                isLiquidCooled = false,
                valvesCount = 2,
                stockBoreMm = 52.4f,
                maxBoreMm = 66.0f,
                stockCaseMaxSleeveOdMm = 61.0f,
                maxSleeveOdWithBoreMm = 71.0f,
                stockStrokeMm = 57.9f,
                stockRodLengthMm = 100.0f,
                stockCompressionRatio = 9.3f,
                stockPeakHp = 9.6f,
                stockPeakHpRpm = 7500,
                stockRedlineRpm = 9400,
                stockIntakeValveMm = 24.5f,
                stockThrottleBodyMm = 24.0f,
                stockInjectorCc = 125f,
                pinDiameterMm = 13,
                highlightNote = "ใช้เสื้อ/ลูก/แคมร่วมกับปลาวาฬได้เกือบหมด ต่างที่ระบบไฟและปลั๊กกล่อง ECU"
            ),
            ModelYearVariant(
                id = "w125_2023_2025",
                yearRange = "2023–2025",
                generationLabel = "Smart Engine (ชักยาว 63.1)",
                chassisCode = "JA58",
                partPrefix = "K2J",
                coolingLabel = "ระบายอากาศ Smart",
                isLiquidCooled = false,
                valvesCount = 2,
                stockBoreMm = 50.0f,
                maxBoreMm = 60.0f,
                stockCaseMaxSleeveOdMm = 57.0f,
                maxSleeveOdWithBoreMm = 65.0f,
                stockStrokeMm = 63.1f,
                stockRodLengthMm = 103.0f,
                stockCompressionRatio = 10.0f,
                stockPeakHp = 9.8f,
                stockPeakHpRpm = 7500,
                stockRedlineRpm = 9400,
                stockIntakeValveMm = 25.0f,
                stockThrottleBodyMm = 24.0f,
                stockInjectorCc = 130f,
                pinDiameterMm = 13,
                highlightNote = "เครื่องบล็อกใหม่ชัก 63.1mm แบบมี Piston Oil Jet! อะไหล่ภายในไม่ตรงกับปลาวาฬ K73"
            )
        )
    ).let { it.applyVariant(it.variants.first().id) }

    val PCX_150 = EnginePlatform(
        id = "pcx_150",
        name = "PCX 150",
        brand = "Honda",
        coolingLabel = "หม้อน้ำ eSP 2V",
        isLiquidCooled = true,
        valvesCount = 2,
        stockBoreMm = 57.3f,
        maxBoreMm = 65.0f,
        stockCaseMaxSleeveOdMm = 63.0f,
        maxSleeveOdWithBoreMm = 69.5f,
        stockStrokeMm = 57.9f,
        stockRodLengthMm = 100.5f,
        stockCompressionRatio = 10.6f,
        stockPeakHp = 13.5f,
        stockPeakHpRpm = 8500,
        stockRedlineRpm = 9600,
        stockIntakeValveMm = 28.0f,
        stockThrottleBodyMm = 26.0f,
        stockInjectorCc = 150f,
        bikeDryWeightKg = 130f,
        drivetrainLossPct = 0.19f,
        defaultFuel = FuelType.GAS_95,
        baseFuelEconomyKmL = 46f,
        shortSummary = "2 วาล์ว 149cc (2014–2020 · K36/K97)",
        drivetrain = DrivetrainSpec(
            isCvt = true,
            primaryRatio = 1.0f,
            gearRatios = listOf(10.6f), // Final reduction ratio for CVT
            stockFrontSprocket = 15,
            stockRearSprocket = 45,
            tireCircumferenceM = 1.69f,
            baseCdA = 0.42f
        ),
        variants = listOf(
            ModelYearVariant(
                id = "pcx150_2014_2017",
                yearRange = "2014–2017",
                generationLabel = "โฉม LED (K36)",
                chassisCode = "KF18",
                partPrefix = "K35 / K36",
                coolingLabel = "หม้อน้ำ eSP 2V",
                isLiquidCooled = true,
                valvesCount = 2,
                stockBoreMm = 57.3f,
                maxBoreMm = 65.0f,
                stockCaseMaxSleeveOdMm = 63.0f,
                maxSleeveOdWithBoreMm = 69.5f,
                stockStrokeMm = 57.9f,
                stockRodLengthMm = 100.5f,
                stockCompressionRatio = 10.6f,
                stockPeakHp = 13.5f,
                stockPeakHpRpm = 8500,
                stockRedlineRpm = 9500,
                stockIntakeValveMm = 28.0f,
                stockThrottleBodyMm = 26.0f,
                stockInjectorCc = 150f,
                pinDiameterMm = 14,
                highlightNote = "eSP 2 วาล์ว สลัก 14mm ใช้ชุดบนร่วมกับ Click 150i บางชิ้นได้"
            ),
            ModelYearVariant(
                id = "pcx150_2018_2020",
                yearRange = "2018–2020",
                generationLabel = "All New Digital (K97)",
                chassisCode = "KF30",
                partPrefix = "K97",
                coolingLabel = "หม้อน้ำ eSP 2V",
                isLiquidCooled = true,
                valvesCount = 2,
                stockBoreMm = 57.3f,
                maxBoreMm = 65.5f,
                stockCaseMaxSleeveOdMm = 63.5f,
                maxSleeveOdWithBoreMm = 70.0f,
                stockStrokeMm = 57.9f,
                stockRodLengthMm = 100.5f,
                stockCompressionRatio = 10.6f,
                stockPeakHp = 14.4f,
                stockPeakHpRpm = 8500,
                stockRedlineRpm = 9700,
                stockIntakeValveMm = 28.0f,
                stockThrottleBodyMm = 26.0f,
                stockInjectorCc = 155f,
                pinDiameterMm = 14,
                highlightNote = "ชามหน้าและสายพาน K97 ยาวกว่าปี 2014–17 (ใส่สลับกับ PCX 160 K1Z ไม่ได้!)"
            )
        )
    ).let { it.applyVariant(it.variants.last().id) }

    val PCX_160 = EnginePlatform(
        id = "pcx_160",
        name = "PCX 160 / Click 160",
        brand = "Honda",
        coolingLabel = "หม้อน้ำ eSP+ 4V",
        isLiquidCooled = true,
        valvesCount = 4,
        stockBoreMm = 60.0f,
        maxBoreMm = 68.0f,
        stockCaseMaxSleeveOdMm = 66.0f,
        maxSleeveOdWithBoreMm = 73.0f,
        stockStrokeMm = 55.5f,
        stockRodLengthMm = 98.0f,
        stockCompressionRatio = 12.0f,
        stockPeakHp = 15.8f,
        stockPeakHpRpm = 8500,
        stockRedlineRpm = 9800,
        stockIntakeValveMm = 22.0f,
        stockThrottleBodyMm = 28.0f,
        stockInjectorCc = 160f,
        bikeDryWeightKg = 132f,
        drivetrainLossPct = 0.19f,
        defaultFuel = FuelType.GAS_95,
        baseFuelEconomyKmL = 44f,
        shortSummary = "4 วาล์ว eSP+ 157cc (2021–2025 · K1Z)",
        drivetrain = DrivetrainSpec(
            isCvt = true,
            primaryRatio = 1.0f,
            gearRatios = listOf(10.1f),
            stockFrontSprocket = 16,
            stockRearSprocket = 44,
            tireCircumferenceM = 1.72f,
            baseCdA = 0.42f
        ),
        variants = listOf(
            ModelYearVariant(
                id = "pcx160_2021_2023",
                yearRange = "2021–2023",
                generationLabel = "eSP+ 4V (Gen 1 · K1Z)",
                chassisCode = "KF47",
                partPrefix = "K1Z",
                coolingLabel = "หม้อน้ำ eSP+ 4V",
                isLiquidCooled = true,
                valvesCount = 4,
                stockBoreMm = 60.0f,
                maxBoreMm = 68.0f,
                stockCaseMaxSleeveOdMm = 66.0f,
                maxSleeveOdWithBoreMm = 73.0f,
                stockStrokeMm = 55.5f,
                stockRodLengthMm = 98.0f,
                stockCompressionRatio = 12.0f,
                stockPeakHp = 15.8f,
                stockPeakHpRpm = 8500,
                stockRedlineRpm = 9800,
                stockIntakeValveMm = 22.0f,
                stockThrottleBodyMm = 28.0f,
                stockInjectorCc = 160f,
                pinDiameterMm = 14,
                highlightNote = "บล็อก 4 วาล์ว eSP+ ใช้อะไหล่กลุ่ม Click 160 / ADV 160 ร่วมกันได้หลายรายการ"
            ),
            ModelYearVariant(
                id = "pcx160_2024_2025",
                yearRange = "2024–2025",
                generationLabel = "RoadSync / MY2025",
                chassisCode = "KF47-R",
                partPrefix = "K1Z-J01",
                coolingLabel = "หม้อน้ำ eSP+ 4V",
                isLiquidCooled = true,
                valvesCount = 4,
                stockBoreMm = 60.0f,
                maxBoreMm = 68.0f,
                stockCaseMaxSleeveOdMm = 66.0f,
                maxSleeveOdWithBoreMm = 73.0f,
                stockStrokeMm = 55.5f,
                stockRodLengthMm = 98.0f,
                stockCompressionRatio = 12.0f,
                stockPeakHp = 15.8f,
                stockPeakHpRpm = 8500,
                stockRedlineRpm = 9900,
                stockIntakeValveMm = 22.0f,
                stockThrottleBodyMm = 28.0f,
                stockInjectorCc = 160f,
                pinDiameterMm = 14,
                highlightNote = "เครื่องยนต์ชุดหลักเหมือนปี 2021–23 แต่ชุดจอ TFT และแมปกล่อง ECU เปลี่ยนใหม่"
            )
        )
    ).let { it.applyVariant(it.variants.first().id) }

    val AEROX_155 = EnginePlatform(
        id = "aerox_155",
        name = "Aerox / NMAX 155",
        brand = "Yamaha",
        coolingLabel = "หม้อน้ำ VVA",
        isLiquidCooled = true,
        valvesCount = 4,
        stockBoreMm = 58.0f,
        maxBoreMm = 66.0f,
        stockCaseMaxSleeveOdMm = 64.0f,
        maxSleeveOdWithBoreMm = 71.0f,
        stockStrokeMm = 58.7f,
        stockRodLengthMm = 102.0f,
        stockCompressionRatio = 11.6f,
        stockPeakHp = 15.1f,
        stockPeakHpRpm = 8000,
        stockRedlineRpm = 9600,
        stockIntakeValveMm = 20.5f,
        stockThrottleBodyMm = 28.0f,
        stockInjectorCc = 155f,
        bikeDryWeightKg = 124f,
        drivetrainLossPct = 0.19f,
        defaultFuel = FuelType.GAS_95,
        baseFuelEconomyKmL = 42f,
        shortSummary = "4 วาล์ว VVA (B65 / BBP)",
        drivetrain = DrivetrainSpec(
            isCvt = true,
            primaryRatio = 1.0f,
            gearRatios = listOf(10.0f),
            stockFrontSprocket = 15,
            stockRearSprocket = 43,
            tireCircumferenceM = 1.74f,
            baseCdA = 0.40f
        ),
        variants = listOf(
            ModelYearVariant(
                id = "aerox_2017_2020",
                yearRange = "2017–2020",
                generationLabel = "Gen 1 VVA (B65)",
                chassisCode = "B65/SG3",
                partPrefix = "B65",
                coolingLabel = "หม้อน้ำ VVA 4V",
                isLiquidCooled = true,
                valvesCount = 4,
                stockBoreMm = 58.0f,
                maxBoreMm = 66.0f,
                stockCaseMaxSleeveOdMm = 64.0f,
                maxSleeveOdWithBoreMm = 71.0f,
                stockStrokeMm = 58.7f,
                stockRodLengthMm = 102.0f,
                stockCompressionRatio = 10.5f,
                stockPeakHp = 15.0f,
                stockPeakHpRpm = 8000,
                stockRedlineRpm = 9500,
                stockIntakeValveMm = 20.5f,
                stockThrottleBodyMm = 28.0f,
                stockInjectorCc = 155f,
                pinDiameterMm = 14,
                highlightNote = "กำลังอัด 10.5:1 เสื้อ DiASil ใส่ชุด 63mm ยอดฮิต"
            ),
            ModelYearVariant(
                id = "aerox_2021_2025",
                yearRange = "2021–2025",
                generationLabel = "All New / Connected (BBP)",
                chassisCode = "BBP/B6H",
                partPrefix = "BBP / B6H",
                coolingLabel = "หม้อน้ำ VVA 4V",
                isLiquidCooled = true,
                valvesCount = 4,
                stockBoreMm = 58.0f,
                maxBoreMm = 66.0f,
                stockCaseMaxSleeveOdMm = 64.0f,
                maxSleeveOdWithBoreMm = 71.0f,
                stockStrokeMm = 58.7f,
                stockRodLengthMm = 102.0f,
                stockCompressionRatio = 11.6f,
                stockPeakHp = 15.4f,
                stockPeakHpRpm = 8000,
                stockRedlineRpm = 9700,
                stockIntakeValveMm = 20.5f,
                stockThrottleBodyMm = 28.0f,
                stockInjectorCc = 160f,
                pinDiameterMm = 14,
                highlightNote = "อัพหัวลูกสูบเพิ่มกำลังอัดเป็น 11.6:1 และฝาสูบ/กล่อง Y-Connect รุ่นใหม่"
            )
        )
    ).let { it.applyVariant(it.variants.last().id) }

    val CBR_150 = EnginePlatform(
        id = "cbr_150r",
        name = "Sonic / CBR150R",
        brand = "Honda",
        coolingLabel = "หม้อน้ำ DOHC",
        isLiquidCooled = true,
        valvesCount = 4,
        stockBoreMm = 57.3f,
        maxBoreMm = 67.0f,
        stockCaseMaxSleeveOdMm = 65.0f,
        maxSleeveOdWithBoreMm = 72.0f,
        stockStrokeMm = 57.8f,
        stockRodLengthMm = 103.5f,
        stockCompressionRatio = 11.3f,
        stockPeakHp = 16.9f,
        stockPeakHpRpm = 9000,
        stockRedlineRpm = 11200,
        stockIntakeValveMm = 22.0f,
        stockThrottleBodyMm = 30.0f,
        stockInjectorCc = 170f,
        bikeDryWeightKg = 135f,
        drivetrainLossPct = 0.15f,
        defaultFuel = FuelType.GAS_95,
        baseFuelEconomyKmL = 39f,
        shortSummary = "DOHC 4V (KPP ลูกโต / K45 ชักยาว)",
        drivetrain = DrivetrainSpec(
            isCvt = false,
            primaryRatio = 3.260f,
            gearRatios = listOf(3.083f, 1.941f, 1.500f, 1.227f, 1.041f, 0.923f),
            stockFrontSprocket = 15,
            stockRearSprocket = 45,
            tireCircumferenceM = 1.92f,
            baseCdA = 0.35f
        ),
        variants = listOf(
            ModelYearVariant(
                id = "cbr150_2010_2015",
                yearRange = "2010–2015",
                generationLabel = "โฉมหัวฉีดรุ่นแรก (KPP Oversquare)",
                chassisCode = "CS1/NC14",
                partPrefix = "KPP",
                coolingLabel = "หม้อน้ำ DOHC 4V",
                isLiquidCooled = true,
                valvesCount = 4,
                stockBoreMm = 63.5f,
                maxBoreMm = 68.0f,
                stockCaseMaxSleeveOdMm = 67.0f,
                maxSleeveOdWithBoreMm = 73.0f,
                stockStrokeMm = 47.2f,
                stockRodLengthMm = 96.5f,
                stockCompressionRatio = 11.0f,
                stockPeakHp = 17.6f,
                stockPeakHpRpm = 10500,
                stockRedlineRpm = 11800,
                stockIntakeValveMm = 24.0f,
                stockThrottleBodyMm = 30.0f,
                stockInjectorCc = 175f,
                pinDiameterMm = 15,
                highlightNote = "ลูกโตชักสั้น (63.5×47.2) รอบจัดมาก! สลัก 15mm ไม่ตรงกับรุ่น 2016+ (K45/K56)"
            ),
            ModelYearVariant(
                id = "cbr150_2016_2025",
                yearRange = "2016–2025",
                generationLabel = "DOHC Near-Square (K45/K56)",
                chassisCode = "NC51/KC9",
                partPrefix = "K45 / K56",
                coolingLabel = "หม้อน้ำ DOHC 4V",
                isLiquidCooled = true,
                valvesCount = 4,
                stockBoreMm = 57.3f,
                maxBoreMm = 67.0f,
                stockCaseMaxSleeveOdMm = 65.0f,
                maxSleeveOdWithBoreMm = 72.0f,
                stockStrokeMm = 57.8f,
                stockRodLengthMm = 103.5f,
                stockCompressionRatio = 11.3f,
                stockPeakHp = 16.9f,
                stockPeakHpRpm = 9000,
                stockRedlineRpm = 11200,
                stockIntakeValveMm = 22.0f,
                stockThrottleBodyMm = 30.0f,
                stockInjectorCc = 170f,
                pinDiameterMm = 14,
                highlightNote = "สลัก 14mm ใช้ชุดบนกลุ่ม K56 ร่วมกับ Winner/Supra GTR150 ได้หลายชิ้น"
            )
        )
    ).let { it.applyVariant(it.variants.last().id) }

    val FORZA_350 = EnginePlatform(
        id = "forza_350",
        name = "Forza 350",
        brand = "Honda",
        coolingLabel = "หม้อน้ำ eSP+ 4V",
        isLiquidCooled = true,
        valvesCount = 4,
        stockBoreMm = 77.0f,
        maxBoreMm = 84.0f,
        stockCaseMaxSleeveOdMm = 83.0f,
        maxSleeveOdWithBoreMm = 89.0f,
        stockStrokeMm = 70.7f,
        stockRodLengthMm = 122.0f,
        stockCompressionRatio = 10.5f,
        stockPeakHp = 28.8f,
        stockPeakHpRpm = 7500,
        stockRedlineRpm = 8800,
        stockIntakeValveMm = 28.0f,
        stockThrottleBodyMm = 36.0f,
        stockInjectorCc = 280f,
        bikeDryWeightKg = 185f,
        drivetrainLossPct = 0.20f,
        defaultFuel = FuelType.GAS_95,
        baseFuelEconomyKmL = 29f,
        shortSummary = "4 วาล์ว eSP+ 330cc (K1B)",
        drivetrain = DrivetrainSpec(
            isCvt = true,
            primaryRatio = 1.0f,
            gearRatios = listOf(8.2f),
            stockFrontSprocket = 16,
            stockRearSprocket = 40,
            tireCircumferenceM = 1.88f,
            baseCdA = 0.44f
        ),
        variants = listOf(
            ModelYearVariant(
                id = "forza350_2020_2022",
                yearRange = "2020–2022",
                generationLabel = "Gen 1 eSP+ (K1B)",
                chassisCode = "NF10",
                partPrefix = "K1B",
                coolingLabel = "หม้อน้ำ eSP+ 4V",
                isLiquidCooled = true,
                valvesCount = 4,
                stockBoreMm = 77.0f,
                maxBoreMm = 84.0f,
                stockCaseMaxSleeveOdMm = 83.0f,
                maxSleeveOdWithBoreMm = 89.0f,
                stockStrokeMm = 70.7f,
                stockRodLengthMm = 122.0f,
                stockCompressionRatio = 10.5f,
                stockPeakHp = 28.8f,
                stockPeakHpRpm = 7500,
                stockRedlineRpm = 8800,
                stockIntakeValveMm = 28.0f,
                stockThrottleBodyMm = 36.0f,
                stockInjectorCc = 280f,
                pinDiameterMm = 16,
                highlightNote = "บล็อก eSP+ 330cc แชร์ชิ้นส่วนหลักกับ ADV 350 ได้"
            ),
            ModelYearVariant(
                id = "forza350_2023_2025",
                yearRange = "2023–2025",
                generationLabel = "New LED / TFT (K1B-T70)",
                chassisCode = "NF10-T",
                partPrefix = "K1B-T70",
                coolingLabel = "หม้อน้ำ eSP+ 4V",
                isLiquidCooled = true,
                valvesCount = 4,
                stockBoreMm = 77.0f,
                maxBoreMm = 84.0f,
                stockCaseMaxSleeveOdMm = 83.0f,
                maxSleeveOdWithBoreMm = 89.0f,
                stockStrokeMm = 70.7f,
                stockRodLengthMm = 122.0f,
                stockCompressionRatio = 10.5f,
                stockPeakHp = 28.8f,
                stockPeakHpRpm = 7500,
                stockRedlineRpm = 8900,
                stockIntakeValveMm = 28.0f,
                stockThrottleBodyMm = 36.0f,
                stockInjectorCc = 280f,
                pinDiameterMm = 16,
                highlightNote = "เครื่องเดิม K1B เปลี่ยนชุดแฟริ่งหน้า ไฟคู่ และเรือนไมล์ใหม่"
            )
        )
    ).let { it.applyVariant(it.variants.last().id) }

    val ALL: List<EnginePlatform> = listOf(
        WAVE_125, WAVE_110, PCX_150, PCX_160, AEROX_155, CBR_150, FORZA_350
    )

    fun byId(id: String): EnginePlatform = ALL.firstOrNull { it.id == id } ?: WAVE_125

    fun resolve(platformId: String, modelYearId: String?): EnginePlatform =
        byId(platformId).applyVariant(modelYearId)

    fun stockConfigFor(platform: EnginePlatform): EngineConfig = EngineConfig(
        platformId = platform.id,
        modelYearId = platform.modelYearId,
        boreMm = platform.stockBoreMm,
        addedStrokeMm = 0f,
        pistonType = PistonType.STOCK_CAST,
        rodType = RodType.STOCK,
        addedValveMm = 0f,
        portingLevel = PortingLevel.STOCK,
        valveSpringType = ValveSpringType.STOCK,
        camProfile = CamProfile.STOCK,
        throttleBodyMm = platform.stockThrottleBodyMm,
        injectorCc = platform.stockInjectorCc,
        fuelType = platform.defaultFuel,
        ecuType = EcuType.STOCK,
        rpmLimiter = platform.stockRedlineRpm,
        exhaustType = ExhaustType.STOCK,
        coolingType = CoolingType.STOCK,
        clutchType = ClutchType.STOCK,
        headSpacerMm = 0f
    )
}
