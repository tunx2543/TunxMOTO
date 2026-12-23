package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.domain.EcuMapEngine
import com.example.hardware.BatteryVerdict
import com.example.hardware.ConnectionState
import com.example.hardware.ConnectionTransport
import com.example.hardware.DataloggerEngine
import com.example.hardware.DiagnosticSessionState
import com.example.hardware.HardwareDeviceItem
import com.example.hardware.ObdProtocols
import com.example.hardware.SafetyGateLevel
import com.example.hardware.TpsVerdict
import com.example.ui.components.CompactExpandCard
import com.example.ui.components.SegmentedSubTabBar
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.RacingOrangeContainer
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
import com.example.ui.viewmodel.DiagSubTab
import java.io.ByteArrayOutputStream

@Composable
fun DiagScreen(
    bikeName: String,
    yearLabel: String,
    platformId: String,
    subTab: DiagSubTab,
    session: DiagnosticSessionState,
    onSelectSubTab: (DiagSubTab) -> Unit,
    onSelectTransport: (ConnectionTransport) -> Unit,
    onScanDevices: () -> Unit,
    onConnectDevice: (HardwareDeviceItem) -> Unit,
    onDisconnect: () -> Unit,
    onTogglePolling: () -> Unit,
    onReadDtc: () -> Unit,
    onClearDtc: () -> Unit,
    onSendHondaInit: () -> Unit,
    onToggleLogRecording: () -> Unit,
    onClearRecordedLog: () -> Unit,
    onBuildDatalogCsv: () -> String,
    onLoadReplayCsv: (String, String) -> Unit,
    onSeekReplay: (Int) -> Unit,
    onToggleReplayPlay: () -> Unit,
    onStartTpsSweep: () -> Unit,
    onStopTpsSweep: () -> Unit,
    onResetTpsSweep: () -> Unit,
    onStartBatteryTest: () -> Unit,
    onStopBatteryTest: () -> Unit,
    onResetBatteryTest: () -> Unit,
    onReadFreezeFrame: () -> Unit,
    onReadExtendedDtcs: () -> Unit,
    onReadReadiness: () -> Unit,
    onReadVehicleInfo: () -> Unit,
    onScanSupportedPids: () -> Unit,
    onArmAccelTimer: () -> Unit,
    onResetAccelTimer: () -> Unit,
    onOpenXray: () -> Unit,
    onBuildDiagnosticReport: () -> String,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showRidingHud by remember { mutableStateOf(false) }
    var pendingLogCsvContent by remember { mutableStateOf("") }

    fun readDisplayName(uri: Uri, fallback: String): String =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback

    fun readBoundedBytes(uri: Uri, maxBytes: Int): ByteArray? =
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) return@use ByteArray(maxBytes + 1)
                out.write(buf, 0, read)
            }
            out.toByteArray()
        }

    val saveLogCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null && pendingLogCsvContent.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingLogCsvContent.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess { onNotify("ส่งออกไฟล์ Datalog CSV เรียบร้อยแล้ว") }
                .onFailure { onNotify("ส่งออกไฟล์ Datalog CSV ไม่สำเร็จ") }
        }
    }

    val openReplayCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val name = readDisplayName(uri, "datalog.csv")
                val bytes = readBoundedBytes(uri, DataloggerEngine.MAX_REPLAY_CSV_BYTES)
                name to bytes
            }.onSuccess { (name, bytes) ->
                if (bytes == null) onNotify("ไม่สามารถเปิดไฟล์ Log CSV ได้")
                else if (bytes.size > DataloggerEngine.MAX_REPLAY_CSV_BYTES) onNotify("ไฟล์ Log ใหญ่เกิน 2MB กรุณาแบ่งไฟล์ก่อนเปิด")
                else onLoadReplayCsv(name, bytes.toString(Charsets.UTF_8))
            }.onFailure { onNotify("อ่านไฟล์ Log CSV ไม่สำเร็จ") }
        }
    }

    val shareReport: () -> Unit = {
        val report = onBuildDiagnosticReport()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "รายงานตรวจเช็ค $bikeName ($yearLabel)")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "แชร์รายงานตรวจเช็คให้ช่าง / LINE"))
        }.onFailure {
            onNotify("ไม่พบแอพที่รองรับการแชร์ข้อความบนเครื่องนี้")
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SegmentedSubTabBar(
            items = listOf(
                Triple(DiagSubTab.LIVE, "ค่าสด & HUD", "diag_tab_live"),
                Triple(DiagSubTab.CHECKS, "ตรวจเช็ค", "diag_tab_checks"),
                Triple(DiagSubTab.TOOLS, "เครื่องมือ", "diag_tab_tools")
            ),
            selected = subTab,
            onSelect = onSelectSubTab
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (subTab) {
                DiagSubTab.LIVE -> {
                    item {
                        CompactConnectionCard(
                            session = session,
                            onSelectTransport = onSelectTransport,
                            onScanDevices = onScanDevices,
                            onConnectDevice = onConnectDevice,
                            onDisconnect = onDisconnect,
                            onNotify = onNotify
                        )
                    }
                    item { CompactSafetyStrip(session = session) }
                    item {
                        TrimWatchBanner(
                            session = session,
                            onOpenXray = onOpenXray
                        )
                    }
                    item {
                        // Primary vs Secondary Action Row — strictly 1 bright orange primary action
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (session.connectionState == ConnectionState.CONNECTED) {
                                Button(
                                    onClick = onTogglePolling,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (session.isPolling) StatusCritical else RacingOrange
                                    ),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("obd_poll_toggle")
                                ) {
                                    Icon(
                                        if (session.isPolling) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (session.isPolling) "หยุดอ่านสด" else "เริ่มอ่านสด")
                                }
                            }
                            OutlinedButton(
                                onClick = { showRidingHud = true },
                                border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .weight(if (session.connectionState == ConnectionState.CONNECTED) 0.72f else 1f)
                                    .height(48.dp)
                                    .testTag("open_riding_hud_btn")
                            ) {
                                Icon(Icons.Rounded.Dashboard, contentDescription = null, tint = TelemetryCyan, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("แดชบอร์ด HUD", color = TelemetryCyan, maxLines = 1)
                            }
                        }
                    }
                    item { LiveTelemetryEssentialCard(session = session) }
                }

                DiagSubTab.CHECKS -> {
                    item {
                        DiagChecksContent(
                            session = session,
                            onReadDtc = onReadDtc,
                            onReadExtendedDtcs = onReadExtendedDtcs,
                            onClearDtc = onClearDtc,
                            onShareReport = shareReport,
                            onStartTpsSweep = onStartTpsSweep,
                            onStopTpsSweep = onStopTpsSweep,
                            onResetTpsSweep = onResetTpsSweep,
                            onStartBatteryTest = onStartBatteryTest,
                            onStopBatteryTest = onStopBatteryTest,
                            onResetBatteryTest = onResetBatteryTest,
                            onReadFreezeFrame = onReadFreezeFrame,
                            onReadReadiness = onReadReadiness,
                            onArmAccelTimer = onArmAccelTimer,
                            onResetAccelTimer = onResetAccelTimer
                        )
                    }
                }

                DiagSubTab.TOOLS -> {
                    item {
                        DiagToolsContent(
                            session = session,
                            onReadVehicleInfo = onReadVehicleInfo,
                            onScanSupportedPids = onScanSupportedPids,
                            onSendHondaInit = onSendHondaInit,
                            onToggleLogRecording = onToggleLogRecording,
                            onClearRecordedLog = onClearRecordedLog,
                            onExportLogCsv = {
                                pendingLogCsvContent = onBuildDatalogCsv()
                                saveLogCsvLauncher.launch("mototune_log_$platformId.csv")
                            },
                            onOpenReplayCsv = {
                                openReplayCsvLauncher.launch(arrayOf("text/*", "text/csv", "application/octet-stream"))
                            },
                            onSeekReplay = onSeekReplay,
                            onToggleReplayPlay = onToggleReplayPlay
                        )
                    }
                }
            }
        }
    }

    if (showRidingHud) {
        RidingDashboardDialog(
            session = session,
            bikeName = "$bikeName ($yearLabel)",
            onDismiss = { showRidingHud = false }
        )
    }
}

