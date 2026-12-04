package com.manihq.tripmate.android.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.manihq.tripmate.domain.model.ThemeMode

/*
 * TripMate's visual identity: deep ocean teal, warm sand and a sunset accent. The same palette is defined in
 * iosApp/Resources/Theme.swift so both apps feel like one product while following their platform's conventions.
 */
object Brand {
    val Ocean = Color(0xFF0E6E73)
    val OceanDark = Color(0xFF0A4F53)
    val Lagoon = Color(0xFF5EA6A8)
    val Sand = Color(0xFFF7F3EC)
    val Sunset = Color(0xFFE8833A)
    val Gold = Color(0xFFF2B66D)
    val Ink = Color(0xFF1B2426)
    val Night = Color(0xFF101415)
    val NightSurface = Color(0xFF1A2022)
}

private val LightColors: ColorScheme = lightColorScheme(
    primary = Brand.Ocean,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBEA),
    onPrimaryContainer = Brand.OceanDark,
    secondary = Brand.Sunset,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE2CC),
    onSecondaryContainer = Color(0xFF5A2A00),
    tertiary = Brand.Gold,
    background = Brand.Sand,
    onBackground = Brand.Ink,
    surface = Color(0xFFFFFCF7),
    onSurface = Brand.Ink,
    surfaceVariant = Color(0xFFECE6DC),
    onSurfaceVariant = Color(0xFF55605F),
    surfaceContainer = Color(0xFFF3EEE5),
    surfaceContainerHigh = Color(0xFFEEE8DE),
    outline = Color(0xFF8A9493),
    outlineVariant = Color(0xFFD9D2C6),
    error = Color(0xFFBA1A1A),
)

private val DarkColors: ColorScheme = darkColorScheme(
    primary = Brand.Lagoon,
    onPrimary = Color(0xFF00363A),
    primaryContainer = Brand.OceanDark,
    onPrimaryContainer = Color(0xFFCDEBEA),
    secondary = Color(0xFFFFB68A),
    onSecondary = Color(0xFF552100),
    secondaryContainer = Color(0xFF7A3B10),
    onSecondaryContainer = Color(0xFFFFDCC6),
    tertiary = Brand.Gold,
    background = Brand.Night,
    onBackground = Color(0xFFE1E4E3),
    surface = Brand.NightSurface,
    onSurface = Color(0xFFE1E4E3),
    surfaceVariant = Color(0xFF2A3133),
    onSurfaceVariant = Color(0xFFB9C3C2),
    surfaceContainer = Color(0xFF1F2628),
    surfaceContainerHigh = Color(0xFF263032),
    outline = Color(0xFF85908F),
    outlineVariant = Color(0xFF3A4446),
    error = Color(0xFFFFB4AB),
)

private val AppTypography = Typography().let { base ->
    val display = FontFamily.Serif
    base.copy(
        displaySmall = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 40.sp),
        headlineLarge = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp),
        headlineMedium = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 32.sp),
        headlineSmall = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Spacing scale used across screens so layouts stay consistent. */
@Immutable
data class Spacing(val xs: Int = 4, val sm: Int = 8, val md: Int = 16, val lg: Int = 24, val xl: Int = 32)

val LocalSpacing = staticCompositionLocalOf { Spacing() }

@Composable
fun TripMateTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

/** Colours for expense categories, shared by charts and chips. */
object CategoryColors {
    val palette = listOf(
        Color(0xFF0E6E73), Color(0xFFE8833A), Color(0xFF6C5CE7), Color(0xFF2E9E5B), Color(0xFFD94F70), Color(0xFF8A9493),
    )
}
