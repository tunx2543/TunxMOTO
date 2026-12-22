package com.example.domain

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

data class BudgetLineItem(
    val category: String,
    val detail: String,
    val minThb: Int,
    val maxThb: Int
)

data class BudgetEstimate(
    val items: List<BudgetLineItem>,
    val totalMinThb: Int,
    val totalMaxThb: Int
) {
    val midpointThb: Int get() = (totalMinThb + totalMaxThb) / 2
}

/**
 * Estimates realistic Thai workshop parts, machining, and labor costs from a [SimulationResult],
 * and generates a clean mechanic-ready Build Sheet text for sharing or copying.
 */
object BuildSheetEstimator {

    private val thbFormatter = NumberFormat.getIntegerInstance(Locale.US)

    fun formatThb(amount: Int): String = "฿${thbFormatter.format(amount)}"

    fun estimateBudget(sim: SimulationResult): BudgetEstimate {
        val cfg = sim.config
        val platform = sim.platform
        val items = mutableListOf<BudgetLineItem>()
        val boreDelta = (cfg.boreMm - platform.stockBoreMm).coerceAtLeast(0f)

        // 1. Piston & Cylinder Bore Kit
        if (boreDelta > 0.3f || cfg.pistonType != PistonType.STOCK_CAST) {
            val baseMin = when (cfg.pistonType) {
                PistonType.STOCK_CAST -> 700
                PistonType.FLAT_TOP_OEM -> 950
                PistonType.HI_COMP_CAST -> 1300
                PistonType.FORGED_FLAT -> 2400
                PistonType.FORGED_DOME -> 2900
            }
            val sleeveCost = when {
                cfg.boreMm > platform.maxBoreMm -> 2200 // must trench/weld crankcase
                boreDelta >= 4.0f -> 1100
                boreDelta > 0.3f -> 600
                else -> 0
            }
            val min = baseMin + sleeveCost
            val max = (min * 1.35f).roundToInt()
            items += BudgetLineItem(
                category = "เสื้อสูบ / ลูกสูบ",
                detail = "${String.format("%.1f", cfg.boreMm)}mm · ${cfg.pistonType.shortLabel}",
                minThb = min,
                maxThb = max
            )
        }

        // 2. Crankshaft Stroke & Connecting Rod
        if (cfg.addedStrokeMm > 0.1f || cfg.rodType != RodType.STOCK) {
            val strokeMin = if (cfg.addedStrokeMm > 0.1f) {
                1200 + (cfg.addedStrokeMm * 280).roundToInt()
            } else 0
            val rodMin = when (cfg.rodType) {
                RodType.STOCK -> 0
                RodType.FORGED_STD -> 1400
                RodType.FORGED_LONG_3 -> 1700
                RodType.FORGED_LONG_5 -> 2000
            }
            val min = strokeMin + rodMin
            items += BudgetLineItem(
                category = "ข้อเหวี่ยง / ก้านสูบ",
                detail = "ชัก +${String.format("%.1f", cfg.addedStrokeMm)}mm · ${cfg.rodType.shortLabel}",
                minThb = min,
                maxThb = (min * 1.32f).roundToInt()
            )
        }

        // 3. Cylinder Head, Cam, Valves & Springs
        if (cfg.camProfile != CamProfile.STOCK ||
            cfg.addedValveMm > 0.1f ||
            cfg.portingLevel != PortingLevel.STOCK ||
            cfg.valveSpringType != ValveSpringType.STOCK
        ) {
            var min = 0
            if (cfg.camProfile != CamProfile.STOCK) {
                min += when (cfg.camProfile) {
                    CamProfile.STREET -> 900
                    CamProfile.TOURING -> 1200
                    CamProfile.RACE -> 1600
                    CamProfile.DRAG -> 2200
                    CamProfile.STOCK -> 0
                }
            }
            if (cfg.addedValveMm > 0.1f) min += 1100 + (cfg.addedValveMm * 320).roundToInt()
            min += when (cfg.portingLevel) {
                PortingLevel.STOCK -> 0
                PortingLevel.STREET_MATCH -> 800
                PortingLevel.RACE_CNC -> 2500
            }
            min += when (cfg.valveSpringType) {
                ValveSpringType.STOCK -> 0
                ValveSpringType.STIFF -> 550
                ValveSpringType.TITANIUM_DUAL -> 1650
            }
            items += BudgetLineItem(
                category = "ฝาสูบ / แคม / วาล์ว",
                detail = "${cfg.camProfile.shortLabel} · พอร์ต${cfg.portingLevel.shortLabel} · สปริง${cfg.valveSpringType.shortLabel}",
                minThb = min,
                maxThb = (min * 1.35f).roundToInt()
            )
        }

        // 4. Fuel, Throttle Body & ECU
        val tbDelta = (cfg.throttleBodyMm - platform.stockThrottleBodyMm).coerceAtLeast(0f)
        val injDelta = (cfg.injectorCc - platform.stockInjectorCc).coerceAtLeast(0f)
        if (tbDelta > 0.5f || injDelta > 5f || cfg.ecuType != EcuType.STOCK) {
            var min = 0
            if (tbDelta > 0.5f) min += 900 + (tbDelta * 180).roundToInt()
            if (injDelta > 5f) min += 550
            min += when (cfg.ecuType) {
                EcuType.STOCK -> 0
                EcuType.REMAP -> 1200
                EcuType.STANDALONE -> 4200
            }
            items += BudgetLineItem(
                category = "ลิ้นเร่ง / หัวฉีด / ECU",
                detail = "ลิ้น ${String.format("%.0f", cfg.throttleBodyMm)}mm · ${String.format("%.0f", cfg.injectorCc)}cc · ${cfg.ecuType.shortLabel}",
                minThb = min,
                maxThb = (min * 1.30f).roundToInt()
            )
        }

        // 5. Exhaust, Cooling & Clutch
        if (cfg.exhaustType != ExhaustType.STOCK ||
            cfg.coolingType != CoolingType.STOCK ||
            cfg.clutchType != ClutchType.STOCK
        ) {
            var min = 0
            min += when (cfg.exhaustType) {
                ExhaustType.STOCK -> 0
                ExhaustType.MUFFLER_MOD -> 1200
                ExhaustType.OPEN_RACE -> 2400
                ExhaustType.TITANIUM_FULL -> 4800
            }
            min += when (cfg.coolingType) {
                CoolingType.STOCK -> 0
                CoolingType.OIL_COOLER -> 1200
                CoolingType.BIG_RADIATOR -> 2400
            }
            min += when (cfg.clutchType) {
                ClutchType.STOCK -> 0
                ClutchType.HEAVY_SPRING -> 650
                ClutchType.RACING_MULTI -> 2200
            }
            items += BudgetLineItem(
                category = "ท่อ / ระบายความร้อน / คลัตช์",
                detail = "ท่อ${cfg.exhaustType.shortLabel} · ${cfg.coolingType.shortLabel} · คลัตช์${cfg.clutchType.shortLabel}",
                minThb = min,
                maxThb = (min * 1.28f).roundToInt()
            )
        }

        // 6. Machining & Assembly Labor
        if (items.isNotEmpty()) {
            val laborMin = when {
                cfg.boreMm > platform.maxBoreMm || cfg.addedStrokeMm >= 5f -> 2800
                cfg.addedStrokeMm > 0.1f || cfg.portingLevel != PortingLevel.STOCK -> 1800
                else -> 950
            }
            val dynoTuneExtra = if (cfg.ecuType.canTuneAfr) 800 else 0
            val min = laborMin + dynoTuneExtra
            items += BudgetLineItem(
                category = "ค่ากลึง / ประกอบ / ไล่จูน",
                detail = if (cfg.ecuType.canTuneAfr) "รวมประกอบตั้งวาล์ว + จูนน้ำมัน/ไฟ" else "รวมค่าแรงประกอบและตั้งเคลียร์แรนซ์",
                minThb = min,
                maxThb = (min * 1.30f).roundToInt()
            )
        }

        return BudgetEstimate(
            items = items,
            totalMinThb = items.sumOf { it.minThb },
            totalMaxThb = items.sumOf { it.maxThb }
        )
    }

