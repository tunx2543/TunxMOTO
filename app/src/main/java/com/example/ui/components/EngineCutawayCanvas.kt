package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.audio.EngineAudioParams
import com.example.audio.EngineAudioSynth
import com.example.domain.SimulationResult
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurfaceHigh
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RacingOrange
import com.example.ui.theme.RacingOrangeContainer
import com.example.ui.theme.StatusCritical
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TelemetryCyanContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

private data class SimSpeedPreset(
    val label: String,
    val multiplier: Float,
    val tag: String
)

private val SPEED_PRESETS = listOf(
    SimSpeedPreset("0.15x", 0.15f, "cutaway_speed_015"),
    SimSpeedPreset("0.5x", 0.50f, "cutaway_speed_050"),
    SimSpeedPreset("1x", 1.00f, "cutaway_speed_100"),
    SimSpeedPreset("2x", 2.00f, "cutaway_speed_200")
)

/**
 * Interactive physically simulated 4-stroke engine cutaway viewer with:
 * - Real slider-crank piston, rod, crankshaft, camshaft, valve springs & spark ignition simulation
 * - Live AudioTrack procedural engine sound synth synced to RPM, exhaust, cam lope & valve float
 * - Expandable P–V indicator diagram & 720° cam timing lobe wheel
 * - X-Ray wireframe housing & dynamic force/gas-flow vector arrow toggles
 * - Fullscreen inspection modal + slow-mo speed presets + manual 0°–720° crank scrubbing
 */
