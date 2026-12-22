package app.shilex.android.tools

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings as AndroidSettings
import app.shilex.android.local.LocalActions
import app.shilex.android.local.LocalCommand
import org.json.JSONObject

/**
 * Device controls & supported Android Settings navigation (Phase 4):
 * - Direct API controls (volume, mute, torch, battery) via [LocalActions]
 * - Safe Android Settings page navigation (`wifi`, `bluetooth`, `display`, `sound`, `notifications`,
 *   `accessibility`, `language`, `storage`, `default_apps`, `app_info`, `battery_settings`, `network`)
 * - Honest live telemetry (`ram`, `storage_free`, `brightness_level`, `ringer_mode`, `power_save`)
 * Never falsely claims unrestricted modification of protected Android settings.
 */
object DeviceTools {
    fun all(): List<PhoneTool> = listOf(DeviceControl, DeviceSettingsTool)

    private val ACTIONS = listOf(
        "volume_set", "volume_up", "volume_down", "mute", "unmute", "torch_on", "torch_off", "battery",
    )

    private val SETTINGS_TARGETS = mapOf(
        "settings" to AndroidSettings.ACTION_SETTINGS,
        "wifi" to AndroidSettings.ACTION_WIFI_SETTINGS,
        "bluetooth" to AndroidSettings.ACTION_BLUETOOTH_SETTINGS,
        "display" to AndroidSettings.ACTION_DISPLAY_SETTINGS,
        "dark_mode" to AndroidSettings.ACTION_DISPLAY_SETTINGS,
        "sound" to AndroidSettings.ACTION_SOUND_SETTINGS,
        "notifications" to AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS,
        "accessibility" to AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS,
        "language" to AndroidSettings.ACTION_LOCALE_SETTINGS,
        "battery_settings" to AndroidSettings.ACTION_BATTERY_SAVER_SETTINGS,
        "storage" to AndroidSettings.ACTION_INTERNAL_STORAGE_SETTINGS,
        "default_apps" to AndroidSettings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,
        "network" to AndroidSettings.ACTION_WIRELESS_SETTINGS,
        "date_time" to AndroidSettings.ACTION_DATE_SETTINGS,
        "app_info" to AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
        "apps" to AndroidSettings.ACTION_APPLICATION_SETTINGS,
        "security" to AndroidSettings.ACTION_SECURITY_SETTINGS,
    )

    private object DeviceControl : PhoneTool {
        override val name = "device_control"

        override fun declaration() = Schema.function(
            name,
            "Phone controls: media volume (set a percent, up, down), mute or unmute (calls vibrate while muted), " +
                "flashlight on or off, and battery level and charging.",
            Schema.string("action", "What to do.", required = true, choices = ACTIONS),
            Schema.integer("percent", "For volume_set: 0 to 100."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val command = command(args.text("action"), args.optInt("percent", -1))
                ?: return Results.failed("bad_action", "Ask what to change: volume, mute, flashlight or battery.")
            val result = LocalActions(host.context).run(command)
            return Results.done(result.reply.ifEmpty { "Done." })
        }
    }

    private object DeviceSettingsTool : PhoneTool {
        override val name = "device_settings"

        override fun declaration() = Schema.function(
            name,
            "Opens Android-supported system settings screens (wifi, bluetooth, display, dark_mode, sound, notifications, " +
                "accessibility, language, battery_settings, storage, default_apps, network, date_time, apps, security, app_info) " +
                "OR reads device status (status, ram, storage_free, brightness, ringer). Never claims restricted OS settings were changed silently.",
            Schema.string("target", "Settings page or status key.", required = true, choices = SETTINGS_TARGETS.keys.toList() + listOf("status", "ram", "storage_free", "brightness", "ringer")),
            Schema.string("package_name", "Optional package name when target is app_info or notifications."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val target = args.text("target").lowercase().trim()
            val ctx = host.context

            when (target) {
                "status" -> return Results.done(readDeviceStatusSummary(ctx))
                "ram" -> return Results.done(readRamSummary(ctx))
                "storage_free" -> return Results.done(readStorageSummary())
                "brightness" -> {
                    val level = runCatching { AndroidSettings.System.getInt(ctx.contentResolver, AndroidSettings.System.SCREEN_BRIGHTNESS) }.getOrNull()
                    return if (level != null) {
                        val pct = ((level / 255f) * 100f).toInt().coerceIn(0, 100)
                        Results.done("Screen brightness is about $pct%. To adjust it directly, open display settings.")
                    } else {
                        Results.done("Could not read brightness level directly. Opening display settings is recommended.")
                    }
                }
                "ringer" -> {
                    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    val mode = when (am?.ringerMode) {
                        AudioManager.RINGER_MODE_SILENT -> "Silent"
                        AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
                        else -> "Normal"
                    }
                    return Results.done("Ringer mode is currently $mode.")
                }
            }

            val action = SETTINGS_TARGETS[target]
                ?: return Results.failed("unknown_target", "Unsupported settings page '$target'.")
            val pkg = args.text("package_name").ifBlank { ctx.packageName }
            val intent = when (target) {
                "app_info" -> Intent(action, Uri.parse("package:$pkg"))
                "notifications" -> Intent(action).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, pkg)
                else -> Intent(action)
            }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            val label = target.replace('_', ' ').replaceFirstChar { it.uppercase() } + " Settings"
            return host.openApp(
                intent,
                label,
                "Opened $label. Because Android protects system toggles, complete any restricted change there if needed.",
            )
        }
    }

    fun readRamSummary(context: Context): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return "RAM status unavailable."
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val totalGb = info.totalMem / (1024.0 * 1024.0 * 1024.0)
        val availGb = info.availMem / (1024.0 * 1024.0 * 1024.0)
        return "RAM: ${String.format("%.1f", availGb)} GB free of ${String.format("%.1f", totalGb)} GB."
    }

    fun readStorageSummary(): String = runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        val freeGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
        val totalGb = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)
        "Storage: ${String.format("%.1f", freeGb)} GB free of ${String.format("%.1f", totalGb)} GB."
    }.getOrDefault("Storage status unavailable.")

    fun readDeviceStatusSummary(context: Context): String {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val save = if (pm?.isPowerSaveMode == true) "Battery Saver ON" else "Battery Saver OFF"
        return listOf(readRamSummary(context), readStorageSummary(), save).joinToString(" · ")
    }

    /** The tool's action → the shared command; null when it can't be done as asked. */
    fun command(action: String, percent: Int): LocalCommand? = when (action) {
        "volume_set" -> if (percent in 0..100) LocalCommand.SetVolume(percent) else null
        "volume_up" -> LocalCommand.StepVolume(true)
        "volume_down" -> LocalCommand.StepVolume(false)
        "mute" -> LocalCommand.Mute(true)
        "unmute" -> LocalCommand.Mute(false)
        "torch_on" -> LocalCommand.Torch(true)
        "torch_off" -> LocalCommand.Torch(false)
        "battery" -> LocalCommand.Battery
        else -> null
    }
}
