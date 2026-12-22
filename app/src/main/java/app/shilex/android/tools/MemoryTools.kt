package app.shilex.android.tools

import app.shilex.android.Diag
import app.shilex.android.data.Settings
import app.shilex.android.memory.LearnedAppAction
import app.shilex.android.memory.MemoryRules
import app.shilex.android.memory.MemoryStore
import app.shilex.android.memory.Routine
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Infinite-capacity memory ("remember …"), permanent directives, routines, and
 * user-taught custom app actions (`learn_app_action`, `run_app_action`).
 */
object MemoryTools {
    fun all(): List<PhoneTool> = listOf(
        Remember,
        Recall,
        Forget,
        RoutineSave,
        RoutineRun,
        LearnAppActionTool,
        RunAppActionTool,
    )

    private object Remember : PhoneTool {
        override val name = "remember"

        override fun declaration() = Schema.function(
            name,
            "Saves a note or permanent user rule/directive to long-term memory. Never passwords, PINs, OTPs or card numbers.",
            Schema.string("note", "The note or rule in the user's words.", required = true),
            Schema.boolean("is_directive", "True if this is a permanent rule/preference Rin must always follow."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val note = args.text("note").take(MemoryRules.MAX_LENGTH).ifEmpty { return Results.failed("empty", "Ask what to remember.") }
            if (MemoryRules.looksSecret(note)) {
                return Results.failed("secret", "That looks like a password, PIN, code or card number. Say it isn't kept, for the user's safety.")
            }
            val infinite = Settings(host.context).infiniteMemoryMode
            val store = MemoryStore(host.context)
            if (args.optBoolean("is_directive", false)) {
                store.addDirective(note)
            } else {
                store.addNote(note)
                store.addUserMemory(note, infiniteCapacity = infinite)
            }
            store.learnFromUserText(note, infiniteCapacity = infinite)
            Diag.i("memory: saved (directive=${args.optBoolean("is_directive", false)})")
            return Results.done("Remembered permanently in long-term memory.")
        }
    }

    private object Recall : PhoneTool {
        override val name = "recall"

        override fun declaration() = Schema.function(
            name,
            "Finds notes, personal memories, and directives ('where did I park?', 'what's my name?'). Empty query lists the latest.",
            Schema.string("query", "A few key words, e.g. parked."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val store = MemoryStore(host.context)
            val combined = store.directives() + store.notes() + store.userMemories()
            val found = MemoryRules.find(args.text("query"), combined)
            val prefix = if (store.userName.isNotEmpty() && args.text("query").isBlank()) "User name: ${store.userName}\n" else ""
            if (found.isEmpty() && prefix.isEmpty()) return Results.done("Nothing remembered about that.")
            return Results.done(
                prefix + found.joinToString("\n") {
                    "- ${it.text} (saved ${DAY.format(Instant.ofEpochMilli(it.atMillis).atZone(ZoneId.systemDefault()))})"
                },
            )
        }
    }

    private object Forget : PhoneTool {
        override val name = "forget"

        override fun declaration() = Schema.function(
            name,
            "Deletes the remembered note that best matches, or every note for 'all'.",
            Schema.string("query", "Key words of the note, or all.", required = true),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val store = MemoryStore(host.context)
            val query = args.text("query")
            var gone = store.forget(query)
            if (query.trim().equals("all", ignoreCase = true)) {
                gone += store.userMemories().size
                store.clearUserMemories()
            } else {
                val matched = MemoryRules.find(query, store.userMemories(), limit = 1)
                matched.forEach { store.removeUserMemory(it.text) }
                gone += matched.size
            }
            return if (gone == 0) Results.done("No note matched; nothing deleted.") else Results.done("Deleted $gone note(s).")
        }
    }

    private object RoutineSave : PhoneTool {
        override val name = "routine_save"

