package com.example.ui.components

import androidx.compose.ui.graphics.Color
import com.example.domain.SimulationResult
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.TelemetryCyan
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 4-stroke cycle phases mapped over 0..720 degrees of crankshaft rotation.
 * 0°   = TDC (Start of Intake)
 * 180° = BDC (Start of Compression)
 * 360° = TDC (Ignition / Start of Power)
 * 540° = BDC (Start of Exhaust)
 * 720° = TDC (Cycle repeats)
 */
enum class StrokePhase(
    val thaiLabel: String,
    val engLabel: String,
    val shortCode: String,
    val baseColor: Color
) {
    INTAKE("ดูด", "INTAKE", "IN", TelemetryCyan),
    COMPRESSION("อัด", "COMP", "CM", Color(0xFF818CF8)),
    POWER("ระเบิด", "POWER", "PW", RacingOrange),
    EXHAUST("คาย", "EXHAUST", "EX", Color(0xFFF59E0B))
}

/**
 * Complete physical snapshot of the single-cylinder 4-stroke engine at a specific crank angle.
 */
data class EngineCycleSnapshot(
    val cycleDeg: Float,                 // 0..720
    val crankRad: Double,                // 0..4π
    val phase: StrokePhase,
    val phaseFraction: Float,            // 0..1 within current 180° stroke
    val pistonNormFromTdc: Float,        // 0 = TDC (top), 1 = BDC (bottom)
    val pistonDispMm: Float,             // exact mm downward from TDC
    val rodAngleRad: Float,              // connecting rod inclination from cylinder axis
    val pistonVelocityMs: Float,         // signed m/s (+ downward, - upward)
    val sideThrustFactor: Float,         // 0..1 lateral piston skirt thrust magnitude
    val intakeValveLiftNorm: Float,      // 0..1 fraction of max cam lift
    val exhaustValveLiftNorm: Float,     // 0..1 fraction of max cam lift
    val intakeValveLiftMm: Float,
    val exhaustValveLiftMm: Float,
    val isValveFloating: Boolean,
    val valveFloatOffsetNorm: Float,     // bounce offset when floating at excessive RPM
    val cylinderPressureBar: Float,      // approximate real bar (0.6..95+)
    val sparkAdvanceDeg: Float,          // BTDC ignition timing advance
    val isSparkFiring: Boolean,          // electric arc visible across spark plug gap
    val flameFrontNorm: Float,           // 0..1 expanding hemispherical flame radius
    val combustionGlowAlpha: Float,      // 0..1 peak incandescent chamber glow
    val exhaustPlumeAlpha: Float,        // 0..1 hot gas flowing out exhaust port
    val intakeMistAlpha: Float,          // 0..1 cool air-fuel mist entering intake port
    val firingRecoilPx: Float,           // subtle damped physical recoil impulse
    val ptvWarningActive: Boolean,       // true when open valve gets dangerously close to piston crown
    val gasTemperatureNorm: Float,       // 0 = cool blue intake, 1 = searing white-orange peak
    val instantVolumeNorm: Float,        // 0 = TDC clearance vol, 1 = BDC max vol
    val intakeOpenDeg: Float,
    val intakeCloseDeg: Float,
    val exhaustOpenDeg: Float,
    val exhaustCloseDeg: Float,
    val overlapDeg: Float
)

data class PvSample(
    val cycleDeg: Float,
    val volumeNorm: Float,
    val pressureBar: Float,
    val phase: StrokePhase
)

object EngineKinematics {

