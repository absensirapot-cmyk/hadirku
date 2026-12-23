package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = OnTealContainerLight,
    secondary = AmberSecondary,
    onSecondary = Color.White,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = OnAmberContainerLight,
    tertiary = EmeraldTertiary,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = OnEmeraldContainerLight,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = OnCrimsonContainerLight,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightOutlineVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = TealPrimaryLight,
    onPrimary = TealPrimaryDark,
    primaryContainer = TealContainerDark,
    onPrimaryContainer = OnTealContainerDark,
    secondary = AmberSecondaryLight,
    onSecondary = Color(0xFF3E2200),
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = OnAmberContainerDark,
    tertiary = EmeraldTertiaryLight,
    onTertiary = Color(0xFF042611),
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = OnEmeraldContainerDark,
    error = CrimsonErrorLight,
    onError = Color(0xFF470315),
    errorContainer = CrimsonContainerDark,
    onErrorContainer = OnCrimsonContainerDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF071014),
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkOutlineVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun scaleStyle(style: TextStyle, family: FontFamily?, scale: Float): TextStyle {
    return style.copy(
        fontFamily = family ?: style.fontFamily,
        fontSize = style.fontSize * scale,
        lineHeight = style.lineHeight * scale
    )
}

fun buildAppTypography(fontFamilyKey: String, fontScalePercent: Int): Typography {
    val scale = fontScalePercent.coerceIn(85, 125) / 100f
    val overrideFamily: FontFamily? = when (fontFamilyKey.trim().uppercase()) {
        "SERIF" -> FontFamily.Serif
        "MONO" -> JetBrainsMonoFontFamily
        "ROUNDED" -> OutfitFontFamily
        else -> null
    }
    if (overrideFamily == null && scale == 1f) return AppTypography
    return Typography(
        displayLarge = scaleStyle(AppTypography.displayLarge, overrideFamily, scale),
        displayMedium = scaleStyle(AppTypography.displayMedium, overrideFamily, scale),
        displaySmall = scaleStyle(AppTypography.displaySmall, overrideFamily, scale),
        headlineLarge = scaleStyle(AppTypography.headlineLarge, overrideFamily, scale),
        headlineMedium = scaleStyle(AppTypography.headlineMedium, overrideFamily, scale),
        headlineSmall = scaleStyle(AppTypography.headlineSmall, overrideFamily, scale),
        titleLarge = scaleStyle(AppTypography.titleLarge, overrideFamily, scale),
        titleMedium = scaleStyle(AppTypography.titleMedium, overrideFamily, scale),
        titleSmall = scaleStyle(AppTypography.titleSmall, overrideFamily, scale),
        bodyLarge = scaleStyle(AppTypography.bodyLarge, overrideFamily, scale),
        bodyMedium = scaleStyle(AppTypography.bodyMedium, overrideFamily, scale),
        bodySmall = scaleStyle(AppTypography.bodySmall, overrideFamily, scale),
        labelLarge = scaleStyle(AppTypography.labelLarge, overrideFamily, scale),
        labelMedium = scaleStyle(AppTypography.labelMedium, overrideFamily, scale),
        labelSmall = scaleStyle(AppTypography.labelSmall, overrideFamily, scale)
    )
}

@Composable
fun HadirKuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontFamilyKey: String = "SANS",
    fontScalePercent: Int = 100,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val typography = remember(fontFamilyKey, fontScalePercent) {
        buildAppTypography(fontFamilyKey, fontScalePercent)
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = AppShapes,
        content = content
    )
}