@Composable
private fun CompactConnectionCard(
    session: DiagnosticSessionState,
    onSelectTransport: (ConnectionTransport) -> Unit,
    onScanDevices: () -> Unit,
    onConnectDevice: (HardwareDeviceItem) -> Unit,
    onDisconnect: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val isConnected = session.connectionState == ConnectionState.CONNECTED
    var expandedWhenConnected by remember { mutableStateOf(false) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it }) onScanDevices()
        else onNotify("ไม่ได้รับสิทธิ์ Bluetooth กรุณาอนุญาตเพื่อสแกนอแดปเตอร์ OBD2")
    }

    val ensureBtThenScan = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val needConnect = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            val needScan = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
            if (needConnect || needScan) {
                btPermissionLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
            } else onScanDevices()
        } else onScanDevices()
    }

    // When connected, collapse cleanly to a 1-line green strip!
    if (isConnected && !expandedWhenConnected) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expandedWhenConnected = true },
            shape = RoundedCornerShape(14.dp),
            color = StatusSafeBg,
            border = BorderStroke(1.dp, StatusSafe.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(StatusSafe))
                Text(
                    text = "เชื่อมต่อ: ${session.connectedDeviceName ?: "OBD2"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = StatusSafe,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text("จัดการ", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
        }
        return
    }

    val statusColor = when (session.connectionState) {
        ConnectionState.CONNECTED -> StatusSafe
        ConnectionState.CONNECTING -> TelemetryCyan
        ConnectionState.ERROR -> StatusCritical
        ConnectionState.DISCONNECTED -> StatusWarning
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ChassisSurface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        if (session.transport == ConnectionTransport.USB_OTG_FTDI) Icons.Rounded.Usb else Icons.Rounded.Bluetooth,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(session.connectionState.label, style = MaterialTheme.typography.titleMedium, color = statusColor)
                }
                if (isConnected) {
                    Text(
                        text = "ย่อ ▴",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        modifier = Modifier.clickable { expandedWhenConnected = false }.padding(6.dp)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ConnectionTransport.entries.forEach { t ->
                    val selected = session.transport == t
                    Surface(
                        onClick = { onSelectTransport(t) },
                        modifier = Modifier.weight(1f).height(44.dp).testTag("obd_transport_${t.name.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) RacingOrangeContainer else ChassisSurfaceHigh,
                        border = BorderStroke(1.dp, if (selected) RacingOrange else ChassisOutline)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(
                                if (t == ConnectionTransport.USB_OTG_FTDI) Icons.Rounded.Cable else Icons.Rounded.Bluetooth,
                                contentDescription = null,
                                tint = if (selected) RacingOrange else TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(t.shortLabel, style = MaterialTheme.typography.labelLarge, color = if (selected) RacingOrange else TextSecondary)
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (session.transport == ConnectionTransport.BLUETOOTH_SPP) ensureBtThenScan()
                        else onScanDevices()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("obd_scan_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("สแกนอุปกรณ์จริง", maxLines = 1)
                }
                if (isConnected) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier.height(48.dp).testTag("obd_disconnect_btn")
                    ) {
                        Icon(Icons.Rounded.LinkOff, contentDescription = "ตัดการเชื่อมต่อ", modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (session.statusMessage.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("obd_status_message"),
                    shape = RoundedCornerShape(10.dp),
                    color = when (session.connectionState) {
                        ConnectionState.ERROR -> StatusCriticalBg
                        ConnectionState.CONNECTING -> TelemetryCyan.copy(alpha = 0.12f)
                        ConnectionState.CONNECTED -> StatusSafeBg
                        ConnectionState.DISCONNECTED -> ChassisSurfaceHigh
                    },
                    border = BorderStroke(
                        1.dp,
                        when (session.connectionState) {
                            ConnectionState.ERROR -> StatusCritical.copy(alpha = 0.5f)
                            ConnectionState.CONNECTING -> TelemetryCyan.copy(alpha = 0.45f)
                            ConnectionState.CONNECTED -> StatusSafe.copy(alpha = 0.4f)
                            ConnectionState.DISCONNECTED -> ChassisOutline.copy(alpha = 0.7f)
                        }
                    )
                ) {
                    Text(
                        text = session.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = when (session.connectionState) {
                            ConnectionState.ERROR -> StatusCritical
                            ConnectionState.CONNECTING -> TelemetryCyan
                            ConnectionState.CONNECTED -> StatusSafe
                            ConnectionState.DISCONNECTED -> TextSecondary
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            if (session.devices.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    session.devices.forEach { dev ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onConnectDevice(dev) }.testTag("obd_device_${dev.id}"),
                            shape = RoundedCornerShape(10.dp),
                            color = ChassisSurfaceHigh,
                            border = BorderStroke(1.dp, ChassisOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.name, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                    Text(dev.detail, fontFamily = MonoFontFamily, fontSize = 10.sp, color = TextMuted)
                                }
                                Text("ต่อ", style = MaterialTheme.typography.labelLarge, color = RacingOrange)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSafetyStrip(session: DiagnosticSessionState) {
    val gate = session.safetyGate
    var expanded by remember { mutableStateOf(false) }
    val (color, bg, icon) = when (gate.level) {
        SafetyGateLevel.CRITICAL_LOCK -> Triple(StatusCritical, StatusCriticalBg, Icons.Rounded.ErrorOutline)
        SafetyGateLevel.WARNING -> Triple(StatusWarning, StatusWarningBg, Icons.Rounded.Warning)
        SafetyGateLevel.SAFE -> Triple(StatusSafe, StatusSafeBg, Icons.Rounded.VerifiedUser)
        SafetyGateLevel.IDLE -> Triple(TelemetryCyan, ChassisSurface, Icons.Rounded.Security)
    }
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                Text(
                    text = gate.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = color,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Text(
                    text = gate.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

private data class AdvTelemetryTile(
    val label: String,
    val value: String,
    val unit: String,
    val accent: Color
)

@Composable
private fun LiveTelemetryEssentialCard(session: DiagnosticSessionState) {
    val t = session.telemetry
    var showFuelTrim by remember { mutableStateOf(false) }
    val effectiveFuelRate = t.fuelRateLh ?: t.estimatedFuelRateLh
    val fuelUnit = if (t.fuelRateLh != null) "L/h (ECU)" else if (t.estimatedFuelRateLh != null) "L/h (คำนวณ)" else "L/h"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("ค่าหลักจากกล่อง (Mode 01)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                if (session.pidsDetected && session.supportedPids.isNotEmpty()) {
                    Text(
                        text = "รองรับ ${session.supportedPids.size} PID",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        color = StatusSafe
                    )
                } else if (session.connectionState != ConnectionState.CONNECTED) {
                    Text("รอเชื่อมต่อ", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CleanGaugeTile("รอบเครื่อง", t.rpm?.toString() ?: "—", "RPM", RacingOrange, Modifier.weight(1f))
                CleanGaugeTile("ความเร็ว", t.speedKmh?.toString() ?: "—", "km/h", TextPrimary, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CleanGaugeTile("คันเร่ง TPS", t.tpsPct?.let { String.format("%.1f", it) } ?: "—", "%", TelemetryCyan, Modifier.weight(1f))
                CleanGaugeTile("อุณหภูมิ ECT", t.ectC?.let { String.format("%.0f", it) } ?: "—", "°C", StatusWarning, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CleanGaugeTile("ไฟแบต", t.batteryVolts?.let { String.format("%.2f", it) } ?: "—", "V", StatusSafe, Modifier.weight(1f))
                CleanGaugeTile("แรงดัน MAP", t.mapKpa?.toString() ?: "—", "kPa", TelemetryCyan, Modifier.weight(1f))
            }

            val filterBySupported = session.pidsDetected && session.supportedPids.isNotEmpty()
            fun supports(pid: Int): Boolean = !filterBySupported || pid in session.supportedPids

            val advTiles = buildList {
                if (supports(0x06)) add(AdvTelemetryTile("STFT (0106)", t.stftPct?.let { String.format("%+.1f", it) } ?: "—", "%", StatusSafe))
                if (supports(0x07)) add(AdvTelemetryTile("LTFT (0107)", t.ltftPct?.let { String.format("%+.1f", it) } ?: "—", "%", TelemetryCyan))
                if (supports(0x44)) add(AdvTelemetryTile("AFR (0144)", t.commandedAfr?.let { String.format("%.1f", it) } ?: "—", t.lambdaRatio?.let { String.format("λ%.2f", it) } ?: "AFR", RacingOrange))
                if (supports(0x14)) add(AdvTelemetryTile("O2 (0114)", t.o2Volts?.let { String.format("%.2f", it) } ?: "—", "V", StatusInfo))
                if (supports(0x5E) || effectiveFuelRate != null || !filterBySupported) {
                    add(AdvTelemetryTile("อัตราใช้", effectiveFuelRate?.let { String.format("%.2f", it) } ?: "—", fuelUnit, StatusWarning))
                }
                if (t.estimatedKmPerL != null || !filterBySupported) {
                    add(AdvTelemetryTile("ประหยัดสด", t.estimatedKmPerL?.let { String.format("%.1f", it) } ?: "—", "km/L", StatusSafe))
                }
                if (supports(0x0F)) add(AdvTelemetryTile("ไอดี IAT", t.iatC?.let { String.format("%.0f", it) } ?: "—", "°C", StatusInfo))
                if (supports(0x0E)) add(AdvTelemetryTile("องศาไฟ", t.timingAdvanceDeg?.let { String.format("%.1f", it) } ?: "—", "°BTDC", RacingOrange))
            }

            if (advTiles.isNotEmpty()) {
                // Quiet toggle for advanced fuel/trim PIDs so screen stays calm
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ChassisSurfaceHigh)
                        .clickable { showFuelTrim = !showFuelTrim }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (filterBySupported) "ค่าขั้นสูงที่รถรองรับ (${advTiles.size})" else "น้ำมัน / AFR / STFT / LTFT / O2",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Icon(
                        if (showFuelTrim) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(visible = showFuelTrim) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        advTiles.chunked(2).forEach { pair ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { tile ->
                                    CleanGaugeTile(tile.label, tile.value, tile.unit, tile.accent, Modifier.weight(1f))
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagChecksContent(
    session: DiagnosticSessionState,
    onReadDtc: () -> Unit,
    onReadExtendedDtcs: () -> Unit,
    onClearDtc: () -> Unit,
    onShareReport: () -> Unit,
    onStartTpsSweep: () -> Unit,
    onStopTpsSweep: () -> Unit,
    onResetTpsSweep: () -> Unit,
    onStartBatteryTest: () -> Unit,
    onStopBatteryTest: () -> Unit,
    onResetBatteryTest: () -> Unit,
    onReadFreezeFrame: () -> Unit,
    onReadReadiness: () -> Unit,
    onArmAccelTimer: () -> Unit,
    onResetAccelTimer: () -> Unit
) {
    var openCard by remember { mutableStateOf("dtc") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (session.connectionState != ConnectionState.CONNECTED) {
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("checks_disconnected_hint"),
                shape = RoundedCornerShape(12.dp),
                color = StatusWarningBg,
                border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                    Text(
                        text = "ยังไม่ได้เชื่อมต่อ OBD2 — ปุ่มตรวจเช็คจะกดได้เมื่อเชื่อมต่ออแดปเตอร์ที่แท็บ \"ค่าสด & HUD\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning
                    )
                }
            }
        }
        // 1. DTC Codes (Mode 03 + Pending 07 + Permanent 0A)
        val extraDtcCount = session.pendingDtcCodes.size + session.permanentDtcCodes.size
        val dtcBadge = when {
            session.dtcCodes.isEmpty() && extraDtcCount == 0 -> "0 โค้ด"
            extraDtcCount > 0 -> "${session.dtcCodes.size}+$extraDtcCount โค้ด"
            else -> "${session.dtcCodes.size} โค้ด"
        }
        CompactExpandCard(
            title = "โค้ดไฟโชว์ (DTC 03/07/0A)",
            badgeText = dtcBadge,
            badgeColor = when {
                session.dtcCodes.isNotEmpty() -> StatusCritical
                extraDtcCount > 0 -> StatusWarning
                else -> StatusSafe
            },
            icon = Icons.Rounded.ErrorOutline,
            expanded = openCard == "dtc",
            onToggle = { openCard = if (openCard == "dtc") "" else "dtc" },
            testTag = "check_card_dtc"
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onReadDtc,
                    enabled = session.connectionState == ConnectionState.CONNECTED,
                    colors = ButtonDefaults.buttonColors(containerColor = RacingOrange),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("obd_read_dtc_btn")
                ) { Text("อ่าน 03", maxLines = 1) }
                OutlinedButton(
                    onClick = onReadExtendedDtcs,
                    enabled = session.connectionState == ConnectionState.CONNECTED,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("obd_read_ext_dtc_btn")
                ) { Text("อ่าน 07/0A", maxLines = 1) }
                OutlinedButton(
                    onClick = onClearDtc,
                    enabled = session.connectionState == ConnectionState.CONNECTED && !session.safetyGate.blockWriteActions,
                    modifier = Modifier.height(48.dp).testTag("obd_clear_dtc_btn")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = "ลบโค้ด", modifier = Modifier.size(18.dp))
                }
            }
            if (session.dtcCodes.isEmpty() && extraDtcCount == 0) {
                Text(
                    text = if (session.connectionState == ConnectionState.CONNECTED) "ไม่พบโค้ดผิดปกติ" else "ต่ออแดปเตอร์ OBD2 ก่อนกดอ่านโค้ดจริง",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                session.dtcCodes.forEach { dtc ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = StatusCriticalBg,
                        border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${dtc.code}${dtc.milBlink?.let { " · $it" } ?: ""} — ${dtc.titleTh}", style = MaterialTheme.typography.labelLarge, color = StatusCritical)
                            Text(dtc.causeHintTh, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
                if (session.pendingDtcCodes.isNotEmpty()) {
                    Text("Pending (Mode 07 — กำลังจะเกิด)", style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                    session.pendingDtcCodes.forEach { dtc ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = StatusWarningBg,
                            border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${dtc.code} — ${dtc.titleTh}", style = MaterialTheme.typography.labelLarge, color = StatusWarning)
                                Text(dtc.causeHintTh, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
                if (session.permanentDtcCodes.isNotEmpty()) {
                    Text("Permanent (Mode 0A — ลบไม่ได้จนกว่ารถหายเสีย)", style = MaterialTheme.typography.labelSmall, color = StatusInfo)
                    session.permanentDtcCodes.forEach { dtc ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = ChassisSurfaceHigh,
                            border = BorderStroke(1.dp, StatusInfo.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${dtc.code} — ${dtc.titleTh}", style = MaterialTheme.typography.labelLarge, color = StatusInfo)
                                Text(dtc.causeHintTh, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        // 2. TPS Sweep & Sensor Health
        val tpsColor = when (session.tpsSweep.verdict) {
            TpsVerdict.PASS -> StatusSafe
            TpsVerdict.WARN -> StatusWarning
            TpsVerdict.FAIL -> StatusCritical
            TpsVerdict.RECORDING -> RacingOrange
            else -> TelemetryCyan
        }
        CompactExpandCard(
            title = "เทสเซ็นเซอร์ & TPS Sweep",
            badgeText = session.tpsSweep.verdict.titleTh,
            badgeColor = tpsColor,
            icon = Icons.Rounded.Tune,
            expanded = openCard == "tps",
            onToggle = { openCard = if (openCard == "tps") "" else "tps" },
            testTag = "check_card_tps"
        ) {
            SensorHealthCard(
                session = session,
                onStartTpsSweep = onStartTpsSweep,
                onStopTpsSweep = onStopTpsSweep,
                onResetTpsSweep = onResetTpsSweep
            )
        }

        // 3. Battery Crank & Charge Test
        val batColor = when (session.batteryTest.verdict) {
            BatteryVerdict.PASS -> StatusSafe
            BatteryVerdict.WARN, BatteryVerdict.INSUFFICIENT -> StatusWarning
            BatteryVerdict.FAIL -> StatusCritical
            BatteryVerdict.RECORDING -> TelemetryCyan
            BatteryVerdict.IDLE -> TextSecondary
        }
        CompactExpandCard(
            title = "เทสแบต & ระบบชาร์จ (0142)",
            badgeText = session.batteryTest.verdict.titleTh,
            badgeColor = batColor,
            icon = Icons.Rounded.BatteryChargingFull,
            expanded = openCard == "battery",
            onToggle = { openCard = if (openCard == "battery") "" else "battery" },
            testTag = "check_card_battery"
        ) {
            BatteryTestCard(
                session = session,
                onStart = onStartBatteryTest,
                onStop = onStopBatteryTest,
                onReset = onResetBatteryTest
            )
        }

        // 4. Freeze Frame & Cooling Fan
        val coolBadge = session.coolingTracker.peakEctC?.let { String.format("พีค %.0f°C", it) } ?: "รอข้อมูล"
        CompactExpandCard(
            title = "พัดลมหม้อน้ำ & Freeze Frame",
            badgeText = coolBadge,
            badgeColor = if (session.coolingTracker.isOverheating) StatusCritical else TelemetryCyan,
            icon = Icons.Rounded.Thermostat,
            expanded = openCard == "cooling",
            onToggle = { openCard = if (openCard == "cooling") "" else "cooling" },
            testTag = "check_card_cooling"
        ) {
            FreezeFrameAndFanCard(
                session = session,
                onReadFreezeFrame = onReadFreezeFrame,
                onShareReport = onShareReport
            )
        }

        // 5. Used-Bike Readiness Check (0101 / 0131 / 0121)
        val readBadgeColor = when {
            !session.readiness.hasData -> TelemetryCyan
            session.readiness.milOn -> StatusCritical
            session.readiness.isSuspicious -> StatusWarning
            else -> StatusSafe
        }
        CompactExpandCard(
            title = "เช็ครถมือสอง (0101 / 0131)",
            badgeText = if (session.readiness.hasData) {
                session.readiness.distanceSinceClearKm?.let { "${it} กม." } ?: if (session.readiness.isSuspicious) "ระวัง!" else "พร้อม"
            } else "รอเช็ค",
            badgeColor = readBadgeColor,
            icon = Icons.Rounded.VerifiedUser,
            expanded = openCard == "readiness",
            onToggle = { openCard = if (openCard == "readiness") "" else "readiness" },
            testTag = "check_card_readiness"
        ) {
            ReadinessUsedBikeContent(
                session = session,
                onReadReadiness = onReadReadiness
            )
        }

        // 6. OBD Speed Acceleration Timer (010D)
        val accelBadge = session.accelTimer.time0To60Sec?.let { String.format("0-60: %.2fs", it) }
            ?: if (session.accelTimer.isActive) "ทำงานอยู่" else "0–100 km/h"
        CompactExpandCard(
            title = "จับเวลาอัตราเร่ง OBD (010D)",
            badgeText = accelBadge,
            badgeColor = if (session.accelTimer.isActive) RacingOrange else TelemetryCyan,
            icon = Icons.Rounded.Speed,
            expanded = openCard == "accel",
            onToggle = { openCard = if (openCard == "accel") "" else "accel" },
            testTag = "check_card_accel"
        ) {
            ObdAccelTimerContent(
                session = session,
                onArmTimer = onArmAccelTimer,
                onResetTimer = onResetAccelTimer
            )
        }

        // Quick Share Diagnostic Report Strip
        OutlinedButton(
            onClick = onShareReport,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("checks_share_report_btn")
        ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("แชร์สรุปผลตรวจเช็คทั้งหมดให้ช่าง / LINE")
        }
    }
}

@Composable
private fun DiagToolsContent(
    session: DiagnosticSessionState,
    onReadVehicleInfo: () -> Unit,
    onScanSupportedPids: () -> Unit,
    onSendHondaInit: () -> Unit,
    onToggleLogRecording: () -> Unit,
    onClearRecordedLog: () -> Unit,
    onExportLogCsv: () -> Unit,
    onOpenReplayCsv: () -> Unit,
    onSeekReplay: (Int) -> Unit,
    onToggleReplayPlay: () -> Unit
) {
    var openTool by remember { mutableStateOf("mode09") }
    var selectedTableId by remember { mutableIntStateOf(0x17) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (session.connectionState != ConnectionState.CONNECTED) {
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("tools_disconnected_hint"),
                shape = RoundedCornerShape(12.dp),
                color = ChassisSurfaceHigh,
                border = BorderStroke(1.dp, ChassisOutline.copy(alpha = 0.7f))
            ) {
                Text(
                    text = "โหมดออฟไลน์: เปิด Replay CSV และดูผังปลั๊กได้ทันที · ต่อ OBD2/USB-OTG เพื่ออ่าน Mode 09, สแกน PID หรืออัด Log",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }
        CompactExpandCard(
            title = "ข้อมูลกล่อง ECU (Mode 09)",
            badgeText = session.vehicleInfo.vin?.takeLast(6)?.let { "VIN …$it" }
                ?: if (session.pidsDetected) "${session.supportedPids.size} PID" else "VIN / CalID",
            badgeColor = if (session.vehicleInfo.hasData) StatusSafe else TelemetryCyan,
            icon = Icons.Rounded.Memory,
            expanded = openTool == "mode09",
            onToggle = { openTool = if (openTool == "mode09") "" else "mode09" },
            testTag = "tool_card_mode09"
        ) {
            VehicleInfoMode09Content(
                session = session,
                onReadVehicleInfo = onReadVehicleInfo,
                onScanSupportedPids = onScanSupportedPids
            )
        }
        CompactExpandCard(
            title = "Datalogger & Replay CSV",
            badgeText = "${session.recordedFrames.size} เฟรม",
            badgeColor = if (session.isRecordingLog) StatusCritical else TelemetryCyan,
            icon = Icons.Rounded.FiberManualRecord,
            expanded = openTool == "logger",
            onToggle = { openTool = if (openTool == "logger") "" else "logger" },
            testTag = "tool_card_logger"
        ) {
            DataloggerCard(
                session = session,
                onToggleRecording = onToggleLogRecording,
                onClearRecorded = onClearRecordedLog,
                onExportLogCsv = onExportLogCsv,
                onOpenReplayCsv = onOpenReplayCsv,
                onSeekReplay = onSeekReplay,
                onToggleReplayPlay = onToggleReplayPlay
            )
        }

        CompactExpandCard(
            title = "แล็บปลุกกล่อง Honda K-Line",
            badgeText = "10,400 bps",
            badgeColor = RacingOrange,
            icon = Icons.Rounded.Memory,
            expanded = openTool == "kline",
            onToggle = { openTool = if (openTool == "kline") "" else "kline" },
            testTag = "tool_card_kline"
        ) {
            val queryPacket = ObdProtocols.buildHondaTableQuery(selectedTableId)
            val csByte = queryPacket.last()
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0x11 to "T11", 0x13 to "T13", 0x17 to "T17", 0xD1 to "TD1").forEach { (id, label) ->
                    val active = selectedTableId == id
                    Surface(
                        onClick = { selectedTableId = id },
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) RacingOrangeContainer else ChassisSurfaceHigh,
                        border = BorderStroke(1.dp, if (active) RacingOrange else ChassisOutline),
                        modifier = Modifier.height(44.dp).weight(1f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, fontFamily = MonoFontFamily, fontSize = 11.sp, color = if (active) RacingOrange else TextSecondary)
                        }
                    }
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(ObsidianBg).padding(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(EcuMapEngine.formatHexPacket(queryPacket), fontFamily = MonoFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StatusSafe)
                    Text("Checksum = 0x${String.format("%02X", csByte)}", fontFamily = MonoFontFamily, fontSize = 11.sp, color = TextMuted)
                }
            }
            FilledTonalButton(
                onClick = onSendHondaInit,
                enabled = session.connectionState == ConnectionState.CONNECTED &&
                    session.transport == ConnectionTransport.USB_OTG_FTDI &&
                    !session.safetyGate.blockWriteActions,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("obd_kline_init_btn")
            ) {
                Text(if (session.safetyGate.blockWriteActions) "ล็อกชั่วคราว (เช็ค Safety Gate)" else "ส่งคำสั่งปลุกกล่อง K-Line")
            }
            if (session.protocolLog.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(ObsidianBg).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    session.protocolLog.takeLast(6).forEach { line ->
                        Text(line, fontFamily = MonoFontFamily, fontSize = 10.sp, color = TextSecondary)
                    }
                }
            }
        }

        ObdProtocols.PINOUT_GUIDES.forEach { guide ->
            CompactExpandCard(
                title = guide.title,
                badgeText = guide.protocolBadge,
                badgeColor = TelemetryCyan,
                icon = Icons.Rounded.Cable,
                expanded = openTool == guide.id,
                onToggle = { openTool = if (openTool == guide.id) "" else guide.id },
                testTag = "tool_pinout_${guide.id}"
            ) {
                Text(guide.bikesCovered, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(guide.baudInfo, fontFamily = MonoFontFamily, fontSize = 11.sp, color = RacingOrange)
                guide.pins.forEach { pin ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(ChassisSurfaceHigh).padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("P${pin.pinNumber}", fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = RacingOrange, modifier = Modifier.width(34.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${pin.label} (${pin.colorHint})", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            Text(pin.description, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                    }
                }
                Text(guide.safetyNote, style = MaterialTheme.typography.bodySmall, color = StatusWarning)
            }
        }

        CompactExpandCard(
            title = "ข้อควรระวังก่อนแฟลช/รีแมปกล่อง",
            badgeText = "SAFETY",
            badgeColor = StatusCritical,
            icon = Icons.Rounded.Security,
            expanded = openTool == "safety",
            onToggle = { openTool = if (openTool == "safety") "" else "safety" },
            testTag = "tool_card_safety"
        ) {
            Text(
                text = "• กล่อง Euro 5 (UDS ISO 14229) ล็อกสิทธิ์เขียนด้วย SecurityAccess (\$27 Seed/Key)\n" +
                    "• ต้องแก้ Internal ROM Checksum ทุกครั้งก่อนเขียนทับไฟล์ BIN ไม่งั้นกล่องจะ Brick\n" +
                    "• แรงดันแบตต้องนิ่ง 12.4–13.5V ตลอดการแฟลช และใช้สาย FTDI แท้ที่มีวงจรกันไฟย้อน",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun CleanGaugeTile(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = ChassisSurfaceHigh,
        border = BorderStroke(1.dp, ChassisOutline.copy(alpha = 0.75f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = value,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = accent,
                    maxLines = 1
                )
                Text(
                    text = unit,
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 3.dp),
                    maxLines = 1
                )
            }
        }
    }
}
