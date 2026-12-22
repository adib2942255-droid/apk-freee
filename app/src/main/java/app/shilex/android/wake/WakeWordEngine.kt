package app.shilex.android.wake

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import app.shilex.android.Diag
import app.shilex.android.local.OfflineSpeech
import org.vosk.Recognizer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Offline wake-word detector powered by the bundled Vosk speech model ([OfflineSpeech]).
 * Detects finalized utterances containing `"Hey Rin"`, `"Ok Rin"`, or `"Rin"` and ignores noisy partial guesses.
 * Stops cleanly and releases the microphone before handing control over via [RinController] to avoid dual-mic conflicts.
 */
class WakeWordEngine(
    private val context: Context,
    private val onWakeDetected: (String) -> Unit,
) {
    private val active = AtomicBoolean(false)
    @Volatile private var thread: Thread? = null

    val isRunning: Boolean get() = active.get()

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (!active.compareAndSet(false, true)) return true
        if (!OfflineSpeech.get(context).available()) {
            active.set(false)
            Diag.w("wake-engine: Vosk model assets missing")
            return false
        }
        thread = Thread({
            val rate = SAMPLE_RATE
            val chunkShorts = rate / 10 // 100 ms
            val minBuffer = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val record = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuffer, chunkShorts * 2 * 10),
                )
            }.getOrNull()

            if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { record?.release() }
                active.set(false)
                Diag.w("wake-engine: mic busy or unavailable")
                return@Thread
            }

            val model = runCatching { OfflineSpeech.get(context).model() }.getOrNull()
            if (model == null) {
                runCatching { record.release() }
                active.set(false)
                Diag.w("wake-engine: could not load Vosk model")
                return@Thread
            }

            Diag.i("wake-engine: started listening for 'Hey Rin'")
            try {
                record.startRecording()
                Recognizer(model, rate.toFloat()).use { recognizer ->
                    recognizer.setMaxAlternatives(3)
                    val buf = ShortArray(chunkShorts)
                    while (active.get()) {
                        val read = record.read(buf, 0, buf.size)
                        if (read <= 0) continue
                        val finalized = recognizer.acceptWaveForm(buf, read)
                        if (finalized) {
                            val candidates = OfflineSpeech.alternatives(recognizer.finalResult)
                            val hit = candidates.firstOrNull { WakePhrase.matchesWake(it) }
                            if (hit != null) {
                                Diag.i("wake-engine: matched '$hit'")
                                active.set(false)
                                onWakeDetected(hit)
                                break
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Diag.w("wake-engine: stopped (${e.javaClass.simpleName})")
            } finally {
                runCatching { record.stop() }
                runCatching { record.release() }
                active.set(false)
                Diag.i("wake-engine: mic released")
            }
        }, "rin-wake-engine").apply { start() }
        return true
    }

    /** Stops the wake loop and waits briefly so the hardware microphone is freed cleanly. */
    fun stopAndWait(timeoutMs: Long = 450L) {
        active.set(false)
        val t = thread
        thread = null
        if (t != null && t !== Thread.currentThread()) {
            runCatching { t.join(timeoutMs) }
        }
    }

    companion object {
        private const val SAMPLE_RATE = 16_000
    }
}
