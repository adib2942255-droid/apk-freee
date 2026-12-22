package app.shilex.android.audio

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import kotlin.math.abs
import kotlin.math.sqrt

enum class BiometricSensitivity(val id: String, val label: String, val threshold: Float) {
    STRICT("strict", "Strict", 0.86f),
    BALANCED("balanced", "Balanced", 0.74f),
    RELAXED("relaxed", "Relaxed", 0.60f),
    ;

    companion object {
        fun fromId(id: String?): BiometricSensitivity =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

data class VoiceBiometricStatus(
    val enrolled: Boolean = false,
    val sampleCount: Int = 0,
    val sensitivity: BiometricSensitivity = BiometricSensitivity.BALANCED,
    val lastSimilarity: Float? = null,
    val lastVerified: Boolean? = null,
)

/**
 * On-device voice biometric fingerprinting using 8-band energy & zero-crossing acoustic vectors.
 * Stores normalized spectral features in app-private SharedPreferences without transmitting voiceprints.
 */
object VoiceBiometrics {
    private const val PREF_NAME = "rin_voice_biometrics"
    private const val KEY_PROFILE = "voice_profile_vec"
    private const val KEY_SAMPLES = "voice_sample_count"
    private const val KEY_SENSITIVITY = "voice_sensitivity"
    private const val FEATURE_DIM = 8

    private val _status = MutableStateFlow(VoiceBiometricStatus())
    val status: StateFlow<VoiceBiometricStatus> = _status.asStateFlow()

    fun refresh(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val count = prefs.getInt(KEY_SAMPLES, 0)
        val vec = loadVector(prefs.getString(KEY_PROFILE, null))
        val sens = BiometricSensitivity.fromId(prefs.getString(KEY_SENSITIVITY, null))
        _status.value = VoiceBiometricStatus(
            enrolled = vec != null && count >= 3,
            sampleCount = count,
            sensitivity = sens,
            lastSimilarity = _status.value.lastSimilarity,
            lastVerified = _status.value.lastVerified,
        )
    }

    fun setSensitivity(context: Context, sensitivity: BiometricSensitivity) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SENSITIVITY, sensitivity.id)
            .apply()
        refresh(context)
    }

    fun resetProfile(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PROFILE)
            .putInt(KEY_SAMPLES, 0)
            .apply()
        _status.value = VoiceBiometricStatus(
            enrolled = false,
            sampleCount = 0,
            sensitivity = _status.value.sensitivity,
        )
    }

    /** Captures a ~1.8 second mic window on IO thread and extracts a normalized 8-float spectral fingerprint. */
    fun extractFeatures(pcmBytes: ByteArray): FloatArray? {
        if (pcmBytes.size < 640) return null
        val sampleCount = pcmBytes.size / 2
        val samples = DoubleArray(sampleCount)
        var energySum = 0.0
        var zcr = 0
        var prevSign = false
        for (i in 0 until sampleCount) {
            val lo = pcmBytes[i * 2].toInt() and 0xFF
            val hi = pcmBytes[i * 2 + 1].toInt()
            val v = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
            samples[i] = v
            energySum += v * v
            val sign = v >= 0.0
            if (i > 0 && sign != prevSign) zcr++
            prevSign = sign
        }
        val rms = sqrt(energySum / sampleCount)
        if (rms < 0.008) return null // silence rejected

        val features = FloatArray(FEATURE_DIM)
        val bandSize = (sampleCount / 6).coerceAtLeast(16)
        for (b in 0 until 6) {
            var bandEnergy = 0.0
            var bandDiff = 0.0
            val start = b * bandSize
            val end = minOf(sampleCount, start + bandSize)
            for (j in start until end) {
                bandEnergy += abs(samples[j])
                if (j > start) bandDiff += abs(samples[j] - samples[j - 1])
            }
            val span = (end - start).coerceAtLeast(1)
            features[b] = (bandEnergy / span).toFloat()
            if (b < 2) features[6 + b] = (bandDiff / span).toFloat()
        }
        features[6] = (features[6] + (zcr.toFloat() / sampleCount)) * 0.5f
        features[7] = rms.toFloat()
        return normalize(features)
    }

    fun enrollSample(context: Context, pcmBytes: ByteArray): Boolean {
        val sampleVec = extractFeatures(pcmBytes) ?: return false
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val existingCount = prefs.getInt(KEY_SAMPLES, 0)
        val prevVec = loadVector(prefs.getString(KEY_PROFILE, null))
        val merged = if (prevVec == null || existingCount == 0) {
            sampleVec
        } else {
            val weight = existingCount.toFloat()
            normalize(
                FloatArray(FEATURE_DIM) { idx ->
                    (prevVec[idx] * weight + sampleVec[idx]) / (weight + 1f)
                },
            )
        }
        val nextCount = (existingCount + 1).coerceAtMost(3)
        prefs.edit()
            .putString(KEY_PROFILE, JSONArray(merged.map { it.toDouble() }).toString())
            .putInt(KEY_SAMPLES, nextCount)
            .apply()
        refresh(context)
        return true
    }

    fun verify(context: Context, pcmBytes: ByteArray): Pair<Boolean, Float> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val enrolledVec = loadVector(prefs.getString(KEY_PROFILE, null)) ?: return true to 1f
        val sampleVec = extractFeatures(pcmBytes) ?: return false to 0f
        val similarity = cosineSimilarity(enrolledVec, sampleVec)
        val sensitivity = BiometricSensitivity.fromId(prefs.getString(KEY_SENSITIVITY, null))
        val matched = similarity >= sensitivity.threshold
        _status.value = _status.value.copy(
            lastSimilarity = similarity,
            lastVerified = matched,
        )
        return matched to similarity
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            magA += a[i] * a[i]
            magB += b[i] * b[i]
        }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom <= 1e-6) 0f else (dot / denom).toFloat().coerceIn(0f, 1f)
    }

    private fun normalize(vec: FloatArray): FloatArray {
        var norm = 0.0
        for (v in vec) norm += v * v
        val mag = sqrt(norm).toFloat().coerceAtLeast(1e-5f)
        return FloatArray(vec.size) { i -> vec[i] / mag }
    }

    private fun loadVector(json: String?): FloatArray? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val arr = JSONArray(json)
            if (arr.length() != FEATURE_DIM) return@runCatching null
            FloatArray(FEATURE_DIM) { i -> arr.optDouble(i, 0.0).toFloat() }
        }.getOrNull()
    }
}
