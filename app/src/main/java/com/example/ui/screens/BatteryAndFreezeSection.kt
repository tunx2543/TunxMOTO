package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hardware.BatteryVerdict
import com.example.hardware.ConnectionState
import com.example.hardware.DiagnosticSessionState
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun BatteryTestCard(
    session: DiagnosticSessionState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = session.batteryTest
    val accent = when (state.verdict) {
        BatteryVerdict.PASS -> StatusSafe
        BatteryVerdict.WARN, BatteryVerdict.INSUFFICIENT -> StatusWarning
        BatteryVerdict.FAIL -> StatusCritical
        BatteryVerdict.RECORDING -> TelemetryCyan
        BatteryVerdict.IDLE -> TextSecondary
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = accent)
                    Text("เทสแบตเตอรี่ & ระบบชาร์จ (0142)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text(state.verdict.titleTh, style = MaterialTheme.typography.labelSmall, color = accent)
            }

            // Live Voltage Waveform Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg)
                    .padding(8.dp)
            ) {
                val minV = 8.5f
                val maxV = 15.5f
                val span = maxV - minV
                // Guide lines: 12.4V rest & 10.0V crank warn
                val y12 = size.height * (1f - (12.4f - minV) / span)
                val y10 = size.height * (1f - (10.0f - minV) / span)
                drawLine(StatusSafe.copy(alpha = 0.35f), Offset(0f, y12), Offset(size.width, y12), strokeWidth = 2f)
                drawLine(StatusWarning.copy(alpha = 0.35f), Offset(0f, y10), Offset(size.width, y10), strokeWidth = 2f)

                val samples = state.samplesVolts
                if (samples.size >= 2) {
                    val path = Path()
                    val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
                    samples.forEachIndexed { idx, v ->
                        val x = idx * stepX
                        val normY = ((v - minV) / span).coerceIn(0f, 1f)
                        val y = size.height * (1f - normY)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = accent, style = Stroke(width = 4f))
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStat("ก่อนสตาร์ท", state.preStartVolts?.let { String.format("%.2fV", it) } ?: "—", TextPrimary, Modifier.weight(1f))
                MiniStat("ตกต่ำสุด", state.crankMinVolts?.let { String.format("%.2fV", it) } ?: "—", StatusWarning, Modifier.weight(1f))
                MiniStat("ชาร์จสูงสุด", state.peakChargeVolts?.let { String.format("%.2fV", it) } ?: "—", StatusSafe, Modifier.weight(1f))
            }

            Text(state.detailTh, style = MaterialTheme.typography.bodySmall, color = TextSecondary)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.isRecording) {
                    Button(
                        onClick = onStop,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusCritical),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("battery_test_stop_btn")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("หยุด & สรุปผล")
                    }
                } else {
                    Button(
                        onClick = onStart,
                        enabled = session.connectionState == ConnectionState.CONNECTED,
                        colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("battery_test_start_btn")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("เริ่มเทสแบต/ชาร์จ")
                    }
                }
                OutlinedButton(
                    onClick = onReset,
                    enabled = !state.isRecording && state.samplesVolts.isNotEmpty(),
                    modifier = Modifier.height(48.dp).testTag("battery_test_reset_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "ล้างผลเทส", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun FreezeFrameAndFanCard(
    session: DiagnosticSessionState,
    onReadFreezeFrame: () -> Unit,
    onShareReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ff = session.freezeFrame
    val cooling = session.coolingTracker
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(1.dp, if (cooling.isOverheating) StatusCritical else ChassisOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Rounded.Thermostat,
                    contentDescription = null,
                    tint = if (cooling.isOverheating) StatusCritical else TelemetryCyan
                )
                Text("จุดตัดพัดลม & Freeze Frame (Mode 02)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }

            // Cooling fan cut-in tracker
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = ChassisSurfaceHigh
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(cooling.statusTh, style = MaterialTheme.typography.bodySmall, color = if (cooling.isOverheating) StatusCritical else TextPrimary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniStat("พีค ECT", cooling.peakEctC?.let { String.format("%.0f°C", it) } ?: "—", StatusWarning, Modifier.weight(1f))
                        MiniStat("จุดตัดพัดลม", cooling.estimatedFanCutInC?.let { String.format("~%.0f°C", it) } ?: "—", TelemetryCyan, Modifier.weight(1f))
                    }
                }
            }

            // Mode 02 snapshot
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onReadFreezeFrame,
                    enabled = session.connectionState == ConnectionState.CONNECTED,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("obd_read_freeze_btn")
                ) {
                    Text("อ่าน Freeze Frame (02)", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onShareReport,
                    modifier = Modifier.height(48.dp).testTag("obd_share_report_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "แชร์รายงานตรวจเช็ค", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("แชร์ให้ช่าง")
                }
            }

            if (ff.hasAnyData) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniStat("RPM", ff.rpm?.toString() ?: "—", RacingOrange, Modifier.weight(1f))
                    MiniStat("TPS", ff.tpsPct?.let { String.format("%.0f%%", it) } ?: "—", TelemetryCyan, Modifier.weight(1f))
                    MiniStat("ECT", ff.ectC?.let { String.format("%.0f°C", it) } ?: "—", StatusWarning, Modifier.weight(1f))
                    MiniStat("MAP", ff.mapKpa?.toString() ?: "—", TextPrimary, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniStat("STFT", ff.stftPct?.let { String.format("%+.1f%%", it) } ?: "—", StatusSafe, Modifier.weight(1f))
                    MiniStat("Speed", ff.speedKmh?.let { "$it km/h" } ?: "—", TextSecondary, Modifier.weight(1f))
                }
            } else {
                Text(
                    text = "Freeze Frame (Mode 02) คือค่าเซ็นเซอร์ที่กล่องบันทึกไว้ตอนไฟเครื่องโชว์ครั้งแรก ใช้หาสาเหตุได้ตรงจุดกว่าอ่านค่าเปล่าๆ",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun MiniStat(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ChassisSurfaceHigh)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = accent,
            maxLines = 1
        )
    }
}