    /**
     * Computes exact slider-crank position, rod angularity, valve lift with overlap & float,
     * spark timing, Wiebe-style combustion pressure, and gas temperatures at [cycleDeg] (0..720).
     */
    fun computeSnapshot(
        simulation: SimulationResult,
        cycleDegRaw: Float,
        rpm: Int,
        slowMoScale: Float,
        isRunning: Boolean
    ): EngineCycleSnapshot {
        val cycleDeg = ((cycleDegRaw % 720f) + 720f) % 720f
        val crankRad = cycleDeg * PI / 180.0
        val cfg = simulation.config
        val platform = simulation.platform

        val strokeMm = simulation.totalStrokeMm.coerceAtLeast(35f)
        val r = (strokeMm / 2.0)
        val rodMm = simulation.rodLengthMm.coerceAtLeast(strokeMm * 1.25f)
        val lambda = (r / rodMm).coerceIn(0.10, 0.55)

        // Exact slider-crank displacement from TDC:
        // x(θ) = r(1 - cos θ) + L(1 - sqrt(1 - (λ sin θ)^2))
        val sinT = sin(crankRad)
        val cosT = cos(crankRad)
        val underRoot = (1.0 - (lambda * sinT) * (lambda * sinT)).coerceAtLeast(0.01)
        val sqrtTerm = sqrt(underRoot)
        val xMm = r * (1.0 - cosT) + rodMm * (1.0 - sqrtTerm)
        val pistonNorm = (xMm / strokeMm).toFloat().coerceIn(0f, 1f)

        // Rod inclination angle β = asin(λ sin θ)
        val rodAngle = kotlin.math.asin((lambda * sinT).coerceIn(-0.98, 0.98)).toFloat()

        // Exact instantaneous piston velocity v_p = r ω (sin θ + (λ sin 2θ) / (2 sqrt(1 - λ^2 sin^2 θ)))
        val safeRpm = rpm.coerceAtLeast(800)
        val omega = safeRpm * 2.0 * PI / 60.0 // rad/s
        val rMeters = r / 1000.0
        val vpMs = (rMeters * omega * (sinT + (lambda * sin(2.0 * crankRad)) / (2.0 * sqrtTerm))).toFloat()

        // Side-thrust normalized against peak rod angularity
        val sideThrust = (abs(sin(rodAngle)) * (abs(vpMs) / (simulation.meanPistonSpeedMs.coerceAtLeast(5f) * 1.45f)))
            .coerceIn(0f, 1f)

        val phase = when {
            cycleDeg < 180f -> StrokePhase.INTAKE
            cycleDeg < 360f -> StrokePhase.COMPRESSION
            cycleDeg < 540f -> StrokePhase.POWER
            else -> StrokePhase.EXHAUST
        }
        val phaseFraction = (cycleDeg % 180f) / 180f

        // Spark advance: increases smoothly with RPM (typical 4-stroke bike 12°..36° BTDC)
        val baseAdvance = 14f + ((safeRpm - 1500f) / 9000f).coerceIn(0f, 1f) * 18f
        val ecuAdvanceBonus = if (cfg.ecuType.canTuneAfr) 3.5f else 0f
        val sparkAdvance = (baseAdvance + ecuAdvanceBonus).coerceIn(10f, 38f)
        val sparkStartDeg = 360f - sparkAdvance
        val sparkEndDeg = sparkStartDeg + 20f
        val isSparkFiring = cycleDeg in sparkStartDeg..sparkEndDeg

        // Real valve timing with overlap driven by cam profile duration
        val duration = cfg.camProfile.durationDeg.toFloat().coerceIn(200f, 300f)
        val halfDur = duration / 2f
        val overlapBoost = cfg.portingLevel.valveOverlapBonus * 8f

        // Intake opens slightly BTDC (~12°..30°) and closes ABDC
        val intakeCenter = 104f - (duration - 212f) * 0.08f
        val intakeOpen = (intakeCenter - halfDur - overlapBoost).let { ((it % 720f) + 720f) % 720f }
        val intakeClose = (intakeCenter + halfDur).coerceAtMost(270f)

        // Exhaust opens BBDC and closes slightly ATDC (creating real overlap around 0°/720°)
        val exhaustCenter = 616f + (duration - 212f) * 0.08f
        val exhaustOpen = (exhaustCenter - halfDur).coerceAtLeast(460f)
        val exhaustClose = (exhaustCenter + halfDur + overlapBoost)

        val baseIntakeLift = cyclicLobeLift(cycleDeg, intakeOpen, intakeClose)
        val baseExhaustLift = cyclicLobeLift(cycleDeg, exhaustOpen, exhaustClose)

        // Valve float check when RPM exceeds platform + spring limit
        val floatLimitRpm = platform.stockRedlineRpm + cfg.valveSpringType.floatRpmLimitBonus + 200
        val isValveFloating = safeRpm > floatLimitRpm
        val floatSeverity = if (isValveFloating) ((safeRpm - floatLimitRpm) / 2200f).coerceIn(0.15f, 1f) else 0f
        val floatBounce = if (isValveFloating) {
            (abs(sin(crankRad * 5.5)) * 0.28f * floatSeverity).toFloat()
        } else 0f

        val intakeLiftNorm = if (baseIntakeLift > 0.05f) {
            (baseIntakeLift + floatBounce * 0.4f).coerceIn(0f, 1.08f)
        } else if (isValveFloating && cycleDeg in intakeClose..(intakeClose + 38f)) {
            floatBounce * 0.7f
        } else 0f

        val exhaustLiftNorm = if (baseExhaustLift > 0.05f) {
            (baseExhaustLift + floatBounce * 0.4f).coerceIn(0f, 1.08f)
        } else if (isValveFloating && (cycleDeg in exhaustClose..(exhaustClose + 35f) || cycleDeg in 0f..28f)) {
            floatBounce * 0.7f
        } else 0f

        val maxLiftMm = cfg.camProfile.liftMm
        val intakeLiftMm = intakeLiftNorm * maxLiftMm
        val exhaustLiftMm = exhaustLiftNorm * maxLiftMm

        // Polytropic + Wiebe combustion pressure curve (approximate physical bar)
        val cr = simulation.staticCompressionRatio.coerceIn(7.5f, 16.5f)
        val clearanceVol = 1.0f / (cr - 1.0f)
        val currentVol = clearanceVol + pistonNorm
        val maxVol = clearanceVol + 1.0f

        val pressureBar = when {
            cycleDeg < 180f -> {
                // Slight intake vacuum below atmospheric 1.01 bar
                0.76f + 0.22f * abs(cosT).toFloat()
            }
            cycleDeg < sparkStartDeg -> {
                // Polytropic compression P = P0 * (Vmax / V)^1.32
                (0.95f * (maxVol / currentVol).pow(1.32f)).coerceIn(0.9f, 38f)
            }
            cycleDeg < 540f -> {
                // Rapid combustion pressure rise (Wiebe-inspired curve) + expansion
                val motoredP = 0.95f * (maxVol / currentVol).pow(1.32f)
                val burnProgress = ((cycleDeg - sparkStartDeg) / 48f).coerceIn(0f, 1f)
                val peakComboMult = 2.6f + (cr - 9.0f) * 0.22f + (if (cfg.fuelType.octane >= 100) 0.35f else 0f)
                val wiebe = 1.0 - exp(-5.0 * burnProgress.toDouble().pow(2.4))
                val expansionFade = ((currentVol / clearanceVol).pow(1.26f)).coerceAtLeast(1f)
                val combustionAdd = (motoredP.coerceAtLeast(14f) * peakComboMult * wiebe.toFloat()) /
                    (expansionFade * 0.42f + 0.58f)
                (motoredP + combustionAdd * (1f - (phaseFraction * 0.16f))).coerceIn(1.2f, 96f)
            }
            else -> {
                // Blowdown & exhaust stroke slightly above atmospheric
                val blowdown = if (cycleDeg < 590f) {
                    val t = (cycleDeg - 540f) / 50f
                    4.8f * (1f - t) + 1.28f * t
                } else {
                    1.15f + 0.25f * sin(phaseFraction * PI).toFloat()
                }
                blowdown.coerceIn(1.0f, 6.5f)
            }
        }

        // Flame front expansion from spark plug (starts at sparkStartDeg, completes by ~395°)
        val flameFrontNorm = when {
            cycleDeg in sparkStartDeg..410f -> ((cycleDeg - sparkStartDeg) / 48f).coerceIn(0f, 1f)
            cycleDeg in 410f..540f -> 1f
            else -> 0f
        }

        // Combustion glow alpha for lighting chamber, piston crown, and block seams
        val combustionGlow = when {
            cycleDeg in sparkStartDeg..360f -> ((cycleDeg - sparkStartDeg) / sparkAdvance.coerceAtLeast(1f))
                .coerceIn(0f, 1f) * 0.85f
            cycleDeg in 360f..540f -> (1f - phaseFraction * 0.65f).coerceIn(0.22f, 1f)
            cycleDeg in 540f..680f -> (0.35f * (1f - ((cycleDeg - 540f) / 140f))).coerceIn(0f, 0.35f)
            else -> 0f
        }

        val intakeMist = when {
            intakeLiftNorm > 0.05f && cycleDeg < 210f -> (intakeLiftNorm * 0.95f).coerceIn(0f, 1f)
            else -> 0f
        }

        val exhaustPlume = when {
            exhaustLiftNorm > 0.05f -> (exhaustLiftNorm * (if (cycleDeg < 600f) 1.0f else 0.72f)).coerceIn(0f, 1f)
            else -> 0f
        }

        // Gas thermal index (0 = cool blue intake, 0.5 = amber, 1 = incandescent white-orange)
        val gasTemp = when {
            cycleDeg < 180f -> 0.08f
            cycleDeg < sparkStartDeg -> (0.12f + (cycleDeg - 180f) / (sparkStartDeg - 180f) * 0.34f).coerceIn(0f, 0.46f)
            cycleDeg < 420f -> (0.75f + (1f - abs(cycleDeg - 375f) / 45f) * 0.25f).coerceIn(0.7f, 1f)
            cycleDeg < 540f -> (0.78f - ((cycleDeg - 420f) / 120f) * 0.32f).coerceIn(0.42f, 0.78f)
            else -> (0.48f * (1f - phaseFraction * 0.65f)).coerceIn(0.15f, 0.48f)
        }

        // Subtle mechanical firing recoil (attenuated in slow motion so inspection stays razor-sharp)
        val recoil = if (isRunning) {
            val motionDamp = slowMoScale.coerceIn(0.15f, 1f)
            val rpmScale = (safeRpm / 9000f).coerceIn(0.35f, 1.35f)
            val powerKick = if (phase == StrokePhase.POWER && phaseFraction < 0.45f) {
                sin((phaseFraction / 0.45f) * PI).toFloat() * 3.4f * rpmScale
            } else 0f
            val crankRipple = sin(crankRad).toFloat() * 0.9f * rpmScale
            (powerKick + crankRipple) * motionDamp
        } else 0f

        // PTV warning highlights whenever piston is very close to TDC while either valve is noticeably open
        val ptvWarning = simulation.pistonToValveClearanceMm < 1.2f &&
            pistonNorm < 0.14f &&
            (intakeLiftNorm > 0.12f || exhaustLiftNorm > 0.12f)

        return EngineCycleSnapshot(
            cycleDeg = cycleDeg,
            crankRad = crankRad,
            phase = phase,
            phaseFraction = phaseFraction,
            pistonNormFromTdc = pistonNorm,
            pistonDispMm = xMm.toFloat(),
            rodAngleRad = rodAngle,
            pistonVelocityMs = vpMs,
            sideThrustFactor = sideThrust,
            intakeValveLiftNorm = intakeLiftNorm,
            exhaustValveLiftNorm = exhaustLiftNorm,
            intakeValveLiftMm = intakeLiftMm,
            exhaustValveLiftMm = exhaustLiftMm,
            isValveFloating = isValveFloating,
            valveFloatOffsetNorm = floatBounce,
            cylinderPressureBar = pressureBar,
            sparkAdvanceDeg = sparkAdvance,
            isSparkFiring = isSparkFiring,
            flameFrontNorm = flameFrontNorm,
            combustionGlowAlpha = combustionGlow,
            exhaustPlumeAlpha = exhaustPlume,
            intakeMistAlpha = intakeMist,
            firingRecoilPx = recoil,
            ptvWarningActive = ptvWarning,
            gasTemperatureNorm = gasTemp,
            instantVolumeNorm = ((currentVol - clearanceVol) / (maxVol - clearanceVol)).coerceIn(0f, 1f),
            intakeOpenDeg = intakeOpen,
            intakeCloseDeg = intakeClose,
            exhaustOpenDeg = exhaustOpen,
            exhaustCloseDeg = exhaustClose,
            overlapDeg = ((720f - intakeOpen) + (exhaustClose - 720f).coerceAtLeast(0f)).coerceIn(0f, 120f)
        )
    }

