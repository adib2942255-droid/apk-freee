package app.shilex.android.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.abs

/**
 * 12 real Automatic Color Combination & Harmony algorithms (Phase 14).
 * Generates coordinated, contrast-safe palettes from a single base color.
 */
enum class ColorHarmonyMode(
    val id: String,
    val label: String,
    val bnGuide: String,
) {
    AUTO("auto", "Auto Color Harmony", "মূল রঙ থেকে স্বয়ংক্রিয়ভাবে মানানসই প্রাইমারি, সেকেন্ডারি ও ব্যাকগ্রাউন্ড তৈরি করে।"),
    COMPLEMENTARY("complementary", "Complementary Colors", "মূল রঙের বিপরীত অ্যাক্সেন্ট রঙ মিলিয়ে উজ্জ্বল কন্ট্রাস্ট তৈরি করে।"),
    ANALOGOUS("analogous", "Analogous Palette", "পাশাপাশি রঙগুলোর সমন্বয়ে নরম ও প্রিমিয়াম লুক দেয়।"),
    MONOCHROMATIC("monochromatic", "Monochromatic", "একই রঙের গাঢ় ও হালকা শেডে মিনিমাল প্রোফেশনাল ডিজাইন।"),
    TRIADIC("triadic", "Triadic Harmony", "তিন কোণের ভারসাম্যপূর্ণ রঙ দিয়ে প্রাণবন্ত ও আধুনিক অ্যাক্সেন্ট।"),
    SOFT_CONTRAST("soft_contrast", "Soft Contrast", "চোখের আরামের জন্য নরম ব্যাকগ্রাউন্ড ও স্মুথ টেক্সট কন্ট্রাস্ট।"),
    HIGH_CONTRAST("high_contrast", "High Contrast", "সব লেখা ও বাটন সর্বোচ্চ স্পষ্ট দেখানোর জন্য তীক্ষ্ণ কন্ট্রাস্ট।"),
    PREMIUM_GRADIENT("premium_gradient", "Premium Gradient", "গভীর গ্রেডিয়েন্ট ব্যাকগ্রাউন্ড ও উজ্জ্বল অ্যাক্সেন্ট হাইলাইট।"),
    DYNAMIC_ACCENT("dynamic_accent", "Dynamic Accent", "ব্যাকগ্রাউন্ড শান্ত রেখে শুধু অ্যাক্সেন্ট ও গ্লো হাইলাইট করে।"),
    ADAPTIVE_BG("adaptive_bg", "Adaptive Background", "পছন্দের রঙের সাথে মানিয়ে ব্যাকগ্রাউন্ড ও কার্ডের স্বচ্ছতা বদলায়।"),
    BALANCED_LIGHT("balanced_light", "Balanced Light Theme", "সাদা/হালকা ব্যাকগ্রাউন্ডে কালো লেখা ও উজ্জ্বল অ্যাক্সেন্ট স্বয়ংক্রিয়ভাবে সেট করে।"),
    BALANCED_DARK("balanced_dark", "Balanced Dark Theme", "গাঢ় ডার্ক ব্যাকগ্রাউন্ডে স্পষ্ট সাদা লেখা ও নিয়ন/সফট অ্যাক্সেন্ট সেট করে।"),
    ;

    companion object {
        fun fromId(id: String?): ColorHarmonyMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class HarmonizedPalette(
    val isDark: Boolean,
    val primaryHex: Long,
    val secondaryHex: Long,
    val bgTopHex: Long,
    val bgBottomHex: Long,
    val cardHex: Long,
    val borderHex: Long,
    val onTextHex: Long,
    val mutedTextHex: Long,
    val successHex: Long,
    val errorHex: Long,
    val glowHex: Long,
)

/**
 * Pure Kotlin HSL-based Color Harmony generator (zero Android framework dependency so it is unit-tested).
 */
object ColorHarmonyEngine {
    fun generate(
        baseHex: Long,
        mode: ColorHarmonyMode,
        preferDark: Boolean,
    ): HarmonizedPalette {
        val (h, s, _) = rgbToHsl(baseHex)
        val isDark = when (mode) {
            ColorHarmonyMode.BALANCED_LIGHT -> false
            ColorHarmonyMode.BALANCED_DARK -> true
            ColorHarmonyMode.HIGH_CONTRAST -> preferDark
            else -> preferDark
        }

        val primaryH = h
        val secondaryH = when (mode) {
            ColorHarmonyMode.COMPLEMENTARY -> wrapHue(h + 180f)
            ColorHarmonyMode.ANALOGOUS -> wrapHue(h + 32f)
            ColorHarmonyMode.MONOCHROMATIC -> h
            ColorHarmonyMode.TRIADIC -> wrapHue(h + 120f)
            ColorHarmonyMode.PREMIUM_GRADIENT -> wrapHue(h + 48f)
            ColorHarmonyMode.DYNAMIC_ACCENT -> wrapHue(h + 150f)
            else -> wrapHue(h + 40f)
        }

        val primaryS = when (mode) {
            ColorHarmonyMode.MONOCHROMATIC -> s.coerceIn(0.15f, 0.72f)
            ColorHarmonyMode.SOFT_CONTRAST -> s.coerceIn(0.35f, 0.65f)
            ColorHarmonyMode.HIGH_CONTRAST -> s.coerceIn(0.70f, 1.0f)
            else -> s.coerceIn(0.50f, 0.92f)
        }
        val primaryL = if (isDark) {
            when (mode) {
                ColorHarmonyMode.HIGH_CONTRAST -> 0.64f
                ColorHarmonyMode.SOFT_CONTRAST -> 0.60f
                else -> 0.58f
            }
        } else {
            when (mode) {
                ColorHarmonyMode.HIGH_CONTRAST -> 0.36f
                else -> 0.44f
            }
        }
        val secondaryS = when (mode) {
            ColorHarmonyMode.MONOCHROMATIC -> (primaryS * 0.55f).coerceIn(0.1f, 0.65f)
            else -> (primaryS * 0.92f).coerceIn(0.35f, 0.92f)
        }
        val secondaryL = if (mode == ColorHarmonyMode.MONOCHROMATIC) {
            if (isDark) 0.74f else 0.30f
        } else {
            if (isDark) 0.62f else 0.42f
        }

        val bgSat = when (mode) {
            ColorHarmonyMode.HIGH_CONTRAST -> if (isDark) 0.08f else 0.04f
            ColorHarmonyMode.SOFT_CONTRAST -> 0.16f
            ColorHarmonyMode.PREMIUM_GRADIENT -> 0.42f
            ColorHarmonyMode.ADAPTIVE_BG -> 0.34f
            ColorHarmonyMode.DYNAMIC_ACCENT -> 0.10f
            else -> if (isDark) 0.28f else 0.18f
        }
        val bgTopL = when {
            isDark && mode == ColorHarmonyMode.HIGH_CONTRAST -> 0.02f
            isDark -> 0.05f
            mode == ColorHarmonyMode.HIGH_CONTRAST -> 0.99f
            else -> 0.96f
        }
        val bgBottomL = when {
            isDark && mode == ColorHarmonyMode.PREMIUM_GRADIENT -> 0.14f
            isDark && mode == ColorHarmonyMode.HIGH_CONTRAST -> 0.04f
            isDark -> 0.10f
            mode == ColorHarmonyMode.PREMIUM_GRADIENT -> 0.90f
            else -> 0.93f
        }
        val cardL = if (isDark) {
            if (mode == ColorHarmonyMode.HIGH_CONTRAST) 0.08f else 0.11f
        } else {
            if (mode == ColorHarmonyMode.HIGH_CONTRAST) 1.0f else 0.99f
        }

        val primary = hslToHex(primaryH, primaryS, primaryL)
        val secondary = hslToHex(secondaryH, secondaryS, secondaryL)
        val bgTop = hslToHex(h, bgSat, bgTopL)
        val bgBottom = hslToHex(if (mode == ColorHarmonyMode.PREMIUM_GRADIENT) secondaryH else h, bgSat, bgBottomL)
        val card = hslToHex(h, (bgSat * 0.85f).coerceAtMost(0.32f), cardL)
        val border = if (isDark) {
            hslToHex(h, 0.24f, if (mode == ColorHarmonyMode.HIGH_CONTRAST) 0.38f else 0.24f)
        } else {
            hslToHex(h, 0.18f, if (mode == ColorHarmonyMode.HIGH_CONTRAST) 0.56f else 0.80f)
        }

        val bgLum = Color(bgTop).luminance()
        val onText = if (bgLum < 0.45f) 0xFFF8FAFC else 0xFF0A0F1A
        val mutedText = if (bgLum < 0.45f) 0xFFB6C2D4 else 0xFF475569
        val success = if (isDark) 0xFF34D399 else 0xFF059669
        val error = if (isDark) 0xFFFB7185 else 0xFFDC2626

        return HarmonizedPalette(
            isDark = isDark,
            primaryHex = primary,
            secondaryHex = secondary,
            bgTopHex = bgTop,
            bgBottomHex = bgBottom,
            cardHex = card,
            borderHex = border,
            onTextHex = onText,
            mutedTextHex = mutedText,
            successHex = success,
            errorHex = error,
            glowHex = primary,
        )
    }

    private fun wrapHue(deg: Float): Float = ((deg % 360f) + 360f) % 360f

    fun rgbToHsl(argb: Long): Triple<Float, Float, Float> {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val l = (max + min) / 2f
        if (max == min) return Triple(0f, 0f, l)
        val d = max - min
        val s = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
        val h = when (max) {
            r -> ((g - b) / d + if (g < b) 6f else 0f) * 60f
            g -> ((b - r) / d + 2f) * 60f
            else -> ((r - g) / d + 4f) * 60f
        }
        return Triple(wrapHue(h), s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    fun hslToHex(h: Float, s: Float, l: Float): Long {
        val hue = wrapHue(h)
        val sat = s.coerceIn(0f, 1f)
        val lig = l.coerceIn(0f, 1f)
        val c = (1f - abs(2f * lig - 1f)) * sat
        val x = c * (1f - abs((hue / 60f) % 2f - 1f))
        val m = lig - c / 2f
        val (r1, g1, b1) = when {
            hue < 60f -> Triple(c, x, 0f)
            hue < 120f -> Triple(x, c, 0f)
            hue < 180f -> Triple(0f, c, x)
            hue < 240f -> Triple(0f, x, c)
            hue < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((r1 + m) * 255f).toInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).toInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).toInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }
}
