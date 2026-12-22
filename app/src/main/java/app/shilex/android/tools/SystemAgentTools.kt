package app.shilex.android.tools

import android.content.Context
import android.os.Handler
import android.os.Looper
import app.shilex.android.ai.AiProvider
import app.shilex.android.ai.AiProviderClient
import app.shilex.android.assistant.Emotion
import app.shilex.android.assistant.EmotionEngine
import app.shilex.android.assistant.PersonalityMode
import app.shilex.android.data.AppThemePreset
import app.shilex.android.data.ConversationStyle
import app.shilex.android.data.FontColorOption
import app.shilex.android.data.FontStyleOption
import app.shilex.android.data.KeyVault
import app.shilex.android.data.OrbDesign
import app.shilex.android.data.Settings
import app.shilex.android.data.UiLayoutStyle
import app.shilex.android.data.VoiceOption
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONObject

/** Emits a clean termination signal observed by MainActivity when Rin executes `self_close`. */
object SelfCloseSignal {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun trigger(reason: String) {
        _events.tryEmit(reason)
    }
}

/** Emits a mid-conversation voice change request observed by VoiceSession when Rin runs `set_voice`. */
object VoiceSwitchSignal {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun trigger(voiceName: String) {
        _events.tryEmit(voiceName)
    }
}

/**
 * Advanced agent tools:
 * - `app_settings_control`: Lets Rin adjust her own app settings (mode, emotion, voice, theme, orb, layout, fonts, silent mode, key slot)
 * - `set_voice`: Mid-conversation Gemini Live voice switching (`Aoede`, `Charon`, `Kore`, `Fenrir`, `Puck`, `Leda`, `Orus`, `Zephyr`)
 * - `coding_agent`: Delegates complex coding/technical prompts to the strongest configured AI provider/model
 * - `self_close`: Cleanly shuts down all active sessions, foreground services, and closes the app directly
 */
object SystemAgentTools {
    val GEMINI_VOICES = listOf("Kore", "Aoede", "Leda", "Zephyr", "Puck", "Charon", "Fenrir", "Orus")

    fun all(): List<PhoneTool> = listOf(AppSettingsControl, SetVoiceTool, OpenDeveloperProfileTool, CodingAgent, SelfClose)

    private object OpenDeveloperProfileTool : PhoneTool {
        override val name = "open_developer_profile"

        override fun declaration() = Schema.function(
            name,
            "Opens the official TikTok profile (${app.shilex.android.Branding.DEVELOPER_TIKTOK_URL}) of ${app.shilex.android.Branding.DEVELOPER_NAME}, developer of ${app.shilex.android.Branding.APP_NAME}, ONLY when the user explicitly asks to open the developer ID, developer profile, or Mahmud's TikTok.",
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val opened = app.shilex.android.Branding.openDeveloperTikTok(host.context)
            return if (opened) {
                Results.done(app.shilex.android.Branding.DEVELOPER_OPEN_REPLY_BN)
            } else {
                Results.failed("open_failed", "Could not open ${app.shilex.android.Branding.DEVELOPER_TIKTOK_URL}.")
            }
        }
    }

    private object SetVoiceTool : PhoneTool {
        override val name = "set_voice"

        override fun declaration() = Schema.function(
            name,
            "Switches the live Gemini conversational voice right now when the user asks for a different voice (e.g. Kore, Aoede, Charon, Fenrir, Puck, Leda, Orus, Zephyr).",
            Schema.string("name", "Voice name: Kore, Aoede, Leda, Zephyr, Puck, Charon, Fenrir, or Orus.", required = true),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val raw = args.text("name").trim()
            val matched = GEMINI_VOICES.firstOrNull { it.equals(raw, ignoreCase = true) }
                ?: when {
                    "female" in raw.lowercase() || "girl" in raw.lowercase() -> Settings.DEFAULT_FEMALE_GEMINI_VOICE
                    "male" in raw.lowercase() || "boy" in raw.lowercase() -> Settings.DEFAULT_MALE_GEMINI_VOICE
                    else -> return Results.failed("unknown_voice", "Supported voices are: ${GEMINI_VOICES.joinToString(", ")}.")
                }
            val settings = Settings(host.context)
            settings.voice = matched
            settings.voiceSelectionMode = app.shilex.android.data.VoiceSelectionMode.CUSTOM
            settings.voiceOption = if (matched in setOf("Puck", "Charon", "Fenrir", "Orus")) {
                VoiceOption.MALE_VOICE
            } else {
                VoiceOption.GEMINI_FEMALE
            }
            VoiceSwitchSignal.trigger(matched)
            return Results.done("Switching voice to $matched right now.")
        }
    }

