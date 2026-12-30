package com.example.guitartunerchords.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

/** Palette derived from the tuner icon: forest green, warm gold and clean neutral surfaces. */
val GuitarLightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF2E6F57),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC2E8D3),
    onPrimaryContainer = Color(0xFF002114),
    secondary = Color(0xFF50655A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E8D9),
    onSecondaryContainer = Color(0xFF0D2016),
    tertiary = Color(0xFF765900),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE08B),
    onTertiaryContainer = Color(0xFF251A00),
    error = Color(0xFFB3261E),
    background = Color(0xFFF7F8F4),
    onBackground = Color(0xFF191C1A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF191C1A),
    surfaceVariant = Color(0xFFDFE5DE),
    onSurfaceVariant = Color(0xFF434943),
    surfaceTint = Color(0xFF2E6F57),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F5EF),
    surfaceContainer = Color(0xFFECF1EA),
    surfaceContainerHigh = Color(0xFFE7EDE5),
    surfaceContainerHighest = Color(0xFFDFE8DF),
    surfaceDim = Color(0xFFD8DFD8),
    surfaceBright = Color(0xFFFAFCF8),
    outline = Color(0xFF737972),
    outlineVariant = Color(0xFFCED8CE),
    inverseSurface = Color(0xFF27352D),
    inverseOnSurface = Color(0xFFF4FAF4),
    inversePrimary = Color(0xFF8DDBB3)
)

val GuitarDarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF8DDBB3),
    onPrimary = Color(0xFF003824),
    primaryContainer = Color(0xFF14513A),
    onPrimaryContainer = Color(0xFFC2F8D4),
    secondary = Color(0xFFB8CCBD),
    onSecondary = Color(0xFF23372B),
    secondaryContainer = Color(0xFF394B40),
    onSecondaryContainer = Color(0xFFD3E8D9),
    tertiary = Color(0xFFFFDB78),
    onTertiary = Color(0xFF3D2E00),
    tertiaryContainer = Color(0xFF5A4400),
    onTertiaryContainer = Color(0xFFFFE08B),
    error = Color(0xFFFFB4AB),
    background = Color(0xFF101513),
    onBackground = Color(0xFFE0E4DF),
    surface = Color(0xFF161D19),
    onSurface = Color(0xFFE0E4DF),
    surfaceVariant = Color(0xFF434943),
    onSurfaceVariant = Color(0xFFC3C9C2),
    surfaceTint = Color(0xFF8DDBB3),
    surfaceContainerLowest = Color(0xFF0B100E),
    surfaceContainerLow = Color(0xFF1E2721),
    surfaceContainer = Color(0xFF222D26),
    surfaceContainerHigh = Color(0xFF29362E),
    surfaceContainerHighest = Color(0xFF334239),
    surfaceDim = Color(0xFF101513),
    surfaceBright = Color(0xFF363F38),
    outline = Color(0xFF8D938B),
    outlineVariant = Color(0xFF414F45),
    inverseSurface = Color(0xFFE0E4DF),
    inverseOnSurface = Color(0xFF191C1A),
    inversePrimary = Color(0xFF2E6F57)
)

val GuitarTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 39.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp)
)

val GuitarShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)
