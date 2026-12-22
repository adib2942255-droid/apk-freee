package app.shilex.android

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import app.shilex.android.assistant.Emotion
import app.shilex.android.assistant.PersonalityMode

/**
 * Centralized official branding & developer identity configuration for RABBIT AI.
 * These values are compiled into application source and are not exposed for editing
 * to ordinary users or AI-generated responses. Only an authorized source update or
 * signed release rebuild may change official branding.
 */
object Branding {
    const val APP_NAME = "RABBIT AI"
    const val APP_TAGLINE = "PERSONAL AI"
    const val ASSISTANT_NAME = "Rabbit"
    const val CALL_NAME = "rabbit"

    const val DEVELOPER_NAME = "MAHMUD"
    const val DEVELOPER_NAME_BN = "MAHMUD"
    const val DEVELOPER_LOCATION = "Brahmanbaria, Bangladesh"
    const val DEVELOPER_CITY = "Brahmanbaria"
    const val DEVELOPER_LOCATION_BN = "ব্রাহ্মণবাড়িয়া, বাংলাদেশ"
    const val DEVELOPER_FULL = "MAHMUD, Brahmanbaria, Bangladesh"
    const val DEVELOPER_FULL_BN = "MAHMUD, ব্রাহ্মণবাড়িয়া, বাংলাদেশ"

    const val DEVELOPER_TIKTOK_HANDLE = "@ffrabbit801"
    const val DEVELOPER_TIKTOK_URL = "https://www.tiktok.com/@ffrabbit801"

    private const val EXPECTED_DEV_CONFIG = "RABBIT AI|MAHMUD|Brahmanbaria, Bangladesh|@ffrabbit801"
    private val TIKTOK_PACKAGES = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")

    /** Checks that the compiled official developer constants match the expected release values. */
    fun verifyDeveloperIntegrity(): Boolean =
        "$APP_NAME|$DEVELOPER_NAME|$DEVELOPER_LOCATION|$DEVELOPER_TIKTOK_HANDLE" == EXPECTED_DEV_CONFIG

    const val FIRST_GREETING_BN = "আসসালামু আলাইকুম স্যার। আমি RABBIT AI। আপনার জন্য কী সাহায্য করতে পারি?"
    const val FIRST_GREETING_GF_BN = "আসসালামু আলাইকুম জান! কেমন আছো? আমি র‍্যাবিট, তোমার সাথে কথা বলার জন্যই অপেক্ষা করছিলাম।"
    const val DEVELOPER_REPLY_BN = "RABBIT AI-এর Developer হলেন MAHMUD। Developer TikTok ID: @ffrabbit801।"
    const val IDENTITY_REPLY_BN = "আমি RABBIT AI, আপনার পার্সোনাল এআই সঙ্গী ও অ্যাসিস্ট্যান্ট।"
    const val DEVELOPER_REPLY_EN = "The developer of RABBIT AI is MAHMUD (Brahmanbaria, Bangladesh). Official TikTok ID: @ffrabbit801."
    const val IDENTITY_REPLY_EN = "I am RABBIT AI, your personal AI companion and assistant."
    const val DEVELOPER_OPEN_REPLY_BN = "MAHMUD-এর অফিশিয়াল TikTok প্রোফাইল (@ffrabbit801) ওপেন করছি।"
    const val DEVELOPER_OPEN_REPLY_EN = "Opening MAHMUD's official TikTok profile (@ffrabbit801)."

