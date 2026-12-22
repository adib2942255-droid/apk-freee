package app.shilex.android.audio

import android.os.Bundle
import android.speech.tts.TextToSpeech

/**
 * Shilex's own voice plays at the phone's normal media volume. The old "Voice volume" setting was
 * removed; a low level saved by an earlier version ("voice_level") is never read, so it can't keep
 * replies quiet.
 */
object VoiceVolume {
    const val level: Float = 1.0f

    /** Pass to [TextToSpeech.speak]: full share of the phone's own volume. */
    fun ttsParams(): Bundle = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, level) }
}
