package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hardware.ConnectionState
import com.example.hardware.DiagnosticSessionState
import com.example.hardware.SensorCheckItem
import com.example.hardware.SensorHealthEngine
import com.example.hardware.SensorHealthStatus
import com.example.hardware.TpsSamplePoint
import com.example.hardware.TpsVerdict
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusCriticalBg
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Interactive real-telemetry Sensor Health Check & TPS Sweep Diagnostic card.
 * Never displays synthetic sensor values; shows honest "รอค่า" / "—" states when offline.
 */
@Composable
fun SensorHealthCard(
    session: DiagnosticSessionState,
    onStartTpsSweep: () -> Unit,
    onStopTpsSweep: () -> Unit,
    onResetTpsSweep: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sweep = session.tpsSweep
    val summary = remember(session.telemetry, session.dtcCodes, sweep) {
        SensorHealthEngine.evaluateSensors(session.telemetry, session.dtcCodes, sweep)
    }

    val isConnected = session.connectionState == ConnectionState.CONNECTED

    val verdictColor = when (sweep.verdict) {
        TpsVerdict.PASS -> StatusSafe
        TpsVerdict.WARN -> StatusWarning
        TpsVerdict.FAIL -> StatusCritical
        TpsVerdict.RECORDING -> RacingOrange
        TpsVerdict.IDLE, TpsVerdict.WAITING_DATA -> TelemetryCyan
    }
    val verdictBg = when (sweep.verdict) {
        TpsVerdict.PASS -> StatusSafeBg
        TpsVerdict.WARN -> StatusWarningBg
        TpsVerdict.FAIL -> StatusCriticalBg
        else -> ChassisSurfaceHigh
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                summary.faultCount > 0 -> StatusCritical.copy(alpha = 0.65f)
                sweep.isRecording -> RacingOrange.copy(alpha = 0.7f)
                else -> ChassisOutline
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HealthAndSafety,
                        contentDescription = null,
                        tint = if (summary.faultCount > 0) StatusCritical else TelemetryCyan
                    )
                    Text(
                        text = "ตรวจสุขภาพเซ็นเซอร์ & เทส TPS",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
            }

            // Summary counter pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SummaryBadge("ปกติ ${summary.okCount}", StatusSafe, Modifier.weight(1f))
                SummaryBadge("ตรวจ ${summary.warnCount}", StatusWarning, Modifier.weight(1f))
                SummaryBadge("เสีย ${summary.faultCount}", StatusCritical, Modifier.weight(1f))
                SummaryBadge("รอค่า ${summary.waitingCount}", TextMuted, Modifier.weight(1f))
            }

            // TPS Sweep Diagnostic Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = ObsidianBg,
                border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "เทสกวาดคันเร่ง TPS (0→100%)",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = if (sweep.isRecording) "โหมดอ่านไวพิเศษ (Fast Poll 0111)" else "ตรวจจุดสะดุด · สัญญาณหล่น · เปิดไม่สุด",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = if (sweep.isRecording) RacingOrange else TextMuted
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = verdictBg,
                            border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = sweep.verdict.titleTh,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = verdictColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Live TPS Trace Graph
                    TpsSweepChart(
                        samples = sweep.samples,
                        traceColor = verdictColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                    )

                    // Mini stats row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SweepStatTile("ต่ำสุด", sweep.minPct?.let { String.format("%.1f%%", it) } ?: "—", TelemetryCyan, Modifier.weight(1f))
                        SweepStatTile("สูงสุด", sweep.maxPct?.let { String.format("%.1f%%", it) } ?: "—", RacingOrange, Modifier.weight(1f))
                        SweepStatTile("กระโดด", "${sweep.jumpCount}", if (sweep.jumpCount > 0) StatusWarning else StatusSafe, Modifier.weight(1f))
                        SweepStatTile("ขาดหาย", "${sweep.dropoutCount}", if (sweep.dropoutCount > 0) StatusCritical else StatusSafe, Modifier.weight(1f))
                    }

                    // Controls (48dp touch targets)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = if (sweep.isRecording) onStopTpsSweep else onStartTpsSweep,
                            enabled = isConnected || sweep.isRecording,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("tps_sweep_toggle_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (sweep.isRecording) StatusCritical else RacingOrange
                            )
                        ) {
                            Icon(
                                imageVector = if (sweep.isRecording) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (sweep.isRecording) "หยุด & สรุปผล" else "เริ่มเทส TPS", maxLines = 1)
                        }

                        if (sweep.samples.isNotEmpty() || sweep.verdict != TpsVerdict.IDLE) {
                            OutlinedButton(
                                onClick = onResetTpsSweep,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("tps_sweep_reset_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "ล้างกราฟ TPS",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = sweep.detailTh,
                        style = MaterialTheme.typography.bodySmall,
                        color = when (sweep.verdict) {
                            TpsVerdict.FAIL -> StatusCritical
                            TpsVerdict.WARN -> StatusWarning
                            TpsVerdict.PASS -> StatusSafe
                            else -> TextSecondary
                        }
                    )
                }
            }

            // Sensor Matrix Checklist
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "ผลตรวจเซ็นเซอร์สด (รวมโค้ดไฟโชว์อัตโนมัติ)",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                summary.items.forEach { item ->
                    SensorStatusRow(item = item)
                }
            }
        }
    }
}