        override fun declaration() = Schema.function(
            name,
            "Saves a routine: a name and plain-language steps, run later with routine_run. Same name replaces it.",
            Schema.string("name", "e.g. Good night", required = true),
            Schema.strings("steps", "Steps in order, each a short request, e.g. \"Set an alarm for 6:30\"."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val name = args.text("name").take(40).ifEmpty { return Results.failed("no_name", "Ask what to call the routine.") }
            val list = args.optJSONArray("steps")
            val steps = (0 until (list?.length() ?: 0)).map { list!!.optString(it).trim().take(120) }.filter { it.isNotEmpty() }
            if (steps.isEmpty()) return Results.failed("no_steps", "Ask what the routine should do, step by step.")
            if (steps.size > MemoryRules.MAX_STEPS) return Results.failed("too_long", "At most ${MemoryRules.MAX_STEPS} steps.")
            if (steps.any(MemoryRules::looksSecret)) return Results.failed("secret", "Routines can't hold passwords, PINs, codes or card numbers.")
            MemoryStore(host.context).saveRoutine(Routine(name, steps))
            return Results.done("Saved \"$name\" with ${steps.size} steps. Say \"$name\" to run it.")
        }
    }

    private object RoutineRun : PhoneTool {
        override val name = "routine_run"

        override fun declaration() = Schema.function(
            name,
            "Gets a routine's steps to carry out now, in order, with the normal tools (\"good morning\"). Empty name lists them.",
            Schema.string("name", "The routine's name."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val all = MemoryStore(host.context).routines()
            val routine = MemoryRules.routine(args.text("name"), all)
                ?: return Results.done("Routines: " + all.joinToString { it.name } + ". Ask which one, or offer to make a new one.")
            return Results.done(
                "Do these steps of \"${routine.name}\" now, in order, with the tools; risky ones still need the user's OK. " +
                    "Then give one short summary.\n" + routine.steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n"),
            )
        }
    }

    private object LearnAppActionTool : PhoneTool {
        override val name = "learn_app_action"

        override fun declaration() = Schema.function(
            name,
            "Teaches and remembers a custom app workflow shown or explained by the user for future repetition.",
            Schema.string("app_name", "Target app name (e.g., WhatsApp, YouTube, Settings).", required = true),
            Schema.string("trigger_phrase", "Voice/text trigger phrase the user wants to say.", required = true),
            Schema.string("steps_description", "Exact UI steps inside the app to reproduce later.", required = true),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val appName = args.text("app_name").take(40)
            val trigger = args.text("trigger_phrase").take(80)
            val steps = args.text("steps_description").take(320)
            if (appName.isEmpty() || trigger.isEmpty() || steps.isEmpty()) {
                return Results.failed("missing_fields", "Provide app_name, trigger_phrase, and steps_description.")
            }
            if (MemoryRules.looksSecret(steps)) {
                return Results.failed("secret", "Learned app actions cannot store passwords, PINs, OTPs, or payment details.")
            }
            MemoryStore(host.context).saveLearnedAppAction(LearnedAppAction(appName, trigger, steps))
            return Results.done("Learned custom action \"$trigger\" for $appName. Next time just ask for it!")
        }
    }

    private object RunAppActionTool : PhoneTool {
        override val name = "run_app_action"

        override fun declaration() = Schema.function(
            name,
            "Looks up a previously learned custom app action so Rin can execute its steps via open_app and ui_* tools.",
            Schema.string("query", "Trigger phrase or app name.", required = true),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val q = args.text("query").lowercase()
            val all = MemoryStore(host.context).learnedAppActions()
            if (all.isEmpty()) return Results.done("No custom learned app actions saved yet.")
            val found = all.firstOrNull {
                q in it.triggerPhrase.lowercase() || q in it.appName.lowercase()
            } ?: return Results.done("Saved custom actions: " + all.joinToString { "${it.appName}: ${it.triggerPhrase}" })
            return Results.done(
                "Execute learned action for ${found.appName} (\"${found.triggerPhrase}\") now by opening the app and following: ${found.stepsDescription}",
            )
        }
    }

    private val DAY = DateTimeFormatter.ofPattern("d MMM")
}
