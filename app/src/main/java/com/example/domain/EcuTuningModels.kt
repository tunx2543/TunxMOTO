package com.example.domain

enum class EcuLoadStrategy(
    val label: String,
    val shortLabel: String,
    val axisUnit: String,
    val description: String
) {
    ALPHA_N(
        "Alpha-N (TPS × RPM)",
        "Alpha-N",
        "TPS%",
        "ใช้ตำแหน่งคันเร่งกับรอบเครื่อง เหมาะกับมอเตอร์ไซค์ลิ้นเร่งเดี่ยว/แคมองศาสูง"
    ),
    SPEED_DENSITY(
        "Speed-Density (MAP × RPM)",
        "MAP",
        "kPa",
        "ใช้แรงดันท่อไอดีคำนวณความหนาแน่นอากาศ ชดเชยความสูงและสภาพอากาศดีเยี่ยม"
    ),
    HYBRID(
        "Hybrid Blend (MAP + TPS)",
        "Hybrid",
        "Load%",
        "เปิดคันเร่งต่ำ (<20%) ใช้ MAP ให้นิ่ง เร่งแรง (>20%) สลับเป็น TPS ฉับไว"
    )
}

enum class RevLimitCutMode(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    SOFT_CUT("Soft Cut (ตัดนุ่ม)", "Soft Cut", "ตัดไฟสลับรอบก่อนถึงขีดแดง ลดแรงกระชากและถนอมเครื่อง"),
    HARD_CUT("Hard Cut (ตัดยิง)", "Hard Cut", "ตัดจุดระเบิดเต็มจังหวะ ล็อกรอบคม เสียงเรซซิ่ง (เพิ่มภาระวาล์ว/ท่อ)"),
    FUEL_CUT("Fuel Cut (ตัดน้ำมัน)", "Fuel Cut", "ตัดการจ่ายหัวฉีดแบบโรงงาน ประหยัดและป้องกันท่อระเบิด")
}

enum class EcuMapType(
    val label: String,
    val shortLabel: String,
    val unit: String,
    val stepFine: Float,
    val stepCoarse: Float,
    val minValue: Float,
    val maxValue: Float
) {
    FUEL_VE("Fuel / VE Map", "Fuel VE", "%", 0.5f, 2.0f, 45f, 145f),
    IGNITION_BTDC("Ignition Advance", "ไฟ BTDC", "°", 0.5f, 1.0f, 6f, 44f),
    TARGET_AFR("Target AFR", "Target AFR", ":1", 0.1f, 0.2f, 7.6f, 16.0f)
}

data class EcuCalibration(
    val enabled: Boolean = false,
    val loadStrategy: EcuLoadStrategy = EcuLoadStrategy.ALPHA_N,
    val cutMode: RevLimitCutMode = RevLimitCutMode.SOFT_CUT,
    val rpmAxis: List<Int> = listOf(2000, 3000, 4000, 5000, 6000, 7000, 8000, 9000, 10000, 11000),
    val loadAxis: List<Int> = listOf(5, 15, 25, 40, 55, 70, 85, 100),
    /** Rows = loadAxis index (0 low -> 7 WOT), Cols = rpmAxis index (0 idle -> 9 redline) */
    val fuelVeMap: List<List<Float>>,
    /** Ignition timing in degrees BTDC [loadRow][rpmCol] */
    val ignitionMap: List<List<Float>>,
    /** Target air-fuel ratio [loadRow][rpmCol] */
    val targetAfrMap: List<List<Float>>,
    val injectorDeadTimeMs: Float = 0.85f,
    val ectEnrichPct: Float = 6.0f,
    val iatTrimPct: Float = 0.0f,
    val launchControlEnabled: Boolean = false,
    val launchControlRpm: Int = 6500,
    val quickShiftEnabled: Boolean = false,
    val quickShiftCutMs: Int = 65,
    val autoTuneIterations: Int = 0
)

data class EcuVoltageDeadTime(
    val voltage: Float,
    val deadTimeMs: Float
)

data class EcuImpactAnalysis(
    val active: Boolean,
    val avgWotVePct: Float,
    val avgWotTimingDeg: Float,
    val mbtTargetTimingDeg: Float,
    val knockMarginDeg: Float,
    val avgWotTargetAfr: Float,
    val powerMultiplier: Float,
    val torqueMultiplier: Float,
    val tempDeltaC: Float,
    val dutyCycleDeltaPct: Float,
    val isKnockRisk: Boolean,
    val isLeanRisk: Boolean,
    val isOverRich: Boolean,
    val statusLabel: String,
    val summaryNote: String,
    val voltageCurve: List<EcuVoltageDeadTime>
)
