package app.shilex.android.data

import android.content.Context
import android.content.SharedPreferences
import app.shilex.android.Branding
import app.shilex.android.assistant.Emotion
import app.shilex.android.assistant.Languages
import app.shilex.android.assistant.PersonalityMode

/** Voice options supported by RIN AI. */
enum class VoiceOption(val id: String, val label: String, val detail: String, val isFemale: Boolean) {
    RIN_FEMALE(
        id = "rin_female",
        label = "RIN Female Voice",
        detail = "Natural warm Maya female voice for Bengali & English.",
        isFemale = true,
    ),
    GEMINI_FEMALE(
        id = "gemini_female",
        label = "Gemini Female Voice",
        detail = "Uses Gemini Live soft female voice (Aoede/Kore/Leda/Zephyr).",
        isFemale = true,
    ),
    MALE_VOICE(
        id = "male",
        label = "Gemini / RIN Male Voice",
        detail = "Uses Gemini male voice (Puck/Charon/Fenrir/Orus) or male System TTS.",
        isFemale = false,
    ),
    SYSTEM_TTS(
        id = "system_tts",
        label = "System TTS Voices",
        detail = "Choose any installed Android text-to-speech voice directly.",
        isFemale = true,
    ),
    ;

    companion object {
        fun fromId(id: String?): VoiceOption =
            entries.firstOrNull { it.id == id } ?: GEMINI_FEMALE
    }
}

enum class VoiceSelectionMode(val id: String, val label: String) {
    DEFAULT_MODEL_DRIVEN("default", "Default (Mode-Driven Auto)"),
    CUSTOM("custom", "Custom (User Selected / API)"),
    ;

    companion object {
        fun fromId(id: String?): VoiceSelectionMode =
            entries.firstOrNull { it.id == id } ?: DEFAULT_MODEL_DRIVEN
    }
}

enum class ThemePreference(val id: String, val label: String) {
    DARK("dark", "Dark"),
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    ;

