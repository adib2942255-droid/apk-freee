package app.shilex.android.live

import android.content.Context
import app.shilex.android.Branding
import app.shilex.android.ai.AiProvider
import app.shilex.android.audio.AudioRoute
import app.shilex.android.audio.Speaker
import app.shilex.android.data.KeyVault
import app.shilex.android.data.Network
import app.shilex.android.data.Settings
import app.shilex.android.local.LocalTurn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Plays a short real spoken voice preview using the actual Gemini Live WebSocket API
 * for any supported Gemini prebuilt voice (`Aoede`, `Charon`, `Kore`, `Fenrir`, `Puck`, `Leda`, `Orus`, `Zephyr`).
 * Falls back cleanly to LocalTurn TTS if no Gemini API key or internet is available.
 */
class VoicePreviewPlayer(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val http = OkHttpClient.Builder().pingInterval(15, TimeUnit.SECONDS).build()
    private val speaker = Speaker()
    private val route = AudioRoute(context)
    private val settings = Settings(context)
    private val vault = KeyVault(context)

    private var client: LiveClient? = null
    private var timeoutJob: Job? = null

    private val _previewingVoice = MutableStateFlow<String?>(null)
    val previewingVoice: StateFlow<String?> = _previewingVoice.asStateFlow()

    private val _lastStatus = MutableStateFlow<String?>(null)
    val lastStatus: StateFlow<String?> = _lastStatus.asStateFlow()

    fun preview(voiceName: String) {
        stop()
        val apiKey = vault.allKeysForProvider(AiProvider.GEMINI).firstOrNull()
        if (apiKey.isNullOrBlank() || !Network.online(context)) {
            _lastStatus.value = "Gemini key/internet unavailable — playing device TTS sample."
            LocalTurn.get(context).speak(sampleLine(voiceName))
            return
        }

        _previewingVoice.value = voiceName
        _lastStatus.value = "Connecting $voiceName via Gemini Live…"
        route.acquire()

        val liveClient = LiveClient(http)
        client = liveClient
        var audioReceived = false

        timeoutJob = scope.launch {
            delay(8_500L)
            if (_previewingVoice.value == voiceName && !audioReceived) {
                _lastStatus.value = "Live preview timed out for $voiceName."
                stop()
            }
        }

        val setup = LiveProtocol.Setup(
            model = settings.model,
            systemInstruction = "You are ${settings.aiName} (${Branding.APP_NAME}). Speak the preview line naturally in a warm human voice. Keep it brief.",
            voice = voiceName,
            languages = settings.speechLanguages,
            resumeHandle = null,
        )

        liveClient.connect(apiKey, setup, object : LiveClient.Listener {
            override fun onEvent(event: LiveEvent) {
                when (event) {
                    LiveEvent.SetupComplete -> {
                        liveClient.send(LiveProtocol.userTextMessage("Say warmly verbatim: ${sampleLine(voiceName)}"))
                    }
                    is LiveEvent.Audio -> {
                        audioReceived = true
                        _lastStatus.value = "Speaking preview: $voiceName"
                        speaker.play(event.pcm, event.sampleRate)
                    }
                    LiveEvent.TurnComplete -> {
                        speaker.endReply()
                        liveClient.close()
                        scope.launch {
                            while (speaker.isAudible(tailMs = 0)) delay(80)
                            if (_previewingVoice.value == voiceName) {
                                _previewingVoice.value = null
                                _lastStatus.value = "Preview finished ($voiceName)."
                                route.release()
                            }
                        }
                    }
                    else -> Unit
                }
            }

            override fun onClosed(problem: String?) {
                if (_previewingVoice.value == voiceName && !audioReceived) {
                    _previewingVoice.value = null
                    _lastStatus.value = problem ?: "Preview closed."
                    route.release()
                }
            }
        })
    }

    fun stop() {
        timeoutJob?.cancel()
        timeoutJob = null
        client?.close()
        client = null
        speaker.flush()
        route.release()
        _previewingVoice.value = null
    }

    private fun sampleLine(voiceName: String): String {
        val bn = settings.replyLanguage == "bn"
        return if (bn) {
            "আসসালামু আলাইকুম, আমি রিন এআই — $voiceName ভয়েসে কথা বলছি। তোমার দিনটা সুন্দর কাটুক!"
        } else {
            "Hey there, I am Rin AI speaking in my $voiceName voice. Ready whenever you are."
        }
    }
}
