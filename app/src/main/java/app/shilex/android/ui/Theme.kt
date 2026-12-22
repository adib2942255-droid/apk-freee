package app.shilex.android.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import app.shilex.android.data.AccentColorOption
import app.shilex.android.data.AppThemePreset
import app.shilex.android.data.ButtonAnimStyle
import app.shilex.android.data.FontColorOption
import app.shilex.android.data.FontStyleOption
import app.shilex.android.data.Settings
import app.shilex.android.data.ThemePreference
import app.shilex.android.data.UiStylePreset

data class RinGlassTokens(
    val isDark: Boolean,
    val accent: Color,
    val secondaryAccent: Color,
    val backdropTop: Color,
    val backdropBottom: Color,
    val glassFill: Color,
    val glassFillElevated: Color,
    val glassBorder: Color,
    val glassEnabled: Boolean,
    val preset: AppThemePreset = AppThemePreset.COSMIC_CRIMSON,
    val fontStyle: FontStyleOption = FontStyleOption.CASUAL_ROUNDED,
    val fontColorOption: FontColorOption = FontColorOption.AUTO_CONTRAST,
    val uiStyle: UiStylePreset = UiStylePreset.PREMIUM_GLASS,
    val buttonAnimStyle: ButtonAnimStyle = ButtonAnimStyle.SMOOTH_PRESS,
    val glassStrength: Float = 0.78f,
    val reducedMotion: Boolean = false,
    val orbSizeScale: Float = 1.0f,
    val orbAnimSpeed: Float = 1.0f,
    val orbGlowIntensity: Float = 1.0f,
    val orbParticleDensity: Float = 1.0f,
    val orbCustomHex: String = "",
)

private val LocalRinGlass = staticCompositionLocalOf {
    RinGlassTokens(
        isDark = true,
        accent = Color(0xFFFF2E63),
        secondaryAccent = Color(0xFFA855F7),
        backdropTop = Color(0xFF070308),
        backdropBottom = Color(0xFF190713),
        glassFill = Color(0xCC160B17),
        glassFillElevated = Color(0xE0211022),
        glassBorder = Color(0x33FFFFFF),
        glassEnabled = true,
    )
}

val RinDisplayFont = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
)

val RinBodyFont = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.noto_sans_bengali, FontWeight.Normal),
)

val RinCasualFont = FontFamily(
    Font(R.font.nunito, FontWeight.Normal),
    Font(R.font.nunito, FontWeight.Medium),
    Font(R.font.nunito, FontWeight.SemiBold),
    Font(R.font.nunito, FontWeight.Bold),
    Font(R.font.noto_sans_bengali, FontWeight.Normal),
)

/** Ensures selected font colors (preset or custom HEX) remain clearly legible over dark or light backgrounds. */
fun resolveContrastFontColor(option: FontColorOption, isDarkBg: Boolean, customHex: String = ""): Color {
    val parsedCustom = Settings.parseHexColor(customHex)
    if (parsedCustom != null) {
        val chosen = Color(parsedCustom)
        val lum = chosen.luminance()
        return when {
            isDarkBg && lum < 0.14f -> Color(0xFFE5E7EB)
            !isDarkBg && lum > 0.76f -> Color(0xFF111827)
            else -> chosen
        }
    }
    if (option == FontColorOption.AUTO_CONTRAST) {
        return if (isDarkBg) Color(0xFFF8FAFC) else Color(0xFF0A0A0A)
    }
    val chosen = Color(option.hex)
    val lum = chosen.luminance()
    return when {
        isDarkBg && lum < 0.18f -> Color(0xFFE5E7EB)
        !isDarkBg && lum > 0.72f -> Color(0xFF111827)
        else -> chosen
    }
}

