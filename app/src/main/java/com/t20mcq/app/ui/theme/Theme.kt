package com.t20mcq.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Exact Tailwind color palette from t20mcq.com mobile-home.blade.php
val WebBgGray100 = Color(0xFFF3F4F6)
val WebCardWhite = Color(0xFFFFFFFF)
val WebTileGray100 = Color(0xFFF3F4F6)
val WebTextGray900 = Color(0xFF111827)
val WebTextGray800 = Color(0xFF1F2937)
val WebTextGray700 = Color(0xFF374151)
val WebTextGray500 = Color(0xFF6B7280)
val WebBorderGray200 = Color(0xFFE5E7EB)

val WebBlue600 = Color(0xFF2563EB)
val WebBlue500 = Color(0xFF3B82F6)
val WebIndigo600 = Color(0xFF4F46E5)
val WebRed600 = Color(0xFFDC2626)
val WebRed500 = Color(0xFFEF4444)
val WebRed50 = Color(0xFFFEF2F2)
val WebRed100 = Color(0xFFFEE2E2)
val WebGreen500 = Color(0xFF22C55E)
val WebGreen50 = Color(0xFFF0FDF4)
val WebLime500 = Color(0xFF84CC16)
val WebCyan500 = Color(0xFF06B6D4)
val WebAmber500 = Color(0xFFF59E0B)
val WebAmber50 = Color(0xFFFFFBEB)
val WebAmber100 = Color(0xFFFEF3C7)
val WebAmber800 = Color(0xFF92400E)

private val T20WebLightScheme = lightColorScheme(
    primary = WebBlue600,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = WebIndigo600,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = Color(0xFF312E81),
    tertiary = WebAmber500,
    onTertiary = Color.White,
    tertiaryContainer = WebAmber100,
    onTertiaryContainer = WebAmber800,
    error = WebRed600,
    errorContainer = WebRed100,
    background = WebBgGray100,
    onBackground = WebTextGray900,
    surface = WebCardWhite,
    onSurface = WebTextGray900,
    surfaceVariant = WebTileGray100,
    onSurfaceVariant = WebTextGray700
)

val T20Typography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp)
)

@Composable
fun T20McqTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = T20WebLightScheme,
        typography = T20Typography,
        content = content
    )
}