    private object AppSettingsControl : PhoneTool {
        override val name = "app_settings_control"

        override fun declaration() = Schema.function(
            name,
            "Controls RABBIT AI's own app settings when the user asks to change personality mode, voice, UI layout, theme preset, 3D orb design, font style, font color, conversation style, wake word, silent mode, language, or Gemini key slot.",
            Schema.string("setting", "Setting name: personality, voice, ui_layout, theme, orb, font_style, font_color, conversation_style, post_task_silent, low_end_mode, wake_word, language, emotion, gemini_slot.", required = true),
            Schema.string("value", "Desired value or preset name (e.g., girlfriend, cosmic_studio, minimal_monochrome, monochrome_black, monochrome_sphere, casual_rounded, kore, aoede, on, off, bn, en, 1..5).", required = true),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val setting = args.text("setting").lowercase().trim()
            val value = args.text("value").trim()
            val lower = value.lowercase()
            val settings = Settings(host.context)

            val summary = when (setting) {
                "personality", "mode" -> {
                    val mode = PersonalityMode.entries.firstOrNull {
                        lower in it.name.lowercase() || lower in it.label.lowercase()
                    } ?: when {
                        "gf" in lower || "girl" in lower || "maya" in lower -> PersonalityMode.GIRLFRIEND_MODE
                        "bf" in lower || "boy" in lower || "kabir" in lower -> PersonalityMode.BOYFRIEND_MODE
                        "pro" in lower -> PersonalityMode.PROFESSIONAL_ASSISTANT
                        "casual" in lower -> PersonalityMode.CASUAL_COMPANION
                        else -> PersonalityMode.FRIENDLY_ASSISTANT
                    }
                    settings.personalityMode = mode
                    EmotionEngine.configure(mode, mode.defaultEmotion, settings.adaptiveEmotion)
                    "Switched personality to ${mode.label}."
                }
                "voice" -> {
                    val exact = GEMINI_VOICES.firstOrNull { it.equals(lower, ignoreCase = true) }
                    if (exact != null) {
                        settings.voice = exact
                        settings.voiceSelectionMode = app.shilex.android.data.VoiceSelectionMode.CUSTOM
                        settings.voiceOption = if (exact in setOf("Puck", "Charon", "Fenrir", "Orus")) {
                            VoiceOption.MALE_VOICE
                        } else {
                            VoiceOption.GEMINI_FEMALE
                        }
                        VoiceSwitchSignal.trigger(exact)
                        "Switched Gemini voice to $exact."
                    } else if ("male" in lower && "female" !in lower) {
                        settings.voiceOption = VoiceOption.MALE_VOICE
                        settings.voice = Settings.DEFAULT_MALE_GEMINI_VOICE
                        VoiceSwitchSignal.trigger(Settings.DEFAULT_MALE_GEMINI_VOICE)
                        "Switched to Male voice (${Settings.DEFAULT_MALE_GEMINI_VOICE})."
                    } else {
                        settings.voiceOption = VoiceOption.GEMINI_FEMALE
                        settings.voice = Settings.DEFAULT_FEMALE_GEMINI_VOICE
                        VoiceSwitchSignal.trigger(Settings.DEFAULT_FEMALE_GEMINI_VOICE)
                        "Switched to Female voice (${Settings.DEFAULT_FEMALE_GEMINI_VOICE})."
                    }
                }
                "ui_layout", "layout" -> {
                    val layout = UiLayoutStyle.entries.firstOrNull {
                        lower in it.id || lower in it.label.lowercase()
                    } ?: UiLayoutStyle.COSMIC_STUDIO
                    settings.uiLayoutStyle = layout
                    "Switched UI layout to ${layout.label}."
                }
                "theme" -> {
                    val preset = AppThemePreset.entries.firstOrNull {
                        lower in it.id || lower in it.label.lowercase()
                    } ?: AppThemePreset.COSMIC_CRIMSON
                    settings.appThemePreset = preset
                    "Applied ${preset.label} theme preset."
                }
                "orb" -> {
                    val orb = OrbDesign.entries.firstOrNull {
                        lower in it.id || lower in it.label.lowercase()
                    } ?: OrbDesign.COSMIC_SPHERE
                    settings.orbDesign = orb
                    "Switched 3D ORB design to ${orb.label}."
                }
                "font_style", "font" -> {
                    val font = FontStyleOption.entries.firstOrNull {
                        lower in it.id || lower in it.label.lowercase()
                    } ?: FontStyleOption.CASUAL_ROUNDED
                    settings.fontStyleOption = font
                    "Changed font style to ${font.label}."
                }
                "font_color" -> {
                    val fc = FontColorOption.entries.firstOrNull {
                        lower in it.id || lower in it.label.lowercase()
                    } ?: FontColorOption.AUTO_CONTRAST
                    settings.fontColorOption = fc
                    "Changed font color to ${fc.label}."
                }
                "conversation_style", "style" -> {
                    val cs = ConversationStyle.entries.firstOrNull {
                        lower in it.id || lower in it.label.lowercase()
                    } ?: ConversationStyle.NATURAL_EXPRESSIVE
                    settings.conversationStyle = cs
                    "Updated conversation style to ${cs.label}."
                }
                "wake_word" -> {
                    val on = lower in setOf("on", "true", "enable", "yes")
                    settings.backgroundWakeWordEnabled = on
                    app.shilex.android.assistant.RinController.get(host.context).syncWakeEngine()
                    "Background 'Hey Rin' wake word is now ${if (on) "ON" else "OFF"}."
                }
                "post_task_silent", "silent" -> {
                    val on = lower in setOf("on", "true", "enable", "yes")
                    settings.postTaskSilentMode = on
                    "Post-task silent mode is now ${if (on) "ON" else "OFF"}."
                }
                "low_end_mode", "smooth_mode" -> {
                    val on = lower in setOf("on", "true", "enable", "yes")
                    settings.lowEndPerformanceMode = on
                    "Low-end smooth mode is now ${if (on) "ON" else "OFF"}."
                }
                "language", "lang" -> {
                    val lang = when {
                        "en" in lower -> "en"
                        "bn" in lower || "bangla" in lower || "bengali" in lower -> "bn"
                        else -> "auto"
                    }
                    settings.replyLanguage = lang
                    "Reply language set to $lang."
                }
                "emotion" -> {
                    val emo = Emotion.entries.firstOrNull {
                        lower in it.name.lowercase() || lower in it.label.lowercase()
                    } ?: return Results.failed("unknown_emotion", "Unknown emotion $value.")
                    settings.emotionMode = emo
                    EmotionEngine.setEmotion(emo)
                    "Emotion set to ${emo.label}."
                }
                "gemini_slot", "slot" -> {
                    val slotIdx = (value.filter { it.isDigit() }.toIntOrNull()?.minus(1))
                        ?.coerceIn(0, KeyVault.GEMINI_SLOT_COUNT - 1)
                        ?: return Results.failed("invalid_slot", "Specify Gemini slot 1 to 5.")
                    KeyVault(host.context).activeGeminiSlot = slotIdx
                    "Switched active Gemini key slot to #${slotIdx + 1}."
                }
                "performance_profile", "performance" -> {
                    val profile = when {
                        "low" in lower -> app.shilex.android.data.DevicePerformanceProfile.LOW_END
                        "med" in lower -> app.shilex.android.data.DevicePerformanceProfile.MEDIUM_END
                        "high" in lower -> app.shilex.android.data.DevicePerformanceProfile.HIGH_END
                        else -> app.shilex.android.data.DevicePerformanceProfile.AUTO
                    }
                    settings.devicePerformanceProfile = profile
                    "Performance profile set to ${profile.label}."
                }
                "color_harmony", "harmony" -> {
                    val on = lower !in setOf("off", "false", "disable", "no")
                    settings.colorHarmonyEnabled = on
                    if (on) {
                        val mode = app.shilex.android.ui.ColorHarmonyMode.entries.firstOrNull {
                            lower in it.id || lower in it.label.lowercase()
                        } ?: app.shilex.android.ui.ColorHarmonyMode.AUTO
                        settings.colorHarmonyModeId = mode.id
                        "Auto Color Harmony ON (${mode.label})."
                    } else {
                        "Auto Color Harmony turned OFF."
                    }
                }
                else -> return Results.failed("unknown_setting", "Cannot change unknown setting '$setting'.")
            }
            return Results.done(summary)
        }
    }