@Composable
private fun SummaryBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = ChassisSurfaceHigh,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 5.dp)) {
            Text(
                text = label,
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SweepStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = ChassisSurfaceHigh
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontFamily = MonoFontFamily, fontSize = 9.sp, color = TextMuted, maxLines = 1)
            Text(
                text = value,
                fontFamily = DisplayFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TpsSweepChart(
    samples: List<TpsSamplePoint>,
    traceColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0A0D14))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

            // Reference horizontal grid (0%, 50%, 88% WOT target, 100%)
            listOf(0f to Color.White.copy(alpha = 0.08f), 0.5f to Color.White.copy(alpha = 0.08f), 0.88f to StatusSafe.copy(alpha = 0.25f), 1f to Color.White.copy(alpha = 0.08f))
                .forEach { (pct, lineColor) ->
                    val y = h - pct * h
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (pct == 0.88f || pct == 0.5f) dash else null
                    )
                }

            if (samples.size == 1) {
                val y = h - (samples[0].tpsPct / 100f).coerceIn(0f, 1f) * h
                drawCircle(color = traceColor, radius = 4.dp.toPx(), center = Offset(w * 0.5f, y))
            } else if (samples.size >= 2) {
                val maxIdx = (samples.size - 1).toFloat()
                val linePath = Path()
                val fillPath = Path()

                samples.forEachIndexed { idx, pt ->
                    val x = (idx / maxIdx) * w
                    val y = h - (pt.tpsPct / 100f).coerceIn(0f, 1f) * h
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        0f to traceColor.copy(alpha = 0.28f),
                        1f to Color.Transparent
                    )
                )
                drawPath(
                    path = linePath,
                    color = traceColor,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Highlight anomaly spikes / dropouts with red/amber markers
                samples.forEachIndexed { idx, pt ->
                    if (pt.isDropoutAnomaly || pt.isJumpAnomaly) {
                        val x = (idx / maxIdx) * w
                        val y = h - (pt.tpsPct / 100f).coerceIn(0f, 1f) * h
                        val dotColor = if (pt.isDropoutAnomaly) StatusCritical else StatusWarning
                        drawCircle(color = Color.Black, radius = 5.5.dp.toPx(), center = Offset(x, y))
                        drawCircle(color = dotColor, radius = 4.dp.toPx(), center = Offset(x, y))
                    }
                }
            }
        }

        if (samples.isEmpty()) {
            Text(
                text = "กราฟรอค่า TPS จริงจากรถ (เส้นประเขียว = เป้า 88%+)",
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun SensorStatusRow(item: SensorCheckItem) {
    val accent = when (item.status) {
        SensorHealthStatus.OK -> StatusSafe
        SensorHealthStatus.WARN -> StatusWarning
        SensorHealthStatus.FAULT -> StatusCritical
        SensorHealthStatus.WAITING -> TextMuted
    }
    val bg = when (item.status) {
        SensorHealthStatus.FAULT -> StatusCriticalBg
        SensorHealthStatus.WARN -> StatusWarningBg
        else -> ChassisSurfaceHigh
    }
    val icon = when (item.status) {
        SensorHealthStatus.OK -> Icons.Rounded.CheckCircle
        SensorHealthStatus.WARN -> Icons.Rounded.WarningAmber
        SensorHealthStatus.FAULT -> Icons.Rounded.ErrorOutline
        SensorHealthStatus.WAITING -> Icons.Rounded.HourglassEmpty
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, if (item.status == SensorHealthStatus.WAITING) ChassisOutline else accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = item.status.labelTh,
                tint = accent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(item.name, style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1)
                        Text(item.pidLabel, fontFamily = MonoFontFamily, fontSize = 9.sp, color = TextMuted)
                    }
                    Text(
                        text = item.valueText,
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = "${item.status.labelTh} · เกณฑ์ ${item.rangeHint}",
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        color = TextMuted
                    )
                }
                Text(
                    text = item.adviceTh,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.status == SensorHealthStatus.FAULT || item.status == SensorHealthStatus.WARN) TextPrimary else TextSecondary
                )
            }
        }
    }
}
