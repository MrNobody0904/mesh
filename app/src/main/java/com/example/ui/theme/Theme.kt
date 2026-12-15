package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MeshColors(
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val border: Color,
    val ink: Color,
    val inkSecondary: Color,
    val accent: Color,
    val connected: Color,
    val isDark: Boolean
)

val LocalMeshColors = staticCompositionLocalOf {
    MeshColors(
        background = MeshLightBackground,
        onBackground = MeshLightOnBackground,
        surface = MeshLightSurface,
        onSurface = MeshLightOnSurface,
        border = MeshLightBorder,
        ink = MeshInk,
        inkSecondary = MeshInkSecondary,
        accent = MeshAccent,
        connected = MeshConnected,
        isDark = false
    )
}

private val LightMeshColors = MeshColors(
    background = MeshLightBackground,
    onBackground = MeshLightOnBackground,
    surface = MeshLightSurface,
    onSurface = MeshLightOnSurface,
    border = MeshLightBorder,
    ink = MeshInk,
    inkSecondary = MeshInkSecondary,
    accent = MeshAccent,
    connected = MeshConnected,
    isDark = false
)

private val DarkMeshColors = MeshColors(
    background = MeshDarkBackground,
    onBackground = MeshDarkOnBackground,
    surface = MeshDarkSurface,
    onSurface = MeshDarkOnSurface,
    border = MeshDarkBorder,
    ink = MeshDarkOnBackground,
    inkSecondary = MeshDarkSecondary,
    accent = MeshAccent,
    connected = MeshConnected,
    isDark = true
)

private val LightColorScheme = lightColorScheme(
    primary = MeshInk,
    onPrimary = MeshLightSurface,
    secondary = MeshConnected,
    onSecondary = MeshLightSurface,
    tertiary = MeshAccent,
    onTertiary = MeshLightSurface,
    background = MeshLightBackground,
    onBackground = MeshLightOnBackground,
    surface = MeshLightSurface,
    onSurface = MeshLightOnSurface,
    surfaceVariant = MeshLightSurface,
    onSurfaceVariant = MeshInkSecondary,
    outline = MeshLightBorder,
    outlineVariant = MeshLightBorder,
    error = MeshAccent,
    onError = MeshLightSurface
)

private val DarkColorScheme = darkColorScheme(
    primary = MeshDarkOnBackground,
    onPrimary = MeshDarkBackground,
    secondary = MeshConnected,
    onSecondary = MeshDarkOnBackground,
    tertiary = MeshAccent,
    onTertiary = MeshDarkOnBackground,
    background = MeshDarkBackground,
    onBackground = MeshDarkOnBackground,
    surface = MeshDarkSurface,
    onSurface = MeshDarkOnSurface,
    surfaceVariant = MeshDarkSurface,
    onSurfaceVariant = MeshDarkSecondary,
    outline = MeshDarkBorder,
    outlineVariant = MeshDarkBorder,
    error = MeshAccent,
    onError = MeshDarkOnBackground
)

val MeshShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object MeshTheme {
    val colors: MeshColors
        @Composable get() = LocalMeshColors.current
}

@Composable
fun MeshConnectTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val meshColors = if (darkTheme) DarkMeshColors else LightMeshColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalMeshColors provides meshColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MeshTypography,
            shapes = MeshShapes,
            content = content
        )
    }
}
