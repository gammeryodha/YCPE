package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val YcpeColorScheme = darkColorScheme(
    primary = YcpeGreen,
    onPrimary = YcpeTextPrimary,
    primaryContainer = YcpeGreenDark,
    onPrimaryContainer = YcpeGreenHighlight,
    secondary = YcpeSlate,
    onSecondary = YcpeTextPrimary,
    tertiary = YcpeSplashYellow,
    error = YcpeRed,
    onError = YcpeTextPrimary,
    background = YcpeBgDeep,
    onBackground = YcpeTextPrimary,
    surface = YcpePanelBg,
    onSurface = YcpeTextPrimary,
    surfaceVariant = YcpeCardBg,
    onSurfaceVariant = YcpeTextSecondary,
    outline = YcpeBorder,
    outlineVariant = YcpeBorderDark
)

private val YcpeShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(10.dp)
)

@Composable
fun YcpeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = YcpeColorScheme,
        typography = Typography,
        shapes = YcpeShapes,
        content = content
    )
}
