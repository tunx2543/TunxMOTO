package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.PistonType
import com.example.domain.SimulationResult
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurfaceHighest
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun EngineCutawayCanvas(
    simulation: SimulationResult,
    previewRpm: Int = 4200,
    isRunning: Boolean = true,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(228.dp)
) {
    val contentDesc = stringResource(R.string.cd_live_cutaway)
    val textMeasurer = rememberTextMeasurer()

    // Full 4-stroke cycle = 720 degrees (4*PI)
    val durationMs = when {
        !isRunning -> 4000
        previewRpm >= 11000 -> 680
        previewRpm >= 9000 -> 880
        previewRpm >= 7000 -> 1150
        previewRpm >= 5000 -> 1500
        else -> 2100
    }

    val infiniteTransition = rememberInfiniteTransition(label = "engine_cycle")
    val cycleDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (isRunning) 720f else 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "crank_angle"
    )

    val config = simulation.config
    val platform = simulation.platform
    val boreMm = config.boreMm
    val strokeMm = simulation.totalStrokeMm
    val rodLenMm = simulation.rodLengthMm
    val sleeveWallMm = simulation.sleeveWallMm

    val hasBoreCrit = config.boreMm > platform.maxBoreMm
    val hasSpeedCrit = simulation.meanPistonSpeedMs > config.pistonType.maxSafeSpeedMs + 2.0f
    val hasPtvWarn = simulation.pistonToValveClearanceMm < 1.2f

    Box(
        modifier = modifier.semantics {
            this.contentDescription = contentDesc
        }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle blueprint grid background
            val gridStep = 22.dp.toPx()
            var gx = 0f
            while (gx < w) {
                drawLine(
                    color = Color(0xFF1A2230).copy(alpha = 0.55f),
                    start = Offset(gx, 0f),
                    end = Offset(gx, h),
                    strokeWidth = 1f
                )
                gx += gridStep
            }
            var gy = 0f
            while (gy < h) {
                drawLine(
                    color = Color(0xFF1A2230).copy(alpha = 0.55f),
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 1f
                )
                gy += gridStep
            }

            // Center axis for cylinder
            val cx = w * 0.44f
            val crankY = h * 0.78f

            // Scale factor so Bore & Stroke visually grow/shrink with tuning
            val scale = (h * 0.0046f) * (76f / maxOf(68f, strokeMm + boreMm * 0.25f))
            val borePx = (boreMm * scale * 2.0f).coerceIn(w * 0.20f, w * 0.42f)
            val crankRadiusPx = (strokeMm * scale * 0.90f).coerceIn(14.dp.toPx(), 32.dp.toPx())
            val rodLenPx = (rodLenMm * scale * 0.92f).coerceIn(crankRadiusPx * 2.0f, h * 0.36f)
            val pistonHeightPx = (borePx * 0.44f).coerceIn(22.dp.toPx(), 36.dp.toPx())
            val sleeveWallPx = (sleeveWallMm * 2.4.dp.toPx()).coerceIn(3.5.dp.toPx(), 13.dp.toPx())

            val rad = (cycleDeg % 360f) * (PI / 180.0)
            val pinX = cx + (sin(rad) * crankRadiusPx).toFloat()
            val pinY = crankY - (cos(rad) * crankRadiusPx).toFloat()

            // Slider-crank exact wrist pin position
            val dx = pinX - cx
            val dyRod = sqrt(maxOf(1f, rodLenPx * rodLenPx - dx * dx))
            val wristY = pinY - dyRod
            val tdcWristY = (crankY - crankRadiusPx) - rodLenPx
            val bdcWristY = (crankY + crankRadiusPx) - rodLenPx

            val pistonTopY = wristY - pistonHeightPx * 0.62f
            val chamberTopY = (tdcWristY - pistonHeightPx * 0.62f) - 18.dp.toPx() -
                (config.headSpacerMm * 2.5.dp.toPx())
            val cylBottomY = bdcWristY + pistonHeightPx * 0.48f

            // Determine 4-stroke phase from cycleDeg (0..720)
            // 0-180: Intake (cyan), 180-360: Compression, 360-540: Power (orange), 540-720: Exhaust
            val strokePhase = when {
                cycleDeg < 180f -> 0 // Intake
                cycleDeg < 360f -> 1 // Compression
                cycleDeg < 540f -> 2 // Power
                else -> 3            // Exhaust
            }
            val phaseColor = when (strokePhase) {
                0 -> TelemetryCyan
                1 -> Color(0xFF93C5FD)
                2 -> if (hasSpeedCrit) StatusCritical else RacingOrange
                else -> Color(0xFF94A3B8)
            }
            val phaseLabel = when (strokePhase) {
                0 -> "ดูด (INTAKE)"
                1 -> "อัด (COMP)"
                2 -> "ระเบิด (POWER)"
                else -> "คาย (EXHAUST)"
            }

            // Cylinder outer crankcase wall / cooling fins
            val blockLeft = cx - borePx / 2f - sleeveWallPx - 8.dp.toPx()
            val blockRight = cx + borePx / 2f + sleeveWallPx + 8.dp.toPx()
            val finCount = if (platform.isLiquidCooled) 0 else 5
            if (!platform.isLiquidCooled) {
                for (i in 0 until finCount) {
                    val fy = chamberTopY + 12.dp.toPx() + i * ((cylBottomY - chamberTopY) / (finCount + 0.5f))
                    drawRoundRect(
                        color = ChassisSurfaceHighest,
                        topLeft = Offset(blockLeft - 10.dp.toPx(), fy),
                        size = Size((blockRight - blockLeft) + 20.dp.toPx(), 4.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }
            }

            // Cylinder outer sleeve walls
            val sleeveColor = when {
                hasBoreCrit -> StatusCritical
                sleeveWallMm < 2.2f -> StatusWarning
                platform.isLiquidCooled -> TelemetryCyan.copy(alpha = 0.35f)
                else -> Color(0xFF475569)
            }
            drawRoundRect(
                color = sleeveColor,
                topLeft = Offset(cx - borePx / 2f - sleeveWallPx, chamberTopY),
                size = Size(borePx + sleeveWallPx * 2f, cylBottomY - chamberTopY + 6.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx())
            )

            // Liquid cooling jackets
            if (platform.isLiquidCooled) {
                drawRoundRect(
                    color = TelemetryCyan.copy(alpha = 0.22f),
                    topLeft = Offset(cx - borePx / 2f - sleeveWallPx - 5.dp.toPx(), chamberTopY + 4.dp.toPx()),
                    size = Size(5.dp.toPx(), (cylBottomY - chamberTopY) * 0.72f),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
                drawRoundRect(
                    color = TelemetryCyan.copy(alpha = 0.22f),
                    topLeft = Offset(cx + borePx / 2f + sleeveWallPx, chamberTopY + 4.dp.toPx()),
                    size = Size(5.dp.toPx(), (cylBottomY - chamberTopY) * 0.72f),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
            }

            // Cylinder inner bore chamber
            drawRect(
                color = ObsidianBg,
                topLeft = Offset(cx - borePx / 2f, chamberTopY + 2.dp.toPx()),
                size = Size(borePx, cylBottomY - chamberTopY + 12.dp.toPx())
            )

            // Combustion chamber gas / mist / spark glow
            val chamberHeight = (pistonTopY - chamberTopY).coerceAtLeast(4f)
            val chamberAlpha = when (strokePhase) {
                0 -> 0.28f
                1 -> 0.14f + (cycleDeg - 180f) / 180f * 0.26f
                2 -> 0.72f - (cycleDeg - 360f) / 180f * 0.50f
                else -> 0.20f
            }
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = chamberAlpha),
                        phaseColor.copy(alpha = chamberAlpha * 0.25f)
                    ),
                    startY = chamberTopY,
                    endY = pistonTopY
                ),
                topLeft = Offset(cx - borePx / 2f + 1f, chamberTopY + 2.dp.toPx()),
                size = Size(borePx - 2f, chamberHeight)
            )

            // Cylinder head deck
            drawRoundRect(
                color = Color(0xFF283244),
                topLeft = Offset(cx - borePx / 2f - sleeveWallPx - 10.dp.toPx(), chamberTopY - 14.dp.toPx()),
                size = Size(borePx + sleeveWallPx * 2f + 20.dp.toPx(), 16.dp.toPx()),
                cornerRadius = CornerRadius(5.dp.toPx())
            )

            // Head Spacer highlight when > 0
            if (config.headSpacerMm > 0f) {
                drawRect(
                    color = StatusWarning,
                    topLeft = Offset(cx - borePx / 2f - sleeveWallPx, chamberTopY + 1.dp.toPx()),
                    size = Size(borePx + sleeveWallPx * 2f, (config.headSpacerMm * 1.8.dp.toPx()).coerceAtLeast(2.dp.toPx()))
                )
            }

            // Intake & Exhaust Valves moving with 4-stroke timing
            val intakeLiftNorm = if (strokePhase == 0) sin((cycleDeg / 180f) * PI).toFloat() else 0f
            val exhaustLiftNorm = if (strokePhase == 3) sin(((cycleDeg - 540f) / 180f) * PI).toFloat() else 0f
            val maxValveDrop = (config.camProfile.liftMm * 1.15.dp.toPx()).coerceIn(6.dp.toPx(), 15.dp.toPx())
            val valveHeadW = (11.dp.toPx() + config.addedValveMm * 1.2.dp.toPx()).coerceAtMost(borePx * 0.36f)

            val intakeX = cx - borePx * 0.24f
            val intakeHeadY = chamberTopY + 4.dp.toPx() + intakeLiftNorm * maxValveDrop
            val exhaustX = cx + borePx * 0.24f
            val exhaustHeadY = chamberTopY + 4.dp.toPx() + exhaustLiftNorm * maxValveDrop

            // Valve stems & heads
            val intakeColor = if (hasPtvWarn && intakeLiftNorm > 0.3f) StatusCritical else TelemetryCyan
            drawLine(
                color = intakeColor,
                start = Offset(intakeX, chamberTopY - 22.dp.toPx()),
                end = Offset(intakeX, intakeHeadY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = intakeColor,
                start = Offset(intakeX - valveHeadW / 2f, intakeHeadY),
                end = Offset(intakeX + valveHeadW / 2f, intakeHeadY),
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            val exhaustColor = if (hasPtvWarn && exhaustLiftNorm > 0.3f) StatusCritical else RacingOrange
            drawLine(
                color = exhaustColor,
                start = Offset(exhaustX, chamberTopY - 22.dp.toPx()),
                end = Offset(exhaustX, exhaustHeadY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = exhaustColor,
                start = Offset(exhaustX - valveHeadW / 2f, exhaustHeadY),
                end = Offset(exhaustX + valveHeadW / 2f, exhaustHeadY),
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Spark plug & ignition flash at TDC power stroke
            drawLine(
                color = Color(0xFFE2E8F0),
                start = Offset(cx, chamberTopY - 20.dp.toPx()),
                end = Offset(cx, chamberTopY + 5.dp.toPx()),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            if (cycleDeg in 348f..392f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, RacingOrange, Color.Transparent),
                        center = Offset(cx, chamberTopY + 8.dp.toPx()),
                        radius = 18.dp.toPx()
                    ),
                    radius = 18.dp.toPx(),
                    center = Offset(cx, chamberTopY + 8.dp.toPx())
                )
            }

            // Crankcase circle housing
            drawCircle(
                color = Color(0xFF1A2230),
                radius = crankRadiusPx + 14.dp.toPx(),
                center = Offset(cx, crankY)
            )
            drawCircle(
                color = ChassisOutline,
                radius = crankRadiusPx + 14.dp.toPx(),
                center = Offset(cx, crankY),
                style = Stroke(width = 2.dp.toPx())
            )

            // Crankshaft counterweight disc
            drawCircle(
                color = Color(0xFF334155),
                radius = crankRadiusPx * 0.72f,
                center = Offset(cx, crankY)
            )
            // Crank arm
            drawLine(
                color = Color(0xFF64748B),
                start = Offset(cx, crankY),
                end = Offset(pinX, pinY),
                strokeWidth = 8.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Connecting Rod
            val rodColor = if (config.rodType.addedLengthMm > 0f || config.rodType.name.contains("FORGED")) {
                RacingOrange.copy(alpha = 0.85f)
            } else {
                Color(0xFF94A3B8)
            }
            drawLine(
                color = rodColor,
                start = Offset(pinX, pinY),
                end = Offset(cx, wristY),
                strokeWidth = 6.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Big-end & center crank journals
            drawCircle(color = Color(0xFFE2E8F0), radius = 4.5.dp.toPx(), center = Offset(pinX, pinY))
            drawCircle(color = ObsidianBg, radius = 3.dp.toPx(), center = Offset(cx, crankY))

            // Piston Body
            val isForged = config.pistonType == PistonType.FORGED_FLAT || config.pistonType == PistonType.FORGED_DOME
            val pistonBrush = Brush.horizontalGradient(
                colors = if (isForged) {
                    listOf(Color(0xFFCBD5E1), Color(0xFFF8FAFC), Color(0xFF94A3B8))
                } else {
                    listOf(Color(0xFF64748B), Color(0xFFCBD5E1), Color(0xFF475569))
                },
                startX = cx - borePx / 2f,
                endX = cx + borePx / 2f
            )
            drawRoundRect(
                brush = pistonBrush,
                topLeft = Offset(cx - borePx / 2f + 2.dp.toPx(), pistonTopY),
                size = Size(borePx - 4.dp.toPx(), pistonHeightPx),
                cornerRadius = CornerRadius(4.dp.toPx())
            )

            // High-compression Dome top
            if (config.pistonType.domeCcOffset > 1.0f) {
                val domeH = (config.pistonType.domeCcOffset * 2.8.dp.toPx()).coerceAtMost(9.dp.toPx())
                val domePath = Path().apply {
                    moveTo(cx - borePx * 0.34f, pistonTopY + 1f)
                    lineTo(cx - borePx * 0.20f, pistonTopY - domeH)
                    lineTo(cx + borePx * 0.20f, pistonTopY - domeH)
                    lineTo(cx + borePx * 0.34f, pistonTopY + 1f)
                    close()
                }
                drawPath(domePath, color = RacingOrange)
            }

            // Piston Rings (2 compression + 1 oil)
            for (r in 0..2) {
                val ry = pistonTopY + 5.dp.toPx() + r * 4.5.dp.toPx()
                drawLine(
                    color = if (r == 0) RacingOrange else Color(0xFF1E293B),
                    start = Offset(cx - borePx / 2f + 2.dp.toPx(), ry),
                    end = Offset(cx + borePx / 2f - 2.dp.toPx(), ry),
                    strokeWidth = 2.dp.toPx()
                )
            }
            // Wrist pin
            drawCircle(color = Color(0xFF1E293B), radius = 5.dp.toPx(), center = Offset(cx, wristY))
            drawCircle(color = Color(0xFFE2E8F0), radius = 2.5.dp.toPx(), center = Offset(cx, wristY))

            // Right-side telemetry callouts drawn directly on Canvas
            val infoX = w * 0.72f
            val labelStyle = TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = TextMuted
            )
            val valStyle = TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary
            )

            // Phase Pill
            drawText(
                textMeasurer = textMeasurer,
                text = phaseLabel,
                topLeft = Offset(infoX, 16.dp.toPx()),
                style = labelStyle.copy(color = phaseColor, fontWeight = FontWeight.Bold)
            )

            // Bore x Stroke
            drawText(
                textMeasurer = textMeasurer,
                text = "BORE × STROKE",
                topLeft = Offset(infoX, 46.dp.toPx()),
                style = labelStyle
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "${String.format("%.1f", boreMm)} × ${String.format("%.1f", strokeMm)}",
                topLeft = Offset(infoX, 60.dp.toPx()),
                style = valStyle.copy(color = if (hasBoreCrit) StatusCritical else Color.White)
            )

            // Sleeve wall
            drawText(
                textMeasurer = textMeasurer,
                text = "ปลอกสูบ / ROD RATIO",
                topLeft = Offset(infoX, 92.dp.toPx()),
                style = labelStyle
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "${String.format("%.1f", sleeveWallMm)}mm · ${String.format("%.2f", simulation.rodToStrokeRatio)}",
                topLeft = Offset(infoX, 106.dp.toPx()),
                style = valStyle.copy(
                    color = when {
                        sleeveWallMm < 2.0f -> StatusCritical
                        simulation.rodToStrokeRatio < 1.54f -> StatusWarning
                        else -> StatusSafe
                    }
                )
            )

            // Mean Piston Speed
            drawText(
                textMeasurer = textMeasurer,
                text = "PISTON SPEED",
                topLeft = Offset(infoX, 138.dp.toPx()),
                style = labelStyle
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "${String.format("%.1f", simulation.meanPistonSpeedMs)} m/s",
                topLeft = Offset(infoX, 152.dp.toPx()),
                style = valStyle.copy(
                    color = when {
                        hasSpeedCrit -> StatusCritical
                        simulation.meanPistonSpeedMs > config.pistonType.maxSafeSpeedMs - 0.8f -> StatusWarning
                        else -> TelemetryCyan
                    }
                )
            )

            // Compression Ratio
            drawText(
                textMeasurer = textMeasurer,
                text = "กำลังอัด (CR)",
                topLeft = Offset(infoX, 184.dp.toPx()),
                style = labelStyle
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "${String.format("%.1f", simulation.staticCompressionRatio)}:1",
                topLeft = Offset(infoX, 198.dp.toPx()),
                style = valStyle.copy(color = RacingOrange)
            )
        }
    }
}