@Composable
fun EngineCutawayCanvas(
    simulation: SimulationResult,
    previewRpm: Int = 4200,
    isRunning: Boolean = true,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    val contentDesc = stringResource(R.string.cd_live_cutaway)

    var userPlaying by remember { mutableStateOf(true) }
    var speedMultiplier by remember { mutableFloatStateOf(0.50f) }
    var cycleDeg by remember { mutableFloatStateOf(30f) }
    var xrayMode by remember { mutableStateOf(false) }
    var showVectors by remember { mutableStateOf(true) }
    var showDiagrams by remember { mutableStateOf(false) }
    var soundEnabled by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }

    val activeRunning = isRunning && userPlaying

    // Pause audio cleanly whenever lifecycle stops
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                soundEnabled = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            soundEnabled = false
        }
    }

    // Frame-rate independent smooth crank accumulator
    LaunchedEffect(activeRunning, previewRpm, speedMultiplier) {
        if (!activeRunning) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val degPerSec = EngineKinematics.visualDegreesPerSecond(previewRpm, speedMultiplier)
                    cycleDeg = (cycleDeg + degPerSec * dtSec) % 720f
                }
                lastNanos = frameNanos
            }
        }
    }

    val snap = EngineKinematics.computeSnapshot(
        simulation = simulation,
        cycleDegRaw = cycleDeg,
        rpm = previewRpm,
        slowMoScale = speedMultiplier,
        isRunning = activeRunning
    )

    // Real-time PCM engine exhaust sound synth (thread-safe volatile parameter handoff)
    val audioSynth = remember { EngineAudioSynth() }
    val audioParamsHolder = remember {
        object {
            @Volatile
            var current: EngineAudioParams = EngineAudioParams(enabled = false)
        }
    }
    val desiredAudioParams = EngineAudioParams(
        rpm = previewRpm,
        rpmLimiter = simulation.config.rpmLimiter,
        compressionRatio = simulation.staticCompressionRatio,
        exhaustType = simulation.config.exhaustType,
        camProfile = simulation.config.camProfile,
        isValveFloating = snap.isValveFloating,
        isRunning = activeRunning,
        enabled = soundEnabled
    )
    SideEffect {
        audioParamsHolder.current = desiredAudioParams
    }
    LaunchedEffect(soundEnabled) {
        if (soundEnabled) {
            audioParamsHolder.current = desiredAudioParams
            audioSynth.run { audioParamsHolder.current }
        }
    }

    if (isFullscreen) {
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = ObsidianBg
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${simulation.platform.name} · ${String.format("%.1f", simulation.displacementCc)} cc",
                                fontFamily = DisplayFontFamily,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "จำลอง 4 จังหวะเต็มจอ · ${previewRpm} RPM · CR ${String.format("%.1f", simulation.staticCompressionRatio)}:1",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.5.sp,
                                color = TelemetryCyan
                            )
                        }
                        IconButton(
                            onClick = { isFullscreen = false },
                            modifier = Modifier.testTag("cutaway_fullscreen_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "ปิดหน้าจอเต็ม",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    CutawayViewportCard(
                        simulation = simulation,
                        snap = snap,
                        xrayMode = xrayMode,
                        showVectors = showVectors,
                        viewportHeightDp = 390,
                        modifier = Modifier.fillMaxWidth()
                    )

                    CutawayControlsBlock(
                        activeRunning = activeRunning,
                        speedMultiplier = speedMultiplier,
                        cycleDeg = cycleDeg,
                        phaseColor = snap.phase.baseColor,
                        xrayMode = xrayMode,
                        showVectors = showVectors,
                        showDiagrams = true,
                        soundEnabled = soundEnabled,
                        isFullscreen = true,
                        onTogglePlay = { userPlaying = !userPlaying },
                        onSelectSpeed = { mult ->
                            speedMultiplier = mult
                            if (!userPlaying) userPlaying = true
                        },
                        onJumpSpark = {
                            userPlaying = false
                            cycleDeg = 352f
                        },
                        onScrubDeg = { deg ->
                            userPlaying = false
                            cycleDeg = deg
                        },
                        onToggleXray = { xrayMode = !xrayMode },
                        onToggleVectors = { showVectors = !showVectors },
                        onToggleDiagrams = {},
                        onToggleSound = { soundEnabled = !soundEnabled },
                        onToggleFullscreen = { isFullscreen = false }
                    )

                    EngineTelemetryDiagramsRow(
                        simulation = simulation,
                        snap = snap,
                        rpm = previewRpm
                    )
                }
            }
        }
    }

    val phaseColor = if (snap.phase == StrokePhase.POWER &&
        simulation.meanPistonSpeedMs > simulation.config.pistonType.maxSafeSpeedMs + 2.0f
    ) StatusCritical else snap.phase.baseColor

    val outerShape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(outerShape)
            .background(Color(0xFF0C1017))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = 0.58f),
                        Color(0xFF283244).copy(alpha = 0.68f),
                        if (simulation.config.boreMm > simulation.platform.maxBoreMm || snap.isValveFloating)
                            StatusCritical.copy(alpha = 0.7f)
                        else Color(0xFF1F2736)
                    )
                ),
                shape = outerShape
            )
            .semantics { this.contentDescription = contentDesc }
    ) {
        CutawayViewportCard(
            simulation = simulation,
            snap = snap,
            xrayMode = xrayMode,
            showVectors = showVectors,
            viewportHeightDp = 304,
            modifier = Modifier.fillMaxWidth()
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ChassisOutline.copy(alpha = 0.65f))
        )

        CutawayControlsBlock(
            activeRunning = activeRunning,
            speedMultiplier = speedMultiplier,
            cycleDeg = cycleDeg,
            phaseColor = phaseColor,
            xrayMode = xrayMode,
            showVectors = showVectors,
            showDiagrams = showDiagrams,
            soundEnabled = soundEnabled,
            isFullscreen = false,
            onTogglePlay = { userPlaying = !userPlaying },
            onSelectSpeed = { mult ->
                speedMultiplier = mult
                if (!userPlaying) userPlaying = true
            },
            onJumpSpark = {
                userPlaying = false
                cycleDeg = 352f
            },
            onScrubDeg = { deg ->
                userPlaying = false
                cycleDeg = deg
            },
            onToggleXray = { xrayMode = !xrayMode },
            onToggleVectors = { showVectors = !showVectors },
            onToggleDiagrams = { showDiagrams = !showDiagrams },
            onToggleSound = { soundEnabled = !soundEnabled },
            onToggleFullscreen = { isFullscreen = true }
        )

        AnimatedVisibility(visible = showDiagrams) {
            EngineTelemetryDiagramsRow(
                simulation = simulation,
                snap = snap,
                rpm = previewRpm,
                modifier = Modifier
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
            )
        }
    }
}

