package com.example.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object EcuMapEngine {

    private val DEFAULT_TPS_AXIS = listOf(5, 15, 25, 40, 55, 70, 85, 100)
    private val DEFAULT_MAP_AXIS = listOf(28, 38, 50, 62, 74, 84, 94, 102)

    fun loadAxisFor(strategy: EcuLoadStrategy): List<Int> = when (strategy) {
        EcuLoadStrategy.SPEED_DENSITY -> DEFAULT_MAP_AXIS
        EcuLoadStrategy.ALPHA_N, EcuLoadStrategy.HYBRID -> DEFAULT_TPS_AXIS
    }

    fun defaultRpmAxisFor(platform: EnginePlatform, config: EngineConfig): List<Int> {
        val topRpm = max(config.rpmLimiter, platform.stockRedlineRpm + 500).coerceIn(8500, 14500)
        val minRpm = 1500
        val count = 10
        val step = (topRpm - minRpm).toFloat() / (count - 1)
        return (0 until count).map { idx ->
            val raw = minRpm + idx * step
            ((raw / 100f).roundToInt() * 100)
        }
    }

    fun defaultCalibration(
        platform: EnginePlatform,
        config: EngineConfig,
        enabled: Boolean = false
    ): EcuCalibration {
        val rpmAxis = defaultRpmAxisFor(platform, config)
        val loadAxis = DEFAULT_TPS_AXIS
        val isE85 = config.fuelType == FuelType.E85
        val peakRpm = platform.stockPeakHpRpm + config.camProfile.peakRpmShift * 0.6f
        val dispRatio = (EnginePhysicsCalculator.displacementCc(
            config.boreMm,
            platform.stockStrokeMm + config.addedStrokeMm
        ) / platform.stockDisplacementCc).coerceIn(0.95f, 1.85f)

        val veBonus = (config.camProfile.veBonus + config.portingLevel.veBonus +
            config.exhaustType.veBonus) * 100f

        val fuelVe = loadAxis.mapIndexed { rIdx, _ ->
            val loadFrac = rIdx.toFloat() / (loadAxis.size - 1)
            rpmAxis.map { rpm ->
                val rpmDelta = abs(rpm - peakRpm) / max(2200f, peakRpm * 0.55f)
                val breathCurve = (1.0f - rpmDelta * rpmDelta * 0.24f).coerceIn(0.68f, 1.0f)
                val base = 58f + loadFrac * 36f
                val camLiftEffect = veBonus * (0.35f + 0.65f * loadFrac)
                val value = (base * breathCurve + camLiftEffect * (0.65f + 0.35f * breathCurve))
                    .coerceIn(48f, 138f)
                round1(value)
            }
        }

        // Higher compression needs slightly less timing; E85 tolerates more advance
        val fuelTimingOffset = when (config.fuelType) {
            FuelType.GAS_91 -> -2.0f
            FuelType.GAS_95 -> 0.0f
            FuelType.E20 -> 1.2f
            FuelType.E85 -> 3.0f
            FuelType.RACE_100 -> 2.5f
        }
        val crPenalty = ((platform.stockCompressionRatio - 10.0f) * 0.8f +
            config.pistonType.domeCcOffset * 1.1f).coerceIn(-1.5f, 4.5f)
        val dispPenalty = ((dispRatio - 1f) * 2.5f).coerceIn(0f, 3.0f)

        val ignition = loadAxis.mapIndexed { rIdx, _ ->
            val loadFrac = rIdx.toFloat() / (loadAxis.size - 1)
            rpmAxis.mapIndexed { cIdx, _ ->
                val rpmFrac = cIdx.toFloat() / (rpmAxis.size - 1)
                // Cruise/low-load wants higher advance; WOT pulls timing back for knock margin
                val cruiseBonus = (1f - loadFrac) * 9.5f
                val rpmCurve = 14f + rpmFrac * 18.5f
                val deg = (rpmCurve + cruiseBonus + fuelTimingOffset - crPenalty - dispPenalty)
                    .coerceIn(8f, 42f)
                round1(deg)
            }
        }

        val targetAfr = loadAxis.mapIndexed { rIdx, _ ->
            val loadFrac = rIdx.toFloat() / (loadAxis.size - 1)
            rpmAxis.map {
                val afr = if (isE85) {
                    // E85 cruise ~9.8, WOT ~8.4
                    9.8f - loadFrac * 1.4f
                } else {
                    // Petrol cruise ~14.2-14.5, WOT ~12.7-12.9
                    14.4f - loadFrac * 1.65f
                }
                round1(afr)
            }
        }

        val deadTime = when {
            config.injectorCc >= 240f -> 1.05f
            config.injectorCc >= 180f -> 0.92f
            else -> 0.82f
        }

        return EcuCalibration(
            enabled = enabled,
            loadStrategy = EcuLoadStrategy.ALPHA_N,
            cutMode = if (config.ecuType == EcuType.STANDALONE) RevLimitCutMode.HARD_CUT else RevLimitCutMode.SOFT_CUT,
            rpmAxis = rpmAxis,
            loadAxis = loadAxis,
            fuelVeMap = fuelVe,
            ignitionMap = ignition,
            targetAfrMap = targetAfr,
            injectorDeadTimeMs = deadTime,
            ectEnrichPct = 6.0f,
            iatTrimPct = 0.0f,
            launchControlEnabled = false,
            launchControlRpm = (platform.stockPeakHpRpm * 0.72f).roundToInt().coerceIn(4500, 8500),
            quickShiftEnabled = false,
            quickShiftCutMs = 65
        )
    }

    /**
     * Simulates wideband O2 closed-loop auto-tuning by shifting Fuel VE cells toward Target AFR
     * based on the current hardware displacement, cam, exhaust, and injector capacity.
     */
    fun cellLockKey(mapType: EcuMapType, row: Int, col: Int): String = "${mapType.name}:$row:$col"

    fun autoTuneFuelMap(
        calibration: EcuCalibration,
        platform: EnginePlatform,
        config: EngineConfig,
        lockedCells: Set<String> = emptySet()
    ): EcuCalibration {
        val totalStroke = platform.stockStrokeMm + config.addedStrokeMm
        val dispRatio = (EnginePhysicsCalculator.displacementCc(config.boreMm, totalStroke) /
            platform.stockDisplacementCc).coerceIn(0.9f, 2.0f)
        val idealAfrWot = if (config.fuelType == FuelType.E85) 8.4f else 12.7f
        val hwVeGain = 1f + config.camProfile.veBonus + config.portingLevel.veBonus +
            config.exhaustType.veBonus
        val peakRpm = platform.stockPeakHpRpm + config.camProfile.peakRpmShift * 0.65f

        val nextVe = calibration.fuelVeMap.mapIndexed { rIdx, row ->
            val loadFrac = rIdx.toFloat() / max(1, calibration.fuelVeMap.size - 1)
            row.mapIndexed { cIdx, currentVe ->
                val rpm = calibration.rpmAxis.getOrElse(cIdx) { 6000 }.toFloat()
                val targetAfr = calibration.targetAfrMap.getOrNull(rIdx)?.getOrNull(cIdx) ?: idealAfrWot
                val stoich = config.fuelType.stoichAfr
                val rpmDelta = abs(rpm - peakRpm) / max(2400f, peakRpm * 0.58f)
                val breathCurve = (1.0f - rpmDelta * rpmDelta * 0.22f).coerceIn(0.68f, 1.0f)
                val physicsTargetVe = (58f + loadFrac * 37f) * breathCurve *
                    (0.88f + (hwVeGain - 1f) * (0.45f + 0.55f * loadFrac) * 1.6f) *
                    (1f + (dispRatio - 1f) * 0.08f) *
                    (stoich / max(7.6f, targetAfr)).coerceIn(0.88f, 1.18f) *
                    (1f + calibration.iatTrimPct / 100f)

                val lockKey = cellLockKey(EcuMapType.FUEL_VE, rIdx, cIdx)
                if (lockKey in lockedCells) {
                    currentVe
                } else {
                    val blended = currentVe + ((physicsTargetVe - currentVe) * 0.72f).coerceIn(-12f, 12f)
                    round1(blended.coerceIn(48f, 140f))
                }
            }
        }
        return calibration.copy(
            enabled = true,
            fuelVeMap = nextVe,
            autoTuneIterations = calibration.autoTuneIterations + 1
        )
    }

    /** 3x3 Gaussian smoothing kernel to remove sharp spikes across fuel/ignition cells. */
    fun smoothMap(
        grid: List<List<Float>>,
        minVal: Float,
        maxVal: Float,
        mapType: EcuMapType? = null,
        lockedCells: Set<String> = emptySet()
    ): List<List<Float>> {
        val rows = grid.size
        if (rows == 0) return grid
        val cols = grid[0].size
        return List(rows) { r ->
            List(cols) { c ->
                if (mapType != null && cellLockKey(mapType, r, c) in lockedCells) {
                    grid[r][c]
                } else {
                    var weightedSum = 0f
                    var totalWeight = 0f
                    for (dr in -1..1) {
                        for (dc in -1..1) {
                            val nr = r + dr
                            val nc = c + dc
                            if (nr in 0 until rows && nc in 0 until cols) {
                                val w = when {
                                    dr == 0 && dc == 0 -> 4f
                                    dr == 0 || dc == 0 -> 2f
                                    else -> 1f
                                }
                                weightedSum += grid[nr][nc] * w
                                totalWeight += w
                            }
                        }
                    }
                    round1((weightedSum / max(1f, totalWeight)).coerceIn(minVal, maxVal))
                }
            }
        }
    }

    fun scaleGrid(
        grid: List<List<Float>>,
        factor: Float,
        minVal: Float,
        maxVal: Float
    ): List<List<Float>> = grid.map { row ->
        row.map { v -> round1((v * factor).coerceIn(minVal, maxVal)) }
    }

    fun offsetGrid(
        grid: List<List<Float>>,
        delta: Float,
        minVal: Float,
        maxVal: Float,
        mapType: EcuMapType? = null,
        lockedCells: Set<String> = emptySet()
    ): List<List<Float>> = grid.mapIndexed { r, row ->
        row.mapIndexed { c, v ->
            if (mapType != null && cellLockKey(mapType, r, c) in lockedCells) v
            else round1((v + delta).coerceIn(minVal, maxVal))
        }
    }

    /** Returns signed difference (current - baseline) for Diff View display. */
    fun diffGrid(
        current: List<List<Float>>,
        baseline: List<List<Float>>
    ): List<List<Float>> = current.mapIndexed { r, row ->
        row.mapIndexed { c, v ->
            val b = baseline.getOrNull(r)?.getOrNull(c) ?: v
            round1(v - b)
        }
    }

    fun updateCell(
        grid: List<List<Float>>,
        row: Int,
        col: Int,
        newValue: Float,
        minVal: Float,
        maxVal: Float
    ): List<List<Float>> = grid.mapIndexed { r, rowValues ->
        if (r != row) rowValues else rowValues.mapIndexed { c, value ->
            if (c != col) value else round1(newValue.coerceIn(minVal, maxVal))
        }
    }

    fun voltageDeadTimeCurve(deadTimeAt14V: Float): List<EcuVoltageDeadTime> = listOf(
        EcuVoltageDeadTime(10.0f, round2(deadTimeAt14V * 1.48f)),
        EcuVoltageDeadTime(12.0f, round2(deadTimeAt14V * 1.18f)),
        EcuVoltageDeadTime(13.5f, round2(deadTimeAt14V * 1.04f)),
        EcuVoltageDeadTime(14.0f, round2(deadTimeAt14V)),
        EcuVoltageDeadTime(15.0f, round2(deadTimeAt14V * 0.92f)),
        EcuVoltageDeadTime(16.0f, round2(deadTimeAt14V * 0.85f))
    )

    fun evaluateImpact(
        calibration: EcuCalibration?,
        platform: EnginePlatform,
        config: EngineConfig,
        staticCr: Float
    ): EcuImpactAnalysis {
        if (calibration == null || !calibration.enabled) {
            return EcuImpactAnalysis(
                active = false,
                avgWotVePct = 0f,
                avgWotTimingDeg = 0f,
                mbtTargetTimingDeg = 0f,
                knockMarginDeg = 0f,
                avgWotTargetAfr = if (config.fuelType == FuelType.E85) 8.4f else 12.6f,
                powerMultiplier = 1.0f,
                torqueMultiplier = 1.0f,
                tempDeltaC = 0f,
                dutyCycleDeltaPct = 0f,
                isKnockRisk = false,
                isLeanRisk = false,
                isOverRich = false,
                statusLabel = "ปิดใช้งานตารางจูน (ใช้ค่ามาตรฐาน)",
                summaryNote = "เปิดสวิตช์ ECU Studio เพื่อนำตาราง VE / Ignition / AFR ไปคำนวณแรงม้าและไดโนจริง",
                voltageCurve = voltageDeadTimeCurve(0.85f)
            )
        }

        val lastRow = calibration.fuelVeMap.lastIndex.coerceAtLeast(0)
        val wotVeRow = calibration.fuelVeMap[lastRow]
        val wotIgnRow = calibration.ignitionMap[lastRow]
        val wotAfrRow = calibration.targetAfrMap[lastRow]
        val highStart = (wotVeRow.size / 2).coerceAtLeast(0)

        val avgWotVe = wotVeRow.subList(highStart, wotVeRow.size).average().toFloat()
        val avgWotIgn = wotIgnRow.subList(highStart, wotIgnRow.size).average().toFloat()
        val avgWotAfr = wotAfrRow.subList(highStart, wotAfrRow.size).average().toFloat()

        val fuelKnockAllowance = when (config.fuelType) {
            FuelType.GAS_91 -> -2.5f
            FuelType.GAS_95 -> 0.0f
            FuelType.E20 -> 1.5f
            FuelType.E85 -> 3.8f
            FuelType.RACE_100 -> 3.2f
        }
        val mbtTiming = (28.5f + fuelKnockAllowance - (staticCr - 10.2f).coerceAtLeast(0f) * 1.1f)
            .coerceIn(18f, 36f)
        val maxSafeTiming = mbtTiming + 3.0f
        val knockMargin = maxSafeTiming - avgWotIgn
        val isKnockRisk = knockMargin < 0f

        val idealAfr = if (config.fuelType == FuelType.E85) 8.4f else 12.6f
        val stoichAfr = config.fuelType.stoichAfr
        val isLeanRisk = avgWotAfr > idealAfr + 0.9f
        val isOverRich = avgWotAfr < idealAfr - 0.8f

        // Compute power & torque multipliers from AFR, Ignition MBT delta, and VE calibration
        val timingDiff = avgWotIgn - mbtTiming
        val timingFactor = when {
            timingDiff < -8f -> 0.89f
            timingDiff < 0f -> 1f + timingDiff * 0.011f
            timingDiff <= 2.5f -> 1.0f + timingDiff * 0.006f
            timingDiff <= 5.5f -> 0.985f - (timingDiff - 2.5f) * 0.016f
            else -> 0.88f
        }
        val afrFactor = when {
            avgWotAfr > stoichAfr - 0.2f -> 0.91f
            avgWotAfr > idealAfr + 0.9f -> 0.96f
            avgWotAfr < idealAfr - 0.9f -> 0.94f
            else -> 1.018f - abs(avgWotAfr - idealAfr) * 0.015f
        }
        val veRef = 94f + (config.camProfile.veBonus + config.portingLevel.veBonus + config.exhaustType.veBonus) * 65f
        val veTrimRatio = (avgWotVe / max(60f, veRef)).coerceIn(0.82f, 1.14f)
        val fuelDemandDelta = ((idealAfr / max(7.6f, avgWotAfr)) - 1f) * 100f +
            (veTrimRatio - 1f) * 65f +
            (calibration.ectEnrichPct * 0.25f) +
            (calibration.iatTrimPct * 0.4f)

        val powerMult = (timingFactor * afrFactor * (0.94f + veTrimRatio * 0.06f)).coerceIn(0.78f, 1.12f)
        val torqueMult = (timingFactor * afrFactor * (0.92f + veTrimRatio * 0.08f)).coerceIn(0.78f, 1.12f)
        val tempDelta = (if (isLeanRisk) 16f else 0f) +
            (if (isKnockRisk) 14f else 0f) +
            (if (avgWotAfr < idealAfr - 0.5f) -6f else 0f) +
            ((avgWotIgn - mbtTiming).coerceAtLeast(0f) * 2.1f)

        val statusLabel = when {
            isKnockRisk -> "เตือน! เสี่ยงน็อก/เขก (ไฟแก่เกิน)"
            isLeanRisk -> "เตือน! น้ำมันบางช่วงรอบสูง"
            isOverRich -> "น้ำมันหนาเกินกำลังตกเล็กน้อย"
            else -> "แมปกล่องสวยสมดุล พร้อมเทสไดโน"
        }

        val summary = when {
            isKnockRisk -> "ไฟแก่กว่าค่าปลอดภัย ${String.format("%.1f", -knockMargin)}° ควรลดไฟช่วง 70–100% หรือเติม E85/ออกเทนสูง"
            isLeanRisk -> "Target AFR เฉลี่ย ${String.format("%.1f", avgWotAfr)}:1 บางเกินไป อาจทำให้หัวลูกสูบร้อนจัด"
            isOverRich -> "Target AFR เฉลี่ย ${String.format("%.1f", avgWotAfr)}:1 หนาไปเล็กน้อย ควรจูนเข้าใกล้ ${String.format("%.1f", idealAfr)}:1"
            else -> "WOT VE ${String.format("%.1f", avgWotVe)}% · ไฟเฉลี่ย ${String.format("%.1f", avgWotIgn)}° · เผื่อเขก +${String.format("%.1f", knockMargin)}°"
        }

        return EcuImpactAnalysis(
            active = true,
            avgWotVePct = avgWotVe,
            avgWotTimingDeg = avgWotIgn,
            mbtTargetTimingDeg = mbtTiming,
            knockMarginDeg = knockMargin,
            avgWotTargetAfr = avgWotAfr,
            powerMultiplier = powerMult,
            torqueMultiplier = torqueMult,
            tempDeltaC = tempDelta,
            dutyCycleDeltaPct = fuelDemandDelta,
            isKnockRisk = isKnockRisk,
            isLeanRisk = isLeanRisk,
            isOverRich = isOverRich,
            statusLabel = statusLabel,
            summaryNote = summary,
            voltageCurve = voltageDeadTimeCurve(calibration.injectorDeadTimeMs)
        )
    }

    /** Generates a TunerPro / Excel-friendly CSV string for any ECU table. */
    fun toCsv(
        calibration: EcuCalibration,
        mapType: EcuMapType,
        platform: EnginePlatform
    ): String {
        val grid = when (mapType) {
            EcuMapType.FUEL_VE -> calibration.fuelVeMap
            EcuMapType.IGNITION_BTDC -> calibration.ignitionMap
            EcuMapType.TARGET_AFR -> calibration.targetAfrMap
        }
        val sb = StringBuilder()
        sb.appendLine("# MotoTune ECU Studio Export")
        sb.appendLine("# Bike: ${platform.name} (${platform.yearLabel}) [${platform.partPrefix}]")
        sb.appendLine("# Table: ${mapType.label} (${mapType.unit})")
        sb.appendLine("# Load Strategy: ${calibration.loadStrategy.label}")
        sb.appendLine("# Injector Dead Time @14V: ${calibration.injectorDeadTimeMs} ms")
        sb.appendLine("# Cut Mode: ${calibration.cutMode.label}")
        sb.appendLine()
        sb.append("${calibration.loadStrategy.axisUnit} \\ RPM,")
        sb.appendLine(calibration.rpmAxis.joinToString(","))
        calibration.loadAxis.forEachIndexed { rIdx, loadVal ->
            sb.append(loadVal)
            sb.append(",")
            sb.appendLine(grid[rIdx].joinToString(",") { String.format("%.1f", it) })
        }
        return sb.toString()
    }

    /**
     * Authentic Honda Keihin / Shindengen K-Line DLC packet checksum:
     * CS = (0x100 - (sum(bytes) mod 0x100)) mod 0x100
     */
    fun calculateKLineChecksum(bytesWithoutCs: List<Int>): Int {
        val sum = bytesWithoutCs.sum() and 0xFF
        return (0x100 - sum) and 0xFF
    }

    fun formatHexPacket(bytes: List<Int>): String =
        bytes.joinToString(" ") { String.format("%02X", it and 0xFF) }

    fun findCellForRpm(rpmAxis: List<Int>, rpm: Int): Int {
        if (rpmAxis.isEmpty()) return 0
        var bestIdx = 0
        var bestDiff = Int.MAX_VALUE
        rpmAxis.forEachIndexed { idx, axisRpm ->
            val diff = abs(axisRpm - rpm)
            if (diff < bestDiff) {
                bestDiff = diff
                bestIdx = idx
            }
        }
        return bestIdx
    }

    private fun round1(v: Float): Float = (v * 10f).roundToInt() / 10f
    private fun round2(v: Float): Float = (v * 100f).roundToInt() / 100f
}
