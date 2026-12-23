package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CineVaultDarkColorScheme = darkColorScheme(
    primary = CinemaCrimson,
    onPrimary = Color.White,
    primaryContainer = CinemaCrimsonDeep,
    onPrimaryContainer = Color.White,
    secondary = MarqueeGold,
    onSecondary = VoidObsidian,
    secondaryContainer = ElevatedSlate,
    onSecondaryContainer = MarqueeGold,
    tertiary = ElectricCyan,
    onTertiary = VoidObsidian,
    background = VoidObsidian,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidObsidian,
    surfaceContainerLow = Color(0xFF101218),
    surfaceContainer = MidnightSurface,
    surfaceContainerHigh = ElevatedSlate,
    surfaceContainerHighest = HighCardSlate,
    outline = GlassBorder,
    outlineVariant = Color(0xFF1F2330),
    error = Color(0xFFFF5361),
    onError = Color.White
)

val CineVaultShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CineVaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CineVaultDarkColorScheme,
        typography = CineVaultTypography,
        shapes = CineVaultShapes,
        content = content
    )
}
