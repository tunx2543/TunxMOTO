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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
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
        .height(256.dp)
) {
    val contentDesc = stringResource(R.string.cd_live_cutaway)
    val textMeasurer = rememberTextMeasurer()

    // Smooth animation scaled to RPM (full 4-stroke cycle = 720 degrees)
    val durationMs = when {
        !isRunning -> 4800
        previewRpm >= 11500 -> 600
        previewRpm >= 9500 -> 780
        previewRpm >= 7500 -> 1020
        previewRpm >= 5000 -> 1380
        else -> 1950
    }

    val infiniteTransition = rememberInfiniteTransition(label = "engine_cycle")
    val cycleDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 720f,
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

            // Deep workshop radial vignette background
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1A2230), Color(0xFF0E121A)),
                    center = Offset(w * 0.40f, h * 0.48f),
                    radius = w * 0.65f
                ),
                size = size
            )

            // Subtle engineering blueprint grid
            val gridStep = 20.dp.toPx()
            var gx = 0f
            while (gx < w) {
                drawLine(
                    color = Color(0xFF243044).copy(alpha = 0.28f),
                    start = Offset(gx, 0f),
                    end = Offset(gx, h),
                    strokeWidth = 1f
                )
                gx += gridStep
            }
            var gy = 0f
            while (gy < h) {
                drawLine(
                    color = Color(0xFF243044).copy(alpha = 0.28f),
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 1f
                )
                gy += gridStep
            }

            // Engine center axis
            val cx = w * 0.40f
            val crankY = h * 0.80f

            // Responsive scaling so bore & stroke grow/shrink dynamically with tuning
            val scale = (h * 0.0042f) * (78f / maxOf(70f, strokeMm + boreMm * 0.24f))
            val borePx = (boreMm * scale * 2.05f).coerceIn(w * 0.20f, w * 0.36f)
            val crankRadiusPx = (strokeMm * scale * 0.88f).coerceIn(14.dp.toPx(), 28.dp.toPx())
            val rodLenPx = (rodLenMm * scale * 0.90f).coerceIn(crankRadiusPx * 2.0f, h * 0.35f)
            val pistonHeightPx = (borePx * 0.42f).coerceIn(22.dp.toPx(), 34.dp.toPx())
            val sleeveWallPx = (sleeveWallMm * 2.2.dp.toPx()).coerceIn(3.5.dp.toPx(), 11.dp.toPx())

            val crankRad = (cycleDeg % 360f) * (PI / 180.0)
            val pinX = cx + (sin(crankRad) * crankRadiusPx).toFloat()
            val pinY = crankY - (cos(crankRad) * crankRadiusPx).toFloat()

            val dx = pinX - cx
            val dyRod = sqrt(maxOf(1f, rodLenPx * rodLenPx - dx * dx))
            val wristY = pinY - dyRod
            val tdcWristY = (crankY - crankRadiusPx) - rodLenPx
            val bdcWristY = (crankY + crankRadiusPx) - rodLenPx

            val pistonTopY = wristY - pistonHeightPx * 0.62f
            val chamberTopY = (tdcWristY - pistonHeightPx * 0.62f) - 18.dp.toPx() -
                (config.headSpacerMm * 2.2.dp.toPx())
            val cylBottomY = bdcWristY + pistonHeightPx * 0.46f

            // 4-Stroke Phase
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
                else -> Color(0xFFF59E0B)
            }
            val phaseLabel = when (strokePhase) {
                0 -> "● ดูด (INTAKE)"
                1 -> "● อัด (COMP)"
                2 -> "● ระเบิด (POWER)"
                else -> "● คาย (EXHAUST)"
            }

            // Intake & Exhaust Port Runners (curved metallic ducts)
            val portY = chamberTopY - 10.dp.toPx()
            // Intake runner (left, cyan glow when open)
            val intakePath = Path().apply {
                moveTo(cx - borePx * 0.78f - 18.dp.toPx(), portY - 16.dp.toPx())
                quadraticTo(cx - borePx * 0.48f, portY - 14.dp.toPx(), cx - borePx * 0.28f, chamberTopY + 2.dp.toPx())
            }
            drawPath(
                path = intakePath,
                color = Color(0xFF1E293B),
                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = intakePath,
                color = if (strokePhase == 0) TelemetryCyan.copy(alpha = 0.42f) else Color(0xFF0F172A),
                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
            )

            // Exhaust runner (right, orange glow on exhaust)
            val exhaustPath = Path().apply {
                moveTo(cx + borePx * 0.28f, chamberTopY + 2.dp.toPx())
                quadraticTo(cx + borePx * 0.48f, portY - 14.dp.toPx(), cx + borePx * 0.78f + 18.dp.toPx(), portY - 16.dp.toPx())
            }
            drawPath(
                path = exhaustPath,
                color = Color(0xFF1E293B),
                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = exhaustPath,
                color = if (strokePhase == 3) RacingOrange.copy(alpha = 0.48f) else Color(0xFF0F172A),
                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
            )

            // Animated flow particles in intake / exhaust ports
            if (strokePhase == 0) {
                val pFrac = (cycleDeg / 180f)
                for (i in 0..3) {
                    val t = ((pFrac * 1.6f + i * 0.24f) % 1f)
                    val px = (cx - borePx * 0.72f - 14.dp.toPx()) + t * (borePx * 0.50f + 14.dp.toPx())
                    val py = (portY - 16.dp.toPx()) + t * (chamberTopY - portY + 26.dp.toPx())
                    drawCircle(
                        color = TelemetryCyan.copy(alpha = (1f - t * 0.4f) * 0.85f),
                        radius = (3.2f - t * 0.8f).dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            } else if (strokePhase == 3) {
                val pFrac = ((cycleDeg - 540f) / 180f)
                for (i in 0..3) {
                    val t = ((pFrac * 1.6f + i * 0.24f) % 1f)
                    val px = (cx + borePx * 0.24f) + t * (borePx * 0.58f + 16.dp.toPx())
                    val py = (chamberTopY + 10.dp.toPx()) - t * (chamberTopY - portY + 26.dp.toPx())
                    drawCircle(
                        color = Color(0xFFF59E0B).copy(alpha = (1f - t * 0.5f) * 0.85f),
                        radius = (3.6f - t * 1.0f).dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }

            // Air-cooled Cylinder Fins with beveled metallic highlight
            val blockLeft = cx - borePx / 2f - sleeveWallPx - 7.dp.toPx()
            val blockRight = cx + borePx / 2f + sleeveWallPx + 7.dp.toPx()
            if (!platform.isLiquidCooled) {
                val finCount = 6
                for (i in 0 until finCount) {
                    val fy = chamberTopY + 10.dp.toPx() + i * ((cylBottomY - chamberTopY - 8.dp.toPx()) / (finCount - 0.5f))
                    val finW = (blockRight - blockLeft) + 22.dp.toPx() - (i * 1.2.dp.toPx())
                    val finLeft = cx - finW / 2f
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF475569), Color(0xFF1E293B)),
                            startY = fy,
                            endY = fy + 4.5.dp.toPx()
                        ),
                        topLeft = Offset(finLeft, fy),
                        size = Size(finW, 4.5.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }
            }

            // Metallic Cylinder Sleeve Exterior
            val sleeveBrush = when {
                hasBoreCrit -> Brush.horizontalGradient(
                    listOf(Color(0xFF991B1B), StatusCritical, Color(0xFF7F1D1D)),
                    startX = cx - borePx / 2f - sleeveWallPx,
                    endX = cx + borePx / 2f + sleeveWallPx
                )
                sleeveWallMm < 2.2f -> Brush.horizontalGradient(
                    listOf(Color(0xFF92400E), StatusWarning, Color(0xFF78350F)),
                    startX = cx - borePx / 2f - sleeveWallPx,
                    endX = cx + borePx / 2f + sleeveWallPx
                )
                else -> Brush.horizontalGradient(
                    listOf(Color(0xFF334155), Color(0xFF94A3B8), Color(0xFF1E293B)),
                    startX = cx - borePx / 2f - sleeveWallPx,
                    endX = cx + borePx / 2f + sleeveWallPx
                )
            }
            drawRoundRect(
                brush = sleeveBrush,
                topLeft = Offset(cx - borePx / 2f - sleeveWallPx, chamberTopY),
                size = Size(borePx + sleeveWallPx * 2f, cylBottomY - chamberTopY + 8.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx())
            )

            // Liquid Cooling Jackets with subtle cyan coolant wave
            if (platform.isLiquidCooled) {
                val coolantAlpha = 0.30f + 0.12f * sin(cycleDeg * 0.03f).toFloat()
                val jH = (cylBottomY - chamberTopY) * 0.78f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(TelemetryCyan.copy(alpha = coolantAlpha), Color(0xFF0284C7).copy(alpha = coolantAlpha * 0.6f))
                    ),
                    topLeft = Offset(cx - borePx / 2f - sleeveWallPx - 6.dp.toPx(), chamberTopY + 4.dp.toPx()),
                    size = Size(6.dp.toPx(), jH),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(TelemetryCyan.copy(alpha = coolantAlpha), Color(0xFF0284C7).copy(alpha = coolantAlpha * 0.6f))
                    ),
                    topLeft = Offset(cx + borePx / 2f + sleeveWallPx, chamberTopY + 4.dp.toPx()),
                    size = Size(6.dp.toPx(), jH),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }

            // Inner honed steel cylinder bore chamber
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFF0B0F17), Color(0xFF18202E), Color(0xFF0B0F17)),
                    startX = cx - borePx / 2f,
                    endX = cx + borePx / 2f
                ),
                topLeft = Offset(cx - borePx / 2f, chamberTopY + 2.dp.toPx()),
                size = Size(borePx, cylBottomY - chamberTopY + 12.dp.toPx())
            )

            // Subtle cross-hatch honing sheen lines inside cylinder
            val honeStep = 12.dp.toPx()
            var hy = chamberTopY + 8.dp.toPx()
            while (hy < cylBottomY) {
                drawLine(
                    color = Color.White.copy(alpha = 0.03f),
                    start = Offset(cx - borePx / 2f + 2f, hy),
                    end = Offset(cx + borePx / 2f - 2f, hy + 8.dp.toPx()),
                    strokeWidth = 1f
                )
                hy += honeStep
            }

            // Combustion chamber gas / compression density / flame propagation
            val chamberHeight = (pistonTopY - chamberTopY).coerceAtLeast(4f)
            val chamberAlpha = when (strokePhase) {
                0 -> 0.34f
                1 -> 0.16f + (cycleDeg - 180f) / 180f * 0.36f
                2 -> 0.88f - (cycleDeg - 360f) / 180f * 0.62f
                else -> 0.24f
            }
            drawRect(
                brush = Brush.verticalGradient(
                    colors = when (strokePhase) {
                        2 -> listOf(
                            Color(0xFFFFFBEB).copy(alpha = (chamberAlpha * 0.65f).coerceAtMost(0.6f)),
                            phaseColor.copy(alpha = chamberAlpha),
                            phaseColor.copy(alpha = chamberAlpha * 0.30f)
                        )
                        else -> listOf(
                            phaseColor.copy(alpha = chamberAlpha),
                            phaseColor.copy(alpha = chamberAlpha * 0.15f)
                        )
                    },
                    startY = chamberTopY,
                    endY = pistonTopY
                ),
                topLeft = Offset(cx - borePx / 2f + 1f, chamberTopY + 2.dp.toPx()),
                size = Size(borePx - 2f, chamberHeight)
            )

            // Cylinder Head Block with machined CNC bevel
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF475569), Color(0xFF1F2937)),
                    startY = chamberTopY - 20.dp.toPx(),
                    endY = chamberTopY + 2.dp.toPx()
                ),
                topLeft = Offset(cx - borePx / 2f - sleeveWallPx - 12.dp.toPx(), chamberTopY - 18.dp.toPx()),
                size = Size(borePx + sleeveWallPx * 2f + 24.dp.toPx(), 20.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx())
            )

            // Head Spacer highlight plate (when > 0mm)
            if (config.headSpacerMm > 0f) {
                drawRect(
                    color = StatusWarning,
                    topLeft = Offset(cx - borePx / 2f - sleeveWallPx, chamberTopY),
                    size = Size(borePx + sleeveWallPx * 2f, (config.headSpacerMm * 1.9.dp.toPx()).coerceAtLeast(2.5.dp.toPx()))
                )
            }

            // Intake & Exhaust Valves + Animated Helical Valve Springs + Rotating Cam Lobes
            val intakeLiftNorm = if (strokePhase == 0) sin((cycleDeg / 180f) * PI).toFloat() else 0f
            val exhaustLiftNorm = if (strokePhase == 3) sin(((cycleDeg - 540f) / 180f) * PI).toFloat() else 0f
            val maxValveDrop = (config.camProfile.liftMm * 1.15.dp.toPx()).coerceIn(6.dp.toPx(), 15.dp.toPx())
            val valveHeadW = (11.dp.toPx() + config.addedValveMm * 1.2.dp.toPx()).coerceAtMost(borePx * 0.36f)

            val intakeX = cx - borePx * 0.24f
            val intakeHeadY = chamberTopY + 4.dp.toPx() + intakeLiftNorm * maxValveDrop
            val exhaustX = cx + borePx * 0.24f
            val exhaustHeadY = chamberTopY + 4.dp.toPx() + exhaustLiftNorm * maxValveDrop

            val springTopY = chamberTopY - 30.dp.toPx()
            val intakeSpringBottom = chamberTopY - 13.dp.toPx() + intakeLiftNorm * (maxValveDrop * 0.55f)
            val exhaustSpringBottom = chamberTopY - 13.dp.toPx() + exhaustLiftNorm * (maxValveDrop * 0.55f)

            drawHelicalSpring(intakeX, springTopY, intakeSpringBottom, 7.dp.toPx(), TelemetryCyan.copy(alpha = 0.7f))
            drawHelicalSpring(exhaustX, springTopY, exhaustSpringBottom, 7.dp.toPx(), RacingOrange.copy(alpha = 0.7f))

            // Camshaft sprocket gear rotating at 1:2 crankshaft speed
            val camDeg = cycleDeg * 0.5f
            val camY = chamberTopY - 34.dp.toPx()
            drawCamSprocket(Offset(cx, camY), 9.dp.toPx(), camDeg, Color(0xFF94A3B8))

            // Valves
            val intakeColor = if (hasPtvWarn && intakeLiftNorm > 0.3f) StatusCritical else TelemetryCyan
            drawValve(intakeX, springTopY - 2.dp.toPx(), intakeHeadY, valveHeadW, intakeColor)

            val exhaustColor = if (hasPtvWarn && exhaustLiftNorm > 0.3f) StatusCritical else RacingOrange
            drawValve(exhaustX, springTopY - 2.dp.toPx(), exhaustHeadY, valveHeadW, exhaustColor)

            // Spark Plug & Ignition Flash + Flame Front
            drawRoundRect(
                color = Color(0xFFF1F5F9),
                topLeft = Offset(cx - 2.5.dp.toPx(), chamberTopY - 22.dp.toPx()),
                size = Size(5.dp.toPx(), 18.dp.toPx()),
                cornerRadius = CornerRadius(1.5.dp.toPx())
            )
            drawLine(
                color = RacingOrange,
                start = Offset(cx, chamberTopY - 4.dp.toPx()),
                end = Offset(cx, chamberTopY + 5.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            if (cycleDeg in 346f..408f) {
                val sparkProgress = ((cycleDeg - 346f) / 62f).coerceIn(0f, 1f)
                val flareRadius = (12.dp.toPx() + sparkProgress * borePx * 0.52f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 1f - sparkProgress * 0.5f),
                            Color(0xFFFDE047).copy(alpha = 0.85f - sparkProgress * 0.5f),
                            RacingOrange.copy(alpha = 0.65f - sparkProgress * 0.55f),
                            Color.Transparent
                        ),
                        center = Offset(cx, chamberTopY + 8.dp.toPx()),
                        radius = flareRadius
                    ),
                    radius = flareRadius,
                    center = Offset(cx, chamberTopY + 8.dp.toPx())
                )
            }

            // Crankcase Housing & Sump Sheen
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1F2937), Color(0xFF0F141D)),
                    center = Offset(cx, crankY),
                    radius = crankRadiusPx + 18.dp.toPx()
                ),
                radius = crankRadiusPx + 16.dp.toPx(),
                center = Offset(cx, crankY)
            )
            drawCircle(
                color = ChassisOutline,
                radius = crankRadiusPx + 16.dp.toPx(),
                center = Offset(cx, crankY),
                style = Stroke(width = 2.5.dp.toPx())
            )

            // Forged Crankshaft Counterweight Disc rotating smoothly
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF64748B), Color(0xFF334155), Color(0xFF1E293B)),
                    center = Offset(cx - 4.dp.toPx(), crankY - 4.dp.toPx()),
                    radius = crankRadiusPx * 0.85f
                ),
                radius = crankRadiusPx * 0.80f,
                center = Offset(cx, crankY)
            )
            // Opposite counterweight dot for visual rotation clarity
            val oppX = cx - (sin(crankRad) * crankRadiusPx * 0.52f).toFloat()
            val oppY = crankY + (cos(crankRad) * crankRadiusPx * 0.52f).toFloat()
            drawCircle(color = Color(0xFF0F172A), radius = 4.dp.toPx(), center = Offset(oppX, oppY))

            // Crank arm
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFCBD5E1), Color(0xFF475569)),
                    start = Offset(cx, crankY),
                    end = Offset(pinX, pinY)
                ),
                start = Offset(cx, crankY),
                end = Offset(pinX, pinY),
                strokeWidth = 9.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Tapered H-Beam Connecting Rod
            val isForgedRod = config.rodType.addedLengthMm > 0f || config.rodType.name.contains("FORGED")
            drawLine(
                color = if (isForgedRod) RacingOrange.copy(alpha = 0.90f) else Color(0xFF94A3B8),
                start = Offset(pinX, pinY),
                end = Offset(cx, wristY),
                strokeWidth = 7.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = if (isForgedRod) Color(0xFFFFB284).copy(alpha = 0.7f) else Color(0xFFCBD5E1),
                start = Offset(pinX, pinY),
                end = Offset(cx, wristY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Big-end & center crank journals
            drawCircle(color = Color(0xFFF1F5F9), radius = 5.dp.toPx(), center = Offset(pinX, pinY))
            drawCircle(color = Color(0xFF1E293B), radius = 2.4.dp.toPx(), center = Offset(pinX, pinY))
            drawCircle(color = ObsidianBg, radius = 3.2.dp.toPx(), center = Offset(cx, crankY))

            // Piston Skirt & Body with 3D Cylindrical Metallic Gradient
            val isForgedPiston = config.pistonType == PistonType.FORGED_FLAT || config.pistonType == PistonType.FORGED_DOME
            val pistonBrush = Brush.horizontalGradient(
                colors = if (isForgedPiston) {
                    listOf(Color(0xFF94A3B8), Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFF64748B))
                } else {
                    listOf(Color(0xFF475569), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF334155))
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

            // Distinct Piston Crown Silhouette
            when (config.pistonType) {
                PistonType.STOCK_CAST -> {
                    // Subtle factory dish recess
                    drawRoundRect(
                        color = Color(0xFF334155),
                        topLeft = Offset(cx - borePx * 0.28f, pistonTopY),
                        size = Size(borePx * 0.56f, 2.5.dp.toPx()),
                        cornerRadius = CornerRadius(1.dp.toPx())
                    )
                }
                PistonType.FLAT_TOP_OEM, PistonType.FORGED_FLAT -> {
                    // Crisp machined smooth flat-top OEM crown sheen
                    drawLine(
                        color = Color(0xFFFFFFFF).copy(alpha = 0.9f),
                        start = Offset(cx - borePx / 2f + 3.dp.toPx(), pistonTopY + 1.dp.toPx()),
                        end = Offset(cx + borePx / 2f - 3.dp.toPx(), pistonTopY + 1.dp.toPx()),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                PistonType.HI_COMP_CAST, PistonType.FORGED_DOME -> {
                    // High-compression machined racing dome
                    val domeH = (config.pistonType.domeCcOffset * 2.6.dp.toPx()).coerceAtMost(9.dp.toPx())
                    val domePath = Path().apply {
                        moveTo(cx - borePx * 0.34f, pistonTopY + 1f)
                        lineTo(cx - borePx * 0.19f, pistonTopY - domeH)
                        lineTo(cx + borePx * 0.19f, pistonTopY - domeH)
                        lineTo(cx + borePx * 0.34f, pistonTopY + 1f)
                        close()
                    }
                    drawPath(
                        domePath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFFC2410C), RacingOrange, Color(0xFFFB923C), Color(0xFF9A3412)),
                            startX = cx - borePx * 0.34f,
                            endX = cx + borePx * 0.34f
                        )
                    )
                }
            }

            // Warm combustion reflection sheen onto piston crown during Power stroke
            if (strokePhase == 2) {
                val glowAlpha = ((1f - (cycleDeg - 360f) / 180f) * 0.55f).coerceIn(0f, 0.55f)
                drawLine(
                    color = Color(0xFFFDE047).copy(alpha = glowAlpha),
                    start = Offset(cx - borePx / 2f + 4.dp.toPx(), pistonTopY + 1.dp.toPx()),
                    end = Offset(cx + borePx / 2f - 4.dp.toPx(), pistonTopY + 1.dp.toPx()),
                    strokeWidth = 3.dp.toPx()
                )
            }

            // Piston Compression + Oil Rings
            for (r in 0..2) {
                val ry = pistonTopY + 6.dp.toPx() + r * 4.5.dp.toPx()
                drawLine(
                    color = if (r == 0) RacingOrange else Color(0xFF0F172A),
                    start = Offset(cx - borePx / 2f + 2.dp.toPx(), ry),
                    end = Offset(cx + borePx / 2f - 2.dp.toPx(), ry),
                    strokeWidth = 2.dp.toPx()
                )
            }

            // Wrist Pin Bore
            drawCircle(color = Color(0xFF1E293B), radius = 5.5.dp.toPx(), center = Offset(cx, wristY))
            drawCircle(color = Color(0xFFE2E8F0), radius = 2.6.dp.toPx(), center = Offset(cx, wristY))

            // Right-side clean telemetry HUD column
            val infoX = w * 0.68f
            val labelStyle = TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                color = TextMuted
            )
            val valStyle = TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary
            )

            // Phase Label
            drawText(
                textMeasurer = textMeasurer,
                text = phaseLabel,
                topLeft = Offset(infoX, 16.dp.toPx()),
                style = labelStyle.copy(color = phaseColor, fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "ทรงลูกสูบ: ${config.pistonType.shortLabel}",
                topLeft = Offset(infoX, 34.dp.toPx()),
                style = labelStyle.copy(color = Color(0xFFCBD5E1))
            )

            // Bore x Stroke
            drawText(textMeasurer, "BORE × STROKE", Offset(infoX, 62.dp.toPx()), labelStyle)
            drawText(
                textMeasurer,
                "${String.format("%.1f", boreMm)} × ${String.format("%.1f", strokeMm)}",
                Offset(infoX, 75.dp.toPx()),
                valStyle.copy(color = if (hasBoreCrit) StatusCritical else Color.White)
            )

            // Sleeve & Rod Ratio
            drawText(textMeasurer, "ปลอกสูบ · ROD RATIO", Offset(infoX, 108.dp.toPx()), labelStyle)
            drawText(
                textMeasurer,
                "${String.format("%.1f", sleeveWallMm)}mm · ${String.format("%.2f", simulation.rodToStrokeRatio)}",
                Offset(infoX, 121.dp.toPx()),
                valStyle.copy(
                    color = when {
                        sleeveWallMm < 2.0f -> StatusCritical
                        simulation.rodToStrokeRatio < 1.54f -> StatusWarning
                        else -> StatusSafe
                    }
                )
            )

            // Piston Speed
            drawText(textMeasurer, "PISTON SPEED", Offset(infoX, 154.dp.toPx()), labelStyle)
            drawText(
                textMeasurer,
                "${String.format("%.1f", simulation.meanPistonSpeedMs)} m/s",
                Offset(infoX, 167.dp.toPx()),
                valStyle.copy(
                    color = when {
                        hasSpeedCrit -> StatusCritical
                        simulation.meanPistonSpeedMs > config.pistonType.maxSafeSpeedMs - 0.8f -> StatusWarning
                        else -> TelemetryCyan
                    }
                )
            )

            // Static Compression Ratio
            drawText(textMeasurer, "กำลังอัด (CR)", Offset(infoX, 200.dp.toPx()), labelStyle)
            drawText(
                textMeasurer,
                "${String.format("%.1f", simulation.staticCompressionRatio)}:1",
                Offset(infoX, 213.dp.toPx()),
                valStyle.copy(color = RacingOrange)
            )
        }
    }
}

