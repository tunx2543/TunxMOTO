package com.example.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

object EnginePhysicsCalculator {

    private const val HP_TORQUE_DIVISOR = 7127.0f

    fun calculate(
        config: EngineConfig,
        ecuCalibration: EcuCalibration? = null
    ): SimulationResult {
        val platform = EnginePlatforms.resolve(config.platformId, config.modelYearId)
        val stockDisp = displacementCc(platform.stockBoreMm, platform.stockStrokeMm)
        val totalStroke = platform.stockStrokeMm + config.addedStrokeMm
        val disp = displacementCc(config.boreMm, totalStroke)
        val rodLength = platform.stockRodLengthMm + config.rodType.addedLengthMm
        val boreToStroke = config.boreMm / totalStroke
        val rodToStroke = rodLength / totalStroke

        // Sleeve wall thickness assuming standard machined outer sleeve diameter
        val effectiveSleeveOd = max(
            platform.stockCaseMaxSleeveOdMm,
            min(platform.maxSleeveOdWithBoreMm, config.boreMm + 5.2f)
        )
        val sleeveWall = max(0.2f, (effectiveSleeveOd - config.boreMm) / 2f)

        // Stock combustion chamber volume derived from stock displacement & CR
        val stockChamberCc = stockDisp / (platform.stockCompressionRatio - 1f)
        // Spacer adds clearance volume: pi/4 * (bore/10)^2 * (spacer/10)
        val spacerCc = displacementCc(config.boreMm, config.headSpacerMm)
        // Slightly expanded head bowl when enlarging valves / porting
        val headWorkCc = (config.addedValveMm * 0.42f) + (config.portingLevel.ordinal * 0.35f)
        val clearanceCc = max(4.2f, stockChamberCc + spacerCc + headWorkCc - config.pistonType.domeCcOffset)
        val staticCr = ((disp + clearanceCc) / clearanceCc).coerceIn(7.0f, 16.5f)
        // Dynamic CR drops as cam duration grows (late intake valve closing)
        val dcrFactor = 1.0f - ((config.camProfile.durationDeg - 212).coerceAtLeast(0) * 0.0029f)
        val dynamicCr = (1f + (staticCr - 1f) * dcrFactor).coerceIn(5.8f, 14.5f)

        // Piston-to-Valve clearance approximation (mm)
        val basePtvMm = 2.8f
        val camLiftPenalty = (config.camProfile.liftMm - CamProfile.STOCK.liftMm) * 0.38f
        val domePenalty = config.pistonType.domeCcOffset * 0.30f
        val valveSizePenalty = config.addedValveMm * 0.22f
        val spacerGain = config.headSpacerMm * 0.90f
        val ptvClearance = basePtvMm - camLiftPenalty - domePenalty - valveSizePenalty + spacerGain

        // Effective RPM limiter
        val effectiveMaxRpm = min(config.rpmLimiter, platform.stockRedlineRpm + config.ecuType.maxSupportedRpm + 200)
        val meanPistonSpeed = (2f * totalStroke * config.rpmLimiter) / 60000f

        // Airflow & VE sizing ratios
        val idealThrottleMm = (sqrt(disp.toDouble()).toFloat() * 2.25f) *
            if (platform.valvesCount == 4) 1.05f else 0.96f
        val throttleRatio = config.throttleBodyMm / max(18f, idealThrottleMm)
        val throttleFactor = when {
            throttleRatio < 0.72f -> 0.80f
            throttleRatio < 0.85f -> 0.91f
            throttleRatio <= 1.18f -> 1.03f
            throttleRatio <= 1.35f -> 0.98f
            else -> 0.89f
        }

        val valveAreaFactor = 1f + (config.addedValveMm / (platform.stockIntakeValveMm * 2.8f))
        val dispRatio = disp / stockDisp
        val exhaustRatio = config.exhaustType.flowCapacityCc / disp
        val exhaustMismatchPenalty = when {
            exhaustRatio < 0.85f -> 0.85f
            exhaustRatio < 1.05f -> 0.94f
            else -> 1.0f
        }

        // Peak Torque RPM estimation
        val stockPeakTorqueRpm = (platform.stockPeakHpRpm * 0.78f).roundToInt()
        val strokeShift = -config.addedStrokeMm * 145f
        val camShift = config.camProfile.peakRpmShift.toFloat()
        val portShift = config.portingLevel.peakRpmShift.toFloat()
        val exhaustShift = config.exhaustType.peakRpmShift.toFloat()
        val tunedPeakTorqueRpm = (stockPeakTorqueRpm + strokeShift + camShift * 0.72f + portShift * 0.55f + exhaustShift * 0.45f)
            .roundToInt()
            .coerceIn(4800, 11800)

        // Stock peak torque derived from stock HP and stock peak HP RPM
        val stockPeakTorque = (platform.stockPeakHp * HP_TORQUE_DIVISOR / platform.stockPeakHpRpm) * 1.13f

        // Compression efficiency bonus (plateau / penalize excessive knock)
        val crFactor = (1f + (staticCr - platform.stockCompressionRatio) * 0.022f).coerceIn(0.86f, 1.16f)
        val veCombined = (1f + config.camProfile.veBonus + config.portingLevel.veBonus + config.exhaustType.veBonus) *
            valveAreaFactor * throttleFactor * exhaustMismatchPenalty
        val ecuFactor = 1f + config.ecuType.timingBonus
        val frictionPenalty = (1f - config.valveSpringType.frictionLossPct) *
            if (rodToStroke < 1.55f) 0.96f else 1.0f

        // Preliminary theoretical HP for fuel demand calculation
        val theoreticalPeakHp = platform.stockPeakHp * dispRatio * veCombined * crFactor *
            config.fuelType.powerMultiplier * ecuFactor * frictionPenalty

        // Required injector flow (cc/min) for gasoline/E85
        // Typical BSFC ~ 0.55 lb/hp/hr for tuned motorcycle engine => ~ 5.6 cc/min per HP at 80% duty
        val requiredFuelCcPerMin = theoreticalPeakHp * 7.25f * config.fuelType.fuelDemandMultiplier
        val injectorDutyPct = (requiredFuelCcPerMin / max(80f, config.injectorCc)) * 100f

        // AFR estimation at WOT
        val idealAfr = if (config.fuelType == FuelType.E85) 8.4f else 12.6f
        val ecuTrimFactor = if (config.ecuType.canTuneAfr) 1.0f else 1.0f + ((dispRatio - 1f) * 0.25f)
        val leanMultiplier = when {
            injectorDutyPct > 95f -> 1f + ((injectorDutyPct - 95f) * 0.011f)
            injectorDutyPct > 85f -> 1f + ((injectorDutyPct - 85f) * 0.004f)
            !config.ecuType.canTuneAfr && dispRatio > 1.08f -> 1.08f
            else -> 1.0f
        }
        val estimatedAfrWot = (idealAfr * leanMultiplier * ecuTrimFactor).coerceIn(7.8f, 17.5f)
        val afrPowerFactor = when {
            injectorDutyPct > 110f -> 0.86f
            injectorDutyPct > 95f -> 0.94f
            !config.ecuType.canTuneAfr && dispRatio > 1.15f -> 0.91f
            else -> 1.0f
        }

        // Optional ECU Studio calibration map impact (Fuel VE, Ignition BTDC, Target AFR)
        val ecuImpact = EcuMapEngine.evaluateImpact(ecuCalibration, platform, config, staticCr)
        val adjustedDutyPct = (injectorDutyPct + ecuImpact.dutyCycleDeltaPct).coerceIn(10f, 180f)
        val adjustedAfrWot = if (ecuImpact.active) {
            ecuImpact.avgWotTargetAfr.coerceIn(7.6f, 17.5f)
        } else {
            estimatedAfrWot
        }

        // Peak Torque scaling
        val tunedPeakTorqueBase = stockPeakTorque * dispRatio * (veCombined * 0.955f) *
            crFactor * config.fuelType.powerMultiplier * ecuFactor * frictionPenalty * afrPowerFactor *
            ecuImpact.torqueMultiplier

        // Build full RPM dyno curve (every 250 RPM from 2500 to max(rpmLimiter, stockRedline + 500))
        val chartMaxRpm = max(config.rpmLimiter, platform.stockRedlineRpm + 250).coerceIn(8500, 15000)
        val dynoPoints = mutableListOf<DynoPoint>()
        var bestTunedHp = 0f
        var bestTunedHpRpm = 0
        var bestTunedTorque = 0f
        var bestTunedTorqueRpm = 0
        var bestStockTorque = 0f

        val stockPeakTorqueRpmCalc = (platform.stockPeakHpRpm * 0.78f).toFloat()
        val valveFloatRpm = platform.stockRedlineRpm + config.valveSpringType.floatRpmLimitBonus

        var rpm = 2500
        while (rpm <= chartMaxRpm) {
            // Stock curve
            val stockNorm = torqueShape(rpm.toFloat(), stockPeakTorqueRpmCalc, 0.98f, 0.0f)
            val stockTq = stockPeakTorque * stockNorm
            val stockHp = if (rpm <= platform.stockRedlineRpm + 250) {
                (stockTq * rpm) / HP_TORQUE_DIVISOR
            } else {
                0f
            }
            if (stockTq > bestStockTorque) bestStockTorque = stockTq

            // Tuned curve
            val lowPenalty = (1f - config.camProfile.lowEndFactor) + config.exhaustType.lowEndPenalty
            var tunedNorm = torqueShape(rpm.toFloat(), tunedPeakTorqueRpm.toFloat(), config.camProfile.lowEndFactor, lowPenalty)
            if (rpm > valveFloatRpm) {
                val floatDrop = ((rpm - valveFloatRpm) / 1400f).coerceIn(0f, 0.55f)
                tunedNorm *= (1f - floatDrop)
            }
            val limiterCut = if (rpm > effectiveMaxRpm) 0.35f else 1.0f
            val tq = (tunedPeakTorqueBase * tunedNorm * limiterCut).coerceAtLeast(0f)
            val hp = (tq * rpm) / HP_TORQUE_DIVISOR

            val pointPistonSpeed = (2f * totalStroke * rpm) / 60000f
            val heatRatio = (hp / max(5f, platform.stockPeakHp)) / config.coolingType.thermalCapacityFactor
            val fuelCoolFactor = 1f - config.fuelType.coolingBonus
            val baseTemp = if (platform.isLiquidCooled) 76f else 84f
            val pointTemp = (baseTemp + heatRatio * (if (platform.isLiquidCooled) 18f else 30f) * fuelCoolFactor +
                (if (adjustedDutyPct > 95f) 14f else 0f) +
                ecuImpact.tempDeltaC +
                (rpm.toFloat() / chartMaxRpm) * 14f).coerceIn(68f, 188f)

            dynoPoints.add(
                DynoPoint(
                    rpm = rpm,
                    tunedHp = hp,
                    tunedTorqueNm = tq,
                    stockHp = stockHp,
                    stockTorqueNm = if (rpm <= platform.stockRedlineRpm + 250) stockTq else 0f,
                    estimatedAfr = (adjustedAfrWot + (1f - rpm.toFloat() / chartMaxRpm) * 0.45f).coerceIn(7.6f, 17.8f),
                    pistonSpeedMs = pointPistonSpeed,
                    engineTempC = pointTemp
                )
            )

            if (rpm <= effectiveMaxRpm) {
                if (hp > bestTunedHp) {
                    bestTunedHp = hp
                    bestTunedHpRpm = rpm
                }
                if (tq > bestTunedTorque) {
                    bestTunedTorque = tq
                    bestTunedTorqueRpm = rpm
                }
            }
            rpm += 250
        }

        val estimatedPeakTempC = dynoPoints.maxOfOrNull { it.engineTempC } ?: 95f
        val hpGainPct = ((bestTunedHp - platform.stockPeakHp) / platform.stockPeakHp) * 100f
        val torqueGainPct = ((bestTunedTorque - bestStockTorque) / max(1f, bestStockTorque)) * 100f

        // Real-world performance estimates
        val totalMassKg = platform.bikeDryWeightKg + 68f
        val wheelHp = bestTunedHp * (1f - platform.drivetrainLossPct)
        val powerToWeight = wheelHp / (totalMassKg / 100f) // hp per 100kg
        val topSpeed = (56f + sqrt(max(1f, wheelHp).toDouble()).toFloat() * 20.5f +
            (if (config.rpmLimiter > platform.stockRedlineRpm) 4.5f else 0f)).coerceIn(82f, 205f)
        val zeroToHundred = (22.0f / max(0.8f, powerToWeight.pow(0.68f))).coerceIn(4.2f, 24.5f)
        val fuelEco = (platform.baseFuelEconomyKmL /
            (dispRatio.pow(0.72f) * config.fuelType.fuelDemandMultiplier *
                (1f + config.camProfile.veBonus * 0.65f))).coerceIn(12f, 68f)

        // Risk & Compatibility Auditing
        val risks = buildRiskAudit(
            platform = platform,
            config = config,
            disp = disp,
            dispRatio = dispRatio,
            totalStroke = totalStroke,
            sleeveWall = sleeveWall,
            rodToStroke = rodToStroke,
            staticCr = staticCr,
            dynamicCr = dynamicCr,
            ptvClearance = ptvClearance,
            meanPistonSpeed = meanPistonSpeed,
            injectorDutyPct = adjustedDutyPct,
            estimatedAfrWot = adjustedAfrWot,
            estimatedPeakTempC = estimatedPeakTempC,
            peakHp = bestTunedHp,
            peakTorque = bestTunedTorque,
            stockPeakTorque = bestStockTorque,
            valveFloatRpm = valveFloatRpm,
            idealThrottleMm = idealThrottleMm,
            exhaustRatio = exhaustRatio,
            effectiveMaxRpm = effectiveMaxRpm
        ).toMutableList()

        if (ecuImpact.active) {
            if (ecuImpact.isKnockRisk) {
                risks.add(
                    RiskItem(
                        id = "ecu_knock_risk",
                        title = "ตารางไฟจุดระเบิดแก่เกิน! เสี่ยงน็อก/เขก",
                        category = RiskCategory.THERMAL,
                        severity = RiskSeverity.CRITICAL,
                        metricValue = "WOT ${format1(ecuImpact.avgWotTimingDeg)}° BTDC",
                        explanation = "องศาไฟสูงกว่าขีดปลอดภัย (${format1(-ecuImpact.knockMarginDeg)}°) อาจเกิดการจุดระเบิดก่อนกำหนดทำให้หัวลูกแตก",
                        recommendation = "ลดไฟในหน้า ECU Studio ช่วงคันเร่ง 70–100% หรือเติม E85/ออกเทน 100+"
                    )
                )
            }
            if (ecuImpact.isLeanRisk) {
                risks.add(
                    RiskItem(
                        id = "ecu_lean_target",
                        title = "Target AFR ในกล่องตั้งไว้บางเกินไป",
                        category = RiskCategory.FUEL_AIR,
                        severity = RiskSeverity.WARNING,
                        metricValue = "${format1(ecuImpact.avgWotTargetAfr)}:1",
                        explanation = "น้ำมันบางช่วงโหลดเต็ม (WOT) ทำให้อุณหภูมิห้องเผาไหม้พุ่งสูงและเสี่ยงลูกสูบละลาย",
                        recommendation = "กด Auto-Tune หรือปรับ Target AFR ให้เข้าใกล้ ${if (config.fuelType == FuelType.E85) "8.4" else "12.6"}:1"
                    )
                )
            }
            if (ecuCalibration?.cutMode == RevLimitCutMode.HARD_CUT) {
                risks.add(
                    RiskItem(
                        id = "ecu_hard_cut_note",
                        title = "เปิดโหมด Hard Cut (ตัดยิงเรซซิ่ง)",
                        category = RiskCategory.VALVETRAIN,
                        severity = RiskSeverity.INFO,
                        metricValue = "Hard Cut",
                        explanation = "แรงดันย้อนและแรงกระชากที่วาล์ว/คอท่อไอเสียจะสูงกว่า Soft Cut เมื่อชนรอบตัดบ่อยๆ",
                        recommendation = "เหมาะกับสนามแข่งหรือท่อโล่ง ระวังอย่าแช่รอบตัดนานเกินจำเป็น"
                    )
                )
            }
        }

        val criticals = risks.count { it.severity == RiskSeverity.CRITICAL }
        val warnings = risks.count { it.severity == RiskSeverity.WARNING }
        val infos = risks.count { it.severity == RiskSeverity.INFO }
        val safetyScore = (100 - criticals * 24 - warnings * 9 - infos * 2).coerceIn(5, 100)
        val durabilityScore = (100 -
            (if (meanPistonSpeed > 20f) ((meanPistonSpeed - 20f) * 6.5f).toInt() else 0) -
            (if (staticCr > 12f) ((staticCr - 12f) * 7f).toInt() else 0) -
            (if (estimatedPeakTempC > 125f) ((estimatedPeakTempC - 125f) * 0.9f).toInt() else 0) -
            criticals * 14 - warnings * 5).coerceIn(10, 100)

        val compatibilityRating = when {
            criticals >= 2 -> "เสี่ยงพังสูง — ไม่แนะนำให้สตาร์ท"
            criticals == 1 -> "มีจุดขัดข้องวิกฤต — ควรแก้ก่อนวิ่งจริง"
            warnings >= 3 -> "พอประกอบได้ — แต่ต้องจูนและระวัง"
            warnings in 1..2 -> "เข้ากันได้ดี — มีข้อควรปรับเล็กน้อย"
            else -> "เข้ากันได้สมบูรณ์แบบ — พร้อมลงถนน!"
        }

        // Assembly Layer Steps (7 steps)
        val assemblySteps = buildAssemblySteps(
            platform = platform,
            config = config,
            totalStroke = totalStroke,
            rodLength = rodLength,
            rodToStroke = rodToStroke,
            sleeveWall = sleeveWall,
            staticCr = staticCr,
            ptvClearance = ptvClearance,
            injectorDutyPct = injectorDutyPct,
            valveFloatRpm = valveFloatRpm,
            idealThrottleMm = idealThrottleMm,
            peakTorque = bestTunedTorque,
            stockPeakTorque = bestStockTorque,
            exhaustRatio = exhaustRatio
        )

        // Dyno live event alert if risk triggers at specific RPM
        val dynoAlert = computeDynoAlert(
            config = config,
            valveFloatRpm = valveFloatRpm,
            meanPistonSpeed = meanPistonSpeed,
            injectorDutyPct = injectorDutyPct,
            staticCr = staticCr,
            estimatedPeakTempC = estimatedPeakTempC
        )

        return SimulationResult(
            platform = platform,
            config = config,
            stockDisplacementCc = stockDisp,
            displacementCc = disp,
            totalStrokeMm = totalStroke,
            rodLengthMm = rodLength,
            boreToStrokeRatio = boreToStroke,
            rodToStrokeRatio = rodToStroke,
            sleeveWallMm = sleeveWall,
            staticCompressionRatio = staticCr,
            dynamicCompressionRatio = dynamicCr,
            pistonToValveClearanceMm = ptvClearance,
            meanPistonSpeedMs = meanPistonSpeed,
            injectorDutyCyclePct = adjustedDutyPct,
            estimatedAfrWot = adjustedAfrWot,
            estimatedPeakTempC = estimatedPeakTempC,
            stockPeakHp = platform.stockPeakHp,
            peakHp = bestTunedHp,
            peakHpRpm = bestTunedHpRpm,
            hpGainPct = hpGainPct,
            stockPeakTorqueNm = bestStockTorque,
            peakTorqueNm = bestTunedTorque,
            peakTorqueRpm = bestTunedTorqueRpm,
            torqueGainPct = torqueGainPct,
            zeroToHundredSec = zeroToHundred,
            estimatedTopSpeedKmh = topSpeed,
            estimatedFuelEconomyKmL = fuelEco,
            safetyScore = safetyScore,
            durabilityScore = durabilityScore,
            compatibilityRating = compatibilityRating,
            risks = risks.sortedBy { it.severity.sortOrder },
            dynoCurve = dynoPoints,
            assemblySteps = assemblySteps,
            dynoAlertMessage = dynoAlert?.first,
            dynoAlertRpm = dynoAlert?.second,
            ecuImpact = ecuImpact
        )
    }