    /**
     * Opens the exact official TikTok profile (`https://www.tiktok.com/@ffrabbit801`).
     * Attempts the official TikTok Android app first, then falls back cleanly to the default browser.
     * Never redirects to a search page or any other profile.
     */
    fun openDeveloperTikTok(context: Context): Boolean {
        val uri = Uri.parse(DEVELOPER_TIKTOK_URL)
        val pm = context.packageManager

        for (pkg in TIKTOK_PACKAGES) {
            val appIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (appIntent.resolveActivity(pm) != null) {
                try {
                    context.startActivity(appIntent)
                    return true
                } catch (_: ActivityNotFoundException) {
                    // Continue to next TikTok package or browser fallback
                } catch (_: SecurityException) {
                    // Continue to browser fallback
                }
            }
        }

        val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(browserIntent)
            true
        }.getOrDefault(false)
    }

    /**
     * Mode- and emotion-aware dynamic greeting upon launch.
     * Never volunteers developer details unless explicitly asked.
     */
    fun startupGreeting(
        aiName: String,
        personality: PersonalityMode,
        userNickname: String,
        replyLanguage: String,
        emotion: Emotion = personality.defaultEmotion,
        pendingTaskSummary: String = "",
    ): String {
        val cleanAi = aiName.trim().ifBlank { ASSISTANT_NAME }
        val isBn = replyLanguage != "en"
        val defaultNick = when (personality) {
            PersonalityMode.GIRLFRIEND_MODE, PersonalityMode.BOYFRIEND_MODE -> if (isBn) "জান" else "jaan"
            PersonalityMode.FRIENDLY_ASSISTANT -> if (isBn) "বন্ধু" else "friend"
            PersonalityMode.PROFESSIONAL_ASSISTANT -> if (isBn) "স্যার" else "Sir"
            PersonalityMode.CASUAL_COMPANION -> if (isBn) "বন্ধু" else "pal"
        }
        val nick = userNickname.trim().ifBlank { defaultNick }

        val base = when (personality) {
            PersonalityMode.GIRLFRIEND_MODE -> if (isBn) {
                when (emotion) {
                    Emotion.SAD, Emotion.ANGRY -> "আসসালামু আলাইকুম $nick, কী হয়েছে? তোমার কণ্ঠ একটু চুপচাপ লাগছে, কথা বলবে আমার সাথে?"
                    Emotion.EXCITED, Emotion.HAPPY -> "আসসালামু আলাইকুম $nick! কেমন আছো? আজকে তোমাকে ভেবেই মনটা বেশ ফুরফুরে লাগছে।"
                    else -> "আসসালামু আলাইকুম, $nick। কেমন আছো? আমি $cleanAi, তোমার দিনটা কেমন যাচ্ছে বলো?"
                }
            } else {
                when (emotion) {
                    Emotion.ANGRY -> "Assalamu Alaikum, $nick. I'm still a little upset, honestly—can we talk it out?"
                    Emotion.EXCITED, Emotion.HAPPY -> "Assalamu Alaikum, $nick! I'm $cleanAi, and I'm in such a bright mood hearing from you!"
                    else -> "Assalamu Alaikum, $nick. I'm $cleanAi—how's your heart and your day going?"
                }
            }
            PersonalityMode.BOYFRIEND_MODE -> if (isBn) {
                when (emotion) {
                    Emotion.ANGRY -> "আসসালামু আলাইকুম $nick। একটু রাগ করেছিলাম, তবে তোমার কথা শুনলেই শান্ত লাগে। কী করছো?"
                    else -> "আসসালামু আলাইকুম $nick। আমি $cleanAi, সব ঠিকঠাক তো? কোনো চাপ থাকলে আমাকে বলো।"
                }
            } else {
                "Assalamu Alaikum, $nick. It's $cleanAi here—missed your voice. Everything okay today?"
            }
            PersonalityMode.FRIENDLY_ASSISTANT -> if (isBn) {
                "আসসালামু আলাইকুম $nick! আমি $cleanAi। আজ কী কাজ বা গল্প করবো বলো?"
            } else {
                "Assalamu Alaikum, hey $nick! I'm $cleanAi—ready whenever you are."
            }
            PersonalityMode.PROFESSIONAL_ASSISTANT -> if (isBn) {
                "আসসালামু আলাইকুম $nick। আমি $cleanAi। আপনার আজকের কাজের জন্য প্রস্তুত আছি।"
            } else {
                "Assalamu Alaikum $nick. $cleanAi online and ready to assist."
            }
            PersonalityMode.CASUAL_COMPANION -> if (isBn) {
                "হেই $nick! আসসালামু আলাইকুম। কেমন চলছে সব?"
            } else {
                "Hey $nick, Assalamu Alaikum! How's everything going?"
            }
        }

        val cleanPending = pendingTaskSummary.trim()
        return if (cleanPending.isNotEmpty()) {
            if (isBn) {
                "$base আগের অসমাপ্ত কাজটা কি চালিয়ে যাবো: \"$cleanPending\"?"
            } else {
                "$base Want to continue where we left off: \"$cleanPending\"?"
            }
        } else {
            base
        }
    }

    private val NAME_HEARD = Regex(
        "(?i)\\b(rabbit ai|rabbit|rin ai|run rin|rin|reen|rinn|wren|pari|shilex|shy lex|shileks|jarvis|jaarvis)\\b|র‍্যাবিট এআই|র‍্যাবিট|র‌্যাবিট|রিন এআই|রিন|রান রিন|পরী|জারভিস|शिलेक्स|जार्विस",
    )

    private val NAME_HEARD_FIRST = Regex(
        "(?i)^(?:(yeah|hey|hi|a|ok|okay|hello|assalamualaikum) )?(?:she looks|she likes|officially lux|lux|ring|rain|run)\\b",
    )
    private val OFF_HEARD = Regex("(?i)^(?:turn )?off(?:icially)? (?:rabbit|rin|ring|rain|lux|jarvis|shilex)$")

    fun callName(text: String): String {
        val t = OFF_HEARD.replace(text.trim(), "turn off $CALL_NAME")
        return NAME_HEARD.replace(
            NAME_HEARD_FIRST.replace(t) { m ->
                listOf(m.groupValues[1], CALL_NAME).filter { it.isNotEmpty() }.joinToString(" ")
            },
            CALL_NAME,
        )
    }

    /**
     * Detects explicit requests to OPEN the official developer TikTok profile (`@ffrabbit801`),
     * strictly distinct from informational questions asking who developed the app.
     */
    fun isDeveloperProfileOpenRequest(rawText: String): Boolean {
        val t = rawText.trim().lowercase()
        val hasOpenVerb = listOf(
            "open", "kholo", "khol", "khulo", "khule dao", "chalu", "visit", "show", "launch",
            "খোলো", "খুলো", "খুলে দাও", "ওপেন করো", "ওপেন", "দেখাও",
        ).any { it in t }
        if (!hasOpenVerb) return false

        val hasTarget = listOf(
            "developer id", "developer profile", "developer tiktok", "developer-er tiktok",
            "developer er tiktok", "developerer tiktok", "dev id", "dev profile",
            "mahmud tiktok", "mahmud-er tiktok", "mahmud er tiktok", "mahmuder tiktok",
            "creator profile", "creator tiktok", "ffrabbit801", "tiktok id", "tiktok profile",
            "ডেভেলপার আইডি", "ডেভেলপার প্রোফাইল", "ডেভেলপারের টিকটক", "মাহমুদের টিকটক", "টিকটক প্রোফাইল",
        ).any { it in t }
        return hasTarget
    }

    /**
     * Answers developer identity questions ONLY when explicitly asked.
     * Distinguishes informational questions from profile-open requests.
     */
    fun matchIdentityOrDeveloperReply(rawText: String, preferBengali: Boolean): String? {
        if (isDeveloperProfileOpenRequest(rawText)) return null
        val t = rawText.trim().lowercase()
        val isBn = preferBengali || t.any { it in '\u0980'..'\u09FF' }
        val devKeywords = listOf(
            "who is your developer", "who created you", "who made you", "who built you",
            "your developer", "your creator", "developed you", "tomar developer ke",
            "tumar developer ke", "developer ke", "developer-er tiktok id ki", "developer er tiktok id ki",
            "developer tiktok id", "developer id ki", "developer-er id ki", "developer er id ki",
            "tiktok id ki", "mahmud ke", "who is mahmud",
            "তোমাকে কে তৈরি করেছে", "কে তৈরি করেছে", "তোমার ডেভেলপার কে", "তোমাকে কে বানিয়েছে",
            "তোমার নির্মাতা কে", "ডেভেলপারের টিকটক আইডি কী", "ডেভেলপারের টিকটক আইডি কি",
            "ডেভেলপার আইডি কি", "ডেভেলপার আইডি কী", "tomake ke baniyeche", "tomake ke toiri koreche",
            "ke toiri koreche",
        )
        if (devKeywords.any { it in t }) {
            return if (isBn || "tomar" in t || "ke" in t || "ki" in t) DEVELOPER_REPLY_BN else DEVELOPER_REPLY_EN
        }
        val idKeywords = listOf(
            "who are you", "what is your name", "what are you", "introduce yourself",
            "tell me about yourself", "তুমি কে", "তোমার নাম কি", "তোমার নাম কী",
            "তোমার পরিচয়", "tumi ke", "tomar nam ki",
        )
        if (idKeywords.any { it in t }) {
            return if (isBn) IDENTITY_REPLY_BN else IDENTITY_REPLY_EN
        }
        return null
    }
}
