package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.domain.EnginePhysicsCalculator
import com.example.domain.SpeedSample
import com.example.domain.SpeedTestSimulator
import com.example.hardware.GpsRunPhase
import com.example.ui.components.SpeedChartCanvas
import com.example.ui.components.TelemetryStatChip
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
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MotoTuneUiState
import kotlin.math.roundToInt

fun LazyListScope.realGpsModeItems(
    uiState: MotoTuneUiState,
    onStartRealGps: () -> Unit,
    onStopRealGps: () -> Unit,
    onArmRealGps: () -> Unit,
    onExportGpsCsv: () -> Unit,
    onNotify: (String) -> Unit
) {
    val gps = uiState.gpsState
    val simRes = uiState.speedResult
    val platform = uiState.simulation.platform

    // 1. Live GPS Digital Speedometer Hero
    item {
        val context = LocalContext.current
        val view = LocalView.current

        DisposableEffect(view, gps.isTracking) {
            if (gps.isTracking) {
                view.keepScreenOn = true
            }
            onDispose {
                view.keepScreenOn = false
            }
        }

        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { grants ->
            val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (granted) {
                onStartRealGps()
            } else {
                onNotify("ไม่ได้รับสิทธิ์ตำแหน่ง GPS — กรุณาอนุญาตเพื่อจับความเร็วจริง")
            }
        }

        val requestAndStart = {
            val fine = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (fine || coarse) {
                onStartRealGps()
            } else {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }

        val acc = gps.accuracyM
        val (accText, accColor, accBg) = when {
            acc == null -> Triple("รอสัญญาณ", TextMuted, ChassisSurfaceHigh)
            acc <= 5f -> Triple("แม่นยำ ±${String.format("%.1f", acc)}ม.", StatusSafe, StatusSafeBg)
            acc <= 12f -> Triple("ดี ±${String.format("%.1f", acc)}ม.", TelemetryCyan, ChassisSurfaceHigh)
            acc <= 25f -> Triple("พอใช้ ±${String.format("%.0f", acc)}ม.", StatusWarning, StatusWarningBg)
            else -> Triple("อ่อน ±${String.format("%.0f", acc)}ม.", StatusCritical, StatusCriticalBg)
        }

        val phaseColor = when (gps.phase) {
            GpsRunPhase.RUNNING -> RacingOrange
            GpsRunPhase.ARMED -> StatusSafe
            GpsRunPhase.SEARCHING -> TelemetryCyan
            GpsRunPhase.FINISHED -> TelemetryCyan
            GpsRunPhase.ERROR -> StatusCritical
            GpsRunPhase.IDLE -> TextMuted
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = ChassisSurface,
            border = BorderStroke(
                1.dp,
                if (gps.phase == GpsRunPhase.RUNNING) RacingOrange else if (gps.isTracking) TelemetryCyan else ChassisOutline
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(phaseColor)
                        )
                        Column {
                            Text(
                                text = "REAL ROAD GPS TELEMETRY",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TelemetryCyan,
                                letterSpacing = 1.1.sp
                            )
                            Text(
                                text = "${gps.phase.label} · ${platform.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Surface(
                        color = accBg,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, accColor.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (acc != null && acc <= 25f) Icons.Rounded.GpsFixed else Icons.Rounded.GpsNotFixed,
                                contentDescription = null,
                                tint = accColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = accText,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = accColor
                            )
                        }
                    }
                }

                // Giant Live GPS Speed Readout
                val speedoEq = SpeedTestSimulator.gpsToSpeedoKmh(gps.liveSpeedKmh)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (gps.fixCount == 0 && !gps.isTracking) "—" else String.format("%.1f", gps.liveSpeedKmh),
                            fontFamily = DisplayFontFamily,
                            fontSize = 58.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (gps.phase == GpsRunPhase.RUNNING) RacingOrange else if (gps.isTracking) TelemetryCyan else Color.White
                        )
                        Text(
                            text = "km/h GPS",
                            fontFamily = MonoFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = RacingOrange,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    Surface(
                        color = ChassisSurfaceHigh,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "พีค ${String.format("%.1f", gps.peakSpeedKmh)} GPS · เทียบไมล์รถ ~${speedoEq.roundToInt()} km/h",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ระยะ ${gps.distanceM.roundToInt()} ม.",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                    Text(
                        text = "เวลา ${String.format("%.2f", gps.elapsedSec)} s",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = TelemetryCyan
                    )
                    Text(
                        text = "สูง ${gps.altitudeM?.let { "${it.roundToInt()}ม." } ?: "—"}",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                    Text(
                        text = "ชัน ${gps.slopePct?.let { "${String.format("%.1f", it)}%" } ?: "—"}",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = RacingOrange
                    )
                }

                Text(
                    text = gps.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                // Primary Actions
                Button(
                    onClick = if (gps.isTracking) onStopRealGps else requestAndStart,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (gps.isTracking) StatusCritical else TelemetryCyan,
                        contentColor = if (gps.isTracking) Color.White else ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("toggle_real_gps_button")
                ) {
                    Icon(
                        imageVector = if (gps.isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (gps.isTracking) "หยุดจับ GPS จริง" else "เปิดจับ GPS จริงบนถนน",
                        fontFamily = DisplayFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onArmRealGps,
                        enabled = gps.isTracking,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("arm_real_gps_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("พร้อมออกตัว (ARM)", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onExportGpsCsv,
                        enabled = gps.samples.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_real_gps_csv_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("บันทึก CSV", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }

                // Safety Disclaimer Banner
                Surface(
                    color = StatusWarningBg,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Security, null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                        Text(
                            text = "ความปลอดภัย: ใช้ที่ยึดแฮนด์ในพื้นที่ปิดหรือทางโล่ง ไม่ก้มมองจอขณะขับขี่",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }

    // 2. Real GPS Milestones vs Simulated Baseline Comparison
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Timer, null, tint = RacingOrange, modifier = Modifier.size(18.dp))
                    Text("ผลจับเวลา GPS จริง เทียบกับค่าจำลองของรถที่เลือก", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryStatChip(
                        label = "0–60 km/h",
                        value = gps.time0To60Sec?.let { "${EnginePhysicsCalculator.format2(it)} s" } ?: "—",
                        subText = "จำลอง ${EnginePhysicsCalculator.format2(simRes.time0To60Sec)} s",
                        accent = StatusSafe,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatChip(
                        label = "0–100 km/h",
                        value = gps.time0To100Sec?.let { "${EnginePhysicsCalculator.format2(it)} s" } ?: "—",
                        subText = simRes.time0To100Sec?.let { "จำลอง ${EnginePhysicsCalculator.format2(it)} s" } ?: "จำลองไม่ถึง",
                        accent = TelemetryCyan,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatChip(
                        label = "60–100 km/h",
                        value = gps.time60To100Sec?.let { "${EnginePhysicsCalculator.format2(it)} s" } ?: "—",
                        subText = simRes.time60To100Sec?.let { "จำลอง ${EnginePhysicsCalculator.format2(it)} s" } ?: "-",
                        accent = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryStatChip(
                        label = "0–200 ม.",
                        value = gps.time200mSec?.let { "${EnginePhysicsCalculator.format2(it)} s" } ?: "—",
                        subText = gps.trap200mKmh?.let { "จริง ${it.roundToInt()} km/h" } ?: "จำลอง ${EnginePhysicsCalculator.format2(simRes.time200mSec)} s",
                        accent = RacingOrange,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatChip(
                        label = "0–400 ม. (1/4mi)",
                        value = gps.time400mSec?.let { "${EnginePhysicsCalculator.format2(it)} s" } ?: "—",
                        subText = gps.trap400mKmh?.let { "จริง ${it.roundToInt()} km/h" } ?: "จำลอง ${EnginePhysicsCalculator.format2(simRes.time400mSec)} s",
                        accent = RacingOrange,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryStatChip(
                        label = "0–1,000 ม.",
                        value = gps.time1000mSec?.let { "${EnginePhysicsCalculator.format2(it)} s" } ?: "—",
                        subText = gps.trap1000mKmh?.let { "จริง ${it.roundToInt()} km/h" } ?: "จำลอง ${EnginePhysicsCalculator.format2(simRes.time1000mSec)} s",
                        accent = TelemetryCyan,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatChip(
                        label = "ท็อปสปีด GPS จริง",
                        value = if (gps.peakSpeedKmh > 0f) "${String.format("%.1f", gps.peakSpeedKmh)} km/h" else "—",
                        subText = "จำลอง ${String.format("%.1f", simRes.topSpeedKmh)} km/h",
                        accent = StatusSafe,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    // 3. Live GPS Speed Curve
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("กราฟความเร็วจากการวิ่งจริง (GPS Log)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                if (gps.samples.size >= 2) {
                    val mapped = remember(gps.samples) {
                        gps.samples.map {
                            SpeedSample(
                                timeSec = it.timeSec,
                                speedKmh = it.speedKmh,
                                distanceM = it.distanceM,
                                rpm = 0,
                                gear = 1,
                                accelG = 0f,
                                wheelHp = 0f,
                                aeroDragHp = 0f
                            )
                        }
                    }
                    SpeedChartCanvas(
                        samples = mapped,
                        shiftTimesSec = emptyList(),
                        liveTimeSec = if (gps.phase == GpsRunPhase.RUNNING) gps.elapsedSec else null
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .background(ChassisSurfaceHigh, MaterialTheme.shapes.medium),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.GpsFixed, null, tint = TextMuted, modifier = Modifier.size(30.dp))
                            Text(
                                text = "ยังไม่มีข้อมูลวิ่งจริง — กดเปิด GPS และออกตัวเพื่อสร้างกราฟ",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
