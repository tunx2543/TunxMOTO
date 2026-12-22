package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hardware.ConnectionState
import com.example.hardware.DiagnosticSessionState
import com.example.hardware.SafetyGateLevel
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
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
 * Battery/Temperature Safety Gate card, Real Datalogger (Record + CSV Save/Load + Replay scrubber),
 * and Read-Only .BIN ROM File Inspector & Checksum Verifier.
 */
@Composable
fun SafetyGateCard(
    session: DiagnosticSessionState,
    modifier: Modifier = Modifier
) {
    val gate = session.safetyGate
    val color = when (gate.level) {
        SafetyGateLevel.CRITICAL_LOCK -> StatusCritical
        SafetyGateLevel.WARNING -> StatusWarning
        SafetyGateLevel.SAFE -> StatusSafe
        SafetyGateLevel.IDLE -> TelemetryCyan
    }
    val bg = when (gate.level) {
        SafetyGateLevel.CRITICAL_LOCK -> StatusCriticalBg
        SafetyGateLevel.WARNING -> StatusWarningBg
        SafetyGateLevel.SAFE -> StatusSafeBg
        SafetyGateLevel.IDLE -> ChassisSurfaceHigh
    }
    val icon = when (gate.level) {
        SafetyGateLevel.CRITICAL_LOCK -> Icons.Rounded.BatteryAlert
        SafetyGateLevel.WARNING -> Icons.Rounded.Warning
        SafetyGateLevel.SAFE -> Icons.Rounded.VerifiedUser
        SafetyGateLevel.IDLE -> Icons.Rounded.BatteryChargingFull
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = bg,
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Safety Gate: ${gate.title}",
                    style = MaterialTheme.typography.labelLarge,
                    color = color
                )
                Text(
                    text = gate.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun DataloggerCard(
    session: DiagnosticSessionState,
    onToggleRecording: () -> Unit,
    onClearRecorded: () -> Unit,
    onExportLogCsv: () -> Unit,
    onOpenReplayCsv: () -> Unit,
    onSeekReplay: (Int) -> Unit,
    onToggleReplayPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val replayFrame = session.replayFrames.getOrNull(session.replayIndex)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(1.dp, if (session.isRecordingLog) StatusCritical.copy(alpha = 0.7f) else ChassisOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("บันทึกค่าจริง & Replay (Datalogger)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    text = "${session.recordedFrames.size} เฟรม",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = if (session.isRecordingLog) StatusCritical else TextMuted
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onToggleRecording,
                    enabled = session.connectionState == ConnectionState.CONNECTED || session.isRecordingLog,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("log_record_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (session.isRecordingLog) StatusCritical else RacingOrange
                    )
                ) {
                    Icon(
                        if (session.isRecordingLog) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (session.isRecordingLog) "หยุดอัด" else "เริ่มอัด Log", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onExportLogCsv,
                    enabled = session.recordedFrames.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("log_save_csv_btn")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("บันทึก CSV", maxLines = 1)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onOpenReplayCsv,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("log_open_replay_btn")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("เปิดไฟล์ Log เล่นซ้ำ", maxLines = 1)
                }
                if (session.recordedFrames.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearRecorded,
                        modifier = Modifier.height(48.dp).testTag("log_clear_btn")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "ล้าง Log")
                    }
                }
            }

            if (session.replayFrames.isNotEmpty() && replayFrame != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = ChassisSurfaceHigh,
                    border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Replay Log จริง: ${session.replayFileName ?: "datalog.csv"}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TelemetryCyan,
                                    maxLines = 1
                                )
                                Text(
                                    text = "t=${String.format("%.2f", replayFrame.elapsedSec)}s · ${replayFrame.rpm ?: "—"} RPM · TPS ${replayFrame.tpsPct?.let { String.format("%.1f", it) } ?: "—"}% · ไฟ ${replayFrame.timingDeg?.let { String.format("%.1f", it) } ?: "—"}° · แบต ${replayFrame.batteryVolts?.let { String.format("%.2f", it) } ?: "—"}V",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    color = TextPrimary
                                )
                            }
                            FilledTonalButton(
                                onClick = onToggleReplayPlay,
                                modifier = Modifier.height(48.dp).testTag("log_replay_play_btn")
                            ) {
                                Icon(
                                    if (session.isReplaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (session.isReplaying) "หยุดเล่นซ้ำ" else "เล่นซ้ำ"
                                )
                            }
                        }

                        if (session.replayFrames.size > 1) {
                            Slider(
                                value = session.replayIndex.toFloat(),
                                onValueChange = { onSeekReplay(it.toInt()) },
                                valueRange = 0f..(session.replayFrames.lastIndex).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = TelemetryCyan,
                                    activeTrackColor = TelemetryCyan,
                                    inactiveTrackColor = ChassisOutline
                                ),
                                modifier = Modifier.testTag("log_replay_slider")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BinInspectorCard(
    session: DiagnosticSessionState,
    onPickBinFile: () -> Unit,
    onPickBinViaFileManager: () -> Unit = onPickBinFile,
    modifier: Modifier = Modifier
) {
    val result = session.binInspection

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Description, contentDescription = null, tint = TelemetryCyan)
                    Text("ตรวจสอบไฟล์ .BIN (Read-Only)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text("64KB–2MB", fontFamily = MonoFontFamily, fontSize = 10.sp, color = TextMuted)
            }

            Text(
                text = "เลือกไฟล์ ROM (.BIN) ที่มีอยู่เพื่อคำนวณ SHA-256, CRC-32, Additive/Complement Checksum, ตรวจไบต์ว่าง (FF%/00%) และสแกนรหัสกล่อง ECM อัตโนมัติ (ไม่เขียนทับกล่องรถ)",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Button(
                onClick = onPickBinFile,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bin_pick_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan, contentColor = ObsidianBg)
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("เลือกไฟล์ .BIN จากเครื่อง", maxLines = 1)
            }

            OutlinedButton(
                onClick = onPickBinViaFileManager,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bin_pick_alt_btn"),
                border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TelemetryCyan)
            ) {
                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("เปิดผ่านแอปจัดการไฟล์อื่น (ถ้าหาไม่เจอ)", maxLines = 1)
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = ChassisSurfaceHigh.copy(alpha = 0.65f)
            ) {
                Text(
                    text = "💡 หากไม่เห็นไฟล์ .BIN: กดเมนู ☰ มุมซ้ายบน → เลือกที่จัดเก็บข้อมูลภายใน → Download (หลีกเลี่ยงโฟลเดอร์ Android/data และแตกไฟล์ .zip/.rar ก่อนเปิด)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            if (result != null) {
                val accent = if (result.isSuspiciousDump) StatusCritical else StatusSafe
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = ChassisSurfaceHigh,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(result.fileName, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text(
                            text = "${result.sizeBytes} bytes · ${result.sizeCategory}",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = TelemetryCyan
                        )
                        Text(
                            text = "CRC-32: ${result.crc32Hex} · Sum16: ${result.additiveSum16Hex} · CS8: 0x${result.complement8Hex}",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = StatusSafe
                        )
                        Text(
                            text = "SHA-256: ${result.sha256Short}… · FF: ${String.format("%.1f", result.ffBytePct)}% · 00: ${String.format("%.1f", result.zeroBytePct)}%",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = TextSecondary
                        )

                        if (result.detectedIdentifiers.isNotEmpty()) {
                            Text(
                                text = "รหัสที่พบในไฟล์: ${result.detectedIdentifiers.joinToString(", ")}",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                color = RacingOrange
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianBg)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = result.headerHexPreview,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        }

                        Text(
                            text = result.safetyNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = accent
                        )
                    }
                }
            }
        }
    }
}