    fun displacementCc(boreMm: Float, strokeMm: Float): Float {
        return (PI * (boreMm / 20.0) * (boreMm / 20.0) * (strokeMm / 10.0)).toFloat()
    }

    private fun torqueShape(rpm: Float, peakRpm: Float, lowEndFactor: Float, penalty: Float): Float {
        val diff = (rpm - peakRpm) / if (rpm < peakRpm) (peakRpm * 0.85f) else (peakRpm * 0.65f)
        val bell = (1f - diff * diff * 0.42f).coerceIn(0.45f, 1.0f)
        return if (rpm < peakRpm) {
            val lowWeight = ((peakRpm - rpm) / peakRpm).coerceIn(0f, 1f)
            (bell * (1f - penalty * lowWeight * 0.65f) * (0.94f + lowEndFactor * 0.06f)).coerceIn(0.35f, 1.0f)
        } else {
            bell
        }
    }

    private fun buildRiskAudit(
        platform: EnginePlatform,
        config: EngineConfig,
        disp: Float,
        dispRatio: Float,
        totalStroke: Float,
        sleeveWall: Float,
        rodToStroke: Float,
        staticCr: Float,
        dynamicCr: Float,
        ptvClearance: Float,
        meanPistonSpeed: Float,
        injectorDutyPct: Float,
        estimatedAfrWot: Float,
        estimatedPeakTempC: Float,
        peakHp: Float,
        peakTorque: Float,
        stockPeakTorque: Float,
        valveFloatRpm: Int,
        idealThrottleMm: Float,
        exhaustRatio: Float,
        effectiveMaxRpm: Int
    ): List<RiskItem> {
        val list = mutableListOf<RiskItem>()

        // 1. Cylinder sleeve & crankcase limit
        when {
            config.boreMm > platform.maxBoreMm -> list.add(
                RiskItem(
                    id = "bore_limit",
                    title = "ลูกสูบใหญ่เกินลิมิตแคร้งเครื่อง",
                    category = RiskCategory.CLEARANCE,
                    severity = RiskSeverity.CRITICAL,
                    metricValue = "${format1(config.boreMm)} / สูงสุด ${format1(platform.maxBoreMm)} mm",
                    explanation = "ขนาดลูกสูบเกินขอบเขตรูน็อตเสาเสื้อสูบ เสี่ยงแคร้งทะลุและน้ำ/น้ำมันรั่ว",
                    recommendation = "ลดขนาดลูกสูบลงให้ไม่เกิน ${format1(platform.maxBoreMm)} mm",
                    autoFix = AutoFixAction("ลดลูกเหลือ ${format1(platform.maxBoreMm)} mm") {
                        it.copy(boreMm = platform.maxBoreMm)
                    }
                )
            )
            config.boreMm + 4.5f > platform.stockCaseMaxSleeveOdMm -> list.add(
                RiskItem(
                    id = "case_boring",
                    title = "ต้องคว้านแคร้งขยายรับปลอกสูบ",
                    category = RiskCategory.CLEARANCE,
                    severity = RiskSeverity.INFO,
                    metricValue = "ปลอกสูบ ~${format1(config.boreMm + 5.2f)} mm",
                    explanation = "ปลอกสูบใหม่ใหญ่กว่าเบ้าแคร้งเดิม ต้องส่งโรงกลึงคว้านแคร้งและตรวจความหนาผนังน้ำมัน",
                    recommendation = "แจ้งโรงกลึงเผื่อระยะบ่าปลอกสูบอย่างน้อย 0.05-0.10 mm"
                )
            )
            sleeveWall < 2.2f -> list.add(
                RiskItem(
                    id = "sleeve_thin",
                    title = "ผนังปลอกสูบบางเกินไป",
                    category = RiskCategory.STRESS,
                    severity = RiskSeverity.WARNING,
                    metricValue = "${format1(sleeveWall)} mm",
                    explanation = "ปลอกสูบบางกว่า 2.2 mm มีโอกาสบิดตัวหรือแตกร้าวเมื่อความร้อนสะสมสูง",
                    recommendation = "ใช้ปลอกแข็งเกรดสูงหรือลดไซส์ลูกสูบลง 1-2 mm"
                )
            )
            else -> list.add(
                RiskItem(
                    id = "bore_ok",
                    title = "ขนาดลูกสูบและปลอกสูบปลอดภัย",
                    category = RiskCategory.CLEARANCE,
                    severity = RiskSeverity.SAFE,
                    metricValue = "${format1(config.boreMm)} mm (หนา ${format1(sleeveWall)} mm)",
                    explanation = "ระยะความหนาปลอกสูบและพื้นที่แคร้งอยู่ในเกณฑ์แข็งแรง",
                    recommendation = "ประกอบตามสเปกโรงงานหรือเผื่อระยะหลบลูกตามคู่มือ"
                )
            )
        }

        // 2. Mean Piston Speed vs Piston Material
        val pistonLimit = config.pistonType.maxSafeSpeedMs
        when {
            meanPistonSpeed > pistonLimit + 2.0f -> list.add(
                RiskItem(
                    id = "piston_speed_crit",
                    title = "ความเร็วลูกสูบสูงระดับอันตราย",
                    category = RiskCategory.STRESS,
                    severity = RiskSeverity.CRITICAL,
                    metricValue = "${format1(meanPistonSpeed)} m/s (ลิมิต ${format1(pistonLimit)})",
                    explanation = "แรงเฉื่อยที่ศูนย์ตายบนสูงมาก เสี่ยงสลักขาด ลูกแตก หรือก้านคด",
                    recommendation = if (config.pistonType == PistonType.STOCK_CAST || config.pistonType == PistonType.HI_COMP_CAST)
                        "เปลี่ยนเป็นลูกฟอร์จและลดรอบตัดลง" else "ลดรอบตัด (RPM Limiter) หรือลดชัก",
                    autoFix = AutoFixAction("อัพลูกฟอร์จ + ลดรอบปลอดภัย") { cfg ->
                        val targetPiston = if (cfg.pistonType.domeCcOffset > 1f) PistonType.FORGED_DOME else PistonType.FORGED_FLAT
                        val safeRpm = ((targetPiston.maxSafeSpeedMs * 60000f) / (2f * totalStroke)).toInt()
                            .coerceIn(platform.stockRedlineRpm, cfg.rpmLimiter)
                        cfg.copy(pistonType = targetPiston, rpmLimiter = safeRpm)
                    }
                )
            )
            meanPistonSpeed > pistonLimit - 0.8f -> list.add(
                RiskItem(
                    id = "piston_speed_warn",
                    title = "ความเร็วลูกสูบใกล้ขีดจำกัดวัสดุ",
                    category = RiskCategory.STRESS,
                    severity = RiskSeverity.WARNING,
                    metricValue = "${format1(meanPistonSpeed)} m/s",
                    explanation = "หากแช่รอบสูงสุดนานๆ ความร้อนและภาระแหวนลูกสูบจะสูงมาก",
                    recommendation = "แนะนำใช้น้ำมันเครื่องสังเคราะห์แท้ 100% หรืออัพเกรดเป็นลูกฟอร์จ",
                    autoFix = if (config.pistonType.strengthRating < 1.4f) AutoFixAction("เปลี่ยนเป็นลูกฟอร์จหัวแบน") {
                        it.copy(pistonType = PistonType.FORGED_FLAT)
                    } else null
                )
            )
            else -> list.add(
                RiskItem(
                    id = "piston_speed_ok",
                    title = "ความเร็วลูกสูบอยู่ในโซนเหนียว",
                    category = RiskCategory.STRESS,
                    severity = RiskSeverity.SAFE,
                    metricValue = "${format1(meanPistonSpeed)} m/s",
                    explanation = "รองรับการใช้งานต่อเนื่องและเร่งแซงได้ดี",
                    recommendation = "รันอินอย่างน้อย 300-500 กม. หลังเปลี่ยนลูกสูบ"
                )
            )
        }

        // 3. Rod-to-Stroke Ratio & Rod Strength
        val powerRatio = peakHp / platform.stockPeakHp
        when {
            powerRatio > config.rodType.maxSafePowerFactor -> list.add(
                RiskItem(
                    id = "rod_strength_crit",
                    title = "ก้านสูบรับแรงม้าเกินขีดจำกัด",
                    category = RiskCategory.STRESS,
                    severity = RiskSeverity.CRITICAL,
                    metricValue = "กำลังเพิ่ม ${format1(powerRatio)}x",
                    explanation = "แรงอัดจุดระเบิดสูงกว่าความเหนียวของก้านสูบปัจจุบัน เสี่ยงก้านขาดทะลุแคร้ง",
                    recommendation = "เปลี่ยนเป็นก้านสูบฟอร์จแต่งเพื่อรองรับแรงกระแทก",
                    autoFix = AutoFixAction("ใส่ก้านฟอร์จ +3mm") {
                        it.copy(rodType = RodType.FORGED_LONG_3)
                    }
                )
            )
            rodToStroke < 1.54f -> list.add(
                RiskItem(
                    id = "rod_ratio_warn",
                    title = "อัตราส่วนก้านสูบต่ำ (มุมก้านชัน)",
                    category = RiskCategory.STRESS,
                    severity = RiskSeverity.WARNING,
                    metricValue = "Rod/Stroke ${format2(rodToStroke)}",
                    explanation = "ชักยาวแต่ก้านสั้นทำให้กระโปรงลูกสูบดันผนังกระบอกสูบแรง สึกหรอเร็ว",
                    recommendation = "แนะนำเปลี่ยนใช้ก้านสูบยาว +3mm หรือ +5mm และรองตีนเสื้อ",
                    autoFix = AutoFixAction("อัพเป็นก้านฟอร์จ +5mm") {
                        it.copy(rodType = RodType.FORGED_LONG_5, headSpacerMm = max(it.headSpacerMm, 1.0f))
                    }
                )
            )
        }

        // 4. Compression Ratio vs Fuel Octane (Knock Risk)
        val safeStaticCr = when (config.fuelType) {
            FuelType.GAS_91 -> 10.6f
            FuelType.GAS_95 -> 11.6f
            FuelType.E20 -> 12.4f
            FuelType.E85 -> 14.3f
            FuelType.RACE_100 -> 14.0f
        }
        when {
            staticCr > safeStaticCr + 1.0f -> list.add(
                RiskItem(
                    id = "knock_crit",
                    title = "เสี่ยงเครื่องน็อก/เขกหนักจากกำลังอัดสูง",
                    category = RiskCategory.FUEL_AIR,
                    severity = RiskSeverity.CRITICAL,
                    metricValue = "CR ${format1(staticCr)}:1 vs ${config.fuelType.shortLabel}",
                    explanation = "กำลังอัดสูงเกินค่าออกเทน ${config.fuelType.octane} เกิดการชิงจุดระเบิด เสี่ยงหัวลูกทะลุ",
                    recommendation = "เปลี่ยนใช้น้ำมัน E85 หรือรองปะเก็นเพิ่มลดกำลังอัด",
                    autoFix = AutoFixAction("เปลี่ยนใช้น้ำมัน E85") {
                        it.copy(fuelType = FuelType.E85)
                    }
                )
            )
            staticCr > safeStaticCr -> list.add(
                RiskItem(
                    id = "knock_warn",
                    title = "กำลังอัดตึงต่อค่าออกเทนน้ำมัน",
                    category = RiskCategory.FUEL_AIR,
                    severity = RiskSeverity.WARNING,
                    metricValue = "CR ${format1(staticCr)}:1 (DCR ${format1(dynamicCr)}:1)",
                    explanation = "อาจเกิดอาการเขกช่วงรอบกลางอากาศร้อนจัดหรือขึ้นทางชัน",
                    recommendation = "แนะนำปรับเป็น E20/E85 หรือรองปะเก็นฝาสูบเพิ่ม 0.5 mm",
                    autoFix = AutoFixAction("อัพน้ำมันเป็น E20") {
                        val nextFuel = if (it.fuelType.ordinal < FuelType.E20.ordinal) FuelType.E20 else FuelType.E85
                        it.copy(fuelType = nextFuel)
                    }
                )
            )
            else -> list.add(
                RiskItem(
                    id = "cr_ok",
                    title = "กำลังอัดเข้ากับน้ำมันได้ดี",
                    category = RiskCategory.FUEL_AIR,
                    severity = RiskSeverity.SAFE,
                    metricValue = "CR ${format1(staticCr)}:1 / ${config.fuelType.shortLabel}",
                    explanation = "เผาไหม้สมบูรณ์ ไม่เสี่ยงชิงจุดระเบิดในสภาพอากาศเมืองไทย",
                    recommendation = "จูนไฟจุดระเบิดให้พอดีตามโหลดจริง"
                )
            )
        }

        // 5. Injector Duty Cycle / AFR Lean Risk
        when {
            injectorDutyPct > 98f -> list.add(
                RiskItem(
                    id = "injector_crit",
                    title = "หัวฉีดจ่ายไม่พอ! เสี่ยงน้ำมันบางลูกติด",
                    category = RiskCategory.FUEL_AIR,
                    severity = RiskSeverity.CRITICAL,
                    metricValue = "Duty ${injectorDutyPct.roundToInt()}% (AFR ${format1(estimatedAfrWot)})",
                    explanation = "หัวฉีดเปิดค้างเกือบ 100% ห้องเผาไหม้ร้อนจัด เสี่ยงลูกสูบละลาย/ติดขัดที่รอบสูง",
                    recommendation = "อัพเกรดขนาดหัวฉีดให้ใหญ่ขึ้นอย่างน้อย 25-35%",
                    autoFix = AutoFixAction("อัพหัวฉีดอัตโนมัติ") {
                        val needed = ((peakHp * 7.25f * it.fuelType.fuelDemandMultiplier) / 0.72f)
                        val snapped = (needed / 10f).roundToInt() * 10f
                        it.copy(injectorCc = snapped.coerceIn(110f, 550f))
                    }
                )
            )
            injectorDutyPct > 84f -> list.add(
                RiskItem(
                    id = "injector_warn",
                    title = "หัวฉีดทำงานหนักเกิน 85%",
                    category = RiskCategory.FUEL_AIR,
                    severity = RiskSeverity.WARNING,
                    metricValue = "Duty ${injectorDutyPct.roundToInt()}%",
                    explanation = "เมื่ออุณหภูมิร้อนหรือเปิดสุดยาวๆ น้ำมันอาจเริ่มบางลง",
                    recommendation = "แนะนำเผื่อขนาดหัวฉีดให้ Duty Cycle อยู่ช่วง 65-80%",
                    autoFix = AutoFixAction("เผื่อหัวฉีดให้ทำงาน ~72%") {
                        val needed = ((peakHp * 7.25f * it.fuelType.fuelDemandMultiplier) / 0.72f)
                        val snapped = (needed / 10f).roundToInt() * 10f
                        it.copy(injectorCc = snapped.coerceIn(110f, 550f))
                    }
                )
            )
            !config.ecuType.canTuneAfr && dispRatio > 1.12f -> list.add(
                RiskItem(
                    id = "ecu_untuned",
                    title = "ขยายซีซีแล้วแต่ยังใช้กล่องเดิมไม่จูน",
                    category = RiskCategory.FUEL_AIR,
                    severity = RiskSeverity.WARNING,
                    metricValue = "AFR ~${format1(estimatedAfrWot)}",
                    explanation = "กล่องเดิมอิงตารางน้ำมันซีซีเก่า ทำให้ส่วนผสมบางและดึงกำลังเครื่องได้ไม่เต็มที่",
                    recommendation = "แนะนำรีแมพกล่องเดิมหรือใช้กล่องแต่ง Standalone",
                    autoFix = AutoFixAction("เปลี่ยนเป็นรีแมพกล่องเดิม") {
                        it.copy(ecuType = EcuType.REMAP)
                    }
                )
            )
            else -> list.add(
                RiskItem(
                    id = "fuel_ok",
                    title = "การจ่ายน้ำมันสมดุลและปลอดภัย",
                    category = RiskCategory.FUEL_AIR,
                    severity = RiskSeverity.SAFE,
                    metricValue = "Duty ${injectorDutyPct.roundToInt()}% · AFR ${format1(estimatedAfrWot)}",
                    explanation = "หัวฉีดมี headroom เพียงพอสำหรับรอบสูงและโหลดหนัก",
                    recommendation = "ตรวจสอบแรงดันปั๊มติ๊กให้คงที่ที่ 3.0 บาร์"
                )
            )
        }

        // 6. Valve Float & Piston-to-Valve Clearance
        if (config.rpmLimiter > valveFloatRpm + 300) {
            list.add(
                RiskItem(
                    id = "valve_float",
                    title = "เสี่ยงวาล์วลอยและชนหัวลูกสูบ",
                    category = RiskCategory.VALVETRAIN,
                    severity = RiskSeverity.CRITICAL,
                    metricValue = "ลิมิต ${config.rpmLimiter} > วาล์วลอย $valveFloatRpm RPM",
                    explanation = "สปริงวาล์วคืนตัวไม่ทันรอบตัดที่ตั้งไว้ อาจทำให้วาล์วชนหัวลูกสูบ",
                    recommendation = "เปลี่ยนเป็นสปริงวาล์วแต่งหรือลดรอบตัดให้ต่ำกว่า $valveFloatRpm RPM",
                    autoFix = AutoFixAction("ใส่สปริงวาล์วแต่ง/ไทเทฯ") {
                        val neededSpring = if (it.rpmLimiter > platform.stockRedlineRpm + 1800)
                            ValveSpringType.TITANIUM_DUAL else ValveSpringType.STIFF
                        it.copy(valveSpringType = neededSpring)
                    }
                )
            )
        }
        if (ptvClearance < 1.15f) {
            list.add(
                RiskItem(
                    id = "ptv_crit",
                    title = "ระยะหลบวาล์วน้อยเกินไป! เสี่ยงวาล์วชนลูก",
                    category = RiskCategory.VALVETRAIN,
                    severity = if (ptvClearance < 0.75f) RiskSeverity.CRITICAL else RiskSeverity.WARNING,
                    metricValue = "${format2(ptvClearance)} mm",
                    explanation = "แคมยกสูง+ลูกหัวนูนทำให้ระยะห่างวาล์วเหลือน้อยกว่ามาตรฐาน (ควร >= 1.5 mm)",
                    recommendation = "หลบวาล์วบนหัวลูกสูบเพิ่มหรือรองปะเก็นตีนเสื้อ 0.5-1.0 mm",
                    autoFix = AutoFixAction("รองปะเก็นเพิ่ม +1.0 mm") {
                        it.copy(headSpacerMm = (it.headSpacerMm + 1.0f).coerceAtMost(3.0f))
                    }
                )
            )
        }

        // 7. Thermal overload
        if (estimatedPeakTempC > 138f) {
            list.add(
                RiskItem(
                    id = "thermal_warn",
                    title = "ความร้อนสะสมสูง เสี่ยงลูกติด/น็อก",
                    category = RiskCategory.THERMAL,
                    severity = if (estimatedPeakTempC > 152f) RiskSeverity.CRITICAL else RiskSeverity.WARNING,
                    metricValue = "~${estimatedPeakTempC.roundToInt()} °C",
                    explanation = "กำลังเครื่องสูงขึ้นมากเมื่อเทียบกับระบบระบายความร้อนปัจจุบัน",
                    recommendation = "ติดตั้งออยคูลเลอร์หรือหม้อน้ำอลูมิเนียมใบใหญ่ขึ้น",
                    autoFix = AutoFixAction("อัพเกรดระบบระบายความร้อน") {
                        val nextCool = if (it.coolingType == CoolingType.STOCK) CoolingType.OIL_COOLER else CoolingType.BIG_RADIATOR
                        it.copy(coolingType = nextCool)
                    }
                )
            )
        }

        // 8. Throttle body sizing mismatch
        val tbRatio = config.throttleBodyMm / max(18f, idealThrottleMm)
        if (tbRatio < 0.76f) {
            list.add(
                RiskItem(
                    id = "tb_small",
                    title = "ลิ้นเร่งเล็กเกินไป อากาศเข้าไม่ทัน",
                    category = RiskCategory.FUEL_AIR,
                    severity = RiskSeverity.WARNING,
                    metricValue = "${format1(config.throttleBodyMm)} mm (แนะนำ ~${idealThrottleMm.roundToInt()} mm)",
                    explanation = "เกิดอาการอั้นช่วงรอบสูง ทำให้เสียแรงม้าที่ควรจะได้",
                    recommendation = "ขยายขนาดลิ้นเร่งให้เหมาะกับซีซีเครื่อง",
                    autoFix = AutoFixAction("ขยายลิ้นเร่งเป็น ${idealThrottleMm.roundToInt()} mm") {
                        it.copy(throttleBodyMm = idealThrottleMm.roundToInt().toFloat().coerceIn(22f, 44f))
                    }
                )
            )
        } else if (tbRatio > 1.32f) {
            list.add(
                RiskItem(
                    id = "tb_big",
                    title = "ลิ้นเร่งโตเกินความจำเป็น (รอบต้นวอด)",
                    category = RiskCategory.FUEL_AIR,
                    severity = RiskSeverity.INFO,
                    metricValue = "${format1(config.throttleBodyMm)} mm (แนะนำ ~${idealThrottleMm.roundToInt()} mm)",
                    explanation = "ความเร็วไอดีรอบต่ำตก ทำให้เปิดคันเร่งช่วงต้นหน่วง/วอดเล็กน้อย",
                    recommendation = "ลดขนาดลิ้นเร่งลงใกล้เคียง ${idealThrottleMm.roundToInt()} mm เพื่อความคม"
                )
            )
        }

        // 9. Clutch slip risk
        if (peakTorque > stockPeakTorque * config.clutchType.torqueCapacityMultiplier) {
            list.add(
                RiskItem(
                    id = "clutch_slip",
                    title = "แรงบิดเกินความสามารถคลัตช์ (เสี่ยงลื่น)",
                    category = RiskCategory.DRIVETRAIN,
                    severity = RiskSeverity.WARNING,
                    metricValue = "${format1(peakTorque)} Nm",
                    explanation = "เปิดคันเร่งแรงๆ รอบเครื่องจะกวาดแต่กำลังลงล้อไม่เต็ม",
                    recommendation = "เปลี่ยนสปริงคลัตช์แต่งหรือชุดคลัตช์แข่ง",
                    autoFix = AutoFixAction("อัพเกรดสปริงคลัตช์แต่ง") {
                        val nextClutch = if (it.clutchType == ClutchType.STOCK) ClutchType.HEAVY_SPRING else ClutchType.RACING_MULTI
                        it.copy(clutchType = nextClutch)
                    }
                )
            )
        }

        // 10. Exhaust bottleneck
        if (exhaustRatio < 0.90f && disp > 140f) {
            list.add(
                RiskItem(
                    id = "exhaust_small",
                    title = "ท่อไอเสียอั้นเกินซีซีเครื่อง",
                    category = RiskCategory.DRIVETRAIN,
                    severity = RiskSeverity.WARNING,
                    metricValue = "${config.exhaustType.shortLabel} vs ${disp.roundToInt()} cc",
                    explanation = "ไอเสียระบายออกไม่ทัน ทำให้ความร้อนสะสมที่วาล์วไอเสียสูง",
                    recommendation = "เปลี่ยนเป็นท่อผ่าหมกหรือท่อสูตรคอโตที่เหมาะกับซีซี",
                    autoFix = AutoFixAction("เปลี่ยนเป็นท่อคอโตสนาม") {
                        it.copy(exhaustType = ExhaustType.OPEN_RACE)
                    }
                )
            )
        }

        // 11. RPM vs ECU limit reminder
        if (config.rpmLimiter > effectiveMaxRpm + 100 && config.ecuType == EcuType.STOCK) {
            list.add(
                RiskItem(
                    id = "ecu_rpm_lock",
                    title = "กล่องเดิมยังล็อกรอบที่ $effectiveMaxRpm RPM",
                    category = RiskCategory.VALVETRAIN,
                    severity = RiskSeverity.INFO,
                    metricValue = "ตั้ง ${config.rpmLimiter} RPM",
                    explanation = "แม้ตั้งรอบตัดสูงขึ้น แต่กล่องเดิมจะตัดรอบไว้เพื่อความปลอดภัยโรงงาน",
                    recommendation = "รีแมพหรือเปลี่ยนกล่องแต่ง Standalone เพื่อปลดรอบจริง",
                    autoFix = AutoFixAction("เปลี่ยนเป็นรีแมพกล่องเดิม") {
                        it.copy(ecuType = EcuType.REMAP)
                    }
                )
            )
        }

        return list
    }