private fun buildPresetDarkScheme(
    preset: AppThemePreset,
    fontColorOption: FontColorOption,
    customFontHex: String = "",
): ColorScheme {
    val primary = Color(preset.primaryHex)
    val secondary = Color(preset.secondaryHex)
    val bgTop = Color(preset.bgTopHex)
    val cardSurf = Color(preset.cardHex)
    val onText = resolveContrastFontColor(fontColorOption, isDarkBg = true, customHex = customFontHex)
    val isMono = preset == AppThemePreset.MONOCHROME_BLACK
    val mutedText = if (isMono && fontColorOption == FontColorOption.AUTO_CONTRAST) {
        Color(0xFF808080)
    } else {
        onText.copy(alpha = 0.70f)
    }
    return darkColorScheme(
        primary = primary,
        onPrimary = if (primary.luminance() > 0.55f) Color.Black else Color.White,
        primaryContainer = primary.copy(alpha = if (isMono) 0.14f else 0.18f),
        onPrimaryContainer = onText,
        secondary = secondary,
        onSecondary = if (secondary.luminance() > 0.55f) Color.Black else Color.White,
        secondaryContainer = secondary.copy(alpha = 0.20f),
        onSecondaryContainer = onText,
        tertiary = if (isMono) Color(0xFF808080) else Color(0xFFF59E0B),
        background = bgTop,
        onBackground = onText,
        surface = cardSurf,
        onSurface = onText,
        surfaceVariant = cardSurf,
        onSurfaceVariant = mutedText,
        surfaceContainer = cardSurf,
        outline = if (isMono) Color(0xFF262626) else Color(0xFF42324B),
        outlineVariant = if (isMono) Color(0xFF262626) else Color(0x26FFFFFF),
        error = Color(0xFFFB7185),
    )
}

private fun buildPresetLightScheme(
    preset: AppThemePreset,
    fontColorOption: FontColorOption,
    customFontHex: String = "",
): ColorScheme {
    val primary = Color(preset.primaryHex)
    val secondary = Color(preset.secondaryHex)
    val bgTop = Color(preset.bgTopHex)
    val cardSurf = Color(preset.cardHex)
    val onText = resolveContrastFontColor(fontColorOption, isDarkBg = false, customHex = customFontHex)
    val isMono = preset == AppThemePreset.MONOCHROME_WHITE
    val mutedText = if (isMono && fontColorOption == FontColorOption.AUTO_CONTRAST) {
        Color(0xFF666666)
    } else {
        onText.copy(alpha = 0.68f)
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = if (primary.luminance() > 0.55f) Color.Black else Color.White,
        primaryContainer = primary.copy(alpha = 0.12f),
        onPrimaryContainer = onText,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondary.copy(alpha = 0.12f),
        onSecondaryContainer = onText,
        tertiary = if (isMono) Color(0xFF808080) else Color(0xFFD97706),
        background = bgTop,
        onBackground = onText,
        surface = cardSurf,
        onSurface = onText,
        surfaceVariant = cardSurf,
        onSurfaceVariant = mutedText,
        surfaceContainer = cardSurf,
        outline = if (isMono) Color(0xFFD9D9D9) else Color(0xFFCBD5E1),
        outlineVariant = if (isMono) Color(0xFFD9D9D9) else Color(0xFFE2E8F0),
        error = Color(0xFFDC2626),
    )
}