    /**
     * Generates a closed 720° Pressure–Volume indicator loop for live P–V diagram visualization.
     */
    fun computePvLoop(simulation: SimulationResult, rpm: Int, steps: Int = 72): List<PvSample> {
        val out = ArrayList<PvSample>(steps + 1)
        for (i in 0..steps) {
            val deg = (i.toFloat() / steps) * 720f
            val s = computeSnapshot(simulation, deg, rpm, slowMoScale = 1f, isRunning = true)
            out.add(
                PvSample(
                    cycleDeg = deg,
                    volumeNorm = s.instantVolumeNorm,
                    pressureBar = s.cylinderPressureBar,
                    phase = s.phase
                )
            )
        }
        return out
    }

    /**
     * Evaluates smooth raised-cosine cam lobe lift in [0..1] handling wrap-around past 720°.
     */
    private fun cyclicLobeLift(cycleDeg: Float, openDeg: Float, closeDeg: Float): Float {
        return if (openDeg < closeDeg) {
            if (cycleDeg in openDeg..closeDeg) {
                val u = (cycleDeg - openDeg) / (closeDeg - openDeg)
                val s = sin(u * PI).toFloat()
                s * s * 0.35f + s * 0.65f
            } else 0f
        } else {
            // Wrap-around across 720°/0° (e.g. intake opening BTDC at 700° or exhaust closing ATDC at 740°)
            val total = (720f - openDeg) + closeDeg
            val rel = when {
                cycleDeg >= openDeg -> cycleDeg - openDeg
                cycleDeg <= closeDeg -> (720f - openDeg) + cycleDeg
                else -> return 0f
            }
            val u = (rel / total).coerceIn(0f, 1f)
            val s = sin(u * PI).toFloat()
            s * s * 0.35f + s * 0.65f
        }
    }

    /**
     * Returns angular visual speed (degrees per second) for smooth viewing.
     * At 0.1x..1x slow-motion modes, keeps individual strokes/valves/sparks crystal clear;
     * in real-feeling RPM mode, maps real motorcycle RPM smoothly into high-energy motion without strobing.
     */
    fun visualDegreesPerSecond(rpm: Int, speedMultiplier: Float): Float {
        val safeRpm = rpm.coerceIn(900, 15000)
        // Base viewable cycle rate scales with RPM (roughly 0.45 rev/s at idle -> 2.8 rev/s at redline in 1x mode)
        val baseRevPerSec = 0.48f + ((safeRpm - 1000f) / 11000f).coerceIn(0f, 1.3f) * 2.1f
        val baseDegPerSec = baseRevPerSec * 360f
        return baseDegPerSec * speedMultiplier
    }
}