    private fun buildAssemblySteps(
        platform: EnginePlatform,
        config: EngineConfig,
        totalStroke: Float,
        rodLength: Float,
        rodToStroke: Float,
        sleeveWall: Float,
        staticCr: Float,
        ptvClearance: Float,
        injectorDutyPct: Float,
        valveFloatRpm: Int,
        idealThrottleMm: Float,
        peakTorque: Float,
        stockPeakTorque: Float,
        exhaustRatio: Float
    ): List<AssemblyStep> {
        val boreOverLimit = config.boreMm > platform.maxBoreMm
        val needsCaseBore = config.boreMm + 4.5f > platform.stockCaseMaxSleeveOdMm
        val rodTooWeak = config.addedStrokeMm >= 5f && config.rodType == RodType.STOCK
        val needsSpacer = config.addedStrokeMm >= 3f && config.headSpacerMm < 1.0f

        return listOf(
            AssemblyStep(
                stepIndex = 1,
                partId = "crankcase",
                title = "1. แคร้งเครื่องและชุดลูกปืน",
                subtitle = "Crankcase & Bearings",
                partSummary = "โครงเครื่อง ${platform.name} (${platform.coolingLabel})",
                status = when {
                    boreOverLimit -> AssemblyStatus.CONFLICT
                    needsCaseBore -> AssemblyStatus.MOD_REQUIRED
                    else -> AssemblyStatus.FIT
                },
                clearanceNote = if (needsCaseBore) "ต้องคว้านเบ้าแคร้งรับปลอกสูบ ~${format1(config.boreMm + 5.2f)} mm"
                else "ใส่ปลอกสูบเข้าเบ้าแคร้งเดิมได้พอดี",
                torqueSpec = "น็อตแคร้งกลาง 10–12 Nm (M6)",
                warningTip = if (boreOverLimit) "ขนาดเกินขอบเขตรูน็อตเสาเสื้อสูบ ห้ามคว้านต่อ!"
                else "เป่าล้างเศษกลึงและเช็คแนวทางเดินน้ำมันให้สะอาด"
            ),
            AssemblyStep(
                stepIndex = 2,
                partId = "crankshaft",
                title = "2. ข้อเหวี่ยง ชัก และก้านสูบ",
                subtitle = "Crankshaft & Con-Rod",
                partSummary = "ชัก ${format1(totalStroke)} mm (+${format1(config.addedStrokeMm)}) · ${config.rodType.shortLabel}",
                status = when {
                    rodTooWeak -> AssemblyStatus.CONFLICT
                    config.addedStrokeMm >= 3f || rodToStroke < 1.56f -> AssemblyStatus.MOD_REQUIRED
                    else -> AssemblyStatus.FIT
                },
                clearanceNote = "ก้านยาว ${format1(rodLength)} mm · อัตราส่วน Rod/Stroke ${format2(rodToStroke)}",
                torqueSpec = "น็อตจานไฟ 42–48 Nm · น็อตเฟืองข้อเหวี่ยง 45–55 Nm",
                warningTip = if (config.addedStrokeMm >= 3f) "เช็คระยะปลายก้านและตุ้มข้อเหวี่ยงไม่ให้ชนผนังแคร้ง"
                else "ตรวจค่า Run-out ข้อเหวี่ยงไม่เกิน 0.03 mm"
            ),
            AssemblyStep(
                stepIndex = 3,
                partId = "cylinder_piston",
                title = "3. เสื้อสูบและชุดลูกสูบ",
                subtitle = "Cylinder & Piston Kit",
                partSummary = "ลูก ${format1(config.boreMm)} mm · ${config.pistonType.shortLabel} · ปะเก็น +${format1(config.headSpacerMm)} mm",
                status = when {
                    boreOverLimit || sleeveWall < 1.6f -> AssemblyStatus.CONFLICT
                    sleeveWall < 2.2f || needsSpacer -> AssemblyStatus.MOD_REQUIRED
                    else -> AssemblyStatus.FIT
                },
                clearanceNote = "ความหนาปลอกสูบ ~${format1(sleeveWall)} mm · กำลังอัด ${format1(staticCr)}:1",
                torqueSpec = "น็อตเสาเสื้อสูบ 22–26 Nm (ขันทแยงมุม 2 จังหวะ)",
                warningTip = "ตั้งปากแหวนสลับ 120° และชโลมน้ำมันเครื่องก่อนสวมกระบอกสูบ"
            ),
            AssemblyStep(
                stepIndex = 4,
                partId = "head_valves",
                title = "4. ฝาสูบ วาล์ว และพอร์ต",
                subtitle = "Cylinder Head & Valves",
                partSummary = "${platform.valvesCount} วาล์ว (+${format1(config.addedValveMm)} mm) · ${config.portingLevel.shortLabel}",
                status = when {
                    ptvClearance < 0.85f -> AssemblyStatus.CONFLICT
                    ptvClearance < 1.4f || config.addedValveMm >= 2f -> AssemblyStatus.MOD_REQUIRED
                    else -> AssemblyStatus.FIT
                },
                clearanceNote = "ระยะหลบวาล์วถึงหัวลูก ~${format2(ptvClearance)} mm",
                torqueSpec = "น็อตฝาสูบ 20–24 Nm · เช็คบ่าวาล์วไม่รั่วซึม",
                warningTip = "ทดลองหมุนข้อเหวี่ยงเปล่า 2 รอบเพื่อยืนยันวาล์วไม่ติดหัวลูก"
            ),
            AssemblyStep(
                stepIndex = 5,
                partId = "cam_springs",
                title = "5. แคมชาร์ฟและสปริงวาล์ว",
                subtitle = "Camshaft & Valve Springs",
                partSummary = "${config.camProfile.shortLabel} (Lift ${format1(config.camProfile.liftMm)} mm) · ${config.valveSpringType.shortLabel}",
                status = when {
                    config.rpmLimiter > valveFloatRpm + 300 -> AssemblyStatus.CONFLICT
                    config.camProfile.ordinal >= CamProfile.RACE.ordinal -> AssemblyStatus.MOD_REQUIRED
                    else -> AssemblyStatus.FIT
                },
                clearanceNote = "ระยะยกวาล์ว ${format1(config.camProfile.liftMm)} mm · รอบวาล์วลอย ~$valveFloatRpm RPM",
                torqueSpec = "เฟืองโซ่ราวลิ้น 12–16 Nm (แต้มน้ำยากันคลาย)",
                warningTip = "ตั้งมาร์กเฟืองแคมและระยะห่างวาล์วไอดี 0.08–0.12 / ไอเสีย 0.12–0.18 mm"
            ),
            AssemblyStep(
                stepIndex = 6,
                partId = "fuel_ecu",
                title = "6. ลิ้นเร่ง หัวฉีด และกล่อง ECU",
                subtitle = "Intake, Injector & ECU",
                partSummary = "ลิ้น ${format1(config.throttleBodyMm)} mm · หัวฉีด ${config.injectorCc.roundToInt()} cc · ${config.ecuType.shortLabel}",
                status = when {
                    injectorDutyPct > 98f -> AssemblyStatus.CONFLICT
                    injectorDutyPct > 84f || abs(config.throttleBodyMm - idealThrottleMm) > 6f -> AssemblyStatus.MOD_REQUIRED
                    else -> AssemblyStatus.FIT
                },
                clearanceNote = "Duty Cycle ${injectorDutyPct.roundToInt()}% · น้ำมัน ${config.fuelType.shortLabel}",
                torqueSpec = "น็อตคอหรีด 9–11 Nm · เช็คโอริงหัวฉีดไม่พับ",
                warningTip = "เช็ค TPS 0% หลังขันยึดลิ้นเร่ง และตรวจสอบรอยรั่วลมไอดี"
            ),
            AssemblyStep(
                stepIndex = 7,
                partId = "exhaust_clutch",
                title = "7. ท่อไอเสีย ระบบระบาย และคลัตช์",
                subtitle = "Exhaust, Cooling & Clutch",
                partSummary = "${config.exhaustType.shortLabel} · ${config.coolingType.shortLabel} · ${config.clutchType.shortLabel}",
                status = when {
                    peakTorque > stockPeakTorque * config.clutchType.torqueCapacityMultiplier -> AssemblyStatus.MOD_REQUIRED
                    exhaustRatio < 0.88f -> AssemblyStatus.MOD_REQUIRED
                    else -> AssemblyStatus.FIT
                },
                clearanceNote = "รองรับแรงบิด ${format1(peakTorque)} Nm · ท่อระบายตามซีซี",
                torqueSpec = "น็อตคอท่อ 14–18 Nm · น็อตเรือนคลัตช์ 40–48 Nm",
                warningTip = "อุ่นเครื่องตรวจรั่วคอท่อและระดับน้ำยา/น้ำมันเครื่องก่อนกดไดโน"
            )
        )
    }

