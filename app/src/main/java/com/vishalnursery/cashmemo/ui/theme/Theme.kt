package com.vishalnursery.cashmemo.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings

object NurseryColors {
    val Maroon = Color(0xFF8B1527)
    val MaroonDark = Color(0xFF5E0B19)
    val MaroonLight = Color(0xFFFDF2F4)
    val BotanicalGreen = Color(0xFF1B6B3A)
    val BotanicalGreenLight = Color(0xFFE6F4EA)
    val GoldAccent = Color(0xFFC98A16)
    val CreamBackground = Color(0xFFF8F5F0)
    val PaperSurface = Color(0xFFFFFDF9)
    val DueRed = Color(0xFFC62828)
    val DueRedContainer = Color(0xFFFFEBEE)
    val InkDark = Color(0xFF1F1A1C)
    val MutedText = Color(0xFF6B5F63)
    val OutlineSoft = Color(0xFFE2D9D0)

    // Aliases for compatibility
    val DarkInk = InkDark
    val InkMedium = MutedText
    val MutedInk = MutedText
    val GreenSoft = BotanicalGreenLight
    val GreenHeader = BotanicalGreen
    val WarningSoft = DueRedContainer
    val WarningHeader = DueRed
}

val LocalAppFontScale = compositionLocalOf { 1.0f }

fun buildCashmemoTypography(fontFamily: FontFamily?): Typography {
    val base = Typography()
    if (fontFamily == null) return base
    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = fontFamily),
        displayMedium = base.displayMedium.copy(fontFamily = fontFamily),
        displaySmall = base.displaySmall.copy(fontFamily = fontFamily),
        headlineLarge = base.headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = base.headlineMedium.copy(fontFamily = fontFamily),
        headlineSmall = base.headlineSmall.copy(fontFamily = fontFamily),
        titleLarge = base.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = base.titleMedium.copy(fontFamily = fontFamily),
        titleSmall = base.titleSmall.copy(fontFamily = fontFamily),
        bodyLarge = base.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = base.bodyMedium.copy(fontFamily = fontFamily),
        bodySmall = base.bodySmall.copy(fontFamily = fontFamily),
        labelLarge = base.labelLarge.copy(fontFamily = fontFamily),
        labelMedium = base.labelMedium.copy(fontFamily = fontFamily),
        labelSmall = base.labelSmall.copy(fontFamily = fontFamily)
    )
}

private val LightColorScheme = lightColorScheme(
    primary = NurseryColors.Maroon,
    onPrimary = Color.White,
    primaryContainer = NurseryColors.MaroonLight,
    onPrimaryContainer = NurseryColors.MaroonDark,
    secondary = NurseryColors.BotanicalGreen,
    onSecondary = Color.White,
    secondaryContainer = NurseryColors.BotanicalGreenLight,
    onSecondaryContainer = Color(0xFF0E4021),
    tertiary = NurseryColors.GoldAccent,
    onTertiary = Color.White,
    background = NurseryColors.CreamBackground,
    onBackground = NurseryColors.InkDark,
    surface = NurseryColors.PaperSurface,
    onSurface = NurseryColors.InkDark,
    surfaceVariant = Color(0xFFF1ECE4),
    onSurfaceVariant = NurseryColors.MutedText,
    outline = NurseryColors.OutlineSoft,
    error = NurseryColors.DueRed,
    errorContainer = NurseryColors.DueRedContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFB2BB),
    onPrimary = Color(0xFF5E0B19),
    primaryContainer = Color(0xFF751223),
    onPrimaryContainer = Color(0xFFFFD9DE),
    secondary = Color(0xFF8CD6A4),
    onSecondary = Color(0xFF06381A),
    secondaryContainer = Color(0xFF14522D),
    onSecondaryContainer = Color(0xFFC2F0CE),
    tertiary = Color(0xFFF3BF62),
    onTertiary = Color(0xFF422C00),
    tertiaryContainer = Color(0xFF5F4100),
    onTertiaryContainer = Color(0xFFFFDFAA),
    background = Color(0xFF171214),
    onBackground = Color(0xFFECE0E2),
    surface = Color(0xFF201A1C),
    onSurface = Color(0xFFECE0E2),
    surfaceVariant = Color(0xFF342B2E),
    onSurfaceVariant = Color(0xFFD5C2C6),
    outline = Color(0xFF6B585D),
    outlineVariant = Color(0xFF4A3C40),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

@Composable
fun CashmemoTheme(
    darkTheme: Boolean = false,
    appearance: AppearanceSettings = AppearanceSettings(),
    customTypeface: Typeface? = null,
    content: @Composable () -> Unit
) {
    val currentDensity = LocalDensity.current
    val overrideScale = appearance.resolveOverrideFontScale()
    val effectiveScale = appearance.effectiveFontScale(currentDensity.fontScale)
    val targetDensity = remember(currentDensity, overrideScale) {
        if (overrideScale != null) {
            Density(density = currentDensity.density, fontScale = overrideScale)
        } else {
            currentDensity
        }
    }
    val activeFontFamily = remember(appearance.fontOption, customTypeface) {
        FontRegistry.resolveFontFamily(appearance.fontOption, customTypeface)
    }
    val typography = remember(activeFontFamily) {
        buildCashmemoTypography(activeFontFamily)
    }

    CompositionLocalProvider(
        LocalDensity provides targetDensity,
        LocalAppFontScale provides effectiveScale
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = typography,
            content = content
        )
    }
}
