package com.yttaa.booster.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val YttaBgDark = Color(0xFF070412)
val YttaPurpleDeep = Color(0xFF1A0B2E)
val YttaElectricViolet = Color(0xFF9D4EDD)
val YttaNeonBlue = Color(0xFF00D4FF)
val YttaGlassFill = Color(0xAA0D0820)
val YttaGlassBorder = Color(0x55A78BFA)
val YttaTextPrimary = Color(0xFFF3E8FF)
val YttaTextSecondary = Color(0xFFB4A7D6)
val YttaSuccess = Color(0xFF22C55E)
val YttaWarning = Color(0xFFF59E0B)
val YttaError = Color(0xFFEF4444)

private val YttaColorScheme = darkColorScheme(
    primary = YttaElectricViolet,
    secondary = YttaNeonBlue,
    tertiary = Color(0xFFC084FC),
    background = YttaBgDark,
    surface = Color(0xFF110926),
    onPrimary = Color.White,
    onSecondary = Color(0xFF04101A),
    onBackground = YttaTextPrimary,
    onSurface = YttaTextPrimary
)

@Composable
fun YttaBoosterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = YttaColorScheme,
        content = content
    )
}
