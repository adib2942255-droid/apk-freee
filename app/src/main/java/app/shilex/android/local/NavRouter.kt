package app.shilex.android.local

/**
 * Voice navigation in English, Hindi and Hinglish: back, home, scroll, tapping a named button,
 * YouTube and turning hands-free off. Runs before [LocalRouter]'s other rules. Pure.
 * Anything not clearly one of these returns null.
 */
object NavRouter {
    fun match(raw: String): LocalCommand? {
        // Checked before clean(), which drops "Shilex" from the start and end of what was said.
        if (turnOff(raw)) return LocalCommand.TurnOff
        val s = clean(raw)
        // Dictation and messages are content, never navigation: "send mummy go back", "type scroll down".
        if (DICTATION.containsMatchIn(s)) return if (Regex("^(tap|press|click|select) ").containsMatchIn(s)) tapLabel(s) else null
        CommandWords.match(raw)?.let { return it }
        if (s.isEmpty()) return null
        // Scrolling by keyword only for short commands: a long sentence that mentions "down" is not one.
        val short = s.split(" ").size <= SHORT_WORDS
        return handsFreeOff(s) ?: stopListening(s) ?: help(s) ?: skipAd(s) ?: video(s) ?: back(s) ?: home(s) ?: (if (short || (has(s, "scroll") && s.split(" ").size <= 8)) scroll(s) else null) ?: tapLabel(s)
    }

    /** Lower case Latin, Devanagari transliterated, numbers as digits, wake phrase and politeness dropped. */
    fun clean(raw: String): String {
        val words = app.shilex.android.Branding.callName(HindiWords.latin(raw))
            .lowercase().replace(Regex("[^a-z0-9 ]"), " ").trim().replace(Regex("\\s+"), " ")
        var s = " ${LocalRouter.numbers(words)} "
        for (lead in listOf(
            "hey rabbit ai", "hi rabbit ai", "ok rabbit ai", "okay rabbit ai", "rabbit ai",
            "hey rabbit", "hi rabbit", "ok rabbit", "okay rabbit", "yeah rabbit", "rabbit",
            "hey rin ai", "hi rin ai", "ok rin ai", "okay rin ai", "rin ai",
            "hey rin", "hi rin", "ok rin", "okay rin", "yeah rin", "run rin", "rin",
            "hey shilex", "hi shilex", "ok shilex", "okay shilex", "yeah shilex", "a shilex", "shilex",
            "hey jarvis", "hi jarvis", "ok jarvis", "okay jarvis", "jarvis",
        )) {
            if (s.startsWith(" $lead ")) s = s.removePrefix(" $lead")
        }
        for (filler in listOf("please", "plz", "zara", "jara", "ji", "can you", "could you")) s = s.replace(" $filler ", " ")
        // A trailing "rabbit", "rin", "shilex", or "jarvis" adds nothing.
        s = s.replace(Regex(" (hey )?(rabbit|rin|shilex|jarvis) $"), " ")
        // Spellings recognisers use for the same Hindi words: "dabaao", "vapas", "neeche screen karo".
        s = s.replace(Regex(" (dabaao|dabaaon|dabaye|dabaiye|dabaa do|dabao na) "), " dabao ")
        s = s.replace(Regex(" (vapas|vaapas|waapas|wapis|vapis) "), " wapas ")
        s = s.replace(Regex(" (paanch|paach|panch|paanc) "), " 5 ")
        s = s.replace(Regex(" (neeche|niche|nichay|neechay|nichhe|neche|upar|oopar|uper|upper|ooper|uppar) (screen|skrin|scrin|scroll|skrol|scrol) "), " $1 scroll ")
        return s.replace(Regex("\\s+"), " ").trim()
    }

    private fun has(s: String, vararg words: String) = words.any { Regex("\\b$it\\b").containsMatchIn(s) }

    private fun handsFreeOff(s: String): LocalCommand? =
        if (has(s, "hands free", "handsfree", "hand free", "wake word", "mic", "microphone", "mike") && has(s, "off", "band", "stop", "disable", "bandh")) {
            LocalCommand.HandsFreeOff
        } else {
            null
        }

    /** "Turn off Rin", "Rin off", "Rin band karo", plus legacy Shilex/Jarvis aliases. */
    fun turnOff(raw: String): Boolean {
        val s = app.shilex.android.Branding.callName(HindiWords.latin(raw)).lowercase()
            .replace(Regex("[^a-z ]"), " ").replace(Regex("\\s+"), " ").trim()
            .removePrefix("yeah ").removePrefix("hey ").removePrefix("okay ").removePrefix("ok ")
        return TURN_OFF.matches(s)
    }

