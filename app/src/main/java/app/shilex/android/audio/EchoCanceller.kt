package app.shilex.android.audio

/**
 * Software echo-canceller stub when native SpeexDSP is omitted (hardware AcousticEchoCanceler
 * and NoiseSuppressor in MicRecorder handle echo cancellation on-device). Preserves the API
 * used by [TalkOver] without requiring NDK/CMake native builds.
 */
class EchoCanceller private constructor() : AutoCloseable {
    val cleaned = ShortArray(CHUNK)
    val suppressed = ShortArray(CHUNK)

    @Synchronized
    fun process(mic: ShortArray, ref: ShortArray) {
        mic.copyInto(cleaned)
        mic.copyInto(suppressed)
    }

    @Synchronized
    fun reset() = Unit

    @Synchronized
    override fun close() = Unit

    companion object {
        const val RATE = 16_000
        const val CHUNK = 1_600

        /** Null when hardware AEC in MicRecorder is used instead of native SpeexDSP. */
        fun create(): EchoCanceller? = null
    }
}
