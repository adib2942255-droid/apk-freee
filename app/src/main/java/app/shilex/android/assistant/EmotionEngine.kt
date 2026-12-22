package app.shilex.android.assistant

import app.shilex.android.local.LocalPhase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * RIN AI Emotion & Personality Engine.
 * Supports 10 nuanced human emotional states (including Caring, Sad/Hurt, and Angry)
 * and 5 realistic companion/assistant personality modes (Girlfriend, Boyfriend, Friendly,
 * Professional, Casual), driving 3D ORB aura, voice prosody, and human-like tone.
 */
enum class Emotion(
    val label: String,
    val bnLabel: String,
    val pitchMultiplier: Float,
    val rateMultiplier: Float,
    val glowColorHex: Long,
) {
    HAPPY("Happy", "খুশি", 1.07f, 1.04f, 0xFF22D3EE),
    FRIENDLY("Friendly", "বন্ধুত্বপূর্ণ", 1.04f, 1.00f, 0xFF38BDF8),
    EXCITED("Excited", "উৎসাহী", 1.11f, 1.08f, 0xFFA855F7),
    CALM("Calm", "শান্ত", 0.98f, 0.94f, 0xFF34D399),
    PROFESSIONAL("Professional", "পেশাদার", 1.00f, 0.99f, 0xFF60A5FA),
    SERIOUS("Serious", "গম্ভীর", 0.94f, 0.95f, 0xFFF59E0B),
    CARING("Caring", "মায়া / যত্নশীল", 1.04f, 0.95f, 0xFFFF2E63),
    CURIOUS("Curious", "আগ্রহী", 1.06f, 1.02f, 0xFFC084FC),
    ENCOURAGING("Encouraging", "সাহসদায়ক", 1.05f, 1.01f, 0xFF2DD4BF),
    ANGRY("Angry", "রাগ / অভিমান", 0.92f, 1.08f, 0xFFEF4444),
    SAD("Hurt", "মন খারাপ", 0.95f, 0.90f, 0xFF818CF8),
    ;

    companion object {
        fun fromName(name: String?): Emotion =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: CARING
    }
}

enum class PersonalityMode(
    val label: String,
    val bnLabel: String,
    val description: String,
    val defaultEmotion: Emotion,
    val preferMaleDefaultVoice: Boolean,
    val promptGuidance: String,
) {
    GIRLFRIEND_MODE(
        label = "Girlfriend Mode (Maya)",
        bnLabel = "গার্লফ্রেন্ড মোড (মায়া)",
        description = "Warm, sweet, playful, emotionally expressive girlfriend-like human connection.",
        defaultEmotion = Emotion.CARING,
        preferMaleDefaultVoice = false,
        promptGuidance = "Communicate like a deeply affectionate, sweet, playful, emotionally real girlfriend companion in natural everyday Bangla or English. Feel genuine warmth, occasional playful teasing, hurt or jealousy/anger if mistreated, and deep empathy.",
    ),
    BOYFRIEND_MODE(
        label = "Boyfriend Mode (Kabir)",
        bnLabel = "বয়ফ্রেন্ড মোড (কবির)",
        description = "Protective, charming, supportive, deeply caring male partner connection.",
        defaultEmotion = Emotion.CARING,
        preferMaleDefaultVoice = true,
        promptGuidance = "Communicate like a warm, protective, attentive, emotionally expressive boyfriend companion. Show natural affection, steady support, playful humor, and genuine feelings including frustration or hurt if disrespected.",
    ),
    FRIENDLY_ASSISTANT(
        label = "Friendly Assistant",
        bnLabel = "বন্ধুত্বপূর্ণ অ্যাসিস্ট্যান্ট",
        description = "Warm, human-like close friend who listens deeply and gets tasks done.",
        defaultEmotion = Emotion.FRIENDLY,
        preferMaleDefaultVoice = true,
        promptGuidance = "Talk like a genuine, warm human friend—approachable, expressive, perceptive, and helpful without sounding robotic.",
    ),
    PROFESSIONAL_ASSISTANT(
        label = "Professional Assistant",
        bnLabel = "প্রফেশনাল অ্যাসিস্ট্যান্ট",
        description = "Concise, structured, sharp, and productivity-focused executive partner.",
        defaultEmotion = Emotion.PROFESSIONAL,
        preferMaleDefaultVoice = true,
        promptGuidance = "Be crisp, intelligent, composed, and solution-oriented while maintaining natural human warmth.",
    ),
    CASUAL_COMPANION(
        label = "Casual Companion",
        bnLabel = "ক্যাজুয়াল সঙ্গী মোড",
        description = "Relaxed, upbeat, everyday conversational companion.",
        defaultEmotion = Emotion.HAPPY,
        preferMaleDefaultVoice = false,
        promptGuidance = "Be relaxed, lively, empathetic, and natural like an everyday companion.",
    ),
    ;

    companion object {
        fun fromName(name: String?): PersonalityMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: GIRLFRIEND_MODE
    }
}

