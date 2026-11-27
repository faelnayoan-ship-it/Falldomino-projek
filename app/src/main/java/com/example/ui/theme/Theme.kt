package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = NexCyan,
    onPrimary = Color(0xFF041318),
    primaryContainer = Color(0xFF0E3A47),
    onPrimaryContainer = NexCyanLight,
    secondary = NexBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF172554),
    onSecondaryContainer = Color(0xFFBFDBFE),
    tertiary = NexEmerald,
    background = NexBgDark,
    onBackground = NexTextPrimaryDark,
    surface = NexSurfaceDark,
    onSurface = NexTextPrimaryDark,
    surfaceVariant = NexSurfaceVariantDark,
    onSurfaceVariant = NexTextSecondaryDark,
    outline = NexBorderDark,
    error = NexRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = NexCyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF164E63),
    secondary = NexBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = NexEmerald,
    background = NexBgLight,
    onBackground = NexTextPrimaryLight,
    surface = NexSurfaceLight,
    onSurface = NexTextPrimaryLight,
    surfaceVariant = NexSurfaceVariantLight,
    onSurfaceVariant = NexTextSecondaryLight,
    outline = NexBorderLight,
    error = NexRed,
    onError = Color.White
)

val NexCodeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NexCodeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = NexCodeTypography,
        shapes = NexCodeShapes,
        content = content
    )
}
