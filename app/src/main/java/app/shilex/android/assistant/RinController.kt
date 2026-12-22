package app.shilex.android.assistant

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import app.shilex.android.Diag
import app.shilex.android.data.Settings
import app.shilex.android.local.LocalTurn
import app.shilex.android.wake.WakeWordEngine

/**
 * Serializes microphone ownership between passive offline wake-word detection ([WakeWordEngine])
 * and active voice sessions ([VoiceSession] / [LocalTurn]), preventing dual-mic hardware conflicts.
 */
class RinController private constructor(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val settings = Settings(context)
    private val lock = Any()

    private val wakeEngine = WakeWordEngine(context) { phrase ->
        main.post {
            Diag.i("controller: wake phrase detected ('$phrase'), starting assistant session")
            startAssistantSession()
        }
    }

    val wakeListening: Boolean get() = wakeEngine.isRunning

    fun syncWakeEngine() {
        synchronized(lock) {
            val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            val busy = VoiceSession.get(context).active || LocalTurn.get(context).active
            if (settings.backgroundWakeWordEnabled && hasMic && !busy) {
                wakeEngine.start()
            } else if (!settings.backgroundWakeWordEnabled || busy) {
                wakeEngine.stopAndWait()
            }
            VoiceService.start(context)
        }
    }

    fun startAssistantSession(firstText: String? = null) {
        synchronized(lock) {
            wakeEngine.stopAndWait()
        }
        val session = VoiceSession.get(context)
        val local = LocalTurn.get(context)
        if (firstText != null) {
            if (session.usesGeminiLiveVoice()) {
                session.start(firstText)
            } else {
                local.typed(firstText)
            }
            return
        }
        if (session.usesGeminiLiveVoice()) {
            session.start()
        } else {
            if (!local.start() && session.state.value.hasKey && session.state.value.activeProvider == app.shilex.android.ai.AiProvider.GEMINI) {
                session.start()
            }
        }
    }

    fun stopAssistantSession(reason: String = "Stop") {
        LocalTurn.get(context).stop()
        VoiceSession.get(context).stop(reason)
        main.postDelayed({ syncWakeEngine() }, 250L)
    }

    fun onSessionEnded() {
        main.postDelayed({ syncWakeEngine() }, 250L)
    }

    companion object {
        @Volatile private var instance: RinController? = null

        fun get(context: Context): RinController = instance ?: synchronized(this) {
            instance ?: RinController(context.applicationContext).also { instance = it }
        }
    }
}