private fun DrawScope.drawValve(
    x: Float,
    topY: Float,
    headY: Float,
    headW: Float,
    color: Color
) {
    drawLine(
        color = color,
        start = Offset(x, topY),
        end = Offset(x, headY),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(x - headW / 2f, headY),
        end = Offset(x + headW / 2f, headY),
        strokeWidth = 3.8.dp.toPx(),
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawHelicalSpring(
    cx: Float,
    topY: Float,
    bottomY: Float,
    halfWidth: Float,
    color: Color
) {
    val coils = 4
    val h = (bottomY - topY).coerceAtLeast(6f)
    val path = Path().apply {
        moveTo(cx - halfWidth, topY)
        for (i in 0 until coils) {
            val y1 = topY + (i + 0.5f) * (h / coils)
            val y2 = topY + (i + 1.0f) * (h / coils)
            lineTo(cx + halfWidth, y1)
            lineTo(cx - halfWidth, y2)
        }
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawCamSprocket(
    center: Offset,
    radius: Float,
    angleDeg: Float,
    color: Color
) {
    drawCircle(
        color = Color(0xFF1E293B),
        radius = radius,
        center = center
    )
    drawCircle(
        color = color,
        radius = radius,
        center = center,
        style = Stroke(width = 2.dp.toPx())
    )
    val teeth = 6
    for (i in 0 until teeth) {
        val a = Math.toRadians((angleDeg + i * (360f / teeth)).toDouble())
        drawLine(
            color = color,
            start = Offset(
                center.x + (cos(a) * radius * 0.45f).toFloat(),
                center.y + (sin(a) * radius * 0.45f).toFloat()
            ),
            end = Offset(
                center.x + (cos(a) * (radius + 2.dp.toPx())).toFloat(),
                center.y + (sin(a) * (radius + 2.dp.toPx())).toFloat()
            ),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
    drawCircle(color = RacingOrange, radius = 2.5.dp.toPx(), center = center)
}
