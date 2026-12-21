package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MotoTuneColorScheme = darkColorScheme(
    primary = RacingOrange,
    onPrimary = OnRacingOrange,
    primaryContainer = RacingOrangeContainer,
    onPrimaryContainer = RacingOrange,
    secondary = TelemetryCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = TelemetryCyanContainer,
    onSecondaryContainer = TelemetryCyan,
    tertiary = StatusSafe,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ChassisSurface,
    onSurface = TextPrimary,
    surfaceVariant = ChassisSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ChassisSurface,
    surfaceContainer = ChassisSurface,
    surfaceContainerHigh = ChassisSurfaceHigh,
    surfaceContainerHighest = ChassisSurfaceHighest,
    outline = ChassisOutline,
    outlineVariant = ChassisOutlineSubtle,
    error = StatusCritical,
    onError = TextPrimary,
    errorContainer = StatusCriticalBg,
    onErrorContainer = StatusCritical
)

val MotoTuneShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MotoTuneTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MotoTuneColorScheme,
        typography = MotoTuneTypography,
        shapes = MotoTuneShapes,
        content = content
    )
}
