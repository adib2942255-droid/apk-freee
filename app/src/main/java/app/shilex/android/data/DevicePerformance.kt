package app.shilex.android.data

import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager

/**
 * Startup & Settings Device Performance Profile (Phase 18).
 * Controls real particle density, glow rendering, glass alpha, and animation workload.
 */
enum class DevicePerformanceProfile(
    val id: String,
    val label: String,
    val bnTitle: String,
    val bnDetail: String,
    val particleFactor: Float,
    val glowFactor: Float,
    val allowGlass: Boolean,
    val animQuality: AnimationQuality,
    val lowEndSmooth: Boolean,
) {
    AUTO(
        id = "auto",
        label = "Auto Detect",
        bnTitle = "অটো ডিটেক্ট (প্রস্তাবিত)",
        bnDetail = "ডিভাইসের RAM, CPU কোর ও ব্যাটারি সেভার দেখে নিজে থেকেই সেরা পারফরম্যান্স সেট করে।",
        particleFactor = 1.0f,
        glowFactor = 1.0f,
        allowGlass = true,
        animQuality = AnimationQuality.HIGH,
        lowEndSmooth = false,
    ),
    LOW_END(
        id = "low_end",
        label = "Low-End Device",
        bnTitle = "লো-এন্ড ডিভাইস (হালকা ও দ্রুত)",
        bnDetail = "কম মেমোরি, হালকা অ্যানিমেশন, কম পার্টিকেল ও সর্বোচ্চ ব্যাটারি সাশ্রয়।",
        particleFactor = 0.42f,
        glowFactor = 0.35f,
        allowGlass = false,
        animQuality = AnimationQuality.LOW,
        lowEndSmooth = true,
    ),
    MEDIUM_END(
        id = "medium_end",
        label = "Medium-End Device",
        bnTitle = "মিডিয়াম ডিভাইস (ব্যালেন্সড)",
        bnDetail = "স্মুথ অ্যানিমেশন, মাঝারি পার্টিকেল ও ভালো ব্যাটারি ব্যালেন্স।",
        particleFactor = 0.72f,
        glowFactor = 0.75f,
        allowGlass = true,
        animQuality = AnimationQuality.MEDIUM,
        lowEndSmooth = false,
    ),
    HIGH_END(
        id = "high_end",
        label = "High-End Device",
        bnTitle = "হাই-এন্ড ডিভাইস (সর্বোচ্চ কোয়ালিটি)",
        bnDetail = "পূর্ণ ৩ডি পার্টিকেল, প্রিমিয়াম গ্লাসমরফিজম, গ্লো ও রিচ ট্রানজিশন।",
        particleFactor = 1.15f,
        glowFactor = 1.25f,
        allowGlass = true,
        animQuality = AnimationQuality.HIGH,
        lowEndSmooth = false,
    ),
    ;

    companion object {
        fun fromId(id: String?): DevicePerformanceProfile =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class DeviceHardwareReport(
    val totalRamMb: Long,
    val cpuCores: Int,
    val isLowRamDevice: Boolean,
    val powerSaveMode: Boolean,
    val recommendedProfile: DevicePerformanceProfile,
)

/**
 * Inspects real Android hardware capability signals (RAM, CPU cores, low-RAM flag,
 * and power-save state) to recommend a balanced rendering profile.
 */
object DeviceCapabilityDetector {
    fun recommend(
        totalRamMb: Long,
        cpuCores: Int,
        isLowRamDevice: Boolean,
        powerSaveMode: Boolean,
    ): DevicePerformanceProfile = when {
        isLowRamDevice || powerSaveMode || totalRamMb in 1..3800L || cpuCores <= 4 -> DevicePerformanceProfile.LOW_END
        totalRamMb in 3801L..6800L || cpuCores <= 6 -> DevicePerformanceProfile.MEDIUM_END
        else -> DevicePerformanceProfile.HIGH_END
    }

    fun detect(context: Context): DeviceHardwareReport {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val info = ActivityManager.MemoryInfo()
        val ramMb = runCatching {
            am?.getMemoryInfo(info)
            info.totalMem / (1024L * 1024L)
        }.getOrDefault(4096L)
        val lowRam = runCatching { am?.isLowRamDevice == true }.getOrDefault(false)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val powerSave = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)
        val rec = recommend(ramMb, cores, lowRam, powerSave)
        return DeviceHardwareReport(
            totalRamMb = ramMb,
            cpuCores = cores,
            isLowRamDevice = lowRam,
            powerSaveMode = powerSave,
            recommendedProfile = rec,
        )
    }

    fun effectiveProfile(context: Context, selected: DevicePerformanceProfile): DevicePerformanceProfile {
        val report = detect(context)
        return when {
            report.powerSaveMode && selected == DevicePerformanceProfile.AUTO -> DevicePerformanceProfile.LOW_END
            selected == DevicePerformanceProfile.AUTO -> report.recommendedProfile
            else -> selected
        }
    }
}
