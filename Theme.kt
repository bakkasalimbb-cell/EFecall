package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val EfecallLightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldLightContainer,
    onPrimaryContainer = OnEmeraldLightContainer,
    secondary = AquaAccent,
    onSecondary = Color.White,
    secondaryContainer = AquaContainer,
    onSecondaryContainer = OnAquaContainer,
    tertiary = EmeraldPrimaryDark,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = CoralAlert,
    onError = Color.White,
    errorContainer = CoralContainer,
    onErrorContainer = Color(0xFF410008)
)

private val EfecallDarkColors = darkColorScheme(
    primary = AquaBright,
    onPrimary = Color(0xFF00382C),
    primaryContainer = EmeraldPrimaryDark,
    onPrimaryContainer = EmeraldLightContainer,
    secondary = AquaAccent,
    onSecondary = Color(0xFF00382E),
    secondaryContainer = Color(0xFF0A473A),
    onSecondaryContainer = AquaContainer,
    tertiary = EmeraldLightContainer,
    onTertiary = OnEmeraldLightContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = Color(0xFFFF8990),
    onError = Color(0xFF680012),
    errorContainer = Color(0xFF93001E),
    onErrorContainer = CoralContainer
)

val EfecallShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun EfecallTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) EfecallDarkColors else EfecallLightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = EfecallTypography,
        shapes = EfecallShapes,
        content = content
    )
}
