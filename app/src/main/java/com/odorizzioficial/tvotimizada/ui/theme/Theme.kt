package com.odorizzioficial.tvotimizada.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Base escura com brilho azul/ciano/violeta por tras do vidro.
val Night = Color(0xFF070A18)
val Indigo = Color(0xFF6366F1)
val Cyan = Color(0xFF22D3EE)
val Violet = Color(0xFFA855F7)
val Mint = Color(0xFF34D399)
val Coral = Color(0xFFFB7185)
val Amber = Color(0xFFFBBF24)
val TextHigh = Color(0xFFF5F7FF)
val TextMid = Color(0xCCDDE3FF)
val TextLow = Color(0x99C9D1F2)

private val scheme = darkColorScheme(
    primary = Cyan,
    onPrimary = Color(0xFF00222A),
    secondary = Indigo,
    tertiary = Violet,
    background = Night,
    surface = Night,
    onBackground = TextHigh,
    onSurface = TextHigh,
    onSurfaceVariant = TextMid,
    error = Coral
)

private val typography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun TvOtimizadaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
