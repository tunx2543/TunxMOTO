package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.hardware.BatteryAndCoolingEngine
import com.example.hardware.ConnectionState
import com.example.hardware.DiagnosticSessionState
import com.example.ui.theme.ChassisOutline
import com.example.ui.theme.ChassisSurface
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

/**
 * Full-screen high-contrast Live Riding HUD with overheat & low-battery audio/haptic alerts.
 */
@Composable
fun RidingDashboardDialog(
    session: DiagnosticSessionState,
    bikeName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var soundAlertEnabled by remember { mutableStateOf(true) }
    var lastAlertMs by remember { mutableLongStateOf(0L) }

    val t = session.telemetry
    val isOverheat = (t.ectC ?: 0f) >= BatteryAndCoolingEngine.OVERHEAT_WARN_C
    val isLowBattery = t.batteryVolts != null && t.batteryVolts < 11.8f
    val hasAlert = isOverheat || isLowBattery

    val toneGen = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 75) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { toneGen?.release() } }
    }

    LaunchedEffect(isOverheat, isLowBattery, soundAlertEnabled, t.ectC, t.batteryVolts) {
        val now = System.currentTimeMillis()
        if (hasAlert && now - lastAlertMs >= 4000L) {
            lastAlertMs = now
            triggerHapticWarning(context)
            if (soundAlertEnabled) {
                runCatching { toneGen?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 220) }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (hasAlert) StatusCriticalBg else ObsidianBg)
                .safeDrawingPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LIVE RIDING HUD",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        color = if (session.connectionState == ConnectionState.CONNECTED) StatusSafe else StatusWarning
                    )
                    Text(
                        text = bikeName,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
                IconButton(
                    onClick = { soundAlertEnabled = !soundAlertEnabled },
                    modifier = Modifier.testTag("hud_sound_toggle")
                ) {
                    Icon(
                        imageVector = if (soundAlertEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        contentDescription = if (soundAlertEnabled) "ปิดเสียงเตือน" else "เปิดเสียงเตือน",
                        tint = if (soundAlertEnabled) TelemetryCyan else TextMuted
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("hud_close_btn")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "ปิดหน้าจอ HUD", tint = TextPrimary)
                }
            }

            if (hasAlert) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = StatusCritical,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                        Text(
                            text = buildString {
                                if (isOverheat) append("ความร้อนสูง ${t.ectC?.toInt()}°C! ")
                                if (isLowBattery) append("ไฟแบตต่ำ ${String.format("%.2fV", t.batteryVolts)}!")
                            }.trim(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                }
            }

            // Hero Speedometer
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.3f),
                shape = RoundedCornerShape(24.dp),
                color = ChassisSurface,
                border = BorderStroke(2.dp, if (hasAlert) StatusCritical else RacingOrange.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = t.speedKmh?.toString() ?: "—",
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 104.sp,
                        lineHeight = 104.sp,
                        color = Color.White
                    )
                    Text(
                        text = "KM/H",
                        fontFamily = MonoFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = RacingOrange
                    )
                }
            }

            // Secondary HUD Grid
            Row(modifier = Modifier.fillMaxWidth().weight(0.9f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HudMetricBlock(
                    label = "รอบเครื่อง",
                    value = t.rpm?.toString() ?: "—",
                    unit = "RPM",
                    accent = RacingOrange,
                    modifier = Modifier.weight(1f)
                )
                HudMetricBlock(
                    label = "อุณหภูมิ ECT",
                    value = t.ectC?.let { String.format("%.0f", it) } ?: "—",
                    unit = "°C",
                    accent = if (isOverheat) StatusCritical else StatusWarning,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth().weight(0.9f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HudMetricBlock(
                    label = "ไฟแบตเตอรี่",
                    value = t.batteryVolts?.let { String.format("%.2f", it) } ?: "—",
                    unit = "V",
                    accent = if (isLowBattery) StatusCritical else StatusSafe,
                    modifier = Modifier.weight(1f)
                )
                HudMetricBlock(
                    label = "ส่วนผสม AFR",
                    value = t.commandedAfr?.let { String.format("%.1f", it) } ?: "—",
                    unit = "AFR",
                    accent = TelemetryCyan,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth().height(92.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HudMetricBlock(
                    label = "คันเร่ง TPS",
                    value = t.tpsPct?.let { String.format("%.0f", it) } ?: "—",
                    unit = "%",
                    accent = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                HudMetricBlock(
                    label = "ประหยัดสด",
                    value = t.estimatedKmPerL?.let { String.format("%.1f", it) } ?: "—",
                    unit = "km/L",
                    accent = StatusSafe,
                    modifier = Modifier.weight(1f)
                )
            }

            if (session.connectionState != ConnectionState.CONNECTED) {
                Text(
                    text = "ยังไม่ได้เชื่อมต่อ OBD2 — ต่ออแดปเตอร์และกด \"เริ่มอ่านสด\" เพื่อให้ตัวเลขวิ่งจริง",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun HudMetricBlock(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(18.dp),
        color = ChassisSurface,
        border = BorderStroke(1.dp, ChassisOutline)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Text(
                text = value,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 36.sp,
                color = accent,
                maxLines = 1
            )
            Text(unit, fontFamily = MonoFontFamily, fontSize = 11.sp, color = TextMuted)
        }
    }
}

private fun triggerHapticWarning(context: Context) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            mgr?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(250L, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createOneShot(250L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(250L)
            }
        }
    }
}
