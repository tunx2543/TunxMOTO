package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ChassisSurfaceHighest
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted

@Composable
fun TachometerCanvas(
    currentRpm: Int,
    maxRpm: Int,
    redlineRpm: Int,
    liveHp: Float,
    liveTorque: Float,
    modifier: Modifier = Modifier.size(196.dp)
) {
    val desc = stringResource(R.string.cd_tachometer)
    val safeMax = maxOf(6000, maxRpm).toFloat()
    val progress = (currentRpm / safeMax).coerceIn(0f, 1f)
    val redlineRatio = (redlineRpm / safeMax).coerceIn(0.6f, 0.98f)
    val isInRedline = currentRpm >= redlineRpm

    Box(
        modifier = modifier.semantics { contentDescription = desc },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 14.dp.toPx()
            val inset = strokePx / 2f + 6.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val startAngle = 140f
            val sweepTotal = 260f

            // Background track
            drawArc(
                color = ChassisSurfaceHighest,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Redline zone hint
            drawArc(
                color = StatusCritical.copy(alpha = 0.28f),
                startAngle = startAngle + sweepTotal * redlineRatio,
                sweepAngle = sweepTotal * (1f - redlineRatio),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Active RPM sweep
            if (progress > 0.01f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to TelemetryCyan,
                        0.55f to RacingOrange,
                        0.85f to StatusCritical,
                        1.0f to StatusCritical
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * progress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Inner ring tick marks
            val tickRadius = (size.minDimension / 2f) - inset - 14.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)
            val tickCount = 12
            for (i in 0..tickCount) {
                val frac = i.toFloat() / tickCount
                val angleRad = Math.toRadians((startAngle + sweepTotal * frac).toDouble())
                val innerR = tickRadius - if (i % 2 == 0) 7.dp.toPx() else 3.dp.toPx()
                val startPt = Offset(
                    center.x + (kotlin.math.cos(angleRad) * innerR).toFloat(),
                    center.y + (kotlin.math.sin(angleRad) * innerR).toFloat()
                )
                val endPt = Offset(
                    center.x + (kotlin.math.cos(angleRad) * tickRadius).toFloat(),
                    center.y + (kotlin.math.sin(angleRad) * tickRadius).toFloat()
                )
                drawLine(
                    color = if (frac >= redlineRatio) StatusCritical else Color(0xFF475569),
                    start = startPt,
                    end = endPt,
                    strokeWidth = if (i % 2 == 0) 2.5.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "RPM",
                style = MaterialTheme.typography.labelSmall,
                color = if (isInRedline) StatusCritical else TextMuted
            )
            Text(
                text = currentRpm.toString(),
                fontFamily = DisplayFontFamily,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = if (isInRedline) StatusCritical else Color.White
            )
            Text(
                text = "${String.format("%.1f", liveHp)} HP · ${String.format("%.1f", liveTorque)} Nm",
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = RacingOrange
            )
        }
    }
}

@Composable
fun SafetyScoreRing(
    score: Int,
    modifier: Modifier = Modifier.size(110.dp)
) {
    val ringColor = when {
        score >= 82 -> StatusSafe
        score >= 60 -> StatusWarning
        else -> StatusCritical
    }
    val frac = (score / 100f).coerceIn(0f, 1f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            drawArc(
                color = ChassisSurfaceHighest,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * frac,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score",
                fontFamily = DisplayFontFamily,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = ringColor
            )
            Text(
                text = "/ 100",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}