@Composable
private fun CutawayViewportCard(
    simulation: SimulationResult,
    snap: EngineCycleSnapshot,
    xrayMode: Boolean,
    showVectors: Boolean,
    viewportHeightDp: Int,
    modifier: Modifier = Modifier
) {
    val config = simulation.config
    val platform = simulation.platform
    val boreMm = config.boreMm
    val strokeMm = simulation.totalStrokeMm
    val sleeveWallMm = simulation.sleeveWallMm

    val hasBoreCrit = config.boreMm > platform.maxBoreMm
    val hasSpeedCrit = simulation.meanPistonSpeedMs > config.pistonType.maxSafeSpeedMs + 2.0f
    val hasPtvWarn = simulation.pistonToValveClearanceMm < 1.2f
    val phaseColor = if (snap.phase == StrokePhase.POWER && hasSpeedCrit) StatusCritical else snap.phase.baseColor

    Box(
        modifier = modifier
            .height(viewportHeightDp.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E121A))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = snap.firingRecoilPx
                }
        ) {
            val hudReservedPx = 132.dp.toPx()
            val engineViewportW = (size.width - hudReservedPx).coerceAtLeast(size.width * 0.56f)
            drawRealisticEngineCutaway(
                simulation = simulation,
                snap = snap,
                viewportWidth = engineViewportW,
                xrayMode = xrayMode,
                showVectors = showVectors
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color(0xFF0E121A).copy(alpha = 0.08f),
                        0.67f to Color(0xFF0E121A).copy(alpha = 0.78f),
                        1.0f to Color(0xFF0E121A).copy(alpha = 0.96f)
                    )
                )
        )

        // Top-left cooling / X-Ray / Spark badges
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xFF0E121A).copy(alpha = 0.80f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (xrayMode) TelemetryCyan else Color.White.copy(alpha = 0.12f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (xrayMode) TelemetryCyan else if (platform.isLiquidCooled) TelemetryCyan else Color(0xFFF59E0B))
                    )
                    Text(
                        text = if (xrayMode) "X-RAY CAD" else if (platform.isLiquidCooled) "หม้อน้ำ" else "ระบายอากาศ",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            if (snap.isSparkFiring) {
                Surface(
                    color = Color(0xFF0369A1).copy(alpha = 0.92f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF7DD3FC))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = Color(0xFFFEF08A),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "SPARK ${snap.sparkAdvanceDeg.roundToInt()}°",
                            fontFamily = MonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Bottom-left warning or IN/EX valve lift readout
        if (hasBoreCrit || hasSpeedCrit || hasPtvWarn || snap.isValveFloating) {
            val alertText = when {
                hasBoreCrit -> "ลูกสูบเกินแคร้ง!"
                snap.isValveFloating -> "วาล์วลอย (VALVE FLOAT)!"
                hasSpeedCrit -> "ความเร็วลูกสูงอันตราย!"
                else -> "ระวังวาล์วชนหัวลูก"
            }
            Surface(
                color = StatusCritical.copy(alpha = 0.90f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = alertText,
                    fontFamily = MonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        } else {
            Surface(
                color = Color(0xFF0E121A).copy(alpha = 0.78f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "IN ${String.format("%.1f", snap.intakeValveLiftMm)}",
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (snap.intakeValveLiftNorm > 0.05f) TelemetryCyan else TextMuted
                    )
                    Text(
                        text = "EX ${String.format("%.1f", snap.exhaustValveLiftMm)}",
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (snap.exhaustValveLiftNorm > 0.05f) RacingOrange else TextMuted
                    )
                }
            }
        }

        // Right-side telemetry HUD
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(138.dp)
                .padding(top = 12.dp, bottom = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Surface(
                    color = phaseColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, phaseColor.copy(alpha = 0.72f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(phaseColor)
                        )
                        Text(
                            text = "${snap.phase.thaiLabel} · ${snap.phase.engLabel}",
                            fontFamily = MonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = phaseColor,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    StrokePhase.entries.forEach { st ->
                        val isActive = snap.phase == st
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (isActive) st.baseColor.copy(alpha = 0.28f)
                                    else Color.White.copy(alpha = 0.05f)
                                )
                                .border(
                                    width = 0.8.dp,
                                    color = if (isActive) st.baseColor else Color.Transparent,
                                    shape = RoundedCornerShape(4.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = st.shortCode,
                                fontFamily = MonoFontFamily,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isActive) st.baseColor else TextMuted
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("PRESSURE", fontFamily = MonoFontFamily, fontSize = 8.sp, color = TextMuted)
                        Text(
                            text = "${String.format("%.1f", snap.cylinderPressureBar)} bar",
                            fontFamily = MonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (snap.cylinderPressureBar > 50f) RacingOrange else TelemetryCyan
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (snap.cylinderPressureBar / 85f).coerceIn(0.02f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape),
                        color = when {
                            snap.cylinderPressureBar > 55f -> RacingOrange
                            snap.cylinderPressureBar > 22f -> Color(0xFFFDE047)
                            else -> TelemetryCyan
                        },
                        trackColor = Color.White.copy(alpha = 0.10f),
                        strokeCap = StrokeCap.Round
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HudMetricRow(
                    label = "CRANK · PISTON VEL",
                    value = "${snap.cycleDeg.roundToInt()}° · ${String.format("%.1f", abs(snap.pistonVelocityMs))} m/s",
                    valueColor = Color.White
                )
                HudMetricRow(
                    label = "BORE × STROKE",
                    value = "${String.format("%.1f", boreMm)} × ${String.format("%.1f", strokeMm)}",
                    valueColor = if (hasBoreCrit) StatusCritical else TelemetryCyan
                )
                HudMetricRow(
                    label = "ปลอกสูบ · ROD RATIO",
                    value = "${String.format("%.1f", sleeveWallMm)}mm · ${String.format("%.2f", simulation.rodToStrokeRatio)}",
                    valueColor = when {
                        sleeveWallMm < 2.0f -> StatusCritical
                        simulation.rodToStrokeRatio < 1.54f -> StatusWarning
                        else -> StatusSafe
                    }
                )
                HudMetricRow(
                    label = "กำลังอัด (CR) · MAX V",
                    value = "${String.format("%.1f", simulation.staticCompressionRatio)}:1 · ${String.format("%.1f", simulation.meanPistonSpeedMs)} m/s",
                    valueColor = if (hasSpeedCrit) StatusCritical else RacingOrange
                )
            }
        }
    }
}

@Composable
private fun CutawayControlsBlock(
    activeRunning: Boolean,
    speedMultiplier: Float,
    cycleDeg: Float,
    phaseColor: Color,
    xrayMode: Boolean,
    showVectors: Boolean,
    showDiagrams: Boolean,
    soundEnabled: Boolean,
    isFullscreen: Boolean,
    onTogglePlay: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onJumpSpark: () -> Unit,
    onScrubDeg: (Float) -> Unit,
    onToggleXray: () -> Unit,
    onToggleVectors: () -> Unit,
    onToggleDiagrams: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleFullscreen: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF111620))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Row 1: Play/Pause + Speed presets + Spark jump + Fullscreen
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.testTag("cutaway_play_pause_button")
            ) {
                Icon(
                    imageVector = if (activeRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (activeRunning) "หยุดภาพชั่วคราว" else "เล่นการจำลอง",
                    tint = if (activeRunning) RacingOrange else TelemetryCyan,
                    modifier = Modifier.size(22.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SPEED_PRESETS.forEach { preset ->
                    val selected = abs(speedMultiplier - preset.multiplier) < 0.01f
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) RacingOrangeContainer else ChassisSurfaceHigh)
                            .border(
                                width = 1.dp,
                                color = if (selected) RacingOrange else ChassisOutline.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectSpeed(preset.multiplier) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag(preset.tag),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.label,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) RacingOrange else TextSecondary
                        )
                    }
                }
            }

            IconButton(
                onClick = onJumpSpark,
                modifier = Modifier.testTag("cutaway_jump_spark_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RotateRight,
                    contentDescription = "หมุนไปจังหวะจุดระเบิด BTDC",
                    tint = TelemetryCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (!isFullscreen) {
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.testTag("cutaway_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = "ขยายดูเต็มจอ",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Row 2: Audio Synth + X-Ray + Force Vectors + P-V/Cam Diagrams toggle chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LayerToggleChip(
                label = if (soundEnabled) "เสียงเปิด" else "เสียงเครื่อง",
                icon = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                active = soundEnabled,
                activeColor = RacingOrange,
                onClick = onToggleSound,
                testTag = "cutaway_sound_toggle"
            )
            LayerToggleChip(
                label = "X-Ray",
                icon = Icons.Rounded.Layers,
                active = xrayMode,
                activeColor = TelemetryCyan,
                onClick = onToggleXray,
                testTag = "cutaway_xray_toggle"
            )
            LayerToggleChip(
                label = "เวกเตอร์แรง",
                icon = Icons.Rounded.ArrowOutward,
                active = showVectors,
                activeColor = Color(0xFFFDE047),
                onClick = onToggleVectors,
                testTag = "cutaway_vectors_toggle"
            )
            if (!isFullscreen) {
                LayerToggleChip(
                    label = "P–V & แคม",
                    icon = Icons.Rounded.ShowChart,
                    active = showDiagrams,
                    activeColor = StatusSafe,
                    onClick = onToggleDiagrams,
                    testTag = "cutaway_diagrams_toggle"
                )
            }
        }

        // Row 3: Manual Crank Angle Scrub Slider (0°–720°)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("0°", fontFamily = MonoFontFamily, fontSize = 9.sp, color = TextMuted)
            Slider(
                value = cycleDeg,
                onValueChange = onScrubDeg,
                valueRange = 0f..720f,
                colors = SliderDefaults.colors(
                    thumbColor = phaseColor,
                    activeTrackColor = phaseColor,
                    inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("cutaway_crank_slider")
            )
            Text(
                text = "${cycleDeg.roundToInt()}°",
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = phaseColor,
                modifier = Modifier.width(34.dp)
            )
        }
    }
}

@Composable
private fun LayerToggleChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val bg = when {
        !active -> ChassisSurfaceHigh
        activeColor == TelemetryCyan -> TelemetryCyanContainer
        activeColor == RacingOrange -> RacingOrangeContainer
        else -> activeColor.copy(alpha = 0.18f)
    }
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (active) activeColor else ChassisOutline.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) activeColor else TextMuted,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) activeColor else TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun HudMetricRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            fontFamily = MonoFontFamily,
            fontSize = 8.sp,
            fontWeight = FontWeight.Medium,
            color = TextMuted,
            letterSpacing = 0.3.sp,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = DisplayFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1
        )
    }
}
