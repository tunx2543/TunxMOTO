package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Usb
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
import com.example.hardware.ConnectionState
import com.example.hardware.ConnectionTransport
import com.example.hardware.DiagnosticSessionState
import com.example.hardware.HardwareDeviceItem
import com.example.hardware.ObdProtocols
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

@Composable
fun LiveObdSection(
    session: DiagnosticSessionState,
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
    onExportLogCsv: () -> Unit,
    onOpenReplayCsv: () -> Unit,
    onSeekReplay: (Int) -> Unit,
    onToggleReplayPlay: () -> Unit,
    onStartTpsSweep: () -> Unit,
    onStopTpsSweep: () -> Unit,
    onResetTpsSweep: () -> Unit,
    onStartBatteryTest: () -> Unit,
    onStopBatteryTest: () -> Unit,
    onResetBatteryTest: () -> Unit,
    onReadFreezeFrame: () -> Unit,
    onBuildDiagnosticReport: () -> String,
    bikeName: String,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTableId by remember { mutableIntStateOf(0x17) }
    var showRidingHud by remember { androidx.compose.runtime.mutableStateOf(false) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.all { it }
        if (granted) {
            onScanDevices()
        } else {
            onNotify("ไม่ได้รับสิทธิ์ Bluetooth กรุณาอนุญาตเพื่อสแกนอแดปเตอร์ OBD2")
        }
    }

    val ensureBtThenScan = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val needConnect = ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
            val needScan = ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_SCAN
            ) != PackageManager.PERMISSION_GRANTED
            if (needConnect || needScan) {
                btPermissionLauncher.launch(
                    arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
                )
            } else {
                onScanDevices()
            }
        } else {
            onScanDevices()
        }
    }

    val statusColor = when (session.connectionState) {
        ConnectionState.CONNECTED -> StatusSafe
        ConnectionState.CONNECTING -> TelemetryCyan
        ConnectionState.ERROR -> StatusCritical
        ConnectionState.DISCONNECTED -> StatusWarning
    }
    val statusBg = when (session.connectionState) {
        ConnectionState.CONNECTED -> StatusSafeBg
        ConnectionState.CONNECTING -> ChassisSurfaceHigh
        ConnectionState.ERROR -> StatusCriticalBg
        ConnectionState.DISCONNECTED -> StatusWarningBg
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Live Battery / Temperature Safety Gate
        SafetyGateCard(session = session)

        // 0.5 Full-Screen Live Riding Dashboard HUD Launcher
        Button(
            onClick = { showRidingHud = true },
            colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_riding_hud_btn")
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("เปิดหน้าจอแดชบอร์ดขี่จริง (HUD + เสียงเตือนร้อน)", color = ObsidianBg, style = MaterialTheme.typography.labelLarge)
        }

        // 1. Hardware Connection Panel (Honest — NO fake telemetry)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (session.transport == ConnectionTransport.USB_OTG_FTDI) Icons.Rounded.Usb else Icons.Rounded.Bluetooth,
                            contentDescription = null,
                            tint = statusColor
                        )
                        Text(
                            text = "ต่อรถจริง (OBD2 / K-Line)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusBg,
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = session.connectionState.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = session.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                // Transport Switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConnectionTransport.entries.forEach { t ->
                        val selected = session.transport == t
                        Surface(
                            onClick = { onSelectTransport(t) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("obd_transport_${t.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) RacingOrangeContainer else ChassisSurfaceHigh,
                            border = BorderStroke(1.dp, if (selected) RacingOrange else ChassisOutline)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = if (t == ConnectionTransport.USB_OTG_FTDI) Icons.Rounded.Cable else Icons.Rounded.Bluetooth,
                                    contentDescription = null,
                                    tint = if (selected) RacingOrange else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = t.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) RacingOrange else TextSecondary
                                )
                            }
                        }
                    }
                }

                Text(
                    text = session.transport.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (session.transport == ConnectionTransport.BLUETOOTH_SPP) ensureBtThenScan()
                            else onScanDevices()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("obd_scan_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = RacingOrange)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("สแกนอุปกรณ์จริง", maxLines = 1)
                    }
                    if (session.connectionState == ConnectionState.CONNECTED) {
                        OutlinedButton(
                            onClick = onDisconnect,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("obd_disconnect_btn")
                        ) {
                            Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ตัดการเชื่อมต่อ")
                        }
                    }
                }

                // Discovered real devices list
                if (session.devices.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "อุปกรณ์ที่ตรวจพบ (${session.devices.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = TelemetryCyan
                        )
                        session.devices.forEach { dev ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onConnectDevice(dev) }
                                    .testTag("obd_device_${dev.id}"),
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
                                        Text(dev.detail, fontFamily = MonoFontFamily, fontSize = 11.sp, color = TextMuted)
                                    }
                                    Text("เชื่อมต่อ", style = MaterialTheme.typography.labelLarge, color = RacingOrange)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Live Mode 01 Telemetry Readout (Shows "—" when offline, NEVER fake values)
        Surface(
            modifier = Modifier.fillMaxWidth(),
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
                    Text("ค่าสดจากกล่อง ECU (Mode 01)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    if (session.connectionState == ConnectionState.CONNECTED) {
                        FilledTonalButton(
                            onClick = onTogglePolling,
                            modifier = Modifier.height(48.dp).testTag("obd_poll_toggle")
                        ) {
                            Icon(
                                if (session.isPolling) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (session.isPolling) "หยุดอ่าน" else "เริ่มอ่านสด")
                        }
                    }
                }

                val t = session.telemetry
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiveGaugeTile("รอบเครื่อง", t.rpm?.let { "$it" } ?: "—", "RPM", RacingOrange, Modifier.weight(1f))
                    LiveGaugeTile("คันเร่ง TPS", t.tpsPct?.let { String.format("%.1f", it) } ?: "—", "%", TelemetryCyan, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiveGaugeTile("อุณหภูมิเครื่อง", t.ectC?.let { String.format("%.0f", it) } ?: "—", "°C", StatusWarning, Modifier.weight(1f))
                    LiveGaugeTile("ไฟแบตเตอรี่", t.batteryVolts?.let { String.format("%.2f", it) } ?: "—", "V", StatusSafe, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiveGaugeTile("อากาศไอดี IAT", t.iatC?.let { String.format("%.0f", it) } ?: "—", "°C", StatusInfo, Modifier.weight(1f))
                    LiveGaugeTile("องศาไฟจุดระเบิด", t.timingAdvanceDeg?.let { String.format("%.1f", it) } ?: "—", "°BTDC", RacingOrange, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiveGaugeTile("แรงดัน MAP", t.mapKpa?.let { "$it" } ?: "—", "kPa", TelemetryCyan, Modifier.weight(1f))
                    LiveGaugeTile("ความเร็วรถ", t.speedKmh?.let { "$it" } ?: "—", "km/h", TextPrimary, Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "น้ำมัน & ส่วนผสม (Fuel / Trim)",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                val stftColor = trimAccentColor(t.stftPct, StatusSafe)
                val ltftColor = trimAccentColor(t.ltftPct, TelemetryCyan)
                val effectiveFuelRate = t.fuelRateLh ?: t.estimatedFuelRateLh
                val fuelRateUnit = when {
                    t.fuelRateLh != null -> "L/h (ECU)"
                    t.estimatedFuelRateLh != null -> "L/h (คำนวณ)"
                    else -> "L/h"
                }
                val afrUnit = t.lambdaRatio?.let { String.format("λ%.2f", it) } ?: "AFR"
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiveGaugeTile(
                        "ชดเชยสั้น STFT (0106)",
                        t.stftPct?.let { String.format("%+.1f", it) } ?: "—",
                        "%",
                        stftColor,
                        Modifier.weight(1f)
                    )
                    LiveGaugeTile(
                        "ชดเชยยาว LTFT (0107)",
                        t.ltftPct?.let { String.format("%+.1f", it) } ?: "—",
                        "%",
                        ltftColor,
                        Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiveGaugeTile(
                        "ส่วนผสม AFR (0144)",
                        t.commandedAfr?.let { String.format("%.1f", it) } ?: "—",
                        afrUnit,
                        RacingOrange,
                        Modifier.weight(1f)
                    )
                    LiveGaugeTile(
                        "เซ็นเซอร์ O2 (0114)",
                        t.o2Volts?.let { String.format("%.2f", it) } ?: "—",
                        "V",
                        StatusInfo,
                        Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiveGaugeTile(
                        "อัตราใช้น้ำมัน",
                        effectiveFuelRate?.let { String.format("%.2f", it) } ?: "—",
                        fuelRateUnit,
                        StatusWarning,
                        Modifier.weight(1f)
                    )
                    LiveGaugeTile(
                        "ประหยัดน้ำมันสด",
                        t.estimatedKmPerL?.let { String.format("%.1f", it) } ?: "—",
                        "km/L",
                        StatusSafe,
                        Modifier.weight(1f)
                    )
                }

                if (session.connectionState != ConnectionState.CONNECTED) {
                    Text(
                        text = "* แสดง \"—\" เนื่องจากยังไม่ได้ต่อสาย/อแดปเตอร์กับรถจริง (แอพนี้ไม่สร้างข้อมูลปลอมแทนค่าเซ็นเซอร์จริง)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                Text(
                    text = "หมายเหตุ: STFT / LTFT / AFR / อัตราใช้น้ำมัน ขึ้นอยู่กับ PID ที่กล่อง ECU รถรองรับ (0106, 0107, 0144, 015E) — หากไม่มี 015E แอพจะคำนวณ L/h และ km/L จาก RPM/MAP/IAT และซีซีจริง (รถปลั๊ก K-Line 4-pin ส่วนใหญ่ไม่รองรับ ELM327 มาตรฐาน)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }

        // 2.5 Sensor Health Check & Live TPS Sweep Diagnostic
        SensorHealthCard(
            session = session,
            onStartTpsSweep = onStartTpsSweep,
            onStopTpsSweep = onStopTpsSweep,
            onResetTpsSweep = onResetTpsSweep
        )

        // 2.6 Battery Crank / Charge Test (0142)
        BatteryTestCard(
            session = session,
            onStart = onStartBatteryTest,
            onStop = onStopBatteryTest,
            onReset = onResetBatteryTest
        )

        // 2.7 Freeze Frame (Mode 02) & Cooling Fan Cut-In Tracker + Share to LINE
        FreezeFrameAndFanCard(
            session = session,
            onReadFreezeFrame = onReadFreezeFrame,
            onShareReport = {
                val report = onBuildDiagnosticReport()
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_SUBJECT, "รายงานตรวจเช็ค $bikeName")
                    putExtra(android.content.Intent.EXTRA_TEXT, report)
                }
                context.startActivity(android.content.Intent.createChooser(shareIntent, "แชร์รายงานตรวจเช็คให้ช่าง / LINE"))
            }
        )

        // 3. DTC Reader & Clearer
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("อ่าน/ลบโค้ดไฟโชว์ (DTC Mode 03 / 04)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onReadDtc,
                        enabled = session.connectionState == ConnectionState.CONNECTED,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("obd_read_dtc_btn")
                    ) { Text("อ่านโค้ดเสีย (03)") }
                    OutlinedButton(
                        onClick = onClearDtc,
                        enabled = session.connectionState == ConnectionState.CONNECTED &&
                            !session.safetyGate.blockWriteActions,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("obd_clear_dtc_btn")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ลบโค้ด (04)")
                    }
                }
                if (session.dtcCodes.isEmpty()) {
                    Text(
                        text = if (session.connectionState == ConnectionState.CONNECTED)
                            "ไม่พบโค้ดผิดปกติหรือยังไม่ได้กดอ่านโค้ด"
                        else "เชื่อมต่ออแดปเตอร์ก่อนเพื่ออ่านโค้ดความผิดปกติจากกล่อง ECU จริง",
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
                                Text(
                                    text = "${dtc.code}${dtc.milBlink?.let { " · $it" } ?: ""} — ${dtc.titleTh}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StatusCritical
                                )
                                Text(dtc.causeHintTh, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        // 4. Interactive Honda Keihin/Shindengen K-Line Checksum & Init Lab
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, ChassisOutline)
        ) {
            val queryPacket = ObdProtocols.buildHondaTableQuery(selectedTableId)
            val csByte = queryPacket.last()
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ห้องแล็บโปรโตคอล Honda K-Line (DLC 4-pin)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    text = "ปลุกกล่อง 10,400 bps (8N1): Tx Low 70ms → High 120ms → ${EcuMapEngine.formatHexPacket(ObdProtocols.HONDA_WAKEUP_CMD)} → ${EcuMapEngine.formatHexPacket(ObdProtocols.HONDA_INIT_CMD)}",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = TelemetryCyan
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0x11 to "Table 11", 0x13 to "Table 13", 0x17 to "Table 17", 0xD1 to "Table D1").forEach { (id, label) ->
                        val active = selectedTableId == id
                        Surface(
                            onClick = { selectedTableId = id },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) RacingOrangeContainer else ChassisSurfaceHigh,
                            border = BorderStroke(1.dp, if (active) RacingOrange else ChassisOutline),
                            modifier = Modifier.height(48.dp).weight(1f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    color = if (active) RacingOrange else TextSecondary
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBg)
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "แพ็กเก็ตส่ง: ${EcuMapEngine.formatHexPacket(queryPacket)}",
                            fontFamily = MonoFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = StatusSafe
                        )
                        Text(
                            text = "Checksum = 0x100 - (sum % 0x100) = 0x${String.format("%02X", csByte)}",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                }

                FilledTonalButton(
                    onClick = onSendHondaInit,
                    enabled = session.connectionState == ConnectionState.CONNECTED &&
                        session.transport == ConnectionTransport.USB_OTG_FTDI &&
                        !session.safetyGate.blockWriteActions,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("obd_kline_init_btn")
                ) {
                    Text(
                        if (session.safetyGate.blockWriteActions)
                            "ล็อกคำสั่งชั่วคราว (เช็ค Safety Gate ด้านบน)"
                        else "ส่งชุดคำสั่งปลุกกล่อง Honda K-Line จริง"
                    )
                }

                if (session.protocolLog.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianBg)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        session.protocolLog.takeLast(6).forEach { line ->
                            Text(line, fontFamily = MonoFontFamily, fontSize = 10.sp, color = TextSecondary)
                        }
                    }
                }
            }
        }

        // 4.5 Live Datalogger + CSV Replay
        DataloggerCard(
            session = session,
            onToggleRecording = onToggleLogRecording,
            onClearRecorded = onClearRecordedLog,
            onExportLogCsv = onExportLogCsv,
            onOpenReplayCsv = onOpenReplayCsv,
            onSeekReplay = onSeekReplay,
            onToggleReplayPlay = onToggleReplayPlay
        )

        // 5. Pinout Wiring Guides
        ObdProtocols.PINOUT_GUIDES.forEach { guide ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = ChassisSurface,
                border = BorderStroke(1.dp, ChassisOutline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(guide.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ChassisSurfaceHigh,
                            border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = guide.protocolBadge,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = TelemetryCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(guide.bikesCovered, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(guide.baudInfo, fontFamily = MonoFontFamily, fontSize = 11.sp, color = RacingOrange)
                    Spacer(modifier = Modifier.height(2.dp))
                    guide.pins.forEach { pin ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(ChassisSurfaceHigh)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "P${pin.pinNumber}",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = RacingOrange,
                                modifier = Modifier.width(34.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${pin.label} (${pin.colorHint})", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                Text(pin.description, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                        Text(guide.safetyNote, style = MaterialTheme.typography.bodySmall, color = StatusWarning)
                    }
                }
            }
        }

        // 6. Remap / Flash Safety Checklist
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = StatusCriticalBg,
            border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = StatusCritical)
                    Text("ข้อควรระวังก่อนแฟลช/รีแมปกล่องจริง", style = MaterialTheme.typography.titleMedium, color = StatusCritical)
                }
                Text(
                    text = "• กล่อง Euro 5 (UDS ISO 14229) ล็อกสิทธิ์เขียนด้วย SecurityAccess ($27 Seed/Key) เฉพาะค่าย\n" +
                        "• ไฟล์ BIN (64KB / 128KB / 256KB) หลังแก้ผ่าน .XDF ต้องแก้ Internal ROM Checksum ทุกครั้ง ไม่งั้นกล่องจะ Brick\n" +
                        "• ต้องเลี้ยงไฟแบตเตอรี่ 12.4–13.5V นิ่งตลอดการแฟลช และใช้สาย FTDI แท้เท่านั้น\n" +
                        "• ระบบนี้รองรับการอ่านค่าสดและลบโค้ดอย่างปลอดภัย และปิดการเขียนทับ Flash อัตโนมัติเพื่อป้องกันกล่องเสียหาย",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
        }
    }

    if (showRidingHud) {
        RidingDashboardDialog(
            session = session,
            bikeName = bikeName,
            onDismiss = { showRidingHud = false }
        )
    }
}

private fun trimAccentColor(value: Float?, normalColor: Color): Color {
    val absVal = kotlin.math.abs(value ?: return normalColor)
    return when {
        absVal >= 10f -> StatusCritical
        absVal >= 5f -> StatusWarning
        else -> normalColor
    }
}

@Composable
private fun LiveGaugeTile(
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
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = value,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = accent
                )
                Text(
                    text = unit,
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
        }
    }
}