fun buildTypographyFor(style: FontStyleOption, scaleFactor: Float = 1.0f): Typography {
    val s = scaleFactor.coerceIn(0.88f, 1.20f)
    val (display, body) = when (style) {
        FontStyleOption.CASUAL_ROUNDED -> RinCasualFont to RinCasualFont
        FontStyleOption.MODERN_SANS -> RinDisplayFont to RinBodyFont
        FontStyleOption.SYSTEM_CLEAN -> FontFamily.SansSerif to FontFamily.SansSerif
        FontStyleOption.MONO_TECH -> FontFamily.Monospace to FontFamily.Monospace
    }
    return Typography(
        displaySmall = TextStyle(fontFamily = display, fontSize = (28f * s).sp, lineHeight = (34f * s).sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        headlineSmall = TextStyle(fontFamily = display, fontSize = (22f * s).sp, lineHeight = (28f * s).sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleLarge = TextStyle(fontFamily = display, fontSize = (19f * s).sp, lineHeight = (25f * s).sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontFamily = body, fontSize = (15f * s).sp, lineHeight = (21f * s).sp, fontWeight = FontWeight.SemiBold),
        titleSmall = TextStyle(fontFamily = display, fontSize = (12f * s).sp, lineHeight = (16f * s).sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
        bodyLarge = TextStyle(fontFamily = body, fontSize = (16f * s).sp, lineHeight = (23f * s).sp),
        bodyMedium = TextStyle(fontFamily = body, fontSize = (14f * s).sp, lineHeight = (20f * s).sp),
        bodySmall = TextStyle(fontFamily = body, fontSize = (12f * s).sp, lineHeight = (17f * s).sp),
        labelLarge = TextStyle(fontFamily = body, fontSize = (14f * s).sp, lineHeight = (20f * s).sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontFamily = body, fontSize = (12f * s).sp, lineHeight = (16f * s).sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp),
    )
}

private fun buildShapesFor(uiStyle: UiStylePreset): Shapes = Shapes(
    small = RoundedCornerShape((uiStyle.buttonCornerDp * 0.85f).dp),
    medium = RoundedCornerShape(uiStyle.cardCornerDp.dp),
    large = RoundedCornerShape((uiStyle.cardCornerDp + 8).dp),
)

@Composable
fun ShilexTheme(
    appThemePreset: AppThemePreset = AppThemePreset.COSMIC_CRIMSON,
    fontStyleOption: FontStyleOption = FontStyleOption.CASUAL_ROUNDED,
    fontColorOption: FontColorOption = FontColorOption.AUTO_CONTRAST,
    @Suppress("UNUSED_PARAMETER") themePreference: ThemePreference = ThemePreference.DARK,
    @Suppress("UNUSED_PARAMETER") accentOption: AccentColorOption = AccentColorOption.CRIMSON,
    glassEnabled: Boolean = true,
    uiStylePreset: UiStylePreset = UiStylePreset.PREMIUM_GLASS,
    buttonAnimStyle: ButtonAnimStyle = ButtonAnimStyle.SMOOTH_PRESS,
    customFontHex: String = "",
    fontScaleFactor: Float = 1.0f,
    glassStrength: Float = 0.78f,
    reducedMotion: Boolean = false,
    orbSizeScale: Float = 1.0f,
    orbAnimSpeed: Float = 1.0f,
    orbGlowIntensity: Float = 1.0f,
    orbParticleDensity: Float = 1.0f,
    orbCustomHex: String = "",
    colorHarmonyEnabled: Boolean = false,
    colorHarmonyModeId: String = "auto",
    colorHarmonyBaseHex: String = "#8B5CF6",
    content: @Composable () -> Unit,
) {
    val harmony = if (colorHarmonyEnabled) {
        val base = Settings.parseHexColor(colorHarmonyBaseHex) ?: appThemePreset.primaryHex
        ColorHarmonyEngine.generate(base, ColorHarmonyMode.fromId(colorHarmonyModeId), appThemePreset.isDark)
    } else {
        null
    }

    val dark = harmony?.isDark ?: appThemePreset.isDark
    val primary = Color(harmony?.primaryHex ?: appThemePreset.primaryHex)
    val secondary = Color(harmony?.secondaryHex ?: appThemePreset.secondaryHex)
    val scheme = if (harmony != null) {
        val onText = resolveContrastFontColor(fontColorOption, isDarkBg = harmony.isDark, customHex = customFontHex)
        val mutedText = Color(harmony.mutedTextHex)
        val cardSurf = Color(harmony.cardHex)
        if (harmony.isDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = if (primary.luminance() > 0.55f) Color.Black else Color.White,
                primaryContainer = primary.copy(alpha = 0.20f),
                onPrimaryContainer = onText,
                secondary = secondary,
                onSecondary = if (secondary.luminance() > 0.55f) Color.Black else Color.White,
                secondaryContainer = secondary.copy(alpha = 0.20f),
                onSecondaryContainer = onText,
                tertiary = Color(harmony.successHex),
                background = Color(harmony.bgTopHex),
                onBackground = onText,
                surface = cardSurf,
                onSurface = onText,
                surfaceVariant = cardSurf,
                onSurfaceVariant = mutedText,
                surfaceContainer = cardSurf,
                outline = Color(harmony.borderHex),
                outlineVariant = Color(harmony.borderHex).copy(alpha = 0.55f),
                error = Color(harmony.errorHex),
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = if (primary.luminance() > 0.55f) Color.Black else Color.White,
                primaryContainer = primary.copy(alpha = 0.14f),
                onPrimaryContainer = onText,
                secondary = secondary,
                onSecondary = if (secondary.luminance() > 0.55f) Color.Black else Color.White,
                secondaryContainer = secondary.copy(alpha = 0.14f),
                onSecondaryContainer = onText,
                tertiary = Color(harmony.successHex),
                background = Color(harmony.bgTopHex),
                onBackground = onText,
                surface = cardSurf,
                onSurface = onText,
                surfaceVariant = cardSurf,
                onSurfaceVariant = mutedText,
                surfaceContainer = cardSurf,
                outline = Color(harmony.borderHex),
                outlineVariant = Color(harmony.borderHex).copy(alpha = 0.65f),
                error = Color(harmony.errorHex),
            )
        }
    } else if (dark) {
        buildPresetDarkScheme(appThemePreset, fontColorOption, customFontHex)
    } else {
        buildPresetLightScheme(appThemePreset, fontColorOption, customFontHex)
    }

    val top = Color(harmony?.bgTopHex ?: appThemePreset.bgTopHex)
    val bottom = Color(harmony?.bgBottomHex ?: appThemePreset.bgBottomHex)
    val card = Color(harmony?.cardHex ?: appThemePreset.cardHex)
    val isMono = appThemePreset == AppThemePreset.MONOCHROME_BLACK || appThemePreset == AppThemePreset.MONOCHROME_WHITE
    val effectiveGlass = glassEnabled && !isMono
    val strength = glassStrength.coerceIn(0f, 1f)

    val blendedBorder = if (isMono) {
        if (dark) Color(0xFF262626) else Color(0xFFD9D9D9)
    } else {
        val baseBorder = if (dark) Color(0x38FFFFFF) else Color(0xFFCBD5E1)
        androidx.compose.ui.graphics.lerp(baseBorder, primary.copy(alpha = 0.65f), uiStylePreset.borderAccentTint)
    }

    val baseFillAlpha = if (dark) uiStylePreset.glassAlphaDark else uiStylePreset.glassAlphaLight
    val fillAlpha = if (effectiveGlass) (1f - (1f - baseFillAlpha) * (0.4f + 0.6f * strength)).coerceIn(0.45f, 0.96f) else 1f
    val elevAlpha = (fillAlpha + 0.12f).coerceIn(0.55f, 0.98f)

    val tokens = RinGlassTokens(
        isDark = dark,
        accent = primary,
        secondaryAccent = secondary,
        backdropTop = top,
        backdropBottom = bottom,
        glassFill = card.copy(alpha = fillAlpha),
        glassFillElevated = card.copy(alpha = elevAlpha),
        glassBorder = blendedBorder,
        glassEnabled = effectiveGlass,
        preset = appThemePreset,
        fontStyle = fontStyleOption,
        fontColorOption = fontColorOption,
        uiStyle = uiStylePreset,
        buttonAnimStyle = buttonAnimStyle,
        glassStrength = strength,
        reducedMotion = reducedMotion,
        orbSizeScale = orbSizeScale,
        orbAnimSpeed = orbAnimSpeed,
        orbGlowIntensity = orbGlowIntensity,
        orbParticleDensity = orbParticleDensity,
        orbCustomHex = orbCustomHex,
    )

    CompositionLocalProvider(LocalRinGlass provides tokens) {
        MaterialTheme(
            colorScheme = scheme,
            typography = buildTypographyFor(fontStyleOption, fontScaleFactor),
            shapes = buildShapesFor(uiStylePreset),
            content = content,
        )
    }
}

val RinGlass: RinGlassTokens @Composable @ReadOnlyComposable get() = LocalRinGlass.current
val Accent: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary
val Background: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background
val Surface: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceVariant
val Muted: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Warning: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.tertiary
