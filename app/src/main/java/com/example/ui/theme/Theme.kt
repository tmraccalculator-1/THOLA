package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ThullaDarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = ObsidianNight,
    primaryContainer = GoldMuted,
    onPrimaryContainer = GoldLight,
    secondary = SafeJade,
    onSecondary = ObsidianNight,
    secondaryContainer = FeltEmerald,
    onSecondaryContainer = TextIvory,
    tertiary = ThullaGlow,
    onTertiary = ObsidianNight,
    background = ObsidianNight,
    onBackground = TextIvory,
    surface = DeepSlate,
    onSurface = TextIvory,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextMuted,
    outline = GlassBorder,
    outlineVariant = FeltBright,
    error = ThullaCrimson,
    onError = TextIvory
)

private val ThullaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ThullaMasterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ThullaDarkColorScheme,
        typography = Typography,
        shapes = ThullaShapes,
        content = content
    )
}
