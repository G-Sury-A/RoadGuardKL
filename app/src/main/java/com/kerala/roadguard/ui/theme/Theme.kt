package com.kerala.roadguard.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object RoadGuardColors {
    val Basalt = Color(0xFF121110)
    val Smoked = Color(0xFF1C1B1A)
    val SmokedElevated = Color(0xFF242220)
    val RecessedWell = Color(0xFF151413)
    val Alabaster = Color(0xFFF2EFEA)
    val Stone = Color(0xFF9E9890)
    val StoneMuted = Color(0xFF6E6962)
    val Terracotta = Color(0xFFD46A4C)
    val TerracottaTint = Color(0x24D46A4C)
    val Hairline = Color(0x14F2EFEA)       // ~8% alabaster
    val HairlineStrong = Color(0x29F2EFEA) // ~16% alabaster
    val SelectionStroke = Color(0xD9F2EFEA)
    val Divider = Color(0x12F2EFEA)        // ~7% alabaster
}

private val RoadGuardDarkScheme = darkColorScheme(
    primary = RoadGuardColors.Terracotta,
    onPrimary = RoadGuardColors.Alabaster,
    primaryContainer = RoadGuardColors.TerracottaTint,
    onPrimaryContainer = RoadGuardColors.Terracotta,
    secondary = RoadGuardColors.Stone,
    onSecondary = RoadGuardColors.Basalt,
    background = RoadGuardColors.Basalt,
    onBackground = RoadGuardColors.Alabaster,
    surface = RoadGuardColors.Smoked,
    onSurface = RoadGuardColors.Alabaster,
    surfaceVariant = RoadGuardColors.SmokedElevated,
    onSurfaceVariant = RoadGuardColors.Stone,
    outline = RoadGuardColors.Hairline,
    outlineVariant = RoadGuardColors.Divider
)

private val RoadGuardTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 48.sp,
        lineHeight = 52.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.1.sp
    )
)

@Composable
fun RoadGuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RoadGuardDarkScheme,
        typography = RoadGuardTypography,
        content = content
    )
}