    /** [turnOff] on the last few words: a running transcript ("…room talk… Shilex band karo"). */
    fun endsWithTurnOff(said: String): Boolean {
        val words = said.trim().split(Regex("\\s+"))
        return (2..minOf(6, words.size)).any { n -> turnOff(words.takeLast(n).joinToString(" ")) }
    }

    /** "stop listening", "sunna band karo", "mat suno": this turn ends. */
    private fun stopListening(s: String): LocalCommand? =
        if (STOP_LISTENING.matches(s)) LocalCommand.StopListening else null

    private fun help(s: String): LocalCommand? =
        if (Regex("^(help|help me|madad|madad karo|sahayata|what can i say|kya bol sakta hoon|commands)$").matches(s)) LocalCommand.Help else null

    /**
     * "tap Subscribe", "press sign in", "click on settings", "Subscribe dabao", "sign in pe tap karo".
     * Needs a tap word; "open X" stays an app.
     */
    private fun tapLabel(s: String): LocalCommand? {
        val lead = Regex("^(?:tap|press|click|select)(?: on)? (.+)$").matchEntire(s)?.groupValues?.get(1)
        val tail = Regex("^(.+?) (?:button )?(?:dabao|daba do|pe tap karo|par tap karo|pe click karo|par click karo|tap karo|click karo|press karo)$").matchEntire(s)?.groupValues?.get(1)
        val label = (lead ?: tail)?.removeSuffix(" button")?.trim().orEmpty()
        return if (label.length in 2..40 && label.split(" ").size <= 5) LocalCommand.TapLabel(label) else null
    }