    private object CodingAgent : PhoneTool {
        override val name = "coding_agent"

        override fun declaration() = Schema.function(
            name,
            "Solves complex programming, debugging, architecture, or technical coding requests using the best configured heavy model (Claude, OpenAI, Custom API, or Gemini Pro).",
            Schema.string("task", "Complete coding question, bug description, or architecture requirement.", required = true),
            Schema.string("language", "Optional programming language (e.g., Kotlin, Python, TypeScript)."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val task = args.text("task")
            if (task.isEmpty()) return Results.failed("empty_task", "Ask what coding problem to solve.")
            val lang = args.text("language").ifBlank { "auto" }
            val settings = Settings(host.context)
            val vault = KeyVault(host.context)
            val (provider, model, keys) = pickBestCodingModel(settings, vault)
            if (keys.isEmpty()) {
                return Results.failed("no_api_key", "No AI API key configured for the Coding Agent.")
            }
            val client = AiProviderClient(host.http)
            val system = "You are RABBIT AI's expert Senior Software Architect & Coding Agent. Write clean, accurate, production-ready $lang solutions clearly and concisely."
            val res = client.sendMessage(
                provider = provider,
                apiKeys = keys,
                model = model,
                systemPrompt = system,
                history = emptyList(),
                userMessage = task,
                customBaseUrl = settings.customApiBaseUrl,
            )
            return res.fold(
                onSuccess = { codeReply -> Results.done(codeReply) },
                onFailure = { err -> Results.failed("coding_error", err.localizedMessage ?: "Coding agent request failed.") },
            )
        }

        private fun pickBestCodingModel(
            settings: Settings,
            vault: KeyVault,
        ): Triple<AiProvider, String, List<String>> {
            val pref = settings.codingAgentModel.trim()
            if (vault.hasProviderKey(AiProvider.CUSTOM) && (AiProvider.fromId(settings.aiProviderId) == AiProvider.CUSTOM || "custom" in pref.lowercase())) {
                return Triple(AiProvider.CUSTOM, settings.customApiModel, vault.allKeysForProvider(AiProvider.CUSTOM))
            }
            if (vault.hasProviderKey(AiProvider.CLAUDE) && ("claude" in pref.lowercase() || !vault.hasProviderKey(AiProvider.GEMINI))) {
                val model = if ("claude" in pref.lowercase()) pref else "claude-sonnet-4-20250514"
                return Triple(AiProvider.CLAUDE, model, vault.allKeysForProvider(AiProvider.CLAUDE))
            }
            if (vault.hasProviderKey(AiProvider.OPENAI) && ("gpt" in pref.lowercase() || "o3" in pref.lowercase() || !vault.hasProviderKey(AiProvider.GEMINI))) {
                val model = if ("gpt" in pref.lowercase() || "o3" in pref.lowercase()) pref else "gpt-4o"
                return Triple(AiProvider.OPENAI, model, vault.allKeysForProvider(AiProvider.OPENAI))
            }
            val geminiModel = if (pref.startsWith("gemini-")) pref else "gemini-2.5-pro"
            return Triple(AiProvider.GEMINI, geminiModel, vault.allKeysForProvider(AiProvider.GEMINI))
        }
    }

    private object SelfClose : PhoneTool {
        override val name = "self_close"

        override fun declaration() = Schema.function(
            name,
            "Closes RABBIT AI directly and stops all background listening/tasks when the user asks to close/exit RABBIT or RIN, or when anger/disrespect self-close is enabled.",
            Schema.string("reason", "Short reason for closing cleanly."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val reason = args.text("reason").ifBlank { "Requested by user" }
            Handler(Looper.getMainLooper()).postDelayed({
                shutdownAll(host.context, reason)
            }, 650L)
            return Results.done("Closing RABBIT AI cleanly now.")
        }

        fun shutdownAll(context: Context, reason: String) {
            runCatching { app.shilex.android.assistant.RinController.get(context).stopAssistantSession(reason) }
            runCatching { app.shilex.android.assistant.VoiceService.stop(context) }
            runCatching { app.shilex.android.task.BackgroundTaskEngine.stop(context) }
            SelfCloseSignal.trigger(reason)
        }
    }
}
