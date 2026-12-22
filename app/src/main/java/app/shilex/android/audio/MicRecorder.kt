package app.shilex.android.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Process
import android.os.SystemClock
import app.shilex.android.Diag
import app.shilex.android.live.LiveProtocol

/**
 * Low-latency 16 kHz mono PCM microphone capture in 20 ms chunks (640 bytes) on an urgent audio thread.
 * Tries [MediaRecorder.AudioSource.VOICE_COMMUNICATION] first for hardware AEC/NS and automatically
 * falls back to [MediaRecorder.AudioSource.MIC] if initialization fails.
 * Suppresses the initial [STARTUP_SUPPRESS_MS] window so connection chimes do not bleed into capture.
 */
class MicRecorder(private val onChunk: (ByteArray) -> Unit) {
    @Volatile private var running = false
    private var thread: Thread? = null

    /** Callers check RECORD_AUDIO permission first. Returns false if the mic cannot start. */
    @SuppressLint("MissingPermission")
    fun start(suppressStartupMs: Long = STARTUP_SUPPRESS_MS): Boolean {
        if (running) return true
        val rate = LiveProtocol.INPUT_SAMPLE_RATE
        val chunkBytes = rate / 50 * 2 // 20 ms @ 16 kHz mono 16-bit = 640 bytes
        val minBuffer = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val bufferSize = maxOf(minBuffer, chunkBytes * 8)

        val record = openWithFallback(rate, bufferSize) ?: run {
            Diag.w("mic: could not initialize VOICE_COMMUNICATION or MIC source")
            return false
        }

        val echo = if (AcousticEchoCanceler.isAvailable()) runCatching { AcousticEchoCanceler.create(record.audioSessionId) }.getOrNull() else null
        val noise = if (NoiseSuppressor.isAvailable()) runCatching { NoiseSuppressor.create(record.audioSessionId) }.getOrNull() else null
        val effects = listOfNotNull(echo, noise).onEach { runCatching { it.enabled = true } }

        runCatching { record.startRecording() }.onFailure {
            effects.forEach { e -> runCatching { e.release() } }
            runCatching { record.release() }
            Diag.w("mic: startRecording threw ${it.javaClass.simpleName}")
            return false
        }

        if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            effects.forEach { runCatching { it.release() } }
            runCatching { record.release() }
            Diag.w("mic: audio record failed to enter RECORDSTATE_RECORDING")
            return false
        }

        Diag.i("mic: started 20ms stream, source=${record.audioSource}, aec=${echo != null}, ns=${noise != null}")
        running = true
        val startedAt = SystemClock.elapsedRealtime()
        thread = Thread({
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
            val buffer = ByteArray(chunkBytes)
            var reportedError = false
            while (running) {
                val read = record.read(buffer, 0, buffer.size)
                if (read > 0) {
                    if (SystemClock.elapsedRealtime() - startedAt >= suppressStartupMs) {
                        onChunk(buffer.copyOf(read))
                    }
                } else if (read < 0 && !reportedError) {
                    reportedError = true
                    Diag.w("mic: read error $read")
                }
            }
            runCatching { record.stop() }
            effects.forEach { runCatching { it.release() } }
            runCatching { record.release() }
        }, "rin-mic").apply { start() }
        return true
    }

    @SuppressLint("MissingPermission")
    private fun openWithFallback(rate: Int, bufferSize: Int): AudioRecord? {
        val sources = listOf(MediaRecorder.AudioSource.VOICE_COMMUNICATION, MediaRecorder.AudioSource.MIC)
        for (source in sources) {
            val candidate = runCatching {
                AudioRecord(
                    source,
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            }.getOrNull() ?: continue
            if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            runCatching { candidate.release() }
        }
        return null
    }

    fun stop() {
        running = false
        thread = null
    }

    companion object {
        const val STARTUP_SUPPRESS_MS = 180L
    }
}
