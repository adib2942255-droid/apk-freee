package app.shilex.android.power

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.view.WindowManager
import app.shilex.android.Diag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlin.math.roundToInt

data class BatterySnapshot(
    val level: Int,
    val isCharging: Boolean,
    val source: String,
    val health: String,
    val tempC: Float,
    val voltageMv: Int,
    val technology: String,
)

data class StorageRamSnapshot(
    val storageFreeGb: Double,
    val storageTotalGb: Double,
    val ramFreeMb: Long,
    val ramTotalMb: Long,
    val lowMemory: Boolean,
)

data class DeviceInfoSnapshot(
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int,
    val abi: String,
    val resolution: String,
    val densityDpi: Int,
    val ipAddress: String,
    val networkType: String,
)

data class InstalledAppItem(
    val label: String,
    val packageName: String,
)

enum class MacroScenario(
    val id: String,
    val title: String,
    val titleBn: String,
    val subtitle: String,
    val steps: List<String>,
) {
    MORNING(
        id = "morning",
        title = "Morning Mode",
        titleBn = "সকাল মোড",
        subtitle = "Normal ring · 80% brightness · 70% media · Torch off",
        steps = listOf("Torch off", "Normal ringer", "Media 70%", "Ring 85%", "Brightness 80%", "Auto-rotate on"),
    ),
    FOCUS(
        id = "focus",
        title = "Study / Focus Mode",
        titleBn = "পড়াশোনা / ফোকাস",
        subtitle = "Vibrate · 20% media · 55% brightness · Rotate off",
        steps = listOf("Vibrate mode", "Media 20%", "Brightness 55%", "Auto-rotate off", "Haptic confirm"),
    ),
    GAMING(
        id = "gaming",
        title = "Gaming Mode",
        titleBn = "গেমিং মোড",
        subtitle = "Max brightness · 85% media · Vibrate · 10m timeout",
        steps = listOf("Brightness 100%", "Media 85%", "Ring vibrate", "Timeout 10m", "Haptic boost"),
    ),
    DRIVING(
        id = "driving",
        title = "Driving Mode",
        titleBn = "ড্রাইভিং মোড",
        subtitle = "Max volume · Auto-rotate on · Brightness 90% · Maps ready",
        steps = listOf("Normal ringer", "Ring 100%", "Media 90%", "Brightness 90%", "Auto-rotate on"),
    ),
    SLEEP(
        id = "sleep",
        title = "Sleep / Night Mode",
        titleBn = "ঘুম / রাত মোড",
        subtitle = "Vibrate · Min brightness · 0% media · Torch off · 30s timeout",
        steps = listOf("Torch off", "Vibrate mode", "Media 0%", "Brightness 8%", "Timeout 30s"),
    ),
    BATTERY_SAVER(
        id = "battery",
        title = "Battery Emergency",
        titleBn = "ব্যাটারি ইমার্জেন্সি",
        subtitle = "Torch off · 10% brightness · 15s timeout · Power Saver panel",
        steps = listOf("Torch off", "Brightness 10%", "Timeout 15s", "Auto-rotate off", "Open Battery Saver"),
    ),
    MOSQUE_MEETING(
        id = "mosque",
        title = "Mosque / Meeting",
        titleBn = "মসজিদ / মিটিং",
        subtitle = "Silent/Vibrate · Media 0% · Torch off · Low brightness",
        steps = listOf("Torch off", "Vibrate/Silent", "Media 0%", "Brightness 30%"),
    ),
    TRAVEL(
        id = "travel",
        title = "Travel Mode",
        titleBn = "ভ্রমণ মোড",
        subtitle = "Ring 95% · Brightness 85% · Maps & Location check",
        steps = listOf("Normal ringer", "Ring 95%", "Media 75%", "Brightness 85%", "Auto-rotate on"),
    );

    companion object {
        fun fromId(id: String): MacroScenario? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Centralized real Android hardware, OS, settings, connectivity, and communication controller.
 * Never fabricates mock values; all reads come from real system services and fall back gracefully
 * when special OS permissions (WRITE_SETTINGS, DND policy) have not yet been granted by the user.
 */
class DeviceControlEngine(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val camera = context.getSystemService(CameraManager::class.java)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val clipboard = context.getSystemService(ClipboardManager::class.java)

    // ─── Torch / Flashlight ────────────────────────────────────────────────────────
    fun hasFlash(): Boolean = runCatching { flashCameraId() != null }.getOrDefault(false)

    private fun flashCameraId(): String? = camera.cameraIdList.firstOrNull { id ->
        camera.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    }

    fun setTorch(on: Boolean): Result<String> {
        val id = runCatching { flashCameraId() }.getOrNull()
            ?: return Result.failure(IllegalStateException("No flashlight available on this device."))
        return runCatching {
            camera.setTorchMode(id, on)
            if (on) "Flashlight turned ON." else "Flashlight turned OFF."
        }.onFailure { Diag.w("power: torch failed (${it.message})") }
    }

    suspend fun runSosStrobe(cycles: Int = 3) {
        val id = runCatching { flashCameraId() }.getOrNull() ?: return
        val morse = listOf(180L, 180L, 180L, 450L, 450L, 450L, 180L, 180L, 180L) // S-O-S
        try {
            repeat(cycles) {
                for (onMs in morse) {
                    runCatching { camera.setTorchMode(id, true) }
                    delay(onMs)
                    runCatching { camera.setTorchMode(id, false) }
                    delay(180L)
                }
                delay(550L)
            }
        } catch (e: CancellationException) {
            runCatching { camera.setTorchMode(id, false) }
            throw e
        } finally {
            runCatching { camera.setTorchMode(id, false) }
        }
    }

    // ─── Audio & Ringer ────────────────────────────────────────────────────────────
    fun getStreamPercent(stream: Int): Int {
        val max = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
        val cur = audio.getStreamVolume(stream)
        return (cur * 100f / max).roundToInt().coerceIn(0, 100)
    }

    fun setStreamPercent(stream: Int, percent: Int, showUi: Boolean = false): Int {
        val max = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
        val target = (percent.coerceIn(0, 100) * max / 100f).roundToInt()
        val flags = if (showUi) AudioManager.FLAG_SHOW_UI else 0
        runCatching { audio.setStreamVolume(stream, target, flags) }
        return getStreamPercent(stream)
    }

    fun getRingerMode(): Int = runCatching { audio.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)

    fun setRingerMode(mode: Int): String {
        if (mode == AudioManager.RINGER_MODE_SILENT && !hasDndAccess()) {
            openDndSettings()
            return "Grant Do Not Disturb access to enable Silent mode."
        }
        return runCatching {
            audio.ringerMode = mode
            when (mode) {
                AudioManager.RINGER_MODE_NORMAL -> "Ringer set to Normal."
                AudioManager.RINGER_MODE_VIBRATE -> "Ringer set to Vibrate."
                AudioManager.RINGER_MODE_SILENT -> "Ringer set to Silent."
                else -> "Ringer updated."
            }
        }.getOrElse {
            "Could not change ringer mode: ${it.localizedMessage}"
        }
    }

    fun hasDndAccess(): Boolean = runCatching {
        notificationManager.isNotificationPolicyAccessGranted
    }.getOrDefault(false)

    fun toggleDnd(enable: Boolean): String {
        if (!hasDndAccess()) {
            openDndSettings()
            return "Please grant Do Not Disturb permission first."
        }
        return runCatching {
            notificationManager.setInterruptionFilter(
                if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            if (enable) "Do Not Disturb enabled." else "Do Not Disturb disabled."
        }.getOrElse { "Failed to toggle DND." }
    }

    fun dispatchMediaKey(keyCode: Int) {
        runCatching {
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }

    // ─── Display, Brightness, Timeout & Rotation ───────────────────────────────────
    fun canWriteSettings(): Boolean = Settings.System.canWrite(context)

    fun requestWriteSettings() {
        launchSettings(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        })
    }

    fun getBrightnessPercent(): Int = runCatching {
        val raw = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        (raw * 100f / 255f).roundToInt().coerceIn(0, 100)
    }.getOrDefault(50)

    fun setBrightnessPercent(percent: Int, openSettingsIfBlocked: Boolean = true): String {
        if (!canWriteSettings()) {
            if (openSettingsIfBlocked) requestWriteSettings()
            return "Grant Modify System Settings to control brightness."
        }
        val clamped = percent.coerceIn(1, 100)
        val raw = (clamped * 255f / 100f).roundToInt().coerceIn(1, 255)
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, raw)
            "Brightness set to $clamped%."
        }.getOrElse { "Could not update brightness." }
    }

    fun isAutoBrightness(): Boolean = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) ==
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    }.getOrDefault(false)

    fun setAutoBrightness(enabled: Boolean): String {
        if (!canWriteSettings()) {
            requestWriteSettings()
            return "Grant Modify System Settings for Auto-Brightness."
        }
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (enabled) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            if (enabled) "Auto-brightness enabled." else "Manual brightness enabled."
        }.getOrElse { "Could not update auto-brightness." }
    }

    fun isAutoRotate(): Boolean = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
    }.getOrDefault(false)

    fun setAutoRotate(enabled: Boolean, openSettingsIfBlocked: Boolean = true): String {
        if (!canWriteSettings()) {
            if (openSettingsIfBlocked) requestWriteSettings()
            return "Grant Modify System Settings to toggle rotation."
        }
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (enabled) 1 else 0,
            )
            if (enabled) "Auto-rotate enabled." else "Screen rotation locked."
        }.getOrElse { "Could not change auto-rotate." }
    }

    fun getScreenTimeoutMs(): Int = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000)
    }.getOrDefault(60_000)

    fun setScreenTimeoutMs(timeoutMs: Int, openSettingsIfBlocked: Boolean = true): String {
        if (!canWriteSettings()) {
            if (openSettingsIfBlocked) requestWriteSettings()
            return "Grant Modify System Settings to change screen timeout."
        }
        return runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, timeoutMs)
            val label = when {
                timeoutMs < 60_000 -> "${timeoutMs / 1000}s"
                else -> "${timeoutMs / 60_000}m"
            }
            "Screen timeout set to $label."
        }.getOrElse { "Could not update timeout." }
    }

    // ─── Haptics ───────────────────────────────────────────────────────────────────
    fun vibrate(durationMs: Long = 35L) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Vibrator::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(durationMs)
                }
            }
        }
    }

    // ─── System Panels & Settings ──────────────────────────────────────────────────
    fun openWifiPanel() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        if (!launchSettings(intent)) launchSettings(Intent(Settings.ACTION_WIFI_SETTINGS))
    }

    fun openInternetPanel() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        }
        if (!launchSettings(intent)) launchSettings(Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }

    fun openVolumePanel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (launchSettings(Intent(Settings.Panel.ACTION_VOLUME))) return
        }
        launchSettings(Intent(Settings.ACTION_SOUND_SETTINGS))
    }

    fun openBluetoothSettings() = launchSettings(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    fun openMobileDataSettings() = launchSettings(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))
    fun openHotspotSettings() {
        val samsungOrAosp = Intent().apply {
            setClassName("com.android.settings", "com.android.settings.TetherSettings")
        }
        if (!launchSettings(samsungOrAosp)) launchSettings(Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }
    fun openAirplaneSettings() = launchSettings(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
    fun openLocationSettings() = launchSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    fun openNfcSettings() = launchSettings(Intent(Settings.ACTION_NFC_SETTINGS))
    fun openDisplaySettings() = launchSettings(Intent(Settings.ACTION_DISPLAY_SETTINGS))
    fun openBatterySaverSettings() = launchSettings(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
    fun openSoundSettings() = launchSettings(Intent(Settings.ACTION_SOUND_SETTINGS))
    fun openDndSettings() = launchSettings(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    fun openAccessibilitySettings() = launchSettings(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    fun openDateSettings() = launchSettings(Intent(Settings.ACTION_DATE_SETTINGS))
    fun openStorageSettings() = launchSettings(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
    fun openAppsSettings() = launchSettings(Intent(Settings.ACTION_APPLICATION_SETTINGS))
    fun openDevOptions() = launchSettings(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
    fun openAppInfo(pkg: String) = launchSettings(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
    )
    fun openUninstall(pkg: String) = launchSettings(
        Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))
    )

    private fun launchSettings(intent: Intent): Boolean = runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    // ─── Communication & Navigation Launchers ──────────────────────────────────────
    fun dialNumber(rawNumber: String): Boolean {
        val clean = rawNumber.filter { it.isDigit() || it == '+' }
        if (clean.isEmpty()) return false
        return launchSettings(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
    }

    fun openWhatsAppDirect(rawPhone: String, message: String = ""): Boolean {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.isEmpty()) return false
        val encodedMsg = Uri.encode(message)
        val url = if (encodedMsg.isNotEmpty()) "https://wa.me/$digits?text=$encodedMsg" else "https://wa.me/$digits"
        return launchSettings(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    fun composeSms(rawPhone: String, body: String): Boolean {
        val clean = rawPhone.filter { it.isDigit() || it == '+' }
        return launchSettings(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$clean")).apply {
            putExtra("sms_body", body)
        })
    }

    fun composeEmail(to: String, subject: String, body: String): Boolean {
        return launchSettings(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(to)}")).apply {
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        })
    }

    fun openMapsSearch(query: String): Boolean {
        val q = Uri.encode(query.trim())
        val nav = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$q")).apply {
            setPackage("com.google.android.apps.maps")
        }
        return launchSettings(nav) || launchSettings(Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$q")))
    }

    fun startMapsNavigation(destination: String): Boolean {
        val q = Uri.encode(destination.trim())
        val nav = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$q")).apply {
            setPackage("com.google.android.apps.maps")
        }
        return launchSettings(nav) || openMapsSearch(destination)
    }

    fun openYouTubeSearch(query: String): Boolean {
        val q = Uri.encode(query.trim())
        val yt = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", query.trim())
        }
        return launchSettings(yt) || launchSettings(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$q")))
    }

    fun openWebSearch(query: String): Boolean = launchSettings(
        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(query.trim())}"))
    )

    fun shareText(text: String, title: String = "Share"): Boolean = launchSettings(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            },
            title,
        )
    )

    // ─── Clipboard ─────────────────────────────────────────────────────────────────
    fun readClipboard(): String = runCatching {
        clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    }.getOrDefault("")

    fun writeClipboard(text: String, label: String = "RABBIT AI") {
        runCatching { clipboard.setPrimaryClip(ClipData.newPlainText(label, text)) }
    }

    // ─── Installed Apps ────────────────────────────────────────────────────────────
    fun getInstalledApps(): List<InstalledAppItem> = runCatching {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm).toString().trim().ifEmpty { pkg }
                InstalledAppItem(label = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }.getOrDefault(emptyList())

    fun launchApp(pkg: String): Boolean = runCatching {
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        true
    }.getOrDefault(false)

    // ─── Live Diagnostics ──────────────────────────────────────────────────────────
    fun getBatterySnapshot(): BatterySnapshot {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val pct = if (level >= 0) (level * 100f / scale).roundToInt() else {
            context.getSystemService(BatteryManager::class.java)
                ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0
        }
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val source = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Charger"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> if (isCharging) "Charging" else "On Battery"
        }
        val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Weak/Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Normal"
        }
        val tempC = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty().ifBlank { "Li-ion" }
        return BatterySnapshot(pct.coerceIn(0, 100), isCharging, source, health, tempC, voltageMv, tech)
    }

    fun getStorageRamSnapshot(): StorageRamSnapshot {
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.totalBytes
        val availBytes = stat.availableBytes
        val am = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        return StorageRamSnapshot(
            storageFreeGb = availBytes / (1024.0 * 1024.0 * 1024.0),
            storageTotalGb = totalBytes / (1024.0 * 1024.0 * 1024.0),
            ramFreeMb = memInfo.availMem / (1024L * 1024L),
            ramTotalMb = memInfo.totalMem / (1024L * 1024L),
            lowMemory = memInfo.lowMemory,
        )
    }

    fun getDeviceInfo(): DeviceInfoSnapshot {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        context.getSystemService(WindowManager::class.java)?.defaultDisplay?.getRealMetrics(dm)
        val ip = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress.orEmpty()
        }.getOrDefault("").ifBlank { "Offline" }
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val net = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        return DeviceInfoSnapshot(
            model = Build.MODEL.orEmpty(),
            manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() },
            androidVersion = "Android ${Build.VERSION.RELEASE}",
            sdkInt = Build.VERSION.SDK_INT,
            abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
            resolution = "${dm.widthPixels} × ${dm.heightPixels}",
            densityDpi = dm.densityDpi,
            ipAddress = ip,
            networkType = net,
        )
    }

    // ─── A-to-Z Macro Execution ────────────────────────────────────────────────────
    suspend fun executeMacro(
        macro: MacroScenario,
        onStep: (String) -> Unit = {},
    ): String {
        val notes = mutableListOf<String>()
        suspend fun step(label: String, action: () -> Unit) {
            onStep(label)
            action()
            delay(180L)
        }
        when (macro) {
            MacroScenario.MORNING -> {
                step("Turning flashlight off") { setTorch(false) }
                step("Normal ringer mode") { setRingerMode(AudioManager.RINGER_MODE_NORMAL) }
                step("Media volume 70%") { setStreamPercent(AudioManager.STREAM_MUSIC, 70) }
                step("Ring volume 85%") { setStreamPercent(AudioManager.STREAM_RING, 85) }
                step("Brightness 80%") { if (canWriteSettings()) setBrightnessPercent(80, false) else notes += "Brightness needs permission" }
                step("Auto-rotate on") { if (canWriteSettings()) setAutoRotate(true, false) }
            }
            MacroScenario.FOCUS -> {
                step("Vibrate mode") { setRingerMode(AudioManager.RINGER_MODE_VIBRATE) }
                step("Media volume 20%") { setStreamPercent(AudioManager.STREAM_MUSIC, 20) }
                step("Brightness 55%") { if (canWriteSettings()) setBrightnessPercent(55, false) else notes += "Brightness needs permission" }
                step("Locking rotation") { if (canWriteSettings()) setAutoRotate(false, false) }
                step("Confirming") { vibrate(50L) }
            }
            MacroScenario.GAMING -> {
                step("Brightness 100%") { if (canWriteSettings()) setBrightnessPercent(100, false) else notes += "Brightness needs permission" }
                step("Media volume 85%") { setStreamPercent(AudioManager.STREAM_MUSIC, 85) }
                step("Ring vibrate") { setRingerMode(AudioManager.RINGER_MODE_VIBRATE) }
                step("Screen timeout 10m") { if (canWriteSettings()) setScreenTimeoutMs(600_000, false) }
                step("Ready to play") { vibrate(70L) }
            }
            MacroScenario.DRIVING -> {
                step("Normal ringer") { setRingerMode(AudioManager.RINGER_MODE_NORMAL) }
                step("Ring volume 100%") { setStreamPercent(AudioManager.STREAM_RING, 100) }
                step("Media volume 90%") { setStreamPercent(AudioManager.STREAM_MUSIC, 90) }
                step("Brightness 90%") { if (canWriteSettings()) setBrightnessPercent(90, false) else notes += "Brightness needs permission" }
                step("Auto-rotate on") { if (canWriteSettings()) setAutoRotate(true, false) }
            }
            MacroScenario.SLEEP -> {
                step("Turning flashlight off") { setTorch(false) }
                step("Vibrate mode") { setRingerMode(AudioManager.RINGER_MODE_VIBRATE) }
                step("Media volume 0%") { setStreamPercent(AudioManager.STREAM_MUSIC, 0) }
                step("Brightness 8%") { if (canWriteSettings()) setBrightnessPercent(8, false) else notes += "Brightness needs permission" }
                step("Screen timeout 30s") { if (canWriteSettings()) setScreenTimeoutMs(30_000, false) }
            }
            MacroScenario.BATTERY_SAVER -> {
                step("Turning flashlight off") { setTorch(false) }
                step("Brightness 10%") { if (canWriteSettings()) setBrightnessPercent(10, false) else notes += "Brightness needs permission" }
                step("Screen timeout 15s") { if (canWriteSettings()) setScreenTimeoutMs(15_000, false) }
                step("Locking rotation") { if (canWriteSettings()) setAutoRotate(false, false) }
                step("Opening Battery Saver") { openBatterySaverSettings() }
            }
            MacroScenario.MOSQUE_MEETING -> {
                step("Turning flashlight off") { setTorch(false) }
                step("Silent / Vibrate mode") {
                    if (hasDndAccess()) setRingerMode(AudioManager.RINGER_MODE_SILENT)
                    else setRingerMode(AudioManager.RINGER_MODE_VIBRATE)
                }
                step("Media volume 0%") { setStreamPercent(AudioManager.STREAM_MUSIC, 0) }
                step("Brightness 30%") { if (canWriteSettings()) setBrightnessPercent(30, false) else notes += "Brightness needs permission" }
            }
            MacroScenario.TRAVEL -> {
                step("Normal ringer") { setRingerMode(AudioManager.RINGER_MODE_NORMAL) }
                step("Ring volume 95%") { setStreamPercent(AudioManager.STREAM_RING, 95) }
                step("Media volume 75%") { setStreamPercent(AudioManager.STREAM_MUSIC, 75) }
                step("Brightness 85%") { if (canWriteSettings()) setBrightnessPercent(85, false) else notes += "Brightness needs permission" }
                step("Auto-rotate on") { if (canWriteSettings()) setAutoRotate(true, false) }
            }
        }
        vibrate(40L)
        return if (notes.isEmpty()) {
            "${macro.title} activated!"
        } else {
            "${macro.title} applied (${notes.distinct().joinToString(", ")})."
        }
    }
}