    /**
     * "open YouTube and play a video", "YouTube pe kesariya chalao", "play Sourav Joshi vlog",
     * "Sourav Joshi ka vlog chalao", "play the Pushpa trailer": YouTube is named, or the thing to
     * play is clearly a video (vlog, trailer, episode…). Songs and music stay with the music app.
     */
    private fun video(s: String): LocalCommand? {
        val named = has(s, "youtube")
        if (!named && (!has(s, *VIDEO_WORDS) || has(s, *SONG_WORDS))) return null
        if (!has(s, "play", "chalao", "chala", "lagao", "laga", "dikhao", "dikha", "video", "search", "dhundo", "watch", "dekhna", "dekho")) return null
        val query = s
            .replace(Regex("\\b(open|kholo|khol|and|aur|then|phir|youtube|on|pe|par|me|mein|play|chalao|chala|lagao|laga|dikhao|dikha|search|dhundo|watch|dekhna|dekho|hai|for|karo|kar|do|de|the|ek|koi|any|some|ka|ki|ke|wala|wali|mujhe|i|want|to)\\b"), " ")
            .replace(Regex("\\b(a|an)\\b"), " ")
            .replace(Regex("\\b(videos?)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return LocalCommand.PlayVideo(query)
    }

    /**
     * "skip ad", "skip ads", "skip the ad", "ad skip karo", "add hatao", "vigyapan hatao", "स्किप करो",
     * and a bare "skip" (which falls back to Next when no ad is on screen).
     */
    private fun skipAd(s: String): LocalCommand? {
        if (s in SKIPS || SKIP_SOUNDS.matches(s)) return LocalCommand.SkipAd
        val ad = has(s, *AD_WORDS)
        return if (ad && has(s, "skip", "skeep", "escape", "hatao", "hata", "band", "close", "remove", "nikalo")) LocalCommand.SkipAd else null
    }

    private fun back(s: String): LocalCommand? =
        if (s in BACKS || Regex("^(go |jao )?(back|peeche|pichhe|piche|wapas)( jao| chalo| jaiye| karo| ja)?$").matches(s)) LocalCommand.Back else null

    private fun home(s: String): LocalCommand? =
        if (Regex("^(go )?(to )?(home|home screen|ghar)( screen)?( pe| par)?( jao| chalo| le chalo)?$").matches(s)) LocalCommand.Home else null

    /**
     * "scroll down", "neeche karo", "upar jao". Indian-English recognisers write "ऊपर करो" as
     * "open karo" / "upper karo" and "नीचे" as "niche" / "nichay"; with nothing to open, "open
     * karo" means up here.
     */
    private fun scroll(s: String): LocalCommand? {
        if (s in UP_SOUNDS) return LocalCommand.Scroll(down = false)
        if (s in DOWN_SOUNDS) return LocalCommand.Scroll(down = true)
        if (!has(s, "scroll", *DOWN_WORDS, *UP_WORDS)) return null
        val up = has(s, "up", "back", *UP_WORDS)
        val down = has(s, "down", "more", "aage", *DOWN_WORDS)
        return when {
            has(s, "scroll") -> LocalCommand.Scroll(down = !up || down)
            up && has(s, "jao", "karo", "chalo", "kar", "ja") -> LocalCommand.Scroll(down = false)
            down && has(s, "jao", "karo", "chalo", "kar", "ja") -> LocalCommand.Scroll(down = true)
            else -> null
        }
    }

    private val AD_WORDS = arrayOf("ad", "ads", "add", "adds", "advert", "advertisement", "advertisements", "vigyapan", "vigyaapan", "commercial")
    /** How the test phone's recogniser writes "skip ad": "skip at", "skip 8", "skip ahead", "skipad". */
    private val SKIP_SOUNDS = Regex("^(skip|skeep|escape|ski)( ?(a|at|8|eight|and|ahead|head|edd|ed|add|ads|adds|ad|it|the|that|this|kar|karo|do))*$")
    private val SKIPS = setOf("skip", "skip it", "skip karo", "skip kar do", "skip kardo", "skip kijiye", "skip this", "skip that")
    private val VIDEO_WORDS = arrayOf(
        "video", "videos", "vlog", "vlogs", "blog", "blogs", "trailer", "teaser", "episode", "episodes", "podcast",
        "tutorial", "unboxing", "review", "highlights", "comedy", "standup", "news", "web series", "cartoon", "movie",
    )
    /** Not a video: music stays with the music app, tickets with booking. */
    private val SONG_WORDS = arrayOf(
        "song", "songs", "gaana", "gana", "gaane", "music", "bhajan", "album", "ticket", "tickets", "book", "booking",
    )
    private val UP_WORDS = arrayOf("upar", "oopar", "uper", "upper", "ooper", "uppar")
    private val DOWN_WORDS = arrayOf("neeche", "niche", "nichay", "neechay", "nichhe", "neche")
    private val UP_SOUNDS = setOf("open karo", "open kar", "open kar do", "up", "go up", "page up", "upar", "upper")
    private val DOWN_SOUNDS = setOf("down", "go down", "page down", "neeche", "niche")

    private val TURN_OFF = Regex(
        "^(turn off (rabbit|rin|shilex)|(rabbit|rin|shilex) of|(rabbit|rin|shilex) banker or|(rabbit|rin|shilex) band crow|switch off (rabbit|rin|shilex)|shut down (rabbit|rin|shilex)|(rabbit|rin|shilex) off|(rabbit|rin|shilex) turn off|(rabbit|rin|shilex) switch off|turn (rabbit|rin|shilex) off|" +
            "(rabbit|rin|shilex) band karo|(rabbit|rin|shilex) band kar do|(rabbit|rin|shilex) band|(rabbit|rin|shilex) ko band karo|(rabbit|rin|shilex) ko band kar do|(rabbit|rin|shilex) bandh karo|" +
            "(rabbit|rin|shilex) band ho jao|(rabbit|rin|shilex) bandh ho jao|(rabbit|rin|shilex) band ho ja|(rabbit|rin|shilex) bandh ho ja|band ho jao (rabbit|rin|shilex)|bandh ho jao (rabbit|rin|shilex)|" +
            "(rabbit|rin|shilex) bandh|(rabbit|rin|shilex) bund karo|(rabbit|rin|shilex) bund ho jao|bondho koro (rabbit|rin|shilex)|(rabbit|rin|shilex) bondho koro)$",
    )
    private val STOP_LISTENING = Regex(
        "^(stop listening|stop listening now|you can stop listening|sunna band karo|sunna band kar do|sunna band|mat suno|ab mat suno|listening band karo|stop sunna|shona bondho koro|bondho koro|chup koro)$",
    )
    /** Words that mark dictation or a message: the rest is content, not a command. */
    private val DICTATION = Regex("\\b(type|write|likho|likh do|dictate|message|msg|text to|send|bhejo|saying|that says|reply|bolo ki|ko bolo|whatsapp|sms|email)\\b")

    private const val SHORT_WORDS = 5
    private val BACKS = setOf(
        "back", "go back", "peeche", "peeche jao", "wapas", "wapas jao", "back jao", "piche jao", "pichhe jao", "pichhe",
        "piche", "peechay jao", "pichay jao", "peche jao", "wapas chalo", "back karo", "go back please", "previous screen",
    )
}
