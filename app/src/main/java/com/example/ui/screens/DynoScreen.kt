package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.CvtTuneMode
import com.example.domain.EnginePhysicsCalculator
import com.example.domain.RidingStance
import com.example.domain.SpeedTestConditions
import com.example.ui.components.DynoChartCanvas
import com.example.ui.components.EngineCutawayCanvas
import com.example.ui.components.OptionChipRow
import com.example.ui.components.SpeedChartCanvas
import com.example.ui.components.TachometerCanvas
import com.example.ui.components.TelemetryStatChip
import com.example.ui.components.TuningSliderRow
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
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TelemetryCyanContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MotoTuneUiState
import com.example.ui.viewmodel.TestMode
import kotlin.math.roundToInt

@Composable
fun DynoScreen(
    uiState: MotoTuneUiState,
    onSelectTestMode: (TestMode) -> Unit,
    onStartDyno: () -> Unit,
    onStopDyno: () -> Unit,
    onStartSpeed: () -> Unit,
    onStopSpeed: () -> Unit,
    onUpdateSpeedConditions: ((SpeedTestConditions) -> SpeedTestConditions) -> Unit,
    onStartRealGps: () -> Unit,
    onStopRealGps: () -> Unit,
    onArmRealGps: () -> Unit,
    onBuildGpsCsv: () -> String,
    onNotify: (String) -> Unit,
    onGoToRisks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingGpsCsv by remember { mutableStateOf("") }
    val saveGpsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null && pendingGpsCsv.isNotEmpty()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pendingGpsCsv.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onNotify("บันทึกไฟล์ผลวิ่ง GPS จริง (.CSV) เรียบร้อยแล้ว")
            }.onFailure {
                onNotify("บันทึกไฟล์ GPS CSV ไม่สำเร็จ")
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Segmented Mode Switcher: Dyno | Sim Speed | Real GPS
        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("test_mode_switcher")
            ) {
                SegmentedButton(
                    selected = uiState.testMode == TestMode.DYNO,
                    onClick = { onSelectTestMode(TestMode.DYNO) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = RacingOrangeContainer,
                        activeContentColor = RacingOrange,
                        inactiveContainerColor = ChassisSurface,
                        inactiveContentColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("mode_dyno")
                ) {
                    Icon(Icons.Rounded.Timeline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ไดโนเทส", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                SegmentedButton(
                    selected = uiState.testMode == TestMode.SPEED,
                    onClick = { onSelectTestMode(TestMode.SPEED) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = TelemetryCyanContainer,
                        activeContentColor = TelemetryCyan,
                        inactiveContainerColor = ChassisSurface,
                        inactiveContentColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("mode_speed")
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("จำลองวิ่ง", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                SegmentedButton(
                    selected = uiState.testMode == TestMode.REAL_GPS,
                    onClick = { onSelectTestMode(TestMode.REAL_GPS) },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = RacingOrangeContainer,
                        activeContentColor = RacingOrange,
                        inactiveContainerColor = ChassisSurface,
                        inactiveContentColor = TextSecondary
                    ),
                    modifier = Modifier.testTag("mode_real_gps")
                ) {
                    Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("GPS จริง", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }

        when (uiState.testMode) {
            TestMode.DYNO -> dynoModeItems(uiState, onStartDyno, onStopDyno, onGoToRisks)
            TestMode.SPEED -> speedModeItems(uiState, onStartSpeed, onStopSpeed, onUpdateSpeedConditions)
            TestMode.REAL_GPS -> realGpsModeItems(
                uiState = uiState,
                onStartRealGps = onStartRealGps,
                onStopRealGps = onStopRealGps,
                onArmRealGps = onArmRealGps,
                onExportGpsCsv = {
                    pendingGpsCsv = onBuildGpsCsv()
                    saveGpsCsvLauncher.launch("mototune_gps_${uiState.simulation.platform.id}.csv")
                },
                onNotify = onNotify
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.dynoModeItems(
    uiState: MotoTuneUiState,
    onStartDyno: () -> Unit,
    onStopDyno: () -> Unit,
    onGoToRisks: () -> Unit
) {
    val sim = uiState.simulation
    val dyno = uiState.dynoState
    val maxChartRpm = sim.dynoCurve.lastOrNull()?.rpm ?: sim.config.rpmLimiter

    val displayHp = if (dyno.isRunning || dyno.hasCompletedRun) dyno.liveHp else sim.peakHp
    val displayTq = if (dyno.isRunning || dyno.hasCompletedRun) dyno.liveTorqueNm else sim.peakTorqueNm
    val displayRpm = if (dyno.isRunning || dyno.hasCompletedRun) dyno.liveRpm else sim.peakHpRpm
    val displayTemp = if (dyno.isRunning || dyno.hasCompletedRun) dyno.liveTempC else sim.estimatedPeakTempC
    val displayAfr = if (dyno.isRunning || dyno.hasCompletedRun) dyno.liveAfr else sim.estimatedAfrWot
    val displaySpeed = if (dyno.isRunning || dyno.hasCompletedRun) dyno.livePistonSpeedMs else sim.meanPistonSpeedMs

    // 1. Dyno Bay Hero
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = ChassisSurface,
            border = BorderStroke(
                1.dp,
                if (dyno.triggeredAlert != null) StatusCritical.copy(alpha = 0.7f) else ChassisOutline
            )
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Image(
                    painter = painterResource(id = R.drawable.img_dyno_bay),
                    contentDescription = stringResource(R.string.cd_dyno_bay),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                        .background(
                            Brush.verticalGradient(
                                0.0f to ObsidianBg.copy(alpha = 0.65f),
                                0.6f to ObsidianBg.copy(alpha = 0.85f),
                                1.0f to ChassisSurface
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "DYNO TEST BAY · ${sim.platform.partPrefix}",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TelemetryCyan,
                                letterSpacing = 1.2.sp
                            )
                            Text(
                                text = "${sim.platform.name} · ${EnginePhysicsCalculator.format1(sim.displacementCc)} cc",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                        Surface(
                            color = if (dyno.isRunning) RacingOrange.copy(alpha = 0.25f) else ChassisSurfaceHigh,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, if (dyno.isRunning) RacingOrange else ChassisOutline)
                        ) {
                            Text(
                                text = if (dyno.isRunning) "กำลังกดรอบ..." else if (dyno.hasCompletedRun) "เทสเสร็จแล้ว" else "พร้อมเทส",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (dyno.isRunning) RacingOrange else TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    TachometerCanvas(
                        currentRpm = displayRpm,
                        maxRpm = maxChartRpm,
                        redlineRpm = sim.platform.stockRedlineRpm,
                        liveHp = displayHp,
                        liveTorque = displayTq,
                        modifier = Modifier.size(190.dp)
                    )

                    Button(
                        onClick = if (dyno.isRunning) onStopDyno else onStartDyno,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (dyno.isRunning) StatusCritical else RacingOrange
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("run_dyno_button")
                    ) {
                        Icon(
                            imageVector = if (dyno.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (dyno.isRunning) "หยุดการทดสอบ" else "เริ่มกดไดโน (RUN DYNO)",
                            fontFamily = DisplayFontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    // 2. Alert Banner
    item {
        AnimatedVisibility(visible = dyno.triggeredAlert != null) {
            Surface(
                onClick = onGoToRisks,
                color = StatusCriticalBg,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, StatusCritical),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dyno_alert_banner")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Warning, null, tint = StatusCritical, modifier = Modifier.size(24.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ตรวจพบความเสี่ยงขณะทดสอบ!", style = MaterialTheme.typography.titleMedium, color = StatusCritical)
                        Text(dyno.triggeredAlert ?: "", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }
            }
        }
    }

    // 3. Telemetry Gauges
    item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TelemetryStatChip(
                label = "อุณหภูมิเครื่อง",
                value = "${displayTemp.roundToInt()} °C",
                accent = if (displayTemp > 140f) StatusCritical else if (displayTemp > 125f) StatusWarning else StatusSafe,
                subText = sim.config.coolingType.shortLabel,
                modifier = Modifier.weight(1f)
            )
            TelemetryStatChip(
                label = "AFR ส่วนผสม",
                value = EnginePhysicsCalculator.format1(displayAfr),
                accent = if (sim.injectorDutyCyclePct > 95f) StatusCritical else TelemetryCyan,
                subText = "Duty ${sim.injectorDutyCyclePct.roundToInt()}%",
                modifier = Modifier.weight(1f)
            )
            TelemetryStatChip(
                label = "ความเร็วลูก",
                value = "${EnginePhysicsCalculator.format1(displaySpeed)} m/s",
                accent = if (displaySpeed > sim.config.pistonType.maxSafeSpeedMs) StatusWarning else TextPrimary,
                subText = sim.config.pistonType.shortLabel,
                modifier = Modifier.weight(1f)
            )
        }
    }

    // 4. Dyno Chart
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Timeline, null, tint = RacingOrange, modifier = Modifier.size(20.dp))
                    Text("กราฟแรงม้า & แรงบิด (เทียบสเปกเดิม)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                DynoChartCanvas(
                    points = sim.dynoCurve,
                    redlineRpm = sim.platform.stockRedlineRpm,
                    sweepRpm = dyno.sweepRpm
                )
            }
        }
    }

    // 5. Mini Engine Cutaway
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "อาการกระบอกสูบและวาล์วที่รอบ $displayRpm RPM",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
                EngineCutawayCanvas(
                    simulation = sim,
                    previewRpm = displayRpm,
                    isRunning = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(248.dp)
                )
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.speedModeItems(
    uiState: MotoTuneUiState,
    onStartSpeed: () -> Unit,
    onStopSpeed: () -> Unit,
    onUpdateSpeedConditions: ((SpeedTestConditions) -> SpeedTestConditions) -> Unit
) {
    val sim = uiState.simulation
    val platform = sim.platform
    val res = uiState.speedResult
    val live = uiState.speedLive
    val cond = uiState.speedConditions

    val showSpeed = if (live.isRunning || live.hasCompletedRun) live.liveSpeedKmh else res.topSpeedKmh
    val showGear = if (live.isRunning || live.hasCompletedRun) live.liveGear else res.topSpeedGear
    val showRpm = if (live.isRunning || live.hasCompletedRun) live.liveRpm else res.topSpeedRpm
    val showDist = if (live.isRunning || live.hasCompletedRun) live.liveDistanceM else 1000f
    val showTime = if (live.isRunning) (live.liveTimeSec ?: 0f) else res.time1000mSec

    // 1. Digital GPS Speedometer & Drag Launch Card
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = ChassisSurface,
            border = BorderStroke(1.dp, if (live.isRunning) TelemetryCyan else ChassisOutline)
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
                    Column {
                        Text(
                            text = "GPS SPEED & DRAG TELEMETRY",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TelemetryCyan,
                            letterSpacing = 1.1.sp
                        )
                        Text(
                            text = "${platform.name} · รวมน้ำหนัก ${res.totalMassKg.roundToInt()} kg",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Surface(
                        color = RacingOrangeContainer,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, RacingOrange.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = if (platform.drivetrain.isCvt) "CVT" else "GEAR $showGear",
                            fontFamily = MonoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = RacingOrange,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Giant Speed Digital Readout (GPS True + Dashboard Speedo Comparison)
                val showSpeedo = com.example.domain.SpeedTestSimulator.gpsToSpeedoKmh(showSpeed)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = String.format("%.1f", showSpeed),
                            fontFamily = DisplayFontFamily,
                            fontSize = 54.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (live.isRunning) TelemetryCyan else Color.White
                        )
                        Text(
                            text = "km/h GPS",
                            fontFamily = MonoFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = RacingOrange,
                            modifier = Modifier.padding(bottom = 11.dp)
                        )
                    }
                    Surface(
                        color = ChassisSurfaceHigh,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "เทียบหน้าปัดไมล์รถ ~${showSpeedo.roundToInt()} km/h (+9.5% ไมล์อ่อนโรงงาน)",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TelemetryCyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // RPM progress bar
                val rpmFrac = (showRpm.toFloat() / maxOf(6000, sim.config.rpmLimiter)).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { rpmFrac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(MaterialTheme.shapes.small),
                    color = if (rpmFrac > 0.90f) StatusCritical else if (rpmFrac > 0.72f) RacingOrange else TelemetryCyan,
                    trackColor = ChassisSurfaceHigh,
                    strokeCap = StrokeCap.Round
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("$showRpm RPM", fontFamily = MonoFontFamily, fontSize = 11.sp, color = TextSecondary)
                    Text("ระยะ ${showDist.roundToInt()} ม.", fontFamily = MonoFontFamily, fontSize = 11.sp, color = TextSecondary)
                    Text("เวลา ${String.format("%.2f", showTime)} s", fontFamily = MonoFontFamily, fontSize = 11.sp, color = TelemetryCyan)
                    Text("G: ${String.format("%.2f", live.liveAccelG)}", fontFamily = MonoFontFamily, fontSize = 11.sp, color = RacingOrange)
                }

                Button(
                    onClick = if (live.isRunning) onStopSpeed else onStartSpeed,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (live.isRunning) StatusCritical else TelemetryCyan,
                        contentColor = if (live.isRunning) Color.White else ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("run_speed_button")
                ) {
                    Icon(
                        imageVector = if (live.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (live.isRunning) "หยุดจับเวลา" else "เริ่มจับเวลาความเร็ว (LAUNCH)",
                        fontFamily = DisplayFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    // 2. Deep Acceleration & Drag Milestones Grid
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
                    Text("ตารางเวลาอัตราเร่ง & ระยะทางควอเตอร์ไมล์", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryStatChip(
                        label = "0–60 km/h",
                        value = "${EnginePhysicsCalculator.format2(res.time0To60Sec)} s",
                        accent = StatusSafe,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatChip(
                        label = "0–100 km/h",
                        value = res.time0To100Sec?.let { "${EnginePhysicsCalculator.format2(it)} s" } ?: "ไม่ถึง GPS",
                        subText = if (res.time0To100Sec == null) "ไมล์รถ ~${res.topSpeedSpeedoKmh.roundToInt()} km/h" else "วัดจริง GPS",
                        accent = TelemetryCyan,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatChip(
                        label = "60–100 km/h",
                        value = res.time60To100Sec?.let { "${EnginePhysicsCalculator.format2(it)} s" } ?: "-",
                        accent = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryStatChip(
                        label = "0–200 ม.",
                        value = "${EnginePhysicsCalculator.format2(res.time200mSec)} s",
                        subText = "GPS ${res.trap200mKmh.roundToInt()} · ไมล์ ~${res.trap200mSpeedoKmh.roundToInt()}",
                        accent = RacingOrange,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatChip(
                        label = "0–400 ม. (1/4mi)",
                        value = "${EnginePhysicsCalculator.format2(res.time400mSec)} s",
                        subText = "GPS ${res.trap400mKmh.roundToInt()} · ไมล์ ~${res.trap400mSpeedoKmh.roundToInt()}",
                        accent = RacingOrange,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryStatChip(
                        label = "0–1,000 ม. (1 กม.)",
                        value = "${EnginePhysicsCalculator.format2(res.time1000mSec)} s",
                        subText = "GPS ${res.trap1000mKmh.roundToInt()} · ไมล์ ~${res.trap1000mSpeedoKmh.roundToInt()}",
                        accent = TelemetryCyan,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatChip(
                        label = "แรงกระชากสูงสุด",
                        value = "${EnginePhysicsCalculator.format2(res.maxGForce)} G",
                        subText = "${EnginePhysicsCalculator.format1(res.powerToWeightHpPer100Kg)} HP/100kg",
                        accent = StatusSafe,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    // 3. Aero Drag & Top Speed Breakdown Card
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Air, null, tint = TelemetryCyan, modifier = Modifier.size(18.dp))
                    Text("วิเคราะห์ท็อปสปีดและแรงต้านอากาศเชิงลึก", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text(
                    text = "GPS จริง ${String.format("%.1f", res.topSpeedKmh)} km/h (หน้าปัดไมล์ ~${res.topSpeedSpeedoKmh.roundToInt()} km/h)",
                    fontFamily = MonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = RacingOrange
                )
                Text(
                    text = "ทำได้ที่รอบ ${res.topSpeedRpm} RPM (${if (platform.drivetrain.isCvt) "CVT" else "เกียร์ ${res.topSpeedGear}"})",
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    color = TelemetryCyan
                )
                Text(
                    text = res.topSpeedLimitReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusWarning
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TelemetryStatChip(
                        label = "แรงม้าลงล้อ",
                        value = "${EnginePhysicsCalculator.format1(res.effectiveWheelHpAtTop)} HP",
                        accent = StatusSafe,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatChip(
                        label = "แรงต้านลม (Aero)",
                        value = "${EnginePhysicsCalculator.format1(res.aeroDragHpAtTop)} HP",
                        subText = "CdA ${EnginePhysicsCalculator.format2(res.effectiveCdA)}",
                        accent = TelemetryCyan,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatChip(
                        label = "แรงต้านยาง",
                        value = "${EnginePhysicsCalculator.format1(res.rollingDragHpAtTop)} HP",
                        accent = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    // 4. Interactive Speed vs Time Chart
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("กราฟการไต่ความเร็ว (เส้นเขียว = จังหวะเปลี่ยนเกียร์)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                SpeedChartCanvas(
                    samples = res.samples,
                    shiftTimesSec = res.shiftTimesSec,
                    liveTimeSec = live.liveTimeSec
                )
            }
        }
    }

    // 5. Real-world Environment & Gearing Setup
    item {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = ChassisSurface,
            border = BorderStroke(1.dp, ChassisOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ปรับเงื่อนไขทดสอบจริง (น้ำหนัก · ท่าหมอบ · ลม · ทดสเตอร์)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                OptionChipRow(
                    label = "ท่านั่ง / แอโรไดนามิก (CdA)",
                    options = RidingStance.entries,
                    selected = cond.ridingStance,
                    labelOf = { it.shortLabel },
                    onSelect = { st -> onUpdateSpeedConditions { it.copy(ridingStance = st) } },
                    testTagPrefix = "stance_opt"
                )
                TuningSliderRow(
                    label = "น้ำหนักคนขี่",
                    valueText = "${cond.riderWeightKg.roundToInt()} kg",
                    value = cond.riderWeightKg,
                    range = 45f..120f,
                    step = 1f,
                    onValueChange = { w -> onUpdateSpeedConditions { it.copy(riderWeightKg = w) } },
                    testTag = "slider_rider_weight"
                )
                TuningSliderRow(
                    label = "กระแสลม (ลบ=สวนลม / บวก=ตามลม)",
                    valueText = "${if (cond.windKmh > 0) "+" else ""}${cond.windKmh.roundToInt()} km/h",
                    value = cond.windKmh,
                    range = -25f..25f,
                    step = 5f,
                    onValueChange = { w -> onUpdateSpeedConditions { it.copy(windKmh = w) } },
                    testTag = "slider_wind"
                )
                TuningSliderRow(
                    label = "ความชันถนน (+ขึ้นเนิน / -ลงเนิน)",
                    valueText = "${String.format("%.1f", cond.roadSlopePct)}%",
                    value = cond.roadSlopePct,
                    range = -6f..8f,
                    step = 1f,
                    onValueChange = { sl -> onUpdateSpeedConditions { it.copy(roadSlopePct = sl) } },
                    testTag = "slider_slope"
                )
                if (platform.drivetrain.isCvt) {
                    OptionChipRow(
                        label = "โหมดไล่ชาม / เม็ดตุ้ม CVT",
                        options = CvtTuneMode.entries,
                        selected = cond.cvtTuneMode,
                        labelOf = { it.shortLabel },
                        onSelect = { m -> onUpdateSpeedConditions { it.copy(cvtTuneMode = m) } },
                        testTagPrefix = "cvt_mode"
                    )
                } else {
                    TuningSliderRow(
                        label = "สเตอร์หน้า (Front Sprocket)",
                        valueText = "${cond.frontSprocketTeeth}T",
                        value = cond.frontSprocketTeeth.toFloat(),
                        range = 12f..17f,
                        step = 1f,
                        onValueChange = { f -> onUpdateSpeedConditions { it.copy(frontSprocketTeeth = f.roundToInt()) } },
                        testTag = "slider_sprocket_front"
                    )
                    TuningSliderRow(
                        label = "สเตอร์หลัง (Rear Sprocket)",
                        valueText = "${cond.rearSprocketTeeth}T",
                        value = cond.rearSprocketTeeth.toFloat(),
                        range = 28f..48f,
                        step = 1f,
                        helperText = "อัตราทดสเตอร์ ${String.format("%.2f", cond.rearSprocketTeeth.toFloat() / cond.frontSprocketTeeth)} (เลขน้อย = ไหลปลาย, เลขมาก = ต้นจัด)",
                        onValueChange = { r -> onUpdateSpeedConditions { it.copy(rearSprocketTeeth = r.roundToInt()) } },
                        testTag = "slider_sprocket_rear"
                    )
                }
            }
        }
    }
}
