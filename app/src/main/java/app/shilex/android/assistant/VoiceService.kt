package app.shilex.android.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.shilex.android.Branding
import app.shilex.android.Diag
import app.shilex.android.MainActivity
import com.example.R
import app.shilex.android.data.Network
import app.shilex.android.data.Settings
import app.shilex.android.local.LocalTurn
import app.shilex.android.task.BackgroundTaskEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Keeps RIN AI running while authorized voice sessions, wake-word standby, or background tasks execute,
 * displaying a transparent Android foreground notification with a clear Stop control.
 */
class VoiceService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var foreground = false

    override fun onCreate() {
        super.onCreate()
        instance = this
        BackgroundTaskEngine.setForegroundServiceActive(true)
        watchState()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                Settings(this).backgroundWakeWordEnabled = false
                RinController.get(this).stopAssistantSession("notification Stop")
                BackgroundTaskEngine.stop(this)
            }
        }
        update()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        BackgroundTaskEngine.setForegroundServiceActive(false)
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun update() {
        val wakeActive = Settings(this).backgroundWakeWordEnabled && RinController.get(this).wakeListening
        val shouldRun = VoiceSession.get(this).active ||
            LocalTurn.get(this).active ||
            BackgroundTaskEngine.hasActiveOrQueuedTasks() ||
            wakeActive
        if (shouldRun) {
            show(sessionNotification(wakeActive))
            return
        }
        stopSelf()
    }

    private fun watchState() {
        scope.launch {
            VoiceSession.get(this@VoiceService).state.map { it.problem }.distinctUntilChanged().collect { problem ->
                if (problem == null || problem == IDLE_PROBLEM) return@collect
                val offline = if (!Network.online(this@VoiceService)) " There's no internet." else ""
                LocalTurn.get(this@VoiceService).speak(problem + offline)
            }
        }
    }

    private fun show(notification: Notification) {
        if (!foreground) {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
            foreground = true
        } else {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun sessionNotification(wakeStandby: Boolean): Notification {
        val activeTask = BackgroundTaskEngine.status.value.activeTaskTitle
        val title = when {
            activeTask != null -> "${Branding.APP_NAME} running task"
            VoiceSession.get(this).active || LocalTurn.get(this).active -> "${Branding.APP_NAME} is active"
            wakeStandby -> "${Branding.APP_NAME} • Listening for Hey Rin"
            else -> "${Branding.APP_NAME} is active"
        }
        val body = when {
            activeTask != null -> activeTask
            wakeStandby && !VoiceSession.get(this).active && !LocalTurn.get(this).active ->
                "Say \"Hey Rin\" or \"Ok Rin\" anytime. Tap Stop to pause."
            else -> "Listening or completing your request. Tap Stop anytime."
        }
        return builder(CHANNEL)
            .setContentTitle(title)
            .setContentText(body)
            .addAction(0, "Stop", action(ACTION_STOP, 1))
            .build()
    }

    private fun builder(channel: String): NotificationCompat.Builder {
        val manager = getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(STANDBY_CHANNEL)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "${Branding.APP_NAME} Background Service", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown transparently while ${Branding.APP_NAME} is listening or running an authorized task."
            },
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(open)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
    }

    private fun action(name: String, code: Int) = PendingIntent.getService(
        this, code, Intent(this, VoiceService::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val IDLE_PROBLEM = "Stopped listening after 3 quiet minutes."
        private const val CHANNEL = "listening"
        private const val STANDBY_CHANNEL = "wake_standby"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "app.rinai.android.STOP"
        @Volatile private var instance: VoiceService? = null

        fun start(context: Context) {
            instance?.let {
                it.update()
                return
            }
            val wakeStandby = Settings(context).backgroundWakeWordEnabled && RinController.get(context).wakeListening
            val active = VoiceSession.get(context).active ||
                LocalTurn.get(context).active ||
                BackgroundTaskEngine.hasActiveOrQueuedTasks() ||
                wakeStandby
            if (!active) return
            runCatching { ContextCompat.startForegroundService(context, Intent(context, VoiceService::class.java)) }
                .onFailure { Diag.w("service: could not start (${it.javaClass.simpleName})") }
        }

        /** Soft synthetic two-tone chime played when Gemini Live WebSocket connects cleanly. */
        fun playConnectChime() {
            Thread({
                runCatching {
                    val sampleRate = 24_000
                    val tone1Samples = (sampleRate * 0.065).toInt()
                    val tone2Samples = (sampleRate * 0.085).toInt()
                    val total = tone1Samples + tone2Samples
                    val pcm = ShortArray(total)
                    for (i in 0 until total) {
                        val isFirst = i < tone1Samples
                        val freq = if (isFirst) 587.33 else 880.0 // D5 -> A5 gentle chime
                        val localIdx = if (isFirst) i else i - tone1Samples
                        val localLen = if (isFirst) tone1Samples else tone2Samples
                        val env = sin(PI * localIdx / localLen.toDouble())
                        pcm[i] = (sin(2.0 * PI * freq * i / sampleRate) * env * 3600.0).toInt().toShort()
                    }
                    val track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build(),
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setSampleRate(sampleRate)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build(),
                        )
                        .setBufferSizeInBytes(pcm.size * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                    if (track.state == AudioTrack.STATE_INITIALIZED) {
                        track.write(pcm, 0, pcm.size)
                        track.play()
                        Thread.sleep(200L)
                        track.stop()
                    }
                    track.release()
                }
            }, "rin-chime").start()
        }

        fun listeningTone() = tone(ToneGenerator.TONE_PROP_BEEP2, 180)
        fun stoppedTone() = tone(ToneGenerator.TONE_PROP_NACK, 120)
        fun workingTone() = tone(ToneGenerator.TONE_PROP_PROMPT, 60)

        private const val TONE_LEVEL = 39
        private fun tone(type: Int, ms: Int) {
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_MUSIC, TONE_LEVEL)
                tone.startTone(type, ms)
                Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, ms + 250L)
            }
        }

        fun stop(context: Context) {
            instance?.update()
        }
    }
}
