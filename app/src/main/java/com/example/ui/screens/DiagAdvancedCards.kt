package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hardware.AccelTimerPhase
import com.example.hardware.ConnectionState
import com.example.hardware.DiagnosticSessionState
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusCriticalBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Quiet 1-line warning alert shown only when STFT+LTFT drifts >= ±15%
 * or O2 stays unusually flat while RPM >= 1200. Includes 1-tap jump to X-Ray AI.
 */
@Composable
fun TrimWatchBanner(
    session: DiagnosticSessionState,
    onOpenXray: () -> Unit
) {
    val watch = session.trimWatch
    if (!watch.hasWarning) return
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trim_watch_banner"),
        shape = RoundedCornerShape(12.dp),
        color = StatusWarningBg,
        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = "คำเตือนส่วนผสมน้ำมัน",
                    tint = StatusWarning,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = watch.warningTitleTh ?: "",
                    style = MaterialTheme.typography.labelLarge,
                    color = StatusWarning,
                    modifier = Modifier.weight(1f)
                )
            }
            watch.warningDetailTh?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            FilledTonalButton(
                onClick = onOpenXray,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("trim_watch_open_xray_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("ส่งให้ X-Ray AI วิเคราะห์จุดเสีย")
            }
        }
    }
}

/**
 * Used-bike / Pre-MIL Inspection card (Mode 0101 Readiness + 0131 Distance since clear + 0121 Distance with MIL).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadinessUsedBikeContent(
    session: DiagnosticSessionState,
    onReadReadiness: () -> Unit
) {
    val r = session.readiness
    val isConnected = session.connectionState == ConnectionState.CONNECTED

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onReadReadiness,
            enabled = isConnected,
            colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("obd_read_readiness_btn")
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("อ่านสถานะเช็ครถมือสอง (0101 / 0131)")
        }

        if (!r.hasData) {
            Text(
                text = if (isConnected) "แตะปุ่มด้านบนเพื่อเช็คระยะหลังลบโค้ดล่าสุด และสถานะระบบตรวจสอบของกล่อง ECU"
                else "ต่ออแดปเตอร์ OBD2 ก่อนตรวจสอบประวัติการลบโค้ด",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            return@Column
        }

        val verdictColor = when {
            r.milOn -> StatusCritical
            r.isSuspicious -> StatusWarning
            else -> StatusSafe
        }
        val verdictBg = when {
            r.milOn -> StatusCriticalBg
            r.isSuspicious -> StatusWarningBg
            else -> StatusSafeBg
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = verdictBg,
            border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(r.verdictTh, style = MaterialTheme.typography.labelLarge, color = verdictColor)
                Text(
                    text = buildString {
                        append("วิ่งหลังลบโค้ด: ${r.distanceSinceClearKm?.let { "$it กม." } ?: "ไม่รองรับ"}")
                        append("  ·  ")
                        append("วิ่งขณะไฟโชว์: ${r.distanceWithMilKm?.let { "$it กม." } ?: "ไม่รองรับ"}")
                    },
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
        }

        val monitors = listOf(
            "Misfire" to r.misfireReady,
            "Fuel" to r.fuelReady,
            "Components" to r.componentsReady,
            "Catalyst" to r.catalystReady,
            "O2 Sensor" to r.o2Ready
        ).filter { it.second != null }

        if (monitors.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                monitors.forEach { (label, ready) ->
                    val ok = ready == true
                    val chipColor = if (ok) StatusSafe else StatusWarning
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (ok) StatusSafeBg else StatusWarningBg,
                        border = BorderStroke(1.dp, chipColor.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                                contentDescription = null,
                                tint = chipColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "$label: ${if (ok) "พร้อม" else "รอเช็ค"}",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = chipColor
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Real OBD Speed (010D) acceleration timer (0-60, 0-80, 0-100 km/h).
 * Fast-polls 010D at 75ms when armed or running.
 */
