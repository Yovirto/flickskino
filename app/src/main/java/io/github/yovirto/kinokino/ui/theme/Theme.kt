package io.github.yovirto.kinokino.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KinoDarkColorScheme = darkColorScheme(
    primary = KinoAccent,
    onPrimary = KinoTextPrimary,
    primaryContainer = KinoAccentSoft,
    onPrimaryContainer = KinoTextPrimary,
    secondary = KinoGold,
    onSecondary = KinoBackground,
    background = KinoBackground,
    onBackground = KinoTextPrimary,
    surface = KinoSurface,
    onSurface = KinoTextPrimary,
    surfaceVariant = KinoSurfaceElevated,
    onSurfaceVariant = KinoTextSecondary,
    outline = KinoOutline,
    error = KinoError,
    onError = KinoTextPrimary,
)

private val KinoShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun KinoKinoTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = KinoDarkColorScheme,
        typography = KinoTypography,
        shapes = KinoShapes,
        content = content,
    )
}
