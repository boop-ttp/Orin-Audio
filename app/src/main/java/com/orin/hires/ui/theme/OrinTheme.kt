package com.orin.hires.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.orin.hires.data.ThemeMode

@Immutable
data class OrinPalette(
    val isDark: Boolean,
    val background: Color,
    val backgroundGlowA: Color,
    val backgroundGlowB: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val glassTint: Color,
    val glassChromeTint: Color,
    val glassDropletTint: Color,
    val glassRimTop: Color,
    val glassRimBottom: Color,
    val glassShadow: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentSoft: Color,
    val positive: Color,
    val warning: Color,
    val danger: Color,
    val chipFill: Color,
    val chipSelectedFill: Color,
    val chipSelectedText: Color,
    val switchOffTrack: Color,
    val switchOnTrack: Color,
    val heroDarkBg: Color,
    val heroDarkText: Color,
    val heroDarkSub: Color,
    val chartGrid: Color,
    val chartCurve: Color,
    val chartTestCurve: Color,
    val chartHpfFill: Color,
    val fftBar: Color,
    val fftBarMuted: Color
)

private val LightPalette = OrinPalette(
    isDark = false,
    background = Color(0xFFF2F2F7),
    backgroundGlowA = Color(0xFFE5EAF3),
    backgroundGlowB = Color(0xFFEDE8F0),
    surfaceCard = Color(0xCCFDFDFE),
    surfaceElevated = Color(0xEBFFFFFF),
    glassTint = Color(0xB8FFFFFF),
    glassChromeTint = Color(0xA6FFFFFF),
    glassDropletTint = Color(0x88E5E5EA),
    glassRimTop = Color(0xE6FFFFFF),
    glassRimBottom = Color(0x38000000),
    glassShadow = Color(0x1F000000),
    divider = Color(0x14000000),
    textPrimary = Color(0xFF111113),
    textSecondary = Color(0xFF636366),
    textTertiary = Color(0xFF8E8E93),
    accent = Color(0xFF111113),
    accentSoft = Color(0x14111113),
    positive = Color(0xFF1F9D55),
    warning = Color(0xFFC97A10),
    danger = Color(0xFFD63939),
    chipFill = Color(0xB8FFFFFF),
    chipSelectedFill = Color(0xFF111113),
    chipSelectedText = Color(0xFFFFFFFF),
    switchOffTrack = Color(0xFFD1D1D6),
    switchOnTrack = Color(0xFF111113),
    heroDarkBg = Color(0xFF161618),
    heroDarkText = Color(0xFFFFFFFF),
    heroDarkSub = Color(0xFFA1A1A6),
    chartGrid = Color(0x14000000),
    chartCurve = Color(0xFF111113),
    chartTestCurve = Color(0xFFC97A10),
    chartHpfFill = Color(0x18D63939),
    fftBar = Color(0xFF1C1C1E),
    fftBarMuted = Color(0x668E8E93)
)

private val DarkPalette = OrinPalette(
    isDark = true,
    background = Color(0xFF000000),
    backgroundGlowA = Color(0xFF181C24),
    backgroundGlowB = Color(0xFF1A161F),
    surfaceCard = Color(0xB81C1C1F),
    surfaceElevated = Color(0xD9242428),
    glassTint = Color(0x991C1C1F),
    glassChromeTint = Color(0x8A1A1A1E),
    glassDropletTint = Color(0x52FFFFFF),
    glassRimTop = Color(0x3DFFFFFF),
    glassRimBottom = Color(0x12FFFFFF),
    glassShadow = Color(0x66000000),
    divider = Color(0x1FFFFFFF),
    textPrimary = Color(0xFFF5F5F7),
    textSecondary = Color(0xFFA1A1A6),
    textTertiary = Color(0xFF6E6E73),
    accent = Color(0xFFF5F5F7),
    accentSoft = Color(0x1FFFFFFF),
    positive = Color(0xFF32C46C),
    warning = Color(0xFFE5A13B),
    danger = Color(0xFFEF5A5A),
    chipFill = Color(0x991F1F23),
    chipSelectedFill = Color(0xFFF5F5F7),
    chipSelectedText = Color(0xFF000000),
    switchOffTrack = Color(0xFF3A3A3E),
    switchOnTrack = Color(0xFFF5F5F7),
    heroDarkBg = Color(0xD91A1A1E),
    heroDarkText = Color(0xFFF5F5F7),
    heroDarkSub = Color(0xFF8E8E93),
    chartGrid = Color(0x1AFFFFFF),
    chartCurve = Color(0xFFF5F5F7),
    chartTestCurve = Color(0xFFE5A13B),
    chartHpfFill = Color(0x22EF5A5A),
    fftBar = Color(0xFFE5E5EA),
    fftBarMuted = Color(0x558E8E93)
)

val LocalOrinPalette = staticCompositionLocalOf { LightPalette }

object OrinTheme {
    val colors: OrinPalette
        @Composable get() = LocalOrinPalette.current
}

private val OrinTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.15).sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun OrinHiResTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (dark) DarkPalette else LightPalette
    val m3Scheme = if (dark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color.Black,
            background = palette.background,
            surface = palette.surfaceCard,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            background = palette.background,
            surface = palette.surfaceCard,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalOrinPalette provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = OrinTypography,
            content = content
        )
    }
}