@Composable
fun ObdAccelTimerContent(
    session: DiagnosticSessionState,
    onArmTimer: () -> Unit,
    onResetTimer: () -> Unit
) {
    val timer = session.accelTimer
    val isConnected = session.connectionState == ConnectionState.CONNECTED

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "สถานะ: ${timer.phase.labelTh} · ความเร็ว OBD ล่าสุด ${timer.currentSpeedKmh} km/h (พีค ${timer.peakSpeedKmh} km/h)",
            style = MaterialTheme.typography.bodySmall,
            color = when (timer.phase) {
                AccelTimerPhase.RUNNING -> RacingOrange
                AccelTimerPhase.ARMED -> TelemetryCyan
                AccelTimerPhase.DONE -> StatusSafe
                AccelTimerPhase.IDLE -> TextSecondary
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AccelSplitBox("0–60 km/h", timer.time0To60Sec, RacingOrange, Modifier.weight(1f))
            AccelSplitBox("0–80 km/h", timer.time0To80Sec, TelemetryCyan, Modifier.weight(1f))
            AccelSplitBox("0–100 km/h", timer.time0To100Sec, StatusSafe, Modifier.weight(1f))
        }

        if (timer.phase == AccelTimerPhase.RUNNING) {
            Text(
                text = String.format("เวลาที่ผ่านไป: %.2f วินาที", timer.elapsedSec),
                fontFamily = MonoFontFamily,
                fontSize = 12.sp,
                color = RacingOrange
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onArmTimer,
                enabled = isConnected && !timer.isActive,
                colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("obd_accel_arm_btn")
            ) {
                Text(
                    text = when (timer.phase) {
                        AccelTimerPhase.ARMED -> "รอออกตัว (>2 km/h)"
                        AccelTimerPhase.RUNNING -> "กำลังจับเวลา..."
                        else -> "ตั้งเวลาจับอัตราเร่ง"
                    },
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = onResetTimer,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("obd_accel_reset_btn")
            ) {
                Text("รีเซ็ต")
            }
        }
    }
}

@Composable
private fun AccelSplitBox(
    label: String,
    sec: Float?,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = ChassisSurfaceHigh,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontFamily = MonoFontFamily, fontSize = 10.sp, color = TextMuted, maxLines = 1)
            Text(
                text = sec?.let { String.format("%.2fs", it) } ?: "—",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = if (sec != null) accent else TextMuted,
                maxLines = 1
            )
        }
    }
}

/**
 * Mode 09 ECU Vehicle Info (VIN 0902 / Calibration ID 0904) + manual Supported PIDs scan (0100/0120/0140).
 */
@Composable
fun VehicleInfoMode09Content(
    session: DiagnosticSessionState,
    onReadVehicleInfo: () -> Unit,
    onScanSupportedPids: () -> Unit
) {
    val isConnected = session.connectionState == ConnectionState.CONNECTED
    val info = session.vehicleInfo

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBg)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            InfoKeyValueRow("VIN (0902)", info.vin ?: "—", TelemetryCyan)
            InfoKeyValueRow("Cal ID (0904)", info.calibrationId ?: "—", RacingOrange)
            InfoKeyValueRow(
                label = "PID ที่รองรับ",
                value = if (session.pidsDetected) "${session.supportedPids.size} รายการ (0100/20/40)" else "ยังไม่ได้สแกน",
                accent = if (session.pidsDetected) StatusSafe else TextMuted
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onReadVehicleInfo,
                enabled = isConnected,
                colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("obd_read_mode09_btn")
            ) {
                Text("อ่านข้อมูลกล่อง", maxLines = 1)
            }
            OutlinedButton(
                onClick = onScanSupportedPids,
                enabled = isConnected,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("obd_scan_pids_btn")
            ) {
                Text("สแกน PID", maxLines = 1)
            }
        }
        Text(
            text = "ข้อมูล VIN และ Cal ID จะถูกแนบในรายงานส่งให้ช่างอัตโนมัติ (บางรุ่นรถเล็ก/K-Line อาจไม่รองรับ Mode 09)",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )
    }
}

@Composable
private fun InfoKeyValueRow(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontFamily = MonoFontFamily, fontSize = 11.sp, color = TextSecondary)
        Text(value, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent)
    }
}
