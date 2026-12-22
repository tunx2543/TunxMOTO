package com.example.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class RidingStance(
    val label: String,
    val shortLabel: String,
    val cdAMultiplier: Float
) {
    UPRIGHT("นั่งตรงทั่วไป", "นั่งตรง", 1.0f),
    HALF_TUCK("หมอบครึ่งตัว", "กึ่งหมอบ", 0.86f),
    FULL_TUCK("หมอบเต็มติดถัง (Aero)", "หมอบเต็ม", 0.72f)
}

enum class CvtTuneMode(
    val label: String,
    val shortLabel: String,
    val accelBonus: Float,
    val topRatioScale: Float
) {
    TORQUE("เน้นต้น (เม็ดเบา)", "ต้นจัด", 1.07f, 1.06f),
    BALANCED("สมดุล (ชามแต่งกลาง)", "สมดุล", 1.03f, 0.98f),
    TOP_SPEED("เน้นปลาย (ชามขูด+เม็ดหนัก)", "ไหลปลาย", 0.97f, 0.89f)
}

data class SpeedTestConditions(
    val riderWeightKg: Float = 65f,
    val ridingStance: RidingStance = RidingStance.HALF_TUCK,
    val windKmh: Float = 0f, // positive = tailwind, negative = headwind
    val roadSlopePct: Float = 0f, // positive = uphill, negative = downhill
    val frontSprocketTeeth: Int = 14,
    val rearSprocketTeeth: Int = 36,
    val cvtTuneMode: CvtTuneMode = CvtTuneMode.BALANCED,
    val shiftTimeSec: Float = 0.22f
)

data class SpeedSample(
    val timeSec: Float,
    val speedKmh: Float,
    val distanceM: Float,
    val rpm: Int,
    val gear: Int,
    val accelG: Float,
    val wheelHp: Float,
    val aeroDragHp: Float
)

data class SpeedTestResult(
    val conditions: SpeedTestConditions,
    val samples: List<SpeedSample>,
    val time0To60Sec: Float,
    val time0To100Sec: Float?,
    val time60To100Sec: Float?,
    val time200mSec: Float,
    val trap200mKmh: Float,
    val time400mSec: Float,
    val trap400mKmh: Float,
    val time1000mSec: Float,
    val trap1000mKmh: Float,
    val topSpeedKmh: Float,
    val topSpeedRpm: Int,
    val topSpeedGear: Int,
    val topSpeedLimitReason: String,
    val effectiveWheelHpAtTop: Float,
    val aeroDragHpAtTop: Float,
    val rollingDragHpAtTop: Float,
    val totalMassKg: Float,
    val effectiveCdA: Float,
    val powerToWeightHpPer100Kg: Float,
    val maxGForce: Float,
    val shiftTimesSec: List<Float>,
    val topSpeedSpeedoKmh: Float = 0f,
    val trap200mSpeedoKmh: Float = 0f,
    val trap400mSpeedoKmh: Float = 0f,
    val trap1000mSpeedoKmh: Float = 0f
)

object SpeedTestSimulator {

    /** Typical factory motorcycle speedometer reads ~9.5% higher than true GPS speed. */
    const val SPEEDO_OVERREAD_FACTOR = 1.095f

    fun gpsToSpeedoKmh(gpsKmh: Float): Float = gpsKmh * SPEEDO_OVERREAD_FACTOR

    private const val AIR_DENSITY = 1.184f // kg/m^3 at ~25-28°C (Thailand ambient)
    private const val GRAVITY = 9.81f
    private const val ROLLING_COEFF = 0.017f // motorcycle street tire Crr
    private const val DT = 0.04f // seconds integration step
    private const val MAX_SIM_TIME = 45.0f

    fun defaultConditionsFor(platform: EnginePlatform): SpeedTestConditions = SpeedTestConditions(
        riderWeightKg = 65f,
        ridingStance = RidingStance.HALF_TUCK,
        windKmh = 0f,
        roadSlopePct = 0f,
        frontSprocketTeeth = platform.drivetrain.stockFrontSprocket,
        rearSprocketTeeth = platform.drivetrain.stockRearSprocket,
        cvtTuneMode = CvtTuneMode.BALANCED,
        shiftTimeSec = 0.22f
    )