    companion object {
        fun fromId(id: String?): ThemePreference =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class AccentColorOption(val id: String, val label: String, val primaryHex: Long, val secondaryHex: Long) {
    CRIMSON("crimson", "Crimson Pulse", 0xFFFF2E63, 0xFFA855F7),
    PURPLE("purple", "Rabbit Cosmic", 0xFFA855F7, 0xFFEC4899),
    CYAN("cyan", "Aurora Cyan", 0xFF22D3EE, 0xFF8B5CF6),
    EMERALD("emerald", "Emerald Mint", 0xFF10B981, 0xFF06B6D4),
    AMBER("amber", "Solar Amber", 0xFFF59E0B, 0xFFEC4899),
    ;

    companion object {
        fun fromId(id: String?): AccentColorOption =
            entries.firstOrNull { it.id == id } ?: CRIMSON
    }
}

/** Structural archetype controlling how HomeScreen arranges headers, orb, cards, and navigation. */
enum class HomeArchetype {
    COSMIC_ORB,
    MINIMAL_FOCUS,
    COMPANION_DOCK,
    PRO_DASHBOARD,
    COMMAND_SPLIT,
    FLOATING_VOICE,
    ZEN_COMPACT,
}

/** 20 genuinely distinct full-app UI Layout Models switchable in UI Studio. */
enum class UiLayoutStyle(
    val id: String,
    val label: String,
    val detail: String,
    val archetype: HomeArchetype,
    val orbSizeDp: Int = 264,
    val hideBottomBarOnHome: Boolean = false,
    val showWeather: Boolean = true,
    val showStarters: Boolean = false,
    val showDashboardMetrics: Boolean = false,
    val compactHeader: Boolean = false,
    val orbTopAligned: Boolean = false,
    val roundedHeaderPill: Boolean = false,
) {
    COSMIC_STUDIO("cosmic_studio", "Cosmic Studio", "Interactive 3D orb, weather card, quick tiles & bottom navigation.", HomeArchetype.COSMIC_ORB, 274),
    MINIMAL_MONOCHROME("minimal_monochrome", "Minimal Focus", "Clean centered 3D orb, monospace status line & plain settings link.", HomeArchetype.MINIMAL_FOCUS, 310, hideBottomBarOnHome = true, showWeather = false, compactHeader = true),
    COMPANION_CARD("companion_card", "Companion Dock", "Rotatable 3D orb with emotion bond badge & live quick starters.", HomeArchetype.COMPANION_DOCK, 230, showStarters = true),
    PRO_DASHBOARD("pro_dashboard", "Professional Dashboard", "Live AI status grid, metrics row, quick control tiles & weather.", HomeArchetype.PRO_DASHBOARD, 178, showDashboardMetrics = true, compactHeader = true),
    HOLOGRAPHIC_DECK("holographic_deck", "Holographic Deck", "Top floating telemetry strip, glowing orb deck & action rail.", HomeArchetype.PRO_DASHBOARD, 204, showDashboardMetrics = true, roundedHeaderPill = true),
    GALAXY_COMMAND("galaxy_command", "Galaxy Command", "Wide command header, elevated orbital sphere & quick dock.", HomeArchetype.COSMIC_ORB, 250, roundedHeaderPill = true),
    GLASSMORPHIC_ASSISTANT("glassmorphic_assistant", "Glassmorphism Assistant", "Translucent floating cards layered under a luminous voice sphere.", HomeArchetype.COMMAND_SPLIT, 210, showStarters = true, roundedHeaderPill = true),
    ORB_CENTERED_PRO("orb_centered_pro", "Orb-Centered Pro", "Full-focus centerpiece orb with compact status pill & instant mic.", HomeArchetype.FLOATING_VOICE, 300, showWeather = false),
    COMPACT_ASSISTANT("compact_assistant", "Compact Assistant", "Tight single-hand layout with small orb, weather & quick actions.", HomeArchetype.ZEN_COMPACT, 162, compactHeader = true),
    CONTROL_PANEL_UI("control_panel_ui", "Advanced Control Panel", "System permissions, memory, API slots & automation dashboard.", HomeArchetype.PRO_DASHBOARD, 152, showDashboardMetrics = true, showWeather = false),
    FLOATING_NAV_STUDIO("floating_nav_studio", "Dynamic Floating Nav", "Floating pill header, responsive orb & curved action cards.", HomeArchetype.FLOATING_VOICE, 244, roundedHeaderPill = true),
    PRODUCTIVITY_CLEAN("productivity_clean", "Clean Productivity", "Weather summary, task focus card, starters & slim voice orb.", HomeArchetype.COMMAND_SPLIT, 172, showStarters = true, showDashboardMetrics = true, compactHeader = true),
    AI_WORKSPACE("ai_workspace", "Modern AI Workspace", "Split workspace: top live orb dock + lower prompt cards.", HomeArchetype.COMMAND_SPLIT, 190, showStarters = true),
    DARK_COCKPIT("dark_cockpit", "Premium Dark Cockpit", "Tactical HUD metrics header, precision orb & quick toggles.", HomeArchetype.PRO_DASHBOARD, 220, showDashboardMetrics = true, orbTopAligned = true),
    LIGHT_ELEGANT("light_elegant", "Elegant Light Studio", "Airy minimal header, soft spacing, calm orb & quick starters.", HomeArchetype.COMPANION_DOCK, 216, showStarters = true, roundedHeaderPill = true),
    VISUAL_INTERACTIVE("visual_interactive", "Interactive Visual", "Oversized touch-rotatable 3D orb with sleek emotion badge.", HomeArchetype.FLOATING_VOICE, 318, hideBottomBarOnHome = false, showWeather = false),
    SPLIT_SCREEN_AI("split_screen_ai", "Split-Screen AI", "Balanced upper orb viewport & lower live conversation starters.", HomeArchetype.COMMAND_SPLIT, 214, showStarters = true, showWeather = false),
    FLOATING_COMMAND("floating_command", "Floating Command", "Compact floating orb bar with instant prompt shortcuts.", HomeArchetype.ZEN_COMPACT, 148, showStarters = true, roundedHeaderPill = true),
    VOICE_FIRST_MINIMAL("voice_first_minimal", "Minimal Voice-First", "Distraction-free voice sphere, clean transcript cue & mute pill.", HomeArchetype.MINIMAL_FOCUS, 286, hideBottomBarOnHome = false, showWeather = false),
    AUTOMATION_HUB("automation_hub", "Automation Dashboard", "Live accessibility, notification, API & device action center.", HomeArchetype.PRO_DASHBOARD, 166, showDashboardMetrics = true, showStarters = true),
    ;

    companion object {
        fun fromId(id: String?): UiLayoutStyle =
            entries.firstOrNull { it.id == id } ?: COSMIC_STUDIO
    }
}

/** Casual & legible typography styles paired with Noto Sans Bengali. */
enum class FontStyleOption(val id: String, val label: String) {
    CASUAL_ROUNDED("casual_rounded", "Casual Rounded (Nunito)"),
    MODERN_SANS("modern_sans", "Modern Sans (Jakarta)"),
    SYSTEM_CLEAN("system_clean", "System Sans-Serif"),
    MONO_TECH("mono_tech", "Monospace Studio"),
    ;

    companion object {
        fun fromId(id: String?): FontStyleOption =
            entries.firstOrNull { it.id == id } ?: CASUAL_ROUNDED
    }
}

/** High-contrast selectable text/font colors across backgrounds. */
enum class FontColorOption(val id: String, val label: String, val hex: Long) {
    AUTO_CONTRAST("auto", "Auto High-Contrast", 0x00000000L),
    PURE_WHITE("white", "Pure White", 0xFFFFFFFFL),
    WARM_CREAM("cream", "Warm Ivory", 0xFFFFF7EDL),
    COOL_SILVER("silver", "Soft Silver", 0xFFE2E8F0L),
    ROSE_PINK("rose", "Rose Blush", 0xFFFECDD3L),
    CYAN_ICE("cyan", "Cyan Ice", 0xFFA5F3FCL),
    MINT_LEAF("mint", "Mint Fresh", 0xFFA7F3D0L),
    GOLDEN_AMBER("gold", "Warm Gold", 0xFFFDE68AL),
    INK_BLACK("black", "Deep Ink Black", 0xFF0A0A0AL),
    ;

    companion object {
        fun fromId(id: String?): FontColorOption =
            entries.firstOrNull { it.id == id } ?: AUTO_CONTRAST
    }
}

/** Human-like conversational style tuning. */
enum class ConversationStyle(val id: String, val label: String, val bnGuide: String, val promptHint: String) {
    NATURAL_EXPRESSIVE(
        "natural_expressive",
        "Human Expressive",
        "স্বাভাবিক মানুষের মতো আবেগপূর্ণ, মায়াময় ও বাস্তবসম্মত কথা বলার ধরন।",
        "Speak with genuine human warmth, subtle pauses, authentic emotional reactions, and natural everyday phrasing.",
    ),
    SWEET_PLAYFUL(
        "sweet_playful",
        "Sweet & Playful",
        "মিষ্টি, খুনসুটিপূর্ণ ও ভালোবাসাময় কথা বলার স্টাইল।",
        "Be affectionate, lightly playful, warm, and emotionally attentive like someone who truly cares.",
    ),
    CONCISE_DIRECT(
        "concise_direct",
        "Crisp & Direct",
        "অপ্রয়োজনীয় কথা ছাড়া দ্রুত, স্পষ্ট ও কাজের উত্তর।",
        "Reply briskly in 1-2 short natural sentences; prioritize immediate action and clarity.",
    ),
    CALM_THOUGHTFUL(
        "calm_thoughtful",
        "Calm & Deep Listener",
        "ধীর, শান্ত, সহানুভূতিশীল এবং মন দিয়ে শোনার ধরন।",
        "Be deeply calm, soothing, reassuring, and emotionally grounding.",
    ),
    ;

    companion object {
        fun fromId(id: String?): ConversationStyle =
            entries.firstOrNull { it.id == id } ?: NATURAL_EXPRESSIVE
    }
}

/** Compact short-reply control for fast voice/task execution. */
enum class CompactResponseMode(val id: String, val label: String, val promptHint: String) {
    OFF("off", "Off", "Respond with natural conversational warmth and normal detail."),
    LOW("low", "Low", "Keep ordinary answers slightly shorter without dropping warmth."),
    MEDIUM("medium", "Medium", "Answer concisely in 1-2 short sentences; skip filler explanations."),
    HIGH("high", "High", "ULTRA-COMPACT MODE: After completing any action reply in 2-5 words only (e.g., \"YouTube opened.\", \"File renamed.\", \"Weather checked.\"). No extra explanations."),
    ;

    companion object {
        fun fromId(id: String?): CompactResponseMode =
            entries.firstOrNull { it.id == id } ?: OFF
    }
}

/** Independent animation workload tier affecting orb rendering and transitions. */
enum class AnimationQuality(val id: String, val label: String, val bnGuide: String) {
    OFF("off", "Off", "সব অ্যানিমেশন বন্ধ (সর্বোচ্চ ব্যাটারি সাশ্রয়)।"),
    LOW("low", "Low", "কম পার্টিকেল ও হালকা অ্যানিমেশন (ব্যাটারি-বান্ধব)।"),
    MEDIUM("medium", "Medium", "ব্যালেন্সড অরব ও মসৃণ ট্রানজিশন।"),
    HIGH("high", "High", "সম্পূর্ণ ৩ডি পার্টিকেল, গ্লো ও সর্বোচ্চ ভিজ্যুয়াল কোয়ালিটি।"),
    ;

    companion object {
        fun fromId(id: String?): AnimationQuality =
            entries.firstOrNull { it.id == id } ?: HIGH
    }
}

/** 12 distinct visual UI Style systems modifying cards, borders, corners, glass, shadows, and buttons. */
enum class UiStylePreset(
    val id: String,
    val label: String,
    val bnGuide: String,
    val cardCornerDp: Int,
    val buttonCornerDp: Int,
    val borderWidthDp: Float,
    val glassAlphaDark: Float,
    val glassAlphaLight: Float,
    val glowAlpha: Float,
    val borderAccentTint: Float,
    val elevationDp: Int,
) {
    PREMIUM_GLASS("premium_glass", "Premium Glassmorphism", "আসল স্বচ্ছ গ্লাস কার্ড, হালকা বর্ডার ও গভীর ব্যাকড্রপ।", 20, 16, 1.0f, 0.78f, 0.86f, 0.20f, 0.12f, 4),
    FUTURISTIC_CYBER("futuristic_cyber", "Futuristic Cyber UI", "শার্প কোণা, উজ্জ্বল সায়ান-অ্যাক্সেন্ট ফ্রেম ও হাই-টেক বর্ডার।", 8, 6, 1.6f, 0.88f, 0.92f, 0.42f, 0.58f, 6),
    MINIMAL_PREMIUM("minimal_premium", "Minimal Premium UI", "সফট স্লিম বর্ডার, পরিষ্কার স্পেসিং ও শান্ত এলিগ্যান্ট কার্ড।", 16, 12, 0.6f, 0.94f, 0.98f, 0.04f, 0.05f, 1),
    LIQUID_GLASS("liquid_glass", "Liquid Glass UI", "তরল কাঁচের মতো অতিরিক্ত গোল কোণা ও স্মুথ ফ্লুয়িড শিমার।", 28, 24, 1.1f, 0.64f, 0.76f, 0.28f, 0.30f, 8),
    HOLOGRAPHIC("holographic", "Holographic Interface", "দ্বৈত রঙের হলোগ্রাফিক বর্ডার ও হালকা প্রিজম গ্লো।", 18, 20, 1.5f, 0.72f, 0.84f, 0.38f, 0.62f, 7),
    MODERN_MATERIAL("modern_material", "Modern Material UI", "ক্লিন ম্যাটেরিয়াল ৩ সারফেস ও ব্যালেন্সড শ্যাডো।", 22, 22, 0.8f, 0.92f, 0.96f, 0.10f, 0.16f, 5),
    FLOATING_CARD("floating_card", "Floating Card UI", "উঁচু ভাসমান কার্ড, নরম শ্যাডো ও প্রশস্ত বর্ডার হাইলাইট।", 24, 18, 1.0f, 0.86f, 0.94f, 0.24f, 0.20f, 12),
    NEON_DARK("neon_dark", "Neon Dark UI", "গাঢ় ব্ল্যাক সারফেস ও উজ্জ্বল নিয়ন গ্লোয়িং আউটলাইন।", 14, 12, 1.8f, 0.92f, 0.95f, 0.55f, 0.78f, 8),
    SOFT_LUXURY("soft_luxury", "Soft Luxury UI", "নরম পিল-স্টাইল বাটন ও মসৃণ প্রিমিয়াম বর্ডার ফিনিশ।", 26, 28, 0.9f, 0.84f, 0.92f, 0.16f, 0.26f, 6),
    AI_DASHBOARD("ai_dashboard", "Advanced AI Dashboard", "ড্যাশবোর্ড স্টাইল টাইট কোণা ও ট্যাকটিকাল ফ্রেম বর্ডার।", 10, 8, 1.2f, 0.90f, 0.94f, 0.18f, 0.42f, 4),
    CRYSTAL_INTERFACE("crystal_interface", "Crystal Interface", "ক্রিস্টাল স্বচ্ছতা, সূক্ষ্ম সাদা বর্ডার ও উজ্জ্বল প্রতিফলন।", 14, 14, 1.3f, 0.58f, 0.70f, 0.30f, 0.24f, 9),
    DYNAMIC_AURORA("dynamic_aurora", "Dynamic Aurora UI", "অরোরা গ্রেডিয়েন্ট বর্ডার ও উজ্জ্বল বায়বীয় সারফেস।", 22, 20, 1.4f, 0.74f, 0.82f, 0.36f, 0.52f, 7),
    ;

    companion object {
        fun fromId(id: String?): UiStylePreset =
            entries.firstOrNull { it.id == id } ?: PREMIUM_GLASS
    }
}

/** Selectable animated button interaction modes. */
enum class ButtonAnimStyle(val id: String, val label: String, val bnGuide: String) {
    SMOOTH_PRESS("smooth_press", "Smooth Press & Haptic", "বাটনে চাপ দিলে নরম স্কেল ও হালকা ভাইব্রেশন।"),
    NEON_PULSE("neon_pulse", "Neon Glow Pulse", "সক্রিয় বাটনে হালকা নিয়ন গ্লো ও স্পন্দন।"),
    GLASS_SHIMMER("glass_shimmer", "Glass Reflection", "বাটনের ওপর দিয়ে সূক্ষ্ম কাঁচের আলো প্রবাহিত হবে।"),
    SUBTLE_OFF("subtle_off", "Minimal / Off", "কোনো বাড়তি বাটন অ্যানিমেশন ছাড়া ফাস্ট রেসপন্স।"),
    ;

    companion object {
        fun fromId(id: String?): ButtonAnimStyle =
            entries.firstOrNull { it.id == id } ?: SMOOTH_PRESS
    }
}

/** 25 full-app UI & Theme Presets applied across every screen, card, navigation bar, and orb. */
enum class AppThemePreset(
    val id: String,
    val label: String,
    val isDark: Boolean,
    val primaryHex: Long,
    val secondaryHex: Long,
    val bgTopHex: Long,
    val bgBottomHex: Long,
    val cardHex: Long,
) {
    COSMIC_CRIMSON("cosmic_crimson", "Cosmic Crimson", true, 0xFFFF2E63, 0xFFA855F7, 0xFF070308, 0xFF190713, 0xFF160B17),
    MONOCHROME_BLACK("monochrome_black", "Midnight Black", true, 0xFFFFFFFF, 0xFF808080, 0xFF000000, 0xFF000000, 0xFF111111),
    MONOCHROME_WHITE("monochrome_white", "Premium White", false, 0xFF000000, 0xFF808080, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF5F5F5),
    CYBER_BLUE("cyber_blue", "Cyber Blue", true, 0xFF00D4FF, 0xFF2563EB, 0xFF040914, 0xFF0B1F3A, 0xFF0E1D34),
    RABBIT_NEBULA("rabbit_nebula", "Royal Purple", true, 0xFFA855F7, 0xFFEC4899, 0xFF060410, 0xFF16092B, 0xFF140D24),
    MIDNIGHT_CYBER("midnight_cyber", "Neon Galaxy", true, 0xFF22D3EE, 0xFF6366F1, 0xFF050A18, 0xFF0D1B38, 0xFF101F3E),
    OCEAN_DEEP("ocean_deep", "Ocean Deep", true, 0xFF0EA5E9, 0xFF14B8A6, 0xFF030D14, 0xFF072536, 0xFF0A202E),
    OBSIDIAN_GOLD("obsidian_gold", "Golden Luxury", true, 0xFFF59E0B, 0xFFFBBF24, 0xFF09090B, 0xFF1A150D, 0xFF16130E),
    SILVER_TITANIUM("silver_titanium", "Silver Titanium", true, 0xFFE2E8F0, 0xFF94A3B8, 0xFF0A0C10, 0xFF1B2028, 0xFF161A22),
    EMERALD_MATRIX("emerald_matrix", "Emerald Matrix", true, 0xFF10B981, 0xFF2DD4BF, 0xFF04100C, 0xFF0A241C, 0xFF0D201A),
    DEEP_FOREST("deep_forest", "Deep Forest", true, 0xFF22C55E, 0xFF84CC16, 0xFF040D07, 0xFF0C2214, 0xFF0E1E14),
    SAKURA_NIGHT("sakura_night", "Sakura Night", true, 0xFFF472B6, 0xFFC084FC, 0xFF120610, 0xFF240C1F, 0xFF1E0D1D),
    AURORA_BOREALIS("aurora_borealis", "Aurora Borealis", true, 0xFF34D399, 0xFF818CF8, 0xFF050E14, 0xFF0E1D2F, 0xFF101E2E),
    QUANTUM_NEON("quantum_neon", "Quantum Neon", true, 0xFF00F5D4, 0xFF7B2CBF, 0xFF05040F, 0xFF100E2B, 0xFF0F1028),
    ELECTRIC_VIOLET("electric_violet", "Electric Violet", true, 0xFF8B5CF6, 0xFFEC4899, 0xFF070412, 0xFF1B0C36, 0xFF170E2B),
    CYBERPUNK_NIGHT("cyberpunk_night", "Cyberpunk Night", true, 0xFFFF007F, 0xFF00F0FF, 0xFF09020D, 0xFF1F0626, 0xFF180820),
    SOLAR_ECLIPSE("solar_eclipse", "Sunset Glow", true, 0xFFFB7185, 0xFFF59E0B, 0xFF0D0707, 0xFF23110D, 0xFF1D100E),
    ROYAL_INDIGO("royal_indigo", "Royal Indigo", true, 0xFF818CF8, 0xFF38BDF8, 0xFF070817, 0xFF141736, 0xFF131632),
    ROSE_MAYA("rose_maya", "Crimson Energy", true, 0xFFFF477E, 0xFFFB7185, 0xFF11050A, 0xFF260916, 0xFF200A14),
    HOLO_FUTURE("holo_future", "Holographic Future", true, 0xFF38BDF8, 0xFFE879F9, 0xFF070814, 0xFF161333, 0xFF121229),
    ARCTIC_FROST("arctic_frost", "Arctic Ice", false, 0xFF0284C7, 0xFF6366F1, 0xFFF1F5F9, 0xFFE0E7FF, 0xFFFFFFFF),
    PEARL_MINIMAL("pearl_minimal", "Pearl Minimal", false, 0xFFDB2777, 0xFF9333EA, 0xFFFAF8FC, 0xFFF3E8FF, 0xFFFFFFFF),
    DARK_GLASS("dark_glass", "Dark Glass", true, 0xFF38BDF8, 0xFF94A3B8, 0xFF05070B, 0xFF10151F, 0xFF0F141E),
    ROSE_GOLD_GLASS("rose_gold_glass", "Rose Gold Glass", true, 0xFFE8A49C, 0xFFF3C6BE, 0xFF120A0C, 0xFF28161A, 0xFF211216),
    BLUE_DIAMOND("blue_diamond", "Blue Diamond", true, 0xFF00E5FF, 0xFF3B82F6, 0xFF030A16, 0xFF0A2442, 0xFF0B1C34),
    ;

    companion object {
        fun fromId(id: String?): AppThemePreset =
            entries.firstOrNull { it.id == id } ?: COSMIC_CRIMSON
    }
}

/** 25 distinct animated & hand-rotatable 3D ORB ball visual designs reacting to voice and emotion. */
enum class OrbDesign(
    val id: String,
    val label: String,
    val primaryHex: Long,
    val secondaryHex: Long,
) {
    COSMIC_SPHERE("cosmic_sphere", "Classic Rabbit Orb", 0xFFFF2E63, 0xFFA855F7),
    MONOCHROME_SPHERE("monochrome_sphere", "Monochrome 700-Dot", 0xFFFFFFFF, 0xFF808080),
    CYBER_PULSE("cyber_pulse", "Cyber Pulse", 0xFF22D3EE, 0xFF3B82F6),
    SOLAR_FLARE("solar_flare", "Solar Flare", 0xFFF59E0B, 0xFFEF4444),
    NEURAL_MATRIX("neural_matrix", "Neural Matrix", 0xFF10B981, 0xFF22D3EE),
    AURORA_VEIL("aurora_veil", "Aurora Wave", 0xFF34D399, 0xFFA855F7),
    GALAXY_VORTEX("galaxy_vortex", "Galaxy Core", 0xFFC084FC, 0xFFEC4899),
    CRIMSON_HEART("crimson_heart", "Digital Pulse", 0xFFFF1E56, 0xFFFF8FAB),
    QUANTUM_CUBE("quantum_cube", "Quantum Lattice", 0xFF60A5FA, 0xFF38BDF8),
    CRYSTAL_PRISM("crystal_prism", "Diamond Prism", 0xFFE0F2FE, 0xFF7DD3FC),
    STARDUST_HALO("stardust_halo", "Floating Particle", 0xFFFDE047, 0xFFA855F7),
    PLASMA_WAVE("plasma_wave", "Cosmic Plasma", 0xFFF43F5E, 0xFF8B5CF6),
    OCEAN_TIDE("ocean_tide", "Liquid Crystal", 0xFF06B6D4, 0xFF2DD4BF),
    SAKURA_ORBIT("sakura_orbit", "Electric Aura", 0xFFF472B6, 0xFFFBCFE8),
    OBSIDIAN_ECLIPSE("obsidian_eclipse", "Obsidian Eclipse", 0xFFF97316, 0xFF475569),
    ELECTRIC_ARC("electric_arc", "Magnetic Energy", 0xFF38BDF8, 0xFFE879F9),
    EMERALD_GUARDIAN("emerald_guardian", "Cybernetic Core", 0xFF059669, 0xFF6EE7B7),
    SUNSET_EMBER("sunset_ember", "Futuristic Reactor", 0xFFFB7185, 0xFFFBBF24),
    MONOCHROME_ZEN("monochrome_zen", "Liquid Metal", 0xFFF8FAFC, 0xFF94A3B8),
    HOLOGRAM_GRID("hologram_grid", "Holographic AI", 0xFF2DD4BF, 0xFF818CF8),
    ROSE_QUARTZ("rose_quartz", "Premium Glass", 0xFFFB7185, 0xFFF9A8D4),
    HYPER_NOVA("hyper_nova", "Rainbow Spectrum", 0xFFFF5F6D, 0xFFFFC371),
    VELVET_RING("velvet_ring", "Infinity Ring", 0xFFA855F7, 0xFF22D3EE),
    BLACK_HOLE_ORB("black_hole_orb", "Black Hole Orb", 0xFFF97316, 0xFF7C3AED),
    DYNAMIC_AI_WAVE("dynamic_ai_wave", "Dynamic AI Wave", 0xFF00D9FF, 0xFF00FF9C),
    ;

    companion object {
        fun fromId(id: String?): OrbDesign =
            entries.firstOrNull { it.id == id } ?: COSMIC_SPHERE
    }
}

/** Snapshot used to detect unsaved settings edits and revert cleanly on 'X' / Discard. */
data class SettingsSnapshot(
    val aiName: String,
    val userNickname: String,
    val personalityMode: PersonalityMode,
    val emotionMode: Emotion,
    val adaptiveEmotion: Boolean,
    val voiceSelectionMode: VoiceSelectionMode,
    val voiceOption: VoiceOption,
    val geminiVoice: String,
    val systemTtsVoiceName: String,
    val voiceSpeed: Float,
    val voicePitch: Float,
    val replyLanguage: String,
    val homeCity: String,
    val appThemePreset: AppThemePreset,
    val orbDesign: OrbDesign,
    val animationsEnabled: Boolean,
    val waveformEnabled: Boolean,
    val glassmorphismEnabled: Boolean,
    val lowEndPerformanceMode: Boolean,
    val infiniteMemoryMode: Boolean,
    val postTaskSilentMode: Boolean,
    val conversationalInterrupt: Boolean,
    val oneTimeInstallPermission: Boolean,
    val persistentMasterPermission: Boolean,
    val allowAutoSendMessages: Boolean,
    val centerUpwardScroll: Boolean,
    val continuousListening: Boolean,
    val backgroundServiceEnabled: Boolean,
    val floatingMascotEnabled: Boolean,
    val voiceBiometricsEnabled: Boolean,
    val productivityTrackingEnabled: Boolean,
    val allowAngerSelfClose: Boolean,
    val cloudBackupEnabled: Boolean,
    val uiLayoutStyle: UiLayoutStyle,
    val fontStyleOption: FontStyleOption,
    val fontColorOption: FontColorOption,
    val conversationStyle: ConversationStyle,
    val compactResponseMode: CompactResponseMode,
    val animationQuality: AnimationQuality,
    val backgroundWakeWordEnabled: Boolean,
    val uiStylePreset: UiStylePreset,
    val buttonAnimStyle: ButtonAnimStyle,
    val customFontHex: String,
    val fontScaleFactor: Float,
    val glassStrength: Float,
    val reducedMotion: Boolean,
    val orbSizeScale: Float,
    val orbAnimSpeed: Float,
    val orbGlowIntensity: Float,
    val orbParticleDensity: Float,
    val orbCustomHex: String,
    val devicePerformanceProfile: DevicePerformanceProfile,
    val colorHarmonyEnabled: Boolean,
    val colorHarmonyModeId: String,
    val colorHarmonyBaseHex: String,
)

/** Plain preferences (no API secrets). Persists RIN AI configuration cleanly. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE).also { LiveModels.attach(context) }

    var model: String
        get() = prefs.getString("model", null)?.takeIf { it != DEFAULT_MODEL } ?: LiveModels.current()
        set(value) = prefs.edit().putString("model", value).apply()

    var voice: String
        get() = prefs.getString("voice", DEFAULT_FEMALE_GEMINI_VOICE) ?: DEFAULT_FEMALE_GEMINI_VOICE
        set(value) = prefs.edit().putString("voice", value).apply()

    var voiceSelectionMode: VoiceSelectionMode
        get() = VoiceSelectionMode.fromId(prefs.getString("voice_selection_mode", VoiceSelectionMode.DEFAULT_MODEL_DRIVEN.id))
        set(value) = prefs.edit().putString("voice_selection_mode", value.id).apply()

    var voiceOption: VoiceOption
        get() = VoiceOption.fromId(prefs.getString("voice_option", VoiceOption.GEMINI_FEMALE.id))
        set(value) = prefs.edit().putString("voice_option", value.id).apply()

    var systemTtsVoiceName: String
        get() = prefs.getString("system_tts_voice", "") ?: ""
        set(value) = prefs.edit().putString("system_tts_voice", value).apply()

    var voiceSpeed: Float
        get() = prefs.getFloat("voice_speed", 0.98f).coerceIn(0.6f, 1.5f)
        set(value) = prefs.edit().putFloat("voice_speed", value.coerceIn(0.6f, 1.5f)).apply()

    var voicePitch: Float
        get() = prefs.getFloat("voice_pitch", 1.06f).coerceIn(0.7f, 1.4f)
        set(value) = prefs.edit().putFloat("voice_pitch", value.coerceIn(0.7f, 1.4f)).apply()

    var replyLanguage: String
        get() = Languages.normalize(prefs.getString("reply_language", "bn"))
        set(value) = prefs.edit().putString("reply_language", Languages.normalize(value)).apply()

    var personalityMode: PersonalityMode
        get() = PersonalityMode.fromName(prefs.getString("personality_mode", PersonalityMode.GIRLFRIEND_MODE.name))
        set(value) = prefs.edit().putString("personality_mode", value.name).apply()

    var emotionMode: Emotion
        get() = Emotion.fromName(prefs.getString("emotion_mode", Emotion.CARING.name))
        set(value) = prefs.edit().putString("emotion_mode", value.name).apply()

    var adaptiveEmotion: Boolean
        get() = prefs.getBoolean("adaptive_emotion", true)
        set(value) = prefs.edit().putBoolean("adaptive_emotion", value).apply()

    var aiName: String
        get() = prefs.getString("ai_name", Branding.ASSISTANT_NAME)?.takeIf { it.isNotBlank() } ?: Branding.ASSISTANT_NAME
        set(value) = prefs.edit().putString("ai_name", value.trim().ifBlank { Branding.ASSISTANT_NAME }).apply()

    var userNickname: String
        get() = prefs.getString("user_nickname", "") ?: ""
        set(value) = prefs.edit().putString("user_nickname", value.trim().take(24)).apply()

    var aiProviderId: String
        get() = prefs.getString("ai_provider", "gemini") ?: "gemini"
        set(value) = prefs.edit().putString("ai_provider", value).apply()

    var aiChatModel: String
        get() = prefs.getString("ai_chat_model", "") ?: ""
        set(value) = prefs.edit().putString("ai_chat_model", value).apply()

    var geminiLiveMode: Boolean
        get() = prefs.getBoolean("gemini_live_mode", true)
        set(value) = prefs.edit().putBoolean("gemini_live_mode", value).apply()

    var customApiBaseUrl: String
        get() = prefs.getString("custom_api_base_url", DEFAULT_CUSTOM_API_URL) ?: DEFAULT_CUSTOM_API_URL
        set(value) = prefs.edit().putString("custom_api_base_url", value.trim().ifBlank { DEFAULT_CUSTOM_API_URL }).apply()

    var customApiModel: String
        get() = prefs.getString("custom_api_model", DEFAULT_CUSTOM_API_MODEL) ?: DEFAULT_CUSTOM_API_MODEL
        set(value) = prefs.edit().putString("custom_api_model", value.trim().ifBlank { DEFAULT_CUSTOM_API_MODEL }).apply()

    var customApiName: String
        get() = prefs.getString("custom_api_name", "Custom AI API") ?: "Custom AI API"
        set(value) = prefs.edit().putString("custom_api_name", value.trim().ifBlank { "Custom AI API" }).apply()

    var customApiAutoModel: Boolean
        get() = prefs.getBoolean("custom_api_auto_model", true)
        set(value) = prefs.edit().putBoolean("custom_api_auto_model", value).apply()

    /** Coding agent preferred model override (OpenAI/Claude/Custom/Gemini Pro). */
    var codingAgentModel: String
        get() = prefs.getString("coding_agent_model", DEFAULT_CODING_MODEL) ?: DEFAULT_CODING_MODEL
        set(value) = prefs.edit().putString("coding_agent_model", value.trim().ifBlank { DEFAULT_CODING_MODEL }).apply()

    // --- Requested Core & Upgrade Switches (M1 - M8 & Final Revisions) ---

    /** M8: Infinite / Maximum memory capacity & strict directive priority. */
    var infiniteMemoryMode: Boolean
        get() = prefs.getBoolean("infinite_memory_mode", true)
        set(value) = prefs.edit().putBoolean("infinite_memory_mode", value).apply()

    /** Stays silent (does not speak aloud) after completing device/assistant tasks. */
    var postTaskSilentMode: Boolean
        get() = prefs.getBoolean("post_task_silent_mode", false)
        set(value) = prefs.edit().putBoolean("post_task_silent_mode", value).apply()

    /** M1: Conversational interrupt + "Hey Rin" / "Rin stop" wake-word control. */
    var conversationalInterrupt: Boolean
        get() = prefs.getBoolean("conversational_interrupt", true)
        set(value) = prefs.edit().putBoolean("conversational_interrupt", value).apply()

    var wakeGateActive: Boolean
        get() = prefs.getBoolean("wake_gate_active", true)
        set(value) = prefs.edit().putBoolean("wake_gate_active", value).apply()

    /** M2: One-time app install authorization (manual toggle in Settings). */
    var oneTimeInstallPermission: Boolean
        get() = prefs.getBoolean("one_time_install_permission", false)
        set(value) = prefs.edit().putBoolean("one_time_install_permission", value).apply()

    /** Persistent master authorization across app sessions (manual toggle in Settings). */
    var persistentMasterPermission: Boolean
        get() = prefs.getBoolean("persistent_master_permission", false)
        set(value) = prefs.edit().putBoolean("persistent_master_permission", value).apply()

    /** Physics-based bouncing 3D floating mascot with radial quick menu (manual toggle in Settings). */
    var floatingMascotEnabled: Boolean
        get() = prefs.getBoolean("floating_mascot_enabled", false)
        set(value) = prefs.edit().putBoolean("floating_mascot_enabled", value).apply()

    /** Voice biometric verification (manual toggle in Settings). */
    var voiceBiometricsEnabled: Boolean
        get() = prefs.getBoolean("voice_biometrics_enabled", false)
        set(value) = prefs.edit().putBoolean("voice_biometrics_enabled", value).apply()

    var productivityTrackingEnabled: Boolean
        get() = prefs.getBoolean("productivity_tracking_enabled", true)
        set(value) = prefs.edit().putBoolean("productivity_tracking_enabled", value).apply()

    var lowEndPerformanceMode: Boolean
        get() = prefs.getBoolean("low_end_performance_mode", false)
        set(value) = prefs.edit().putBoolean("low_end_performance_mode", value).apply()

    /** Allow Rin to close session if user mistreats/angers AI (manual toggle in Settings). */
    var allowAngerSelfClose: Boolean
        get() = prefs.getBoolean("allow_anger_self_close", false)
        set(value) = prefs.edit().putBoolean("allow_anger_self_close", value).apply()

    var cloudBackupEnabled: Boolean
        get() = prefs.getBoolean("cloud_backup_enabled", false)
        set(value) = prefs.edit().putBoolean("cloud_backup_enabled", value).apply()

    var continuousListening: Boolean
        get() = prefs.getBoolean("continuous_listening", true)
        set(value) = prefs.edit().putBoolean("continuous_listening", value).apply()

    var allowAutoSendMessages: Boolean
        get() = prefs.getBoolean("allow_auto_send_messages", false)
        set(value) = prefs.edit().putBoolean("allow_auto_send_messages", value).apply()

    var centerUpwardScroll: Boolean
        get() = prefs.getBoolean("center_upward_scroll", true)
        set(value) = prefs.edit().putBoolean("center_upward_scroll", value).apply()

    /** M3/M4: 14 App Theme Presets, 23 3D ORB Designs, UI Layout Styles, Casual Fonts & Font Colors. */
    var appThemePreset: AppThemePreset
        get() = AppThemePreset.fromId(prefs.getString("app_theme_preset", AppThemePreset.COSMIC_CRIMSON.id))
        set(value) = prefs.edit().putString("app_theme_preset", value.id).apply()

    var orbDesign: OrbDesign
        get() = OrbDesign.fromId(prefs.getString("orb_design", OrbDesign.COSMIC_SPHERE.id))
        set(value) = prefs.edit().putString("orb_design", value.id).apply()

    var uiLayoutStyle: UiLayoutStyle
        get() = UiLayoutStyle.fromId(prefs.getString("ui_layout_style", UiLayoutStyle.COSMIC_STUDIO.id))
        set(value) = prefs.edit().putString("ui_layout_style", value.id).apply()

    var fontStyleOption: FontStyleOption
        get() = FontStyleOption.fromId(prefs.getString("font_style_option", FontStyleOption.CASUAL_ROUNDED.id))
        set(value) = prefs.edit().putString("font_style_option", value.id).apply()

    var fontColorOption: FontColorOption
        get() = FontColorOption.fromId(prefs.getString("font_color_option", FontColorOption.AUTO_CONTRAST.id))
        set(value) = prefs.edit().putString("font_color_option", value.id).apply()

    var conversationStyle: ConversationStyle
        get() = ConversationStyle.fromId(prefs.getString("conversation_style", ConversationStyle.NATURAL_EXPRESSIVE.id))
        set(value) = prefs.edit().putString("conversation_style", value.id).apply()

    var compactResponseMode: CompactResponseMode
        get() = CompactResponseMode.fromId(prefs.getString("compact_response_mode", CompactResponseMode.OFF.id))
        set(value) = prefs.edit().putString("compact_response_mode", value.id).apply()

    var animationQuality: AnimationQuality
        get() = AnimationQuality.fromId(prefs.getString("animation_quality", AnimationQuality.HIGH.id))
        set(value) {
            prefs.edit().putString("animation_quality", value.id).apply()
            animationsEnabled = value != AnimationQuality.OFF
            lowEndPerformanceMode = value == AnimationQuality.LOW
        }

    var backgroundWakeWordEnabled: Boolean
        get() = prefs.getBoolean("background_wake_word_enabled", false)
        set(value) = prefs.edit().putBoolean("background_wake_word_enabled", value).apply()

    // --- Studio Customization (UI Style, Button Anim, Custom HEX, Glass, Orb Fine-Tuning) ---
    var uiStylePreset: UiStylePreset
        get() = UiStylePreset.fromId(prefs.getString("ui_style_preset", UiStylePreset.PREMIUM_GLASS.id))
        set(value) = prefs.edit().putString("ui_style_preset", value.id).apply()

    var buttonAnimStyle: ButtonAnimStyle
        get() = ButtonAnimStyle.fromId(prefs.getString("button_anim_style", ButtonAnimStyle.SMOOTH_PRESS.id))
        set(value) = prefs.edit().putString("button_anim_style", value.id).apply()

    var customFontHex: String
        get() = prefs.getString("custom_font_hex", "") ?: ""
        set(value) = prefs.edit().putString("custom_font_hex", normalizeHexOrEmpty(value)).apply()

    var fontScaleFactor: Float
        get() = prefs.getFloat("font_scale_factor", 1.0f).coerceIn(0.88f, 1.20f)
        set(value) = prefs.edit().putFloat("font_scale_factor", value.coerceIn(0.88f, 1.20f)).apply()

    var glassStrength: Float
        get() = prefs.getFloat("glass_strength", 0.78f).coerceIn(0f, 1f)
        set(value) = prefs.edit().putFloat("glass_strength", value.coerceIn(0f, 1f)).apply()

    var reducedMotion: Boolean
        get() = prefs.getBoolean("reduced_motion", false)
        set(value) = prefs.edit().putBoolean("reduced_motion", value).apply()

    var orbSizeScale: Float
        get() = prefs.getFloat("orb_size_scale", 1.0f).coerceIn(0.72f, 1.28f)
        set(value) = prefs.edit().putFloat("orb_size_scale", value.coerceIn(0.72f, 1.28f)).apply()

    var orbAnimSpeed: Float
        get() = prefs.getFloat("orb_anim_speed", 1.0f).coerceIn(0.4f, 2.0f)
        set(value) = prefs.edit().putFloat("orb_anim_speed", value.coerceIn(0.4f, 2.0f)).apply()

    var orbGlowIntensity: Float
        get() = prefs.getFloat("orb_glow_intensity", 1.0f).coerceIn(0f, 1.5f)
        set(value) = prefs.edit().putFloat("orb_glow_intensity", value.coerceIn(0f, 1.5f)).apply()

    var orbParticleDensity: Float
        get() = prefs.getFloat("orb_particle_density", 1.0f).coerceIn(0.35f, 1.5f)
        set(value) = prefs.edit().putFloat("orb_particle_density", value.coerceIn(0.35f, 1.5f)).apply()

    var orbCustomHex: String
        get() = prefs.getString("orb_custom_hex", "") ?: ""
        set(value) = prefs.edit().putString("orb_custom_hex", normalizeHexOrEmpty(value)).apply()

    // --- Device Performance Profile (Phase 18) & Auto Color Harmony (Phase 14) ---
    var devicePerformanceProfile: DevicePerformanceProfile
        get() = DevicePerformanceProfile.fromId(prefs.getString("device_performance_profile", DevicePerformanceProfile.AUTO.id))
        set(value) {
            prefs.edit().putString("device_performance_profile", value.id).apply()
            if (value != DevicePerformanceProfile.AUTO) {
                animationQuality = value.animQuality
                lowEndPerformanceMode = value.lowEndSmooth
                glassmorphismEnabled = value.allowGlass
            }
        }

    var colorHarmonyEnabled: Boolean
        get() = prefs.getBoolean("color_harmony_enabled", false)
        set(value) = prefs.edit().putBoolean("color_harmony_enabled", value).apply()

    var colorHarmonyModeId: String
        get() = prefs.getString("color_harmony_mode_id", "auto") ?: "auto"
        set(value) = prefs.edit().putString("color_harmony_mode_id", value.ifBlank { "auto" }).apply()

    var colorHarmonyBaseHex: String
        get() = prefs.getString("color_harmony_base_hex", "#8B5CF6")?.let { normalizeHexOrEmpty(it).ifEmpty { "#8B5CF6" } } ?: "#8B5CF6"
        set(value) = prefs.edit().putString("color_harmony_base_hex", normalizeHexOrEmpty(value).ifEmpty { "#8B5CF6" }).apply()

    var themePreference: ThemePreference
        get() = ThemePreference.fromId(prefs.getString("theme_preference", ThemePreference.DARK.id))
        set(value) = prefs.edit().putString("theme_preference", value.id).apply()

    var accentColor: AccentColorOption
        get() = AccentColorOption.fromId(prefs.getString("accent_color", AccentColorOption.CRIMSON.id))
        set(value) = prefs.edit().putString("accent_color", value.id).apply()

    var animationsEnabled: Boolean
        get() = prefs.getBoolean("animations_enabled", true)
        set(value) = prefs.edit().putBoolean("animations_enabled", value).apply()

    var waveformEnabled: Boolean
        get() = prefs.getBoolean("waveform_enabled", true)
        set(value) = prefs.edit().putBoolean("waveform_enabled", value).apply()

    var glassmorphismEnabled: Boolean
        get() = prefs.getBoolean("glassmorphism_enabled", true)
        set(value) = prefs.edit().putBoolean("glassmorphism_enabled", value).apply()

    var backgroundServiceEnabled: Boolean
        get() = prefs.getBoolean("background_service_enabled", true)
        set(value) = prefs.edit().putBoolean("background_service_enabled", value).apply()

    var halfDuplex: Boolean
        get() = prefs.getBoolean("half_duplex", true)
        set(value) = prefs.edit().putBoolean("half_duplex", value).apply()

    var analyticsConsent: Boolean?
        get() = if (prefs.contains("analytics_consent")) prefs.getBoolean("analytics_consent", false) else null
        set(value) = prefs.edit().apply { if (value == null) remove("analytics_consent") else putBoolean("analytics_consent", value) }.apply()

    val localCommands: Boolean get() = true

    var networkSpeech: Boolean
        get() = prefs.getBoolean("network_speech", false)
        set(value) = prefs.edit().putBoolean("network_speech", value).apply()

    var listenOnOpen: Boolean
        get() = prefs.getBoolean("listen_on_open", false)
        set(value) = prefs.edit().putBoolean("listen_on_open", value).apply()

    var briefingOn: Boolean
        get() = prefs.getBoolean("briefing_on", false)
        set(value) = prefs.edit().putBoolean("briefing_on", value).apply()

    var briefingApps: Set<String>
        get() = prefs.getStringSet("briefing_apps", emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet("briefing_apps", value).apply()

    var briefingPriority: Set<String>
        get() = prefs.getStringSet("briefing_priority", emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet("briefing_priority", value).apply()

    val routinesLearning: Boolean get() = false
    val routinesOn: Boolean get() = false

    var listenSeconds: Int
        get() = prefs.getInt("listen_seconds", if (continuousListening) 0 else app.shilex.android.local.ListenWindow.DEFAULT_SECONDS)
        set(value) = prefs.edit().putInt("listen_seconds", value).apply()

    var lockScreenUse: Boolean
        get() = prefs.getBoolean("lock_screen_use", true)
        set(value) = prefs.edit().putBoolean("lock_screen_use", value).apply()

    val learning: Boolean get() = false

    var onboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(value) = prefs.edit().putBoolean("onboarded", value).apply()

    var listeningSign: String
        get() = SIGN_OFF
        set(_) = Unit

    var homeCity: String
        get() = prefs.getString("home_city", DEFAULT_HOME_CITY)?.takeIf { it.isNotBlank() } ?: DEFAULT_HOME_CITY
        set(value) = prefs.edit().putString("home_city", value.trim().ifBlank { DEFAULT_HOME_CITY }).apply()

    fun snapshot(): SettingsSnapshot = SettingsSnapshot(
        aiName = aiName,
        userNickname = userNickname,
        personalityMode = personalityMode,
        emotionMode = emotionMode,
        adaptiveEmotion = adaptiveEmotion,
        voiceSelectionMode = voiceSelectionMode,
        voiceOption = voiceOption,
        geminiVoice = voice,
        systemTtsVoiceName = systemTtsVoiceName,
        voiceSpeed = voiceSpeed,
        voicePitch = voicePitch,
        replyLanguage = replyLanguage,
        homeCity = homeCity,
        appThemePreset = appThemePreset,
        orbDesign = orbDesign,
        animationsEnabled = animationsEnabled,
        waveformEnabled = waveformEnabled,
        glassmorphismEnabled = glassmorphismEnabled,
        lowEndPerformanceMode = lowEndPerformanceMode,
        infiniteMemoryMode = infiniteMemoryMode,
        postTaskSilentMode = postTaskSilentMode,
        conversationalInterrupt = conversationalInterrupt,
        oneTimeInstallPermission = oneTimeInstallPermission,
        persistentMasterPermission = persistentMasterPermission,
        allowAutoSendMessages = allowAutoSendMessages,
        centerUpwardScroll = centerUpwardScroll,
        continuousListening = continuousListening,
        backgroundServiceEnabled = backgroundServiceEnabled,
        floatingMascotEnabled = floatingMascotEnabled,
        voiceBiometricsEnabled = voiceBiometricsEnabled,
        productivityTrackingEnabled = productivityTrackingEnabled,
        allowAngerSelfClose = allowAngerSelfClose,
        cloudBackupEnabled = cloudBackupEnabled,
        uiLayoutStyle = uiLayoutStyle,
        fontStyleOption = fontStyleOption,
        fontColorOption = fontColorOption,
        conversationStyle = conversationStyle,
        compactResponseMode = compactResponseMode,
        animationQuality = animationQuality,
        backgroundWakeWordEnabled = backgroundWakeWordEnabled,
        uiStylePreset = uiStylePreset,
        buttonAnimStyle = buttonAnimStyle,
        customFontHex = customFontHex,
        fontScaleFactor = fontScaleFactor,
        glassStrength = glassStrength,
        reducedMotion = reducedMotion,
        orbSizeScale = orbSizeScale,
        orbAnimSpeed = orbAnimSpeed,
        orbGlowIntensity = orbGlowIntensity,
        orbParticleDensity = orbParticleDensity,
        orbCustomHex = orbCustomHex,
        devicePerformanceProfile = devicePerformanceProfile,
        colorHarmonyEnabled = colorHarmonyEnabled,
        colorHarmonyModeId = colorHarmonyModeId,
        colorHarmonyBaseHex = colorHarmonyBaseHex,
    )

    fun restore(snap: SettingsSnapshot) {
        aiName = snap.aiName
        userNickname = snap.userNickname
        personalityMode = snap.personalityMode
        emotionMode = snap.emotionMode
        adaptiveEmotion = snap.adaptiveEmotion
        voiceSelectionMode = snap.voiceSelectionMode
        voiceOption = snap.voiceOption
        voice = snap.geminiVoice
        systemTtsVoiceName = snap.systemTtsVoiceName
        voiceSpeed = snap.voiceSpeed
        voicePitch = snap.voicePitch
        replyLanguage = snap.replyLanguage
        homeCity = snap.homeCity
        appThemePreset = snap.appThemePreset
        orbDesign = snap.orbDesign
        animationsEnabled = snap.animationsEnabled
        waveformEnabled = snap.waveformEnabled
        glassmorphismEnabled = snap.glassmorphismEnabled
        lowEndPerformanceMode = snap.lowEndPerformanceMode
        infiniteMemoryMode = snap.infiniteMemoryMode
        postTaskSilentMode = snap.postTaskSilentMode
        conversationalInterrupt = snap.conversationalInterrupt
        oneTimeInstallPermission = snap.oneTimeInstallPermission
        persistentMasterPermission = snap.persistentMasterPermission
        allowAutoSendMessages = snap.allowAutoSendMessages
        centerUpwardScroll = snap.centerUpwardScroll
        continuousListening = snap.continuousListening
        backgroundServiceEnabled = snap.backgroundServiceEnabled
        floatingMascotEnabled = snap.floatingMascotEnabled
        voiceBiometricsEnabled = snap.voiceBiometricsEnabled
        productivityTrackingEnabled = snap.productivityTrackingEnabled
        allowAngerSelfClose = snap.allowAngerSelfClose
        cloudBackupEnabled = snap.cloudBackupEnabled
        uiLayoutStyle = snap.uiLayoutStyle
        fontStyleOption = snap.fontStyleOption
        fontColorOption = snap.fontColorOption
        conversationStyle = snap.conversationStyle
        compactResponseMode = snap.compactResponseMode
        animationQuality = snap.animationQuality
        backgroundWakeWordEnabled = snap.backgroundWakeWordEnabled
        uiStylePreset = snap.uiStylePreset
        buttonAnimStyle = snap.buttonAnimStyle
        customFontHex = snap.customFontHex
        fontScaleFactor = snap.fontScaleFactor
        glassStrength = snap.glassStrength
        reducedMotion = snap.reducedMotion
        orbSizeScale = snap.orbSizeScale
        orbAnimSpeed = snap.orbAnimSpeed
        orbGlowIntensity = snap.orbGlowIntensity
        orbParticleDensity = snap.orbParticleDensity
        orbCustomHex = snap.orbCustomHex
        devicePerformanceProfile = snap.devicePerformanceProfile
        colorHarmonyEnabled = snap.colorHarmonyEnabled
        colorHarmonyModeId = snap.colorHarmonyModeId
        colorHarmonyBaseHex = snap.colorHarmonyBaseHex
    }

    /** Exports only visual customization presets as JSON (zero API keys or secrets). */
    fun exportCustomizationPresetJson(): String = org.json.JSONObject()
        .put("version", 1)
        .put("app", Branding.APP_NAME)
        .put("theme", appThemePreset.id)
        .put("ui_layout", uiLayoutStyle.id)
        .put("ui_style", uiStylePreset.id)
        .put("button_anim", buttonAnimStyle.id)
        .put("font_style", fontStyleOption.id)
        .put("font_color", fontColorOption.id)
        .put("custom_font_hex", customFontHex)
        .put("font_scale", fontScaleFactor.toDouble())
        .put("glass_enabled", glassmorphismEnabled)
        .put("glass_strength", glassStrength.toDouble())
        .put("anim_quality", animationQuality.id)
        .put("reduced_motion", reducedMotion)
        .put("orb_design", orbDesign.id)
        .put("orb_size", orbSizeScale.toDouble())
        .put("orb_speed", orbAnimSpeed.toDouble())
        .put("orb_glow", orbGlowIntensity.toDouble())
        .put("orb_density", orbParticleDensity.toDouble())
        .put("orb_custom_hex", orbCustomHex)
        .put("perf_profile", devicePerformanceProfile.id)
        .put("harmony_enabled", colorHarmonyEnabled)
        .put("harmony_mode", colorHarmonyModeId)
        .put("harmony_base_hex", colorHarmonyBaseHex)
        .toString(2)

    /** Restores a visual customization preset exported via [exportCustomizationPresetJson]. */
    fun importCustomizationPresetJson(raw: String): Boolean = runCatching {
        val j = org.json.JSONObject(raw)
        if (j.has("theme")) appThemePreset = AppThemePreset.fromId(j.optString("theme"))
        if (j.has("ui_layout")) uiLayoutStyle = UiLayoutStyle.fromId(j.optString("ui_layout"))
        if (j.has("ui_style")) uiStylePreset = UiStylePreset.fromId(j.optString("ui_style"))
        if (j.has("button_anim")) buttonAnimStyle = ButtonAnimStyle.fromId(j.optString("button_anim"))
        if (j.has("font_style")) fontStyleOption = FontStyleOption.fromId(j.optString("font_style"))
        if (j.has("font_color")) fontColorOption = FontColorOption.fromId(j.optString("font_color"))
        if (j.has("custom_font_hex")) customFontHex = j.optString("custom_font_hex")
        if (j.has("font_scale")) fontScaleFactor = j.optDouble("font_scale", 1.0).toFloat()
        if (j.has("glass_enabled")) glassmorphismEnabled = j.optBoolean("glass_enabled", true)
        if (j.has("glass_strength")) glassStrength = j.optDouble("glass_strength", 0.78).toFloat()
        if (j.has("anim_quality")) animationQuality = AnimationQuality.fromId(j.optString("anim_quality"))
        if (j.has("reduced_motion")) reducedMotion = j.optBoolean("reduced_motion", false)
        if (j.has("orb_design")) orbDesign = OrbDesign.fromId(j.optString("orb_design"))
        if (j.has("orb_size")) orbSizeScale = j.optDouble("orb_size", 1.0).toFloat()
        if (j.has("orb_speed")) orbAnimSpeed = j.optDouble("orb_speed", 1.0).toFloat()
        if (j.has("orb_glow")) orbGlowIntensity = j.optDouble("orb_glow", 1.0).toFloat()
        if (j.has("orb_density")) orbParticleDensity = j.optDouble("orb_density", 1.0).toFloat()
        if (j.has("orb_custom_hex")) orbCustomHex = j.optString("orb_custom_hex")
        if (j.has("perf_profile")) devicePerformanceProfile = DevicePerformanceProfile.fromId(j.optString("perf_profile"))
        if (j.has("harmony_enabled")) colorHarmonyEnabled = j.optBoolean("harmony_enabled", false)
        if (j.has("harmony_mode")) colorHarmonyModeId = j.optString("harmony_mode", "auto")
        if (j.has("harmony_base_hex")) colorHarmonyBaseHex = j.optString("harmony_base_hex", "#8B5CF6")
        true
    }.getOrDefault(false)

    fun resetStudioToDefault() {
        appThemePreset = AppThemePreset.COSMIC_CRIMSON
        uiLayoutStyle = UiLayoutStyle.COSMIC_STUDIO
        uiStylePreset = UiStylePreset.PREMIUM_GLASS
        buttonAnimStyle = ButtonAnimStyle.SMOOTH_PRESS
        fontStyleOption = FontStyleOption.CASUAL_ROUNDED
        fontColorOption = FontColorOption.AUTO_CONTRAST
        customFontHex = ""
        fontScaleFactor = 1.0f
        glassmorphismEnabled = true
        glassStrength = 0.78f
        animationQuality = AnimationQuality.HIGH
        reducedMotion = false
        orbDesign = OrbDesign.COSMIC_SPHERE
        orbSizeScale = 1.0f
        orbAnimSpeed = 1.0f
        orbGlowIntensity = 1.0f
        orbParticleDensity = 1.0f
        orbCustomHex = ""
        colorHarmonyEnabled = false
        colorHarmonyModeId = "auto"
        colorHarmonyBaseHex = "#8B5CF6"
    }

    /**
     * M5: Master Reset reverts all themes, UIs, ORB animations, and toggles to factory defaults.
     * Strictly excludes API keys in KeyVault — all 5 Gemini keys and custom/OpenAI/Claude keys stay saved!
     */
    fun masterResetKeepingApiKeys() {
        val keptOnboarded = onboarded
        val keptProvider = aiProviderId
        val keptChatModel = aiChatModel
        val keptCustomUrl = customApiBaseUrl
        val keptCustomModel = customApiModel
        val keptLiveMode = geminiLiveMode
        prefs.edit().clear().apply()
        onboarded = keptOnboarded
        aiProviderId = keptProvider
        aiChatModel = keptChatModel
        customApiBaseUrl = keptCustomUrl
        customApiModel = keptCustomModel
        geminiLiveMode = keptLiveMode
    }

    fun watch(onChange: () -> Unit): SharedPreferences.OnSharedPreferenceChangeListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange() }
            .also(prefs::registerOnSharedPreferenceChangeListener)

    fun unwatch(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    val speechLanguages: List<String> = listOf("bn-BD", "bn-IN", "en-IN", "en-US")

    companion object {
        const val DEFAULT_MODEL = "gemini-3.1-flash-live-preview"
        const val DEFAULT_FEMALE_GEMINI_VOICE = "Kore"
        const val DEFAULT_MALE_GEMINI_VOICE = "Puck"
        const val DEFAULT_HOME_CITY = "Brahmanbaria"
        const val DEFAULT_CUSTOM_API_URL = "https://openrouter.ai/api/v1"
        const val DEFAULT_CUSTOM_API_MODEL = "openai/gpt-4o-mini"
        const val DEFAULT_CODING_MODEL = "gemini-2.5-pro"
        const val SIGN_SMALL = "small"
        const val SIGN_BIG = "big"
        const val SIGN_OFF = "off"

        /** Normalizes a `#RRGGBB` or `RRGGBB` string; returns empty string if blank or invalid. */
        fun normalizeHexOrEmpty(raw: String): String {
            val cleaned = raw.trim().removePrefix("#").uppercase()
            return if (cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'A'..'F' }) {
                "#$cleaned"
            } else {
                ""
            }
        }

        /** Parses a `#RRGGBB` string into ARGB Long (`0xFFRRGGBB`), or null if invalid. */
        fun parseHexColor(raw: String): Long? {
            val normalized = normalizeHexOrEmpty(raw)
            if (normalized.isEmpty()) return null
            return runCatching { 0xFF000000L or normalized.removePrefix("#").toLong(16) }.getOrNull()
        }
    }
}
