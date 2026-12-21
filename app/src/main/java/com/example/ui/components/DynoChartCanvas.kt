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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.domain.DynoPoint
import com.example.ui.theme.ChassisOutlineSubtle
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun DynoChartCanvas(
    points: List<DynoPoint>,
    redlineRpm: Int,
    sweepRpm: Int? = null,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    if (points.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val chartDesc = stringResource(R.string.cd_dyno_chart)

    val activePoint = remember(points, selectedIndex, sweepRpm) {
        when {
            sweepRpm != null -> points.minByOrNull { kotlin.math.abs(it.rpm - sweepRpm) }
            selectedIndex != null -> points.getOrNull(selectedIndex!!)
            else -> null
        }
    }

    val visiblePoints = remember(points, sweepRpm) {
        if (sweepRpm == null) points else points.filter { it.rpm <= sweepRpm }.ifEmpty { listOf(points.first()) }
    }

    val maxHpVal = max(10f, points.maxOf { max(it.tunedHp, it.stockHp) } * 1.15f)
    val maxTqVal = max(10f, points.maxOf { max(it.tunedTorqueNm, it.stockTorqueNm) } * 1.18f)
    val minRpm = points.first().rpm
    val maxRpm = points.last().rpm
    val rpmSpan = max(1000, maxRpm - minRpm)

    Column(modifier = modifier) {
        // Legend & interactive readout strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot(color = RacingOrange, label = "แรงม้า (HP)")
                LegendDot(color = TelemetryCyan, label = "แรงบิด (Nm)")
                LegendDot(color = TextMuted, label = "เดิม (เส้นประ)")
            }
            if (activePoint != null) {
                Surface(
                    color = ChassisSurfaceHigh,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "${activePoint.rpm} RPM · ${String.format("%.1f", activePoint.tunedHp)} HP · ${String.format("%.1f", activePoint.tunedTorqueNm)} Nm",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            } else {
                Text(
                    text = "แตะลากดูค่าได้",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .semantics { contentDescription = chartDesc }
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val padLeft = 36.dp.toPx()
                        val padRight = 14.dp.toPx()
                        val plotW = size.width - padLeft - padRight
                        if (plotW > 0) {
                            val ratio = ((offset.x - padLeft) / plotW).coerceIn(0f, 1f)
                            selectedIndex = (ratio * (points.size - 1)).roundToInt()
                        }
                    }
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val padLeft = 36.dp.toPx()
                        val padRight = 14.dp.toPx()
                        val plotW = size.width - padLeft - padRight
                        if (plotW > 0) {
                            val ratio = ((change.position.x - padLeft) / plotW).coerceIn(0f, 1f)
                            selectedIndex = (ratio * (points.size - 1)).roundToInt()
                        }
                    }
                }
        ) {
            val padLeft = 36.dp.toPx()
            val padRight = 14.dp.toPx()
            val padTop = 12.dp.toPx()
            val padBottom = 26.dp.toPx()
            val plotW = size.width - padLeft - padRight
            val plotH = size.height - padTop - padBottom

            fun xForRpm(rpm: Int): Float = padLeft + ((rpm - minRpm).toFloat() / rpmSpan) * plotW
            fun yForHp(hp: Float): Float = padTop + plotH - (hp / maxHpVal) * plotH
            fun yForTq(tq: Float): Float = padTop + plotH - (tq / maxTqVal) * plotH

            // Redline shaded zone
            val redlineX = xForRpm(redlineRpm).coerceIn(padLeft, padLeft + plotW)
            if (redlineX < padLeft + plotW) {
                drawRect(
                    color = StatusCritical.copy(alpha = 0.10f),
                    topLeft = Offset(redlineX, padTop),
                    size = Size((padLeft + plotW) - redlineX, plotH)
                )
            }

            // Horizontal grid & Y-axis HP labels
            val axisStyle = TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 9.sp,
                color = TextMuted
            )
            for (i in 0..4) {
                val y = padTop + plotH * (i / 4f)
                drawLine(
                    color = ChassisOutlineSubtle,
                    start = Offset(padLeft, y),
                    end = Offset(padLeft + plotW, y),
                    strokeWidth = 1f
                )
                val valLabel = (maxHpVal * (1f - i / 4f)).roundToInt().toString()
                drawText(
                    textMeasurer = textMeasurer,
                    text = valLabel,
                    topLeft = Offset(4.dp.toPx(), y - 6.dp.toPx()),
                    style = axisStyle
                )
            }

            // X-axis RPM labels
            val rpmStep = if (rpmSpan > 9000) 2500 else 2000
            var rLabel = ((minRpm / 1000) * 1000) + 1000
            while (rLabel <= maxRpm) {
                val x = xForRpm(rLabel)
                drawLine(
                    color = ChassisOutlineSubtle.copy(alpha = 0.5f),
                    start = Offset(x, padTop),
                    end = Offset(x, padTop + plotH),
                    strokeWidth = 1f
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = "${rLabel / 1000}k",
                    topLeft = Offset(x - 9.dp.toPx(), padTop + plotH + 6.dp.toPx()),
                    style = axisStyle
                )
                rLabel += rpmStep
            }

            // Stock dashed curves
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            val stockHpPoints = points.filter { it.stockHp > 0.1f }
            if (stockHpPoints.size >= 2) {
                val pathStockHp = Path().apply {
                    moveTo(xForRpm(stockHpPoints.first().rpm), yForHp(stockHpPoints.first().stockHp))
                    stockHpPoints.drop(1).forEach { lineTo(xForRpm(it.rpm), yForHp(it.stockHp)) }
                }
                drawPath(
                    path = pathStockHp,
                    color = RacingOrange.copy(alpha = 0.42f),
                    style = Stroke(width = 1.6.dp.toPx(), pathEffect = dashEffect, cap = StrokeCap.Round)
                )
                val pathStockTq = Path().apply {
                    moveTo(xForRpm(stockHpPoints.first().rpm), yForTq(stockHpPoints.first().stockTorqueNm))
                    stockHpPoints.drop(1).forEach { lineTo(xForRpm(it.rpm), yForTq(it.stockTorqueNm)) }
                }
                drawPath(
                    path = pathStockTq,
                    color = TelemetryCyan.copy(alpha = 0.35f),
                    style = Stroke(width = 1.6.dp.toPx(), pathEffect = dashEffect, cap = StrokeCap.Round)
                )
            }

            // Tuned HP filled area
            if (visiblePoints.size >= 2) {
                val fillHp = Path().apply {
                    moveTo(xForRpm(visiblePoints.first().rpm), padTop + plotH)
                    visiblePoints.forEach { lineTo(xForRpm(it.rpm), yForHp(it.tunedHp)) }
                    lineTo(xForRpm(visiblePoints.last().rpm), padTop + plotH)
                    close()
                }
                drawPath(
                    path = fillHp,
                    brush = Brush.verticalGradient(
                        colors = listOf(RacingOrange.copy(alpha = 0.24f), Color.Transparent),
                        startY = padTop,
                        endY = padTop + plotH
                    )
                )

                // Tuned Torque line (Cyan)
                val pathTq = Path().apply {
                    moveTo(xForRpm(visiblePoints.first().rpm), yForTq(visiblePoints.first().tunedTorqueNm))
                    visiblePoints.drop(1).forEach { lineTo(xForRpm(it.rpm), yForTq(it.tunedTorqueNm)) }
                }
                drawPath(
                    path = pathTq,
                    color = TelemetryCyan,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Tuned HP line (Orange)
                val pathHp = Path().apply {
                    moveTo(xForRpm(visiblePoints.first().rpm), yForHp(visiblePoints.first().tunedHp))
                    visiblePoints.drop(1).forEach { lineTo(xForRpm(it.rpm), yForHp(it.tunedHp)) }
                }
                drawPath(
                    path = pathHp,
                    color = RacingOrange,
                    style = Stroke(width = 3.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Active scrub/sweep crosshair
            if (activePoint != null) {
                val cx = xForRpm(activePoint.rpm)
                val cyHp = yForHp(activePoint.tunedHp)
                val cyTq = yForTq(activePoint.tunedTorqueNm)
                drawLine(
                    color = Color.White.copy(alpha = 0.45f),
                    start = Offset(cx, padTop),
                    end = Offset(cx, padTop + plotH),
                    strokeWidth = 1.2.dp.toPx()
                )
                drawCircle(color = RacingOrange, radius = 5.dp.toPx(), center = Offset(cx, cyHp))
                drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(cx, cyHp))
                drawCircle(color = TelemetryCyan, radius = 5.dp.toPx(), center = Offset(cx, cyTq))
                drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(cx, cyTq))
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.padding(end = 2.dp)) {
            drawCircle(color = color, radius = 3.5.dp.toPx())
        }
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}