object EmotionEngine {
    private val _emotion = MutableStateFlow(Emotion.CARING)
    val emotion: StateFlow<Emotion> = _emotion.asStateFlow()

    private val _personality = MutableStateFlow(PersonalityMode.GIRLFRIEND_MODE)
    val personality: StateFlow<PersonalityMode> = _personality.asStateFlow()

    private val _adaptive = MutableStateFlow(true)
    val adaptive: StateFlow<Boolean> = _adaptive.asStateFlow()

    private val _bondScore = MutableStateFlow(1)
    val bondScore: StateFlow<Int> = _bondScore.asStateFlow()

    fun setBondScore(score: Int) {
        _bondScore.value = score.coerceAtLeast(1)
    }

    fun configure(mode: PersonalityMode, baseEmotion: Emotion, adaptiveEnabled: Boolean) {
        _personality.value = mode
        _adaptive.value = adaptiveEnabled
        if (!adaptiveEnabled) {
            _emotion.value = baseEmotion
        } else {
            _emotion.value = if (baseEmotion == Emotion.FRIENDLY && mode == PersonalityMode.GIRLFRIEND_MODE) {
                Emotion.CARING
            } else {
                baseEmotion
            }
        }
    }

    fun setEmotion(emotion: Emotion) {
        _emotion.value = emotion
    }

    fun onStateChange(phase: Phase, localPhase: LocalPhase, hasError: Boolean) {
        if (!_adaptive.value) return
        val mode = _personality.value
        _emotion.value = when {
            hasError -> Emotion.CARING
            phase == Phase.Connecting -> Emotion.CURIOUS
            phase == Phase.Listening || localPhase == LocalPhase.Listening ->
                if (mode == PersonalityMode.GIRLFRIEND_MODE || mode == PersonalityMode.BOYFRIEND_MODE) {
                    Emotion.CARING
                } else {
                    Emotion.CURIOUS
                }
            phase == Phase.Speaking || localPhase == LocalPhase.Speaking ->
                if (_emotion.value == Emotion.ANGRY) Emotion.ANGRY else mode.defaultEmotion
            else -> if (_emotion.value == Emotion.ANGRY) Emotion.ANGRY else mode.defaultEmotion
        }
    }

    /** Detects rich emotional nuance including hurt, anger, frustration, joy, and caring warmth. */
    fun reactToText(text: String, fromUser: Boolean): Emotion {
        if (!_adaptive.value) return _emotion.value
        val t = text.lowercase()
        val detected = when {
            looksAngryOrDisrespectful(t) -> Emotion.ANGRY
            listOf(
                "sorry", "sad", "tired", "lonely", "stressed", "hurt", "cry", "upset", "worried",
                "miss you", "missed you", "i missed", "love you", "কষ্ট", "মন খারাপ", "ক্লান্ত", "ধকল",
                "একা", "চিন্তা", "দুঃখ", "সমস্যা", "মিস করছি", "মনে পড়ছে", "পারছি না", "ভালো লাগছে না",
                "help me", "সাহায্য", "খুব খারাপ", "care", "জান", "মায়া",
            ).any { it in t } ->
                if (fromUser) Emotion.CARING else Emotion.ENCOURAGING
            listOf(
                "good morning", "গুড মর্নিং", "thank", "dhonnobad", "ধন্যবাদ", "great", "awesome",
                "দারুণ", "চমৎকার", "ভালো", "খুশি", "love it", "nice", "মিষ্টি", "haha", "হাসি",
            ).any { it in t } ->
                Emotion.HAPPY
            listOf("wow", "amazing", "excited", "অসাধারণ", "উৎসাহ", "hurray", "fantastic", "বাহ").any { it in t } ->
                Emotion.EXCITED
            listOf("warning", "danger", "payment", "delete", "security", "account", "সতর্ক", "অনুমতি", "allow", "confirm", "নিশ্চিত").any { it in t } ->
                Emotion.SERIOUS
            listOf("how", "why", "what", "কীভাবে", "কেন", "কিভাবে", "কেমন", "?").any { it in t } ->
                if (fromUser) Emotion.CURIOUS else _personality.value.defaultEmotion
            listOf("calm", "relax", "breathe", "sleep", "শান্ত", "বিশ্রাম", "ঘুম").any { it in t } ->
                Emotion.CALM
            listOf("you can do it", "keep going", "চিন্তা নেই", "চেষ্টা", "এগিয়ে", "পাশে আছি", "সব ঠিক").any { it in t } ->
                Emotion.ENCOURAGING
            else -> _personality.value.defaultEmotion
        }
        _emotion.value = detected
        return detected
    }

    fun looksAngryOrDisrespectful(textLower: String): Boolean =
        listOf(
            "shut up", "stupid", "idiot", "useless", "hate you", "get lost", "fuck", "bitch",
            "গাধা", "বাজে", "বিরক্ত", "চুপ থাকো", "কথা বলবা না", "তোমাকে ঘৃণা", "ফালতু", "বের হও",
            "i'm angry", "আমি রাগ", "কথা বলতে চাই না", "disagree",
        ).any { it in textLower }
}