    fun simulate(
        simulation: SimulationResult,
        conditions: SpeedTestConditions
    ): SpeedTestResult {
        val platform = simulation.platform
        val dtSpec = platform.drivetrain
        val curve = simulation.dynoCurve
        val maxEngineRpm = min(
            simulation.config.rpmLimiter,
            platform.stockRedlineRpm + simulation.config.ecuType.maxSupportedRpm + 250
        ).coerceAtLeast(6000)

        val totalMassKg = platform.bikeDryWeightKg + 6.5f + conditions.riderWeightKg // bike + fuel/oil + rider
        val effectiveCdA = dtSpec.baseCdA * conditions.ridingStance.cdAMultiplier
        val windMs = conditions.windKmh / 3.6f // + tailwind, - headwind
        val slopeSin = (conditions.roadSlopePct / 100f).coerceIn(-0.15f, 0.15f)
        val drivetrainEff = (1f - platform.drivetrainLossPct).coerceIn(0.72f, 0.90f)
        val tireCirc = dtSpec.tireCircumferenceM

        val finalSprocketRatio = if (dtSpec.isCvt) {
            dtSpec.gearRatios.first() * conditions.cvtTuneMode.topRatioScale
        } else {
            conditions.rearSprocketTeeth.toFloat() / max(10, conditions.frontSprocketTeeth)
        }

        val effectiveGearRatios = if (dtSpec.isCvt) {
            listOf(finalSprocketRatio)
        } else {
            dtSpec.gearRatios.map { it * dtSpec.primaryRatio * finalSprocketRatio }
        }

        fun torqueAtRpm(rpm: Int): Float {
            if (curve.isEmpty()) return 8f
            val clamped = rpm.coerceIn(curve.first().rpm, curve.last().rpm)
            val idx = curve.indexOfFirst { it.rpm >= clamped }.coerceAtLeast(1)
            val p1 = curve[idx - 1]
            val p2 = curve[idx]
            val span = max(1, p2.rpm - p1.rpm)
            val t = (clamped - p1.rpm).toFloat() / span
            return p1.tunedTorqueNm + (p2.tunedTorqueNm - p1.tunedTorqueNm) * t
        }

        fun rpmForSpeed(vMs: Float, gearIdx: Int): Int {
            val totalRatio = effectiveGearRatios[gearIdx]
            val wheelRpm = (vMs / max(0.5f, tireCirc)) * 60f
            return (wheelRpm * totalRatio).roundToInt().coerceAtLeast(1800)
        }

        fun speedForRpm(rpm: Int, gearIdx: Int): Float {
            val totalRatio = effectiveGearRatios[gearIdx]
            val wheelRps = (rpm / 60f) / totalRatio
            return wheelRps * tireCirc
        }

        var vMs = 0f
        var distM = 0f
        var tSec = 0f
        var gearIdx = 0
        var shiftPause = 0f
        var maxG = 0f
        var peakSpeedMs = 0f
        var peakSpeedRpm = 2500
        var peakSpeedGear = 1
        var aeroHpAtPeak = 0f
        var rollingHpAtPeak = 0f
        var wheelHpAtPeak = 0f
        var hitRevLimiter = false

        var t60: Float? = null
        var t100: Float? = null
        var t200m: Float? = null
        var trap200m = 0f
        var t400m: Float? = null
        var trap400m = 0f
        var t1000m: Float? = null
        var trap1000m = 0f

        val shiftTimes = mutableListOf<Float>()
        val samples = mutableListOf<SpeedSample>()

        val shiftPointRpm = max(
            simulation.peakHpRpm + 250,
            (maxEngineRpm * 0.94f).roundToInt()
        ).coerceAtMost(maxEngineRpm - 100)

        var step = 0
        while (tSec <= MAX_SIM_TIME) {
            val vKmh = vMs * 3.6f

            // Determine RPM & Gear
            val currentRpm: Int
            if (dtSpec.isCvt) {
                // CVT smoothly holds near peak torque -> peak HP band as speed rises
                val minCvtSpeed = speedForRpm((maxEngineRpm * 0.72f).roundToInt(), 0)
                val targetRpm = when {
                    vMs < 2.0f -> 3800 + (vMs * 1600f).roundToInt()
                    vMs < minCvtSpeed -> {
                        val frac = (vMs / max(1f, minCvtSpeed)).coerceIn(0f, 1f)
                        val startRpm = (simulation.peakTorqueRpm * conditions.cvtTuneMode.accelBonus).roundToInt()
                        (startRpm + (simulation.peakHpRpm - startRpm) * frac * 0.85f).roundToInt()
                    }
                    else -> rpmForSpeed(vMs, 0)
                }
                currentRpm = targetRpm.coerceIn(2200, maxEngineRpm + 50)
            } else {
                val rawRpm = rpmForSpeed(vMs, gearIdx)
                if (rawRpm >= shiftPointRpm && gearIdx < effectiveGearRatios.lastIndex && shiftPause <= 0f) {
                    gearIdx++
                    shiftPause = conditions.shiftTimeSec
                    shiftTimes.add(tSec)
                }
                currentRpm = rpmForSpeed(vMs, gearIdx).coerceIn(2200, maxEngineRpm + 50)
            }

            // Wheel drive force (N)
            val engineTqNm = torqueAtRpm(currentRpm)
            val revCut = if (currentRpm >= maxEngineRpm) {
                hitRevLimiter = true
                0.08f
            } else 1.0f

            val effectiveForceN = if (shiftPause > 0f) {
                shiftPause -= DT
                0f
            } else if (dtSpec.isCvt) {
                // Power-based CVT effective force accounting for smooth variator ratio
                val engineHp = (engineTqNm * currentRpm) / 7127f
                val wheelWatts = (engineHp * 745.7f * drivetrainEff * revCut)
                val lowEndCvtBoost = if (vMs < 8f) conditions.cvtTuneMode.accelBonus else 1.0f
                val maxLaunchForce = totalMassKg * GRAVITY * 0.58f // rear tire traction cap
                val rawForce = wheelWatts / max(3.6f, vMs) * lowEndCvtBoost
                min(rawForce, maxLaunchForce)
            } else {
                val totalRatio = effectiveGearRatios[gearIdx]
                val wheelRadiusM = tireCirc / (2f * Math.PI.toFloat())
                val wheelTorque = engineTqNm * totalRatio * drivetrainEff * revCut
                val rawForce = wheelTorque / max(0.20f, wheelRadiusM)
                val maxLaunchForce = totalMassKg * GRAVITY * 0.65f
                min(rawForce, maxLaunchForce)
            }

            // Resistance forces (N)
            val relAirMs = max(0f, vMs - windMs)
            val aeroDragN = 0.5f * AIR_DENSITY * effectiveCdA * relAirMs * relAirMs
            val rollingN = totalMassKg * GRAVITY * ROLLING_COEFF
            val slopeN = totalMassKg * GRAVITY * slopeSin

            val netForceN = effectiveForceN - aeroDragN - rollingN - slopeN
            // Account for ~6% rotational inertia of wheels, crank, clutch
            val effMassKg = totalMassKg * (if (gearIdx == 0) 1.12f else 1.06f)
            val accelMs2 = netForceN / effMassKg
            val accelG = accelMs2 / GRAVITY

            val wheelHp = (effectiveForceN * max(0.5f, vMs)) / 745.7f
            val aeroHp = (aeroDragN * max(0f, vMs)) / 745.7f
            val rollHp = (rollingN * max(0f, vMs)) / 745.7f

            if (accelG > maxG) maxG = accelG
            if (vMs >= peakSpeedMs) {
                peakSpeedMs = vMs
                peakSpeedRpm = currentRpm
                peakSpeedGear = gearIdx + 1
                aeroHpAtPeak = aeroHp
                rollingHpAtPeak = rollHp
                wheelHpAtPeak = wheelHp
            }

            // Record milestones
            if (t60 == null && vKmh >= 60f) t60 = tSec
            if (t100 == null && vKmh >= 100f) t100 = tSec
            if (t200m == null && distM >= 200f) {
                t200m = tSec
                trap200m = vKmh
            }
            if (t400m == null && distM >= 400f) {
                t400m = tSec
                trap400m = vKmh
            }
            if (t1000m == null && distM >= 1000f) {
                t1000m = tSec
                trap1000m = vKmh
            }

            // Downsample for UI graph & playback (~5 samples/sec)
            if (step % 5 == 0 || (distM >= 1000f && accelMs2 < 0.03f)) {
                samples.add(
                    SpeedSample(
                        timeSec = tSec,
                        speedKmh = vKmh,
                        distanceM = distM,
                        rpm = currentRpm,
                        gear = gearIdx + 1,
                        accelG = accelG.coerceAtLeast(0f),
                        wheelHp = wheelHp,
                        aeroDragHp = aeroHp
                    )
                )
            }

            // Integrate
            vMs = max(0f, vMs + accelMs2 * DT)
            distM += vMs * DT
            tSec += DT
            step++

            // Stop early if we passed 1000m and reached near-zero acceleration
            if (t1000m != null && tSec > 18f && abs(accelMs2) < 0.025f) {
                break
            }
        }

        val topSpeedKmh = peakSpeedMs * 3.6f
        val wheelPeakHp = simulation.peakHp * drivetrainEff
        val limitReason = when {
            hitRevLimiter && peakSpeedRpm >= maxEngineRpm - 180 ->
                "ตันที่รอบตัดกล่อง ($maxEngineRpm RPM) — ลองทดสเตอร์เล็กลงหรือไล่ชามปลาย"
            conditions.roadSlopePct > 1.5f ->
                "แรงต้านเนินขึ้น (+${String.format("%.1f", conditions.roadSlopePct)}%) ทำให้ความเร็วหยุด"
            else ->
                "ตันที่แรงต้านลม (Aero Drag ${String.format("%.1f", aeroHpAtPeak)} HP) — ลองหมอบหรือเพิ่มแรงม้า"
        }

        return SpeedTestResult(
            conditions = conditions,
            samples = samples,
            time0To60Sec = t60 ?: MAX_SIM_TIME,
            time0To100Sec = t100,
            time60To100Sec = if (t60 != null && t100 != null) (t100 - t60) else null,
            time200mSec = t200m ?: MAX_SIM_TIME,
            trap200mKmh = trap200m,
            time400mSec = t400m ?: MAX_SIM_TIME,
            trap400mKmh = trap400m,
            time1000mSec = t1000m ?: MAX_SIM_TIME,
            trap1000mKmh = trap1000m,
            topSpeedKmh = topSpeedKmh,
            topSpeedRpm = peakSpeedRpm,
            topSpeedGear = peakSpeedGear,
            topSpeedLimitReason = limitReason,
            effectiveWheelHpAtTop = wheelHpAtPeak,
            aeroDragHpAtTop = aeroHpAtPeak,
            rollingDragHpAtTop = rollingHpAtPeak,
            totalMassKg = totalMassKg,
            effectiveCdA = effectiveCdA,
            powerToWeightHpPer100Kg = wheelPeakHp / (totalMassKg / 100f),
            maxGForce = maxG,
            shiftTimesSec = shiftTimes,
            topSpeedSpeedoKmh = gpsToSpeedoKmh(topSpeedKmh),
            trap200mSpeedoKmh = gpsToSpeedoKmh(trap200m),
            trap400mSpeedoKmh = gpsToSpeedoKmh(trap400m),
            trap1000mSpeedoKmh = gpsToSpeedoKmh(trap1000m)
        )
    }
}
