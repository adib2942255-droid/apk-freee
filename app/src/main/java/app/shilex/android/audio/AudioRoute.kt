package app.shilex.android.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import app.shilex.android.Diag

/**
 * Manages transient voice communication audio routing during a Gemini Live conversation:
 * - Requests transient audio focus (`USAGE_VOICE_COMMUNICATION` + `CONTENT_TYPE_SPEECH`).
 * - Switches `AudioManager` into `MODE_IN_COMMUNICATION` for hardware AEC/noise suppression.
 * - Routes to loudspeaker ONLY when no wired/Bluetooth/USB headset is connected.
 * - Cleanly restores previous audio mode & communication device on [release].
 */
class AudioRoute(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    @Volatile private var acquired = false
    @Volatile private var savedMode = AudioManager.MODE_NORMAL
    @Volatile private var savedSpeakerphone = false

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .setOnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS) {
                Diag.i("audio-route: focus lost")
            }
        }
        .build()

    fun acquire() {
        val mgr = audio ?: return
        if (acquired) {
            refreshRouting(mgr)
            return
        }
        savedMode = runCatching { mgr.mode }.getOrDefault(AudioManager.MODE_NORMAL)
        @Suppress("DEPRECATION")
        savedSpeakerphone = runCatching { mgr.isSpeakerphoneOn }.getOrDefault(false)

        val focusResult = runCatching { mgr.requestAudioFocus(focusRequest) }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        runCatching { mgr.mode = AudioManager.MODE_IN_COMMUNICATION }
        acquired = true
        refreshRouting(mgr)
        Diag.i("audio-route: acquired (focus=${focusResult == AudioManager.AUDIOFOCUS_REQUEST_GRANTED}, headphones=${headphonesConnected(context)})")
    }

    fun refreshRouting() {
        val mgr = audio ?: return
        if (acquired) refreshRouting(mgr)
    }

    private fun refreshRouting(mgr: AudioManager) {
        val hasHeadset = headphonesConnected(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (hasHeadset) {
                runCatching { mgr.clearCommunicationDevice() }
            } else {
                val speakerDevice = mgr.availableCommunicationDevices
                    .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                if (speakerDevice != null) {
                    runCatching { mgr.setCommunicationDevice(speakerDevice) }
                }
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching { mgr.isSpeakerphoneOn = !hasHeadset }
        }
    }

    fun release() {
        val mgr = audio ?: return
        if (!acquired) return
        acquired = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { mgr.clearCommunicationDevice() }
        } else {
            @Suppress("DEPRECATION")
            runCatching { mgr.isSpeakerphoneOn = savedSpeakerphone }
        }
        runCatching { mgr.mode = savedMode }
        runCatching { mgr.abandonAudioFocusRequest(focusRequest) }
        Diag.i("audio-route: released")
    }
}
