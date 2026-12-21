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
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.EnginePhysicsCalculator
import com.example.ui.components.DynoChartCanvas
import com.example.ui.components.EngineCutawayCanvas
import com.example.ui.components.TachometerCanvas
import com.example.ui.components.TelemetryStatChip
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
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MotoTuneUiState
import kotlin.math.roundToInt

@Composable
fun DynoScreen(
    uiState: MotoTuneUiState,
    onStartDyno: () -> Unit,
    onStopDyno: () -> Unit,
    onGoToRisks: () -> Unit,
    modifier: Modifier = Modifier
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Dyno Bay Hero with Tachometer & Run Button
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
                                    text = "DYNO TEST BAY",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TelemetryCyan,
                                    letterSpacing = 1.4.sp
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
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
        }

        // 2. Real-time Failure Alert Banner (when triggered)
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
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = StatusCritical,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ตรวจพบความเสี่ยงขณะทดสอบ!",
                                style = MaterialTheme.typography.titleMedium,
                                color = StatusCritical
                            )
                            Text(
                                text = dyno.triggeredAlert ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // 3. Live Telemetry Gauges Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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

        // 4. Interactive Dyno Curve Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = ChassisSurface,
                border = BorderStroke(1.dp, ChassisOutline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timeline,
                            contentDescription = null,
                            tint = RacingOrange,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "กราฟแรงม้า & แรงบิด (เทียบสเปกเดิม)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    DynoChartCanvas(
                        points = sim.dynoCurve,
                        redlineRpm = sim.platform.stockRedlineRpm,
                        sweepRpm = dyno.sweepRpm
                    )
                }
            }
        }

        // 5. Real-world Performance Estimate Summary
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = ChassisSurface,
                border = BorderStroke(1.dp, ChassisOutline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ผลประเมินสมรรถนะบนถนนจริง",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryStatChip(
                            label = "ความเร็วปลาย",
                            value = "${sim.estimatedTopSpeedKmh.roundToInt()} km/h",
                            accent = RacingOrange,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatChip(
                            label = "อัตราเร่ง 0-100",
                            value = "${EnginePhysicsCalculator.format1(sim.zeroToHundredSec)} s",
                            accent = TelemetryCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryStatChip(
                            label = "อัตราสิ้นเปลือง",
                            value = "${EnginePhysicsCalculator.format1(sim.estimatedFuelEconomyKmL)} km/L",
                            accent = StatusSafe,
                            subText = sim.config.fuelType.shortLabel,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatChip(
                            label = "ความทนทานประเมิน",
                            value = "${sim.durabilityScore}%",
                            accent = when {
                                sim.durabilityScore >= 78 -> StatusSafe
                                sim.durabilityScore >= 55 -> StatusWarning
                                else -> StatusCritical
                            },
                            subText = "เดิม ${EnginePhysicsCalculator.format1(sim.stockPeakHp)} -> ${EnginePhysicsCalculator.format1(sim.peakHp)} HP",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 6. Synchronized Mini Engine Animation during Dyno Pull
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = ChassisSurface,
                border = BorderStroke(1.dp, ChassisOutline)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "อาการลูกสูบและวาล์วที่รอบ $displayRpm RPM",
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
                            .height(195.dp)
                    )
                }
            }
        }
    }
}
