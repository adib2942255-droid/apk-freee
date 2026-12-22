package app.shilex.android.data

import android.content.Context

/**
 * Privacy-first local usage counters (no external analytics SDK, no audio, words, contacts,
 * messages, screen contents, labels, or keys ever leave the phone). [Allowlist] is preserved
 * for strict event allowlisting and unit tests.
 */
object UsageStats {
    object Allowlist {
        const val COMMAND_DONE = "command_done"
        const val TASK_DONE = "task_done"
        const val AD_FREE_VERIFIED = "ad_free_verified"
        const val HANDS_FREE = "hands_free_set"

        val COMMANDS = setOf(
            "Volume", "Mute", "Unmute", "Music: play", "Music: pause", "Music: next", "Music: previous", "Flashlight",
            "Battery", "Time", "Date", "Timer", "Alarm", "Open app", "Stop", "Back", "Home", "Scroll",
            "YouTube", "Skip ad", "Hands-free off", "Gemini request", "AI request",
        )
        val DURATIONS = listOf(2_000L to "under_2s", 5_000L to "2_5s", 15_000L to "5_15s", 60_000L to "15_60s")

        fun duration(ms: Long): String = DURATIONS.firstOrNull { ms < it.first }?.second ?: "over_60s"

        fun command(label: String): String = when {
            label in COMMANDS -> label
            label.startsWith("Open ") -> "Open app"
            label.startsWith("Music: ") -> "Music: play"
            else -> "Other"
        }

        fun clean(event: String, params: Map<String, String>): Map<String, String>? {
            val allowed = when (event) {
                COMMAND_DONE, TASK_DONE -> mapOf(
                    "command" to COMMANDS + "Other",
                    "engine" to setOf("local", "gemini", "openai", "claude"),
                    "result" to setOf("ok", "failed"),
                    "duration" to DURATIONS.map { it.second }.toSet() + "over_60s",
                )
                AD_FREE_VERIFIED -> mapOf("store" to setOf("play"))
                HANDS_FREE -> mapOf("on" to setOf("true", "false"))
                else -> return null
            }
            return params.filter { (k, v) -> allowed[k]?.contains(v) == true }
        }
    }

    fun commandDone(context: Context, label: String, local: Boolean, ok: Boolean, ms: Long) {
        if (Settings(context).analyticsConsent != true) return
        val clean = Allowlist.clean(
            Allowlist.COMMAND_DONE,
            mapOf(
                "command" to Allowlist.command(label),
                "engine" to if (local) "local" else "gemini",
                "result" to if (ok) "ok" else "failed",
                "duration" to Allowlist.duration(ms),
            ),
        ) ?: return
        val prefs = context.getSharedPreferences("rin_usage", Context.MODE_PRIVATE)
        val total = prefs.getInt("total_commands", 0) + 1
        prefs.edit().putInt("total_commands", total).putString("last_command", clean["command"]).apply()
    }

    fun geminiDone(context: Context, reason: String, ms: Long) =
        commandDone(context, "Gemini request", local = false, ok = reason !in setOf("connection lost", "mic busy", "mic permission refused"), ms = ms)

    fun adFreeVerified(context: Context) = Unit

    fun applyConsent(context: Context) {
        if (Settings(context).analyticsConsent != true) {
            context.getSharedPreferences("rin_usage", Context.MODE_PRIVATE).edit().clear().apply()
        }
    }
}
