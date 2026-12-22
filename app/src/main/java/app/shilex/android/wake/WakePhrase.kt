package app.shilex.android.wake

import app.shilex.android.Branding

/**
 * Wake and stop phrase normalization and matching for RABBIT AI.
 * Supports: "Hey Rin", "Hello Rin", "Hi Rin", "Ok Rin", "Hey Rabbit", "হেই রিন", "হ্যালো রিন", "রিন শুনো".
 * Stop Phrases: "Rin stop", "Rin off", "Rin bondho", "রিন অফ", "রিন বন্ধ", "বন্ধ হয়ে যাও", "Stop listening".
 */
object WakePhrase {
    val PHRASE = "Hey ${Branding.ASSISTANT_NAME}"

    private val OPENERS = setOf("hey", "hi", "hay", "a", "ok", "okay", "he", "yeah", "hello", "run", "arey")
    private val ALIASES = setOf("rabbit", "rin", "reen", "rinn", "ai", "shilex", "shy", "lex", "jarvis")

    private val WAKE_PREFIXES = listOf(
        "hey rabbit", "hi rabbit", "hello rabbit", "ok rabbit", "okay rabbit", "rabbit",
        "hey rin", "ok rin", "okay rin", "hi rin", "hello rin", "hey reen", "ok reen", "rin",
        "হেই রিন", "হ্যালো রিন", "রিন শুনো", "রিন",
        "হেই র‍্যাবিট", "হ্যালো র‍্যাবিট", "র‍্যাবিট শুনো", "র‍্যাবিট",
        "হেই র‌্যাবিট", "হ্যালো র‌্যাবিট", "র‌্যাবিট শুনো", "র‌্যাবিট",
    )
    private val STOP_PHRASES = listOf(
        "rin stop",
        "stop rin",
        "rin off",
        "rin bondho",
        "rin turn off",
        "turn off rin",
        "rabbit stop",
        "stop rabbit",
        "rabbit off",
        "rabbit bondho",
        "rabbit turn off",
        "turn off rabbit",
        "stop listening",
        "rin sleep",
        "rabbit sleep",
        "রিন থামো",
        "রিন বন্ধ",
        "রিন অফ",
        "র‍্যাবিট থামো",
        "র‍্যাবিট বন্ধ",
        "র‍্যাবিট অফ",
        "র‌্যাবিট বন্ধ",
        "র‌্যাবিট অফ",
        "বন্ধ হয়ে যাও",
        "বন্ধ হয়ে যাও",
    )

    private fun normalize(text: String): String =
        Branding.callName(app.shilex.android.local.HindiWords.latin(text))
            .lowercase()
            .replace(Regex("[^a-z0-9\\u0980-\\u09FF ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** True if [text] is only the assistant's name, with nothing asked. */
    fun onlyThePhrase(text: String): Boolean {
        val normalized = normalize(text)
        val words = normalized.split(" ").filter { it.isNotEmpty() }
        return words.isNotEmpty() && words.size <= 3 && words.all { it in OPENERS || it in ALIASES }
    }

    /** True if finalized speech [text] contains a valid wake phrase. */
    fun matchesWake(text: String): Boolean {
        val rawLower = text.lowercase().trim()
        if (WAKE_PREFIXES.any { it.any { c -> c in '\u0980'..'\u09FF' } && it in rawLower }) return true
        val norm = normalize(text)
        if (norm.isEmpty()) return false
        if (onlyThePhrase(norm)) return true
        return WAKE_PREFIXES.any { prefix ->
            val p = normalize(prefix)
            p.isNotEmpty() && (norm == p || norm.startsWith("$p ") || " $p " in " $norm ")
        }
    }

    /** True if [text] asks the assistant to stop listening. */
    fun matchesStop(text: String): Boolean {
        val rawLower = text.lowercase().trim()
        if (STOP_PHRASES.any { it.any { c -> c in '\u0980'..'\u09FF' } && it in rawLower }) return true
        val norm = normalize(text)
        if (norm.isEmpty()) return false
        return STOP_PHRASES.any { stop ->
            val s = normalize(stop)
            s.isNotEmpty() && (norm == s || norm.startsWith("$s ") || norm.endsWith(" $s") || " $s " in " $norm ")
        }
    }
}