    private fun computeDynoAlert(
        config: EngineConfig,
        valveFloatRpm: Int,
        meanPistonSpeed: Float,
        injectorDutyPct: Float,
        staticCr: Float,
        estimatedPeakTempC: Float
    ): Pair<String, Int>? {
        val safeStaticCr = when (config.fuelType) {
            FuelType.GAS_91 -> 10.6f
            FuelType.GAS_95 -> 11.6f
            FuelType.E20 -> 12.4f
            FuelType.E85 -> 14.3f
            FuelType.RACE_100 -> 14.0f
        }
        return when {
            config.rpmLimiter > valveFloatRpm + 300 ->
                "เสี่ยงวาล์วลอย/วาล์วชนหัวลูกที่ ${valveFloatRpm} RPM!" to valveFloatRpm
            staticCr > safeStaticCr + 1.0f ->
                "ตรวจพบอาการน็อก/เขกหนักช่วงรอบกลาง (${(config.rpmLimiter * 0.62f).roundToInt()} RPM)!" to (config.rpmLimiter * 0.62f).roundToInt()
            injectorDutyPct > 98f ->
                "หัวฉีดจ่ายไม่ทัน (น้ำมันบางจัด) เกิน ${(config.rpmLimiter * 0.82f).roundToInt()} RPM!" to (config.rpmLimiter * 0.82f).roundToInt()
            meanPistonSpeed > config.pistonType.maxSafeSpeedMs + 2.0f ->
                "ความเร็วลูกสูบเกินลิมิตวัสดุที่ ${(config.rpmLimiter * 0.88f).roundToInt()} RPM!" to (config.rpmLimiter * 0.88f).roundToInt()
            estimatedPeakTempC > 152f ->
                "ความร้อนสะสมทะลุขีดปลอดภัย (${estimatedPeakTempC.roundToInt()}°C)!" to (config.rpmLimiter * 0.90f).roundToInt()
            else -> null
        }
    }

    fun format1(value: Float): String = String.format("%.1f", value)
    fun format2(value: Float): String = String.format("%.2f", value)
}