    fun formatBuildSheetText(
        sim: SimulationResult,
        budget: BudgetEstimate,
        buildTitle: String
    ): String {
        val cfg = sim.config
        val p = sim.platform
        return buildString {
            appendLine("📋 ใบสรุปสเปกเครื่องยนต์ — MotoTune")
            appendLine("ชื่อสเปก: $buildTitle")
            appendLine("รุ่นรถ: ${p.name} (ปี ${p.yearLabel} · รหัส ${p.partPrefix})")
            appendLine("────────────────────────")
            appendLine("🔧 สเปกเครื่องยนต์")
            appendLine("• ลูกสูบ: ${String.format("%.1f", cfg.boreMm)} mm (${cfg.pistonType.shortLabel})")
            appendLine("• ชัก / ก้าน: +${String.format("%.1f", cfg.addedStrokeMm)} mm (รวม ${String.format("%.1f", sim.totalStrokeMm)} mm) · ก้าน${cfg.rodType.shortLabel}")
            appendLine("• ความจุสุทธิ: ${String.format("%.1f", sim.displacementCc)} cc (เดิม ${String.format("%.1f", sim.stockDisplacementCc)} cc)")
            appendLine("• ปะเก็นรอง: +${String.format("%.1f", cfg.headSpacerMm)} mm · กำลังอัด ${String.format("%.1f", sim.staticCompressionRatio)}:1")
            appendLine("• ปลอกสูบเหลือ: ${String.format("%.1f", sim.sleeveWallMm)} mm · Rod Ratio ${String.format("%.2f", sim.rodToStrokeRatio)}")
            appendLine("• ฝาสูบ/แคม: แคม${cfg.camProfile.shortLabel} · วาล์ว +${String.format("%.1f", cfg.addedValveMm)} mm · พอร์ต${cfg.portingLevel.shortLabel} · สปริง${cfg.valveSpringType.shortLabel}")
            appendLine("• ระบบน้ำมัน/ไฟ: ลิ้น ${String.format("%.0f", cfg.throttleBodyMm)} mm · หัวฉีด ${String.format("%.0f", cfg.injectorCc)} cc · ${cfg.fuelType.shortLabel} · ${cfg.ecuType.shortLabel} (ตัด ${cfg.rpmLimiter} RPM)")
            appendLine("• ท่อ/ระบาย/คลัตช์: ท่อ${cfg.exhaustType.shortLabel} · ${cfg.coolingType.shortLabel} · คลัตช์${cfg.clutchType.shortLabel}")
            appendLine("────────────────────────")
            appendLine("📊 ผลจำลองสมรรถนะ")
            appendLine("• แรงม้าสูงสุด: ${String.format("%.1f", sim.peakHp)} HP @ ${sim.peakHpRpm} RPM")
            appendLine("• แรงบิดสูงสุด: ${String.format("%.1f", sim.peakTorqueNm)} Nm @ ${sim.peakTorqueRpm} RPM")
            appendLine("• 0–100 km/h: ${String.format("%.1f", sim.zeroToHundredSec)} s · ท็อปสปีด ~${String.format("%.0f", sim.estimatedTopSpeedKmh)} km/h")
            appendLine("• ระยะหลบวาล์ว: ${String.format("%.2f", sim.pistonToValveClearanceMm)} mm · คะแนนความปลอดภัย ${sim.safetyScore}/100")
            if (sim.criticalCount > 0 || sim.warningCount > 0) {
                appendLine("────────────────────────")
                appendLine("⚠️ จุดที่ช่างควรตรวจสอบก่อนประกอบ:")
                sim.risks
                    .filter { it.severity == RiskSeverity.CRITICAL || it.severity == RiskSeverity.WARNING }
                    .take(5)
                    .forEach { appendLine("- [${it.severity.label}] ${it.title} (${it.metricValue})") }
            }
            if (budget.items.isNotEmpty()) {
                appendLine("────────────────────────")
                appendLine("💰 งบประมาณโดยประมาณ (อะไหล่+กลึง+ประกอบ)")
                budget.items.forEach { item ->
                    appendLine("• ${item.category}: ${formatThb(item.minThb)}–${formatThb(item.maxThb)}")
                }
                appendLine("รวมประมาณ: ${formatThb(budget.totalMinThb)} – ${formatThb(budget.totalMaxThb)}")
            }
            appendLine("────────────────────────")
            append("หมายเหตุ: ค่าตัวเลขเป็นการจำลองเบื้องต้น กรุณาวัดเคลียร์แรนซ์จริงตอนประกอบ")
        }
    }
}
