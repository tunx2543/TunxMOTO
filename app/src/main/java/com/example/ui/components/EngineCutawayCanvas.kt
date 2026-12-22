package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.SimulationResult
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import kotlin.math.PI
import kotlin.math.sin

/**
 * Photorealistic 3D CAD cutaway engine viewer with RPM-synced dual-layer lighting crossfade
 * between cool intake/compression and blazing ignition/power stroke.
 */
@Composable
fun EngineCutawayCanvas(
    simulation: SimulationResult,
    previewRpm: Int = 4200,
    isRunning: Boolean = true,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(258.dp)
) {
    val contentDesc = stringResource(R.string.cd_live_cutaway)

    val durationMs = when {
        !isRunning -> 4800
        previewRpm >= 11500 -> 620
        previewRpm >= 9500 -> 820
        previewRpm >= 7500 -> 1080
        previewRpm >= 5000 -> 1440
        else -> 2000
    }

    val infiniteTransition = rememberInfiniteTransition(label = "engine_cutaway_cycle")
    val cycleDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 720f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "crank_cycle_deg"
    )

    val config = simulation.config
    val platform = simulation.platform
    val boreMm = config.boreMm
    val strokeMm = simulation.totalStrokeMm
    val sleeveWallMm = simulation.sleeveWallMm

    val hasBoreCrit = config.boreMm > platform.maxBoreMm
    val hasSpeedCrit = simulation.meanPistonSpeedMs > config.pistonType.maxSafeSpeedMs + 2.0f
    val hasPtvWarn = simulation.pistonToValveClearanceMm < 1.2f

    // 4-stroke cycle phases: 0=Intake, 1=Compression, 2=Power/Ignition, 3=Exhaust
    val strokePhase = when {
        cycleDeg < 180f -> 0
        cycleDeg < 360f -> 1
        cycleDeg < 540f -> 2
        else -> 3
    }
    val phaseFraction = (cycleDeg % 180f) / 180f

    // Crossfade weight to blazing power/spark cutaway image
    val powerLayerAlpha = when (strokePhase) {
        0 -> 0.0f
        1 -> if (cycleDeg > 325f) ((cycleDeg - 325f) / 35f).coerceIn(0f, 1f) else 0.04f
        2 -> (1.0f - (phaseFraction * 0.42f)).coerceIn(0.45f, 1.0f)
        else -> (0.58f * (1f - phaseFraction)).coerceIn(0f, 0.58f)
    }

    // Subtle mechanical firing recoil scaled to RPM for authentic engine feel
    val vibrationPx = if (isRunning) {
        val powerKick = if (strokePhase == 2) sin(phaseFraction * PI).toFloat() * 3.8f else 0f
        val crankPulse = sin((cycleDeg * PI / 180.0)).toFloat() * 1.4f
        powerKick + crankPulse
    } else 0f

    val phaseColor = when (strokePhase) {
        0 -> TelemetryCyan
        1 -> Color(0xFF93C5FD)
        2 -> if (hasSpeedCrit) StatusCritical else RacingOrange
        else -> Color(0xFFF59E0B)
    }
    val phaseTitle = when (strokePhase) {
        0 -> "ดูด · INTAKE"
        1 -> "อัด · COMP"
        2 -> "ระเบิด · POWER"
        else -> "คาย · EXHAUST"
    }

    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0E121A))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = 0.55f),
                        Color(0xFF283244).copy(alpha = 0.65f),
                        if (hasBoreCrit || hasSpeedCrit) StatusCritical.copy(alpha = 0.65f) else Color(0xFF1F2736)
                    )
                ),
                shape = shape
            )
            .semantics {
                this.contentDescription = contentDesc
            }
    ) {
        // Dual pixel-aligned photorealistic 3D CAD cutaway layers
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = vibrationPx
                    scaleX = 1.02f
                    scaleY = 1.02f
                }
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_piston_cutaway_cool_1797917708394),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.CenterStart,
                modifier = Modifier.fillMaxSize()
            )
            Image(
                painter = painterResource(id = R.drawable.img_piston_cutaway_power_1797917729748),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = powerLayerAlpha }
            )
        }

        // Seamless ambient dark vignette fading the right side cleanly into the HUD panel
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.48f to Color(0xFF0E121A).copy(alpha = 0.14f),
                        0.68f to Color(0xFF0E121A).copy(alpha = 0.78f),
                        1.0f to Color(0xFF0E121A).copy(alpha = 0.96f)
                    )
                )
        )

        // Subtle top-left cooling & bore badge
        Surface(
            color = Color(0xFF0E121A).copy(alpha = 0.76f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (platform.isLiquidCooled) TelemetryCyan else Color(0xFFF59E0B))
                )
                Text(
                    text = if (platform.isLiquidCooled) "หม้อน้ำ" else "ระบายอากาศ",
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        // Subtle bottom-left alert pill if critical clearance/stress risk exists
        if (hasBoreCrit || hasSpeedCrit || hasPtvWarn) {
            val alertText = when {
                hasBoreCrit -> "ลูกสูบเกินแคร้ง!"
                hasSpeedCrit -> "ความเร็วลูกสูงอันตราย!"
                else -> "ระวังวาล์วชนหัวลูก"
            }
            Surface(
                color = StatusCritical.copy(alpha = 0.88f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = alertText,
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Right-side clean glassmorphic telemetry HUD column
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(142.dp)
                .padding(top = 12.dp, bottom = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Active 4-stroke phase badge + live cycle progress bar
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Surface(
                    color = phaseColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, phaseColor.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(phaseColor)
                        )
                        Text(
                            text = phaseTitle,
                            fontFamily = MonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = phaseColor,
                            maxLines = 1
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { (cycleDeg / 720f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape),
                    color = phaseColor,
                    trackColor = Color.White.copy(alpha = 0.10f),
                    strokeCap = StrokeCap.Round
                )
                Text(
                    text = "หัวลูก: ${config.pistonType.shortLabel}",
                    fontFamily = MonoFontFamily,
                    fontSize = 9.5.sp,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1
                )
            }

            // Key Live Mechanical Readouts
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HudMetricRow(
                    label = "BORE × STROKE",
                    value = "${String.format("%.1f", boreMm)} × ${String.format("%.1f", strokeMm)}",
                    valueColor = if (hasBoreCrit) StatusCritical else Color.White
                )
                HudMetricRow(
                    label = "ปลอกสูบ · ROD RATIO",
                    value = "${String.format("%.1f", sleeveWallMm)}mm · ${String.format("%.2f", simulation.rodToStrokeRatio)}",
                    valueColor = when {
                        sleeveWallMm < 2.0f -> StatusCritical
                        simulation.rodToStrokeRatio < 1.54f -> StatusWarning
                        else -> StatusSafe
                    }
                )
                HudMetricRow(
                    label = "PISTON SPEED",
                    value = "${String.format("%.1f", simulation.meanPistonSpeedMs)} m/s",
                    valueColor = when {
                        hasSpeedCrit -> StatusCritical
                        simulation.meanPistonSpeedMs > config.pistonType.maxSafeSpeedMs - 0.8f -> StatusWarning
                        else -> TelemetryCyan
                    }
                )
                HudMetricRow(
                    label = "กำลังอัด (CR)",
                    value = "${String.format("%.1f", simulation.staticCompressionRatio)}:1",
                    valueColor = RacingOrange
                )
            }
        }
    }
}

@Composable
private fun HudMetricRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextMuted,
            letterSpacing = 0.4.sp,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = DisplayFontFamily,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1
        )
    }
}
