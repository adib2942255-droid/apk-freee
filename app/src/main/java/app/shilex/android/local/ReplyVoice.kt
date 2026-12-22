package app.shilex.android.local

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import app.shilex.android.Diag
import app.shilex.android.assistant.EmotionEngine
import app.shilex.android.audio.VoiceVolume
import app.shilex.android.data.Settings
import app.shilex.android.data.VoiceOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class TtsVoiceInfo(
    val name: String,
    val localeLabel: String,
    val genderHint: String,
    val isOffline: Boolean,
)

/**
 * RIN AI's emotion-aware, female-default Text-to-Speech Engine.
 * Supports clear Bengali (bn-BD / bn-IN) and English pronunciation, adapts pitch/speed
 * to the active [EmotionEngine] state, and exposes real installed Android TTS voices.
 */
class ReplyVoice(private val context: Context, private val main: Handler, private val onReplyDone: () -> Unit) {
    private var tts: TextToSpeech? = null
    @Volatile var ready = false
        private set
    private var partDone: ((Int) -> Unit)? = null
    private var lastPart = 0
    private val settings by lazy { Settings(context) }

    fun warmUp() {
        if (tts != null) return
        tts = TextToSpeech(context) { status ->
            ready = status == TextToSpeech.SUCCESS
            _engineReady.value = ready
            if (ready) {
                refreshAvailableVoices()
                applyVoiceForText("")
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        SelfVoice.started()
                        _speakingNow.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        SelfVoice.ended()
                        _speakingNow.value = false
                        if (utteranceId?.startsWith(PART) == true) {
                            utteranceId.removePrefix(PART).toIntOrNull()?.let { i -> main.post { partDone?.invoke(i) } }
                        }
                        if (utteranceId == REPLY) {
                            main.post { partDone?.invoke(lastPart); partDone = null; onReplyDone() }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        SelfVoice.ended()
                        _speakingNow.value = false
                        if (utteranceId == REPLY) main.post { partDone = null; onReplyDone() }
                    }
                })
            } else {
                Diag.w("local: TTS failed to initialize (status=$status)")
            }
        }
    }

    private fun refreshAvailableVoices() {
        val engine = tts ?: return
        val voices = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
        val mapped = voices
            .filter { it.locale != null }
            .sortedWith(
                compareBy<Voice> {
                    when (it.locale.language) {
                        "bn" -> 0
                        "en" -> 1
                        else -> 2
                    }
                }.thenBy { it.name },
            )
            .map { v ->
                val lower = v.name.lowercase()
                val gender = when {
                    listOf("female", "sfg", "sfb", "bnd", "ief", "iol", "iob", "woman").any { it in lower } -> "Female"
                    listOf("male", "smg", "iom", "iod", "man").any { it in lower } -> "Male"
                    else -> "Standard"
                }
                TtsVoiceInfo(
                    name = v.name,
                    localeLabel = v.locale.displayName,
                    genderHint = gender,
                    isOffline = !v.isNetworkConnectionRequired,
                )
            }
        _availableVoices.value = mapped
    }

    private fun applyVoiceForText(text: String) {
        val engine = tts ?: return
        val hasBengali = text.any { it in '\u0980'..'\u09FF' }
        val targetLocales = if (hasBengali || (text.isBlank() && settings.replyLanguage == "bn")) {
            listOf(Locale("bn", "BD"), Locale("bn", "IN"), Locale("en", "IN"), Locale.US)
        } else {
            listOf(Locale("en", "IN"), Locale.US, Locale("bn", "BD"), Locale.getDefault())
        }

        val chosenLocale = targetLocales.firstOrNull { locale ->
            engine.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE
        }
        _activeLocale.value = chosenLocale?.toLanguageTag() ?: "default"

        val option = settings.voiceOption
        val emotion = EmotionEngine.emotion.value
        val basePitch = when (option) {
            VoiceOption.MALE_VOICE -> (settings.voicePitch * 0.84f).coerceIn(0.72f, 1.0f)
            else -> settings.voicePitch
        }
        val pitch = (basePitch * emotion.pitchMultiplier).coerceIn(0.7f, 1.45f)
        val rate = (settings.voiceSpeed * emotion.rateMultiplier).coerceIn(0.6f, 1.5f)
        engine.setPitch(pitch)
        engine.setSpeechRate(rate)

        val voices = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
        if (voices.isNotEmpty()) {
            val langCode = chosenLocale?.language ?: if (hasBengali) "bn" else "en"
            val matchedVoice: Voice? = when (option) {
                VoiceOption.SYSTEM_TTS -> {
                    val wantedName = settings.systemTtsVoiceName
                    voices.firstOrNull { it.name == wantedName }
                        ?: pickGenderedVoice(voices, langCode, preferFemale = true)
                }
                VoiceOption.MALE_VOICE -> pickGenderedVoice(voices, langCode, preferFemale = false)
                VoiceOption.RIN_FEMALE, VoiceOption.GEMINI_FEMALE -> pickGenderedVoice(voices, langCode, preferFemale = true)
            }
            if (matchedVoice != null) {
                runCatching { engine.voice = matchedVoice }
            }
        }
    }

    private fun pickGenderedVoice(voices: Set<Voice>, lang: String, preferFemale: Boolean): Voice? {
        val langVoices = voices.filter { it.locale?.language.equals(lang, ignoreCase = true) }
            .ifEmpty { voices.filter { it.locale?.language == "en" } }
        if (langVoices.isEmpty()) return null
        val femaleHints = listOf("female", "sfg", "sfb", "bnd", "ief", "iol", "iob", "bn-bd-x-ban", "bn-in-x-bnf")
        val maleHints = listOf("male", "smg", "iom", "iod", "bn-bd-x-bam", "bn-in-x-bnm")
        val hints = if (preferFemale) femaleHints else maleHints
        return langVoices.firstOrNull { v -> hints.any { it in v.name.lowercase() } }
            ?: langVoices.firstOrNull { !it.isNetworkConnectionRequired }
            ?: langVoices.firstOrNull()
    }

    /** Speaks a turn's reply with emotion-aware female/male prosody. */
    fun reply(text: String): Boolean {
        val voice = tts?.takeIf { ready } ?: return false
        applyVoiceForText(text)
        voice.speak(text, TextToSpeech.QUEUE_FLUSH, VoiceVolume.ttsParams(), REPLY)
        return true
    }

    /** Speaks [parts] sequentially as one reply. */
    fun parts(parts: List<String>, done: (Int) -> Unit): Boolean {
        val voice = tts?.takeIf { ready } ?: return false
        if (parts.isEmpty()) return reply("")
        applyVoiceForText(parts.first())
        partDone = done
        lastPart = parts.lastIndex
        parts.forEachIndexed { i, text ->
            val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            voice.speak(text, mode, VoiceVolume.ttsParams(), if (i == parts.lastIndex) REPLY else "$PART$i")
        }
        return true
    }

    fun stop() {
        partDone = null
        tts?.stop()
        _speakingNow.value = false
        main.post(onReplyDone)
    }

    fun notice(text: String) {
        warmUp()
        main.postDelayed({
            val voice = tts?.takeIf { ready }
            if (voice != null) {
                applyVoiceForText(text)
                voice.speak(text, TextToSpeech.QUEUE_ADD, VoiceVolume.ttsParams(), "notice")
            } else {
                Diag.w("local: no voice for a notice")
            }
        }, if (ready) 0 else WARMUP_MS)
    }

    fun shutDown() {
        tts?.shutdown()
        tts = null
        ready = false
        _engineReady.value = false
        _speakingNow.value = false
    }

    companion object {
        const val WARMUP_MS = 1_200L
        private const val REPLY = "reply"
        private const val PART = "part:"

        private val _engineReady = MutableStateFlow(false)
        val engineReady: StateFlow<Boolean> = _engineReady.asStateFlow()

        private val _speakingNow = MutableStateFlow(false)
        val speakingNow: StateFlow<Boolean> = _speakingNow.asStateFlow()

        private val _activeLocale = MutableStateFlow("bn-BD")
        val activeLocale: StateFlow<String> = _activeLocale.asStateFlow()

        private val _availableVoices = MutableStateFlow<List<TtsVoiceInfo>>(emptyList())
        val availableVoices: StateFlow<List<TtsVoiceInfo>> = _availableVoices.asStateFlow()
    }
}
