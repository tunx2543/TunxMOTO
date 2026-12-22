package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.SpeedSample
import com.example.ui.theme.ChassisOutlineSubtle
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun SpeedChartCanvas(
    samples: List<SpeedSample>,
    shiftTimesSec: List<Float>,
    liveTimeSec: Float? = null,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    if (samples.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()
    var selectedIdx by remember(samples) { mutableStateOf<Int?>(null) }

    val activeSample = remember(samples, selectedIdx, liveTimeSec) {
        when {
            liveTimeSec != null -> samples.minByOrNull { kotlin.math.abs(it.timeSec - liveTimeSec) }
            selectedIdx != null -> samples.getOrNull(selectedIdx!!)
            else -> null
        }
    }

    val visibleSamples = remember(samples, liveTimeSec) {
        if (liveTimeSec == null) samples else samples.filter { it.timeSec <= liveTimeSec }.ifEmpty { listOf(samples.first()) }
    }

    val maxTime = max(10f, samples.last().timeSec)
    val maxSpeed = max(80f, samples.maxOf { it.speedKmh } * 1.15f)

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "กราฟความเร็ว (km/h) เทียบเวลา (วินาที)",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            if (activeSample != null) {
                Surface(
                    color = ChassisSurfaceHigh,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "${String.format("%.1f", activeSample.timeSec)}s · ${activeSample.speedKmh.roundToInt()} km/h · G${activeSample.gear} · ${activeSample.distanceM.roundToInt()}m",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .pointerInput(samples) {
                    detectTapGestures { offset ->
                        val padLeft = 36.dp.toPx()
                        val padRight = 14.dp.toPx()
                        val plotW = size.width - padLeft - padRight
                        if (plotW > 0) {
                            val ratio = ((offset.x - padLeft) / plotW).coerceIn(0f, 1f)
                            selectedIdx = (ratio * (samples.size - 1)).roundToInt()
                        }
                    }
                }
                .pointerInput(samples) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val padLeft = 36.dp.toPx()
                        val padRight = 14.dp.toPx()
                        val plotW = size.width - padLeft - padRight
                        if (plotW > 0) {
                            val ratio = ((change.position.x - padLeft) / plotW).coerceIn(0f, 1f)
                            selectedIdx = (ratio * (samples.size - 1)).roundToInt()
                        }
                    }
                }
        ) {
            val padLeft = 36.dp.toPx()
            val padRight = 14.dp.toPx()
            val padTop = 10.dp.toPx()
            val padBottom = 26.dp.toPx()
            val plotW = size.width - padLeft - padRight
            val plotH = size.height - padTop - padBottom

            fun xForTime(t: Float): Float = padLeft + (t / maxTime) * plotW
            fun yForSpeed(s: Float): Float = padTop + plotH - (s / maxSpeed) * plotH

            val axisStyle = TextStyle(fontFamily = MonoFontFamily, fontSize = 9.sp, color = TextMuted)

            // Horizontal speed grid
            for (i in 0..4) {
                val y = padTop + plotH * (i / 4f)
                drawLine(ChassisOutlineSubtle, Offset(padLeft, y), Offset(padLeft + plotW, y), 1f)
                drawText(
                    textMeasurer,
                    (maxSpeed * (1f - i / 4f)).roundToInt().toString(),
                    Offset(4.dp.toPx(), y - 6.dp.toPx()),
                    axisStyle
                )
            }

            // Vertical time markers
            val tStep = if (maxTime > 28f) 10f else 5f
            var tLabel = tStep
            while (tLabel <= maxTime) {
                val x = xForTime(tLabel)
                drawLine(ChassisOutlineSubtle.copy(alpha = 0.5f), Offset(x, padTop), Offset(x, padTop + plotH), 1f)
                drawText(textMeasurer, "${tLabel.toInt()}s", Offset(x - 8.dp.toPx(), padTop + plotH + 6.dp.toPx()), axisStyle)
                tLabel += tStep
            }

            // Gear shift vertical dashed cues
            shiftTimesSec.forEach { st ->
                val sx = xForTime(st)
                drawLine(
                    color = StatusSafe.copy(alpha = 0.35f),
                    start = Offset(sx, padTop),
                    end = Offset(sx, padTop + plotH),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Speed curve + gradient fill
            if (visibleSamples.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(xForTime(visibleSamples.first().timeSec), padTop + plotH)
                    visibleSamples.forEach { lineTo(xForTime(it.timeSec), yForSpeed(it.speedKmh)) }
                    lineTo(xForTime(visibleSamples.last().timeSec), padTop + plotH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(TelemetryCyan.copy(alpha = 0.28f), Color.Transparent),
                        startY = padTop,
                        endY = padTop + plotH
                    )
                )

                val linePath = Path().apply {
                    moveTo(xForTime(visibleSamples.first().timeSec), yForSpeed(visibleSamples.first().speedKmh))
                    visibleSamples.drop(1).forEach { lineTo(xForTime(it.timeSec), yForSpeed(it.speedKmh)) }
                }
                drawPath(
                    path = linePath,
                    color = TelemetryCyan,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Active point marker
            if (activeSample != null) {
                val cx = xForTime(activeSample.timeSec)
                val cy = yForSpeed(activeSample.speedKmh)
                drawLine(Color.White.copy(alpha = 0.45f), Offset(cx, padTop), Offset(cx, padTop + plotH), 1.2.dp.toPx())
                drawCircle(RacingOrange, 5.5.dp.toPx(), Offset(cx, cy))
                drawCircle(Color.White, 2.2.dp.toPx(), Offset(cx, cy))
            }
        }
    }
}
