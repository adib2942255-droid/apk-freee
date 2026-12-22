package app.shilex.android.local

/**
 * Voice navigation in India's main languages, in their own scripts (what recognisers return)
 * plus common Roman spellings: back, home, scroll down/up and cancel. English and Hindi/Hinglish are also handled by [NavRouter]'s rules.
 * Pure and unit-tested; a phrase not listed here goes on to the other rules (or Gemini).
 */
object CommandWords {
    enum class Cmd { Back, Home, Down, Up, Cancel }

    /** Phrases per command. A command matches when one phrase appears as whole words. */
    private val PHRASES: Map<Cmd, List<String>> = mapOf(
        Cmd.Back to listOf(
            // Gujarati
            "પાછળ જાઓ", "પાછા જાઓ", "પાછું જાઓ", "પાછળ જા", "પાછા જા", "pachhal jao", "pacha jao", "pachu jao",
            // Marathi
            "मागे जा", "परत जा", "मागे जा ना", "mage ja", "maage ja", "parat ja",
            // Bengali
            "পিছনে যাও", "ব্যাকে যাও", "ফিরে যাও", "পেছনে যাও", "আগের পেজে যাও", "pichone jao", "phire jao",
            // Tamil
            "பின்னால் போ", "பின்னாடி போ", "பின் செல்", "திரும்பி போ", "pinnadi po", "pinnal po",
            // Telugu
            "వెనక్కి వెళ్ళు", "వెనక్కి వెళ్లు", "వెనక్కి", "venakki vellu", "venakki",
            // Kannada
            "ಹಿಂದೆ ಹೋಗು", "ಹಿಂದಕ್ಕೆ ಹೋಗು", "hinde hogu",
            // Malayalam
            "പിന്നോട്ട് പോകൂ", "പിന്നോട്ട് പോ", "തിരികെ പോകൂ", "pinnottu po", "thirike po",
            // Punjabi
            "ਪਿੱਛੇ ਜਾਓ", "ਵਾਪਸ ਜਾਓ", "ਪਿੱਛੇ ਜਾ",
            // Urdu
            "پیچھے جاؤ", "واپس جاؤ", "پیچھے جائیں",
        ),
        Cmd.Home to listOf(
            "હોમ", "ઘરે જાઓ", "होम", "হোম", "হোমে যাও", "হোম স্ক্রিনে যাও", "ஹோம்", "முகப்பு", "హోమ్", "ಹೋమ్", "ಹೋം", "ഹോം", "ਹੋਮ", "ہوم",
        ),
        Cmd.Down to listOf(
            "નીચે કરો", "નીચે જાઓ", "નીચે સ્ક્રોલ", "સ્ક્રોલ ડાઉન", "niche karo",
            "खाली करा", "खाली जा", "खाली स्क्रोल", "khali kara", "khali ja",
            "নিচে যাও", "নিচে করো", "নিচে স্ক্রল", "নিচে স্ক্রল করো", "স্ক্রল ডাউন", "niche jao",
            "கீழே போ", "கீழே ஸ்க்ரோல்", "கீழே தள்ளு", "keezhe po",
            "కిందకి", "కిందికి స్క్రోల్", "kindaki",
            "ಕೆಳಗೆ ಹೋಗು", "ಕೆಳಗೆ ಸ್ಕ್ರಾಲ್", "kelage",
            "താഴേക്ക്", "താഴോട്ട്", "thazhekku",
            "ਥੱਲੇ ਕਰੋ", "ਹੇਠਾਂ ਜਾਓ", "ਥੱਲੇ ਜਾਓ",
            "نیچے کرو", "نیچے جاؤ",
        ),
        Cmd.Up to listOf(
            "ઉપર કરો", "ઉપર જાઓ", "ઉપર સ્ક્રોલ", "સ્ક્રોલ અપ", "upar karo",
            "वर करा", "वर जा", "वर स्क्रोल", "var kara",
            "উপরে যাও", "উপরে করো", "উপরে স্ক্রল", "উপরে স্ক্রল করো", "স্ক্রল আপ", "upore jao",
            "மேலே போ", "மேலே ஸ்க்ரோல்", "mele po",
            "పైకి", "పైకి స్క్రోల్", "paiki",
            "ಮೇಲೆ ಹೋಗು", "ಮೇಲೆ ಸ್ಕ್ರಾಲ್",
            "മുകളിലേക്ക്", "mukalilekku",
            "ਉੱਪਰ ਕਰੋ", "ਉੱਪਰ ਜਾਓ",
            "اوپر کرو", "اوپر جاؤ",
        ),
        Cmd.Cancel to listOf(
            "રદ કરો", "બંધ કરો", "રહેવા દો", "rehva do",
            "रद्द करा", "थांबा", "राहू दे", "थांब",
            "বাতিল করো", "থামো", "থেমে যাও", "বন্ধ করো", "বাতিল",
            "ரத்து செய்", "நிறுத்து", "ரத்து",
            "రద్దు చేయి", "ఆపు", "రద్దు",
            "ರದ್ದು ಮಾಡು", "ನಿಲ್ಲಿಸು", "ರದ್ದು",
            "റദ്ദാക്കൂ", "നിർത്തൂ",
            "ਰੱਦ ਕਰੋ", "ਰੁਕੋ",
            "منسوخ کرو", "رکو", "منسوخ",
        ),
    )

    /** Every script's digits (Gujarati ૩, Bengali ৩, Arabic ٣ …) → 0-9. */
    fun latinDigits(text: String): String = buildString(text.length) {
        for (c in text) {
            val zero = DIGIT_ZEROS.firstOrNull { c in it..(it + 9) }
            append(if (zero != null) '0' + (c - zero) else c)
        }
    }

    fun match(raw: String): LocalCommand? {
        val s = " " + clean(raw) + " "
        if (s.isBlank()) return null
        for (cmd in ORDER) {
            if (PHRASES.getValue(cmd).any { " ${clean(it)} " in s }) return toCommand(cmd)
        }
        return null
    }

    private fun toCommand(cmd: Cmd): LocalCommand = when (cmd) {
        Cmd.Back -> LocalCommand.Back
        Cmd.Home -> LocalCommand.Home
        Cmd.Down -> LocalCommand.Scroll(down = true)
        Cmd.Up -> LocalCommand.Scroll(down = false)
        Cmd.Cancel -> LocalCommand.Stop
    }

    private fun clean(text: String) = latinDigits(text).lowercase()
        .replace(Regex("[।॥,.?!؟،\"'()]"), " ")
        .replace(Regex("\\s+"), " ").trim()

    /** Cancel last (its words are short). */
    private val ORDER = listOf(Cmd.Back, Cmd.Home, Cmd.Down, Cmd.Up, Cmd.Cancel)

    private val DIGIT_ZEROS = listOf('०', '૦', '০', '੦', '௦', '౦', '೦', '൦', '٠', '۰', '୦')

    /**
     * The recogniser locale for the reply-language setting: Indian languages as xx-IN; Auto and
     * Hinglish as Hindi (India), Bengali defaults to bn-BD.
     */
    fun speechLocale(setting: String): String = when (setting) {
        "auto", "hinglish", "hi" -> "hi-IN"
        "en" -> "en-IN"
        "bn" -> "bn-BD"
        in INDIAN -> "$setting-IN"
        else -> setting
    }

    private val INDIAN = setOf("gu", "mr", "bn", "ta", "te", "kn", "ml", "pa", "ur", "or", "as")
}
