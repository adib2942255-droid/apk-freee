package app.shilex.android.memory

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** A custom user-taught app workflow (e.g. "when I say morning check in WhatsApp, do ..."). */
data class LearnedAppAction(
    val appName: String,
    val triggerPhrase: String,
    val stepsDescription: String,
    val atMillis: Long = System.currentTimeMillis(),
)

/** Pure extractor for personal preferences, directives, feelings, and profile details from user messages. */
object UserMemoryExtractor {
    data class Extracted(
        val userName: String? = null,
        val memory: String? = null,
        val directive: String? = null,
    )

    private val EN_NAME = Regex("""\b(?:my name is|i am called|call me)\s+([A-Za-z][A-Za-z\s'.-]{1,28})""", RegexOption.IGNORE_CASE)
    private val BN_NAME = Regex("""(?:আমার নাম|আমাকে)\s+([^\s,।.?!]{2,24})(?:\s+বলে|\s+ডাকবে)?""")
    private val EN_FACT = Regex(
        """\b(?:i like|i love|my favorite|my favourite|i live in|i work as|i am feeling|i feel|remember that i)\b(.{3,90})""",
        RegexOption.IGNORE_CASE,
    )
    private val BN_FACT = Regex(
        """(?:আমার\s+[^\s]{1,20}\s+(?:ভালো লাগে|পছন্দ|মন খারাপ|কষ্ট হচ্ছে)|আমি\s+[^\s]{2,25}\s+(?:থাকি|পড়ি|কাজ করি|ভালোবাসি)|মনে রেখো\s+.{3,90})""",
    )
    private val DIRECTIVE_EN = Regex(
        """\b(?:always remember|from now on|make sure you always|never forget to|whenever i say|always call me|always reply)\b(.{3,110})""",
        RegexOption.IGNORE_CASE,
    )
    private val DIRECTIVE_BN = Regex(
        """(?:সবসময় মনে রাখবে|এখন থেকে|ভুলবে না|সবসময় আমাকে|যখন আমি বলব)\s+(.{3,110})""",
    )

    fun extract(raw: String): Extracted {
        val text = raw.trim().replace(Regex("\\s+"), " ")
        if (text.length < 4 || MemoryRules.looksSecret(text)) return Extracted()
        val detectedName = EN_NAME.find(text)?.groupValues?.getOrNull(1)?.trim()
            ?.split(" ")?.take(2)?.joinToString(" ")
            ?.takeIf { it.length in 2..30 && it.lowercase() !in NOT_NAMES }
            ?: BN_NAME.find(text)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.length in 2..24 && it !in NOT_NAMES_BN }

        val directive = when {
            DIRECTIVE_EN.containsMatchIn(text) -> text.take(MAX_DIRECTIVE_LEN)
            DIRECTIVE_BN.containsMatchIn(text) -> text.take(MAX_DIRECTIVE_LEN)
            else -> null
        }

        val fact = when {
            detectedName != null -> "User's name is $detectedName"
            EN_FACT.containsMatchIn(text) -> text.take(MemoryRules.MAX_LENGTH)
            BN_FACT.containsMatchIn(text) -> text.take(MemoryRules.MAX_LENGTH)
            else -> null
        }
        return Extracted(userName = detectedName, memory = fact, directive = directive)
    }

    private const val MAX_DIRECTIVE_LEN = 200
    private val NOT_NAMES = setOf("happy", "sad", "tired", "good", "fine", "rin", "ok", "here", "ready", "angry")
    private val NOT_NAMES_BN = setOf("কি", "কী", "কে", "একটা", "ভালো", "খারাপ", "রিন")
}

/**
 * High-capacity private memory store for RIN AI:
 * - Infinite / high-capacity personal memories (up to 500 entries)
 * - Permanent prioritized user directives (M8)
 * - User-taught custom app actions (`LearnedAppAction`)
 * - Incomplete task resume context across app restarts
 * - Relationship bond progression & productivity metrics
 */
class MemoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("memory", Context.MODE_PRIVATE)

    var userName: String
        get() = prefs.getString(USER_NAME, "")?.trim().orEmpty()
        set(value) {
            val clean = value.trim().take(40)
            prefs.edit().putString(USER_NAME, clean).apply()
        }

    var interactionCount: Int
        get() = prefs.getInt(INTERACTION_COUNT, 1)
        private set(value) = prefs.edit().putInt(INTERACTION_COUNT, value.coerceAtLeast(1)).apply()

    var tasksCompletedCount: Int
        get() = prefs.getInt(TASKS_COMPLETED, 0)
        private set(value) = prefs.edit().putInt(TASKS_COMPLETED, value.coerceAtLeast(0)).apply()

    var pendingTaskSummary: String
        get() = prefs.getString(PENDING_TASK, "")?.trim().orEmpty()
        set(value) = prefs.edit().putString(PENDING_TASK, value.trim().take(120)).apply()

    fun recordInteraction(taskCompleted: Boolean = false) {
        interactionCount += 1
        if (taskCompleted) tasksCompletedCount += 1
    }

    fun notes(): List<Note> = array(NOTES).let { a ->
        (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { Note(it.optString("t"), it.optLong("at")) } }
    }

    fun addNote(text: String) {
        val kept = (notes() + Note(text, System.currentTimeMillis())).takeLast(MAX_INFINITE_MEMORIES)
        saveNotes(kept)
    }

    fun userMemories(): List<Note> = array(USER_MEMORIES).let { a ->
        (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { Note(it.optString("t"), it.optLong("at")) } }
    }

    fun addUserMemory(text: String, infiniteCapacity: Boolean = true) {
        val clean = text.trim().take(240)
        if (clean.isEmpty() || MemoryRules.looksSecret(clean)) return
        val existing = userMemories().filterNot { it.text.equals(clean, ignoreCase = true) }
        val cap = if (infiniteCapacity) MAX_INFINITE_MEMORIES else 30
        val kept = (existing + Note(clean, System.currentTimeMillis())).takeLast(cap)
        saveUserMemories(kept)
    }

    fun removeUserMemory(text: String) {
        saveUserMemories(userMemories().filterNot { it.text == text })
    }

    fun clearUserMemories() {
        prefs.edit().remove(USER_NAME).apply()
        saveUserMemories(emptyList())
        saveDirectives(emptyList())
    }

    /** Permanent prioritized instructions/directives (M8). */
    fun directives(): List<Note> = array(USER_DIRECTIVES).let { a ->
        (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { Note(it.optString("t"), it.optLong("at")) } }
    }

    fun addDirective(text: String) {
        val clean = text.trim().take(240)
        if (clean.isEmpty() || MemoryRules.looksSecret(clean)) return
        val existing = directives().filterNot { it.text.equals(clean, ignoreCase = true) }
        saveDirectives((existing + Note(clean, System.currentTimeMillis())).takeLast(MAX_DIRECTIVES))
    }

    fun removeDirective(text: String) {
        saveDirectives(directives().filterNot { it.text == text })
    }

    /** Custom learned actions inside specific apps taught by the user. */
    fun learnedAppActions(): List<LearnedAppAction> = array(LEARNED_ACTIONS).let { a ->
        (0 until a.length()).mapNotNull { i ->
            a.optJSONObject(i)?.let { o ->
                LearnedAppAction(
                    appName = o.optString("app"),
                    triggerPhrase = o.optString("trigger"),
                    stepsDescription = o.optString("steps"),
                    atMillis = o.optLong("at"),
                )
            }
        }
    }

    fun saveLearnedAppAction(action: LearnedAppAction) {
        val filtered = learnedAppActions().filterNot {
            it.triggerPhrase.equals(action.triggerPhrase, ignoreCase = true) &&
                it.appName.equals(action.appName, ignoreCase = true)
        }
        val list = (filtered + action).takeLast(120)
        val arr = JSONArray(
            list.map {
                JSONObject()
                    .put("app", it.appName)
                    .put("trigger", it.triggerPhrase)
                    .put("steps", it.stepsDescription)
                    .put("at", it.atMillis)
            },
        )
        prefs.edit().putString(LEARNED_ACTIONS, arr.toString()).apply()
    }

    fun learnFromUserText(text: String, infiniteCapacity: Boolean = true) {
        recordInteraction(taskCompleted = false)
        val extracted = UserMemoryExtractor.extract(text)
        extracted.userName?.let { userName = it }
        extracted.directive?.let { addDirective(it) }
        extracted.memory?.let { addUserMemory(it, infiniteCapacity) }
    }

    /** High-efficiency prioritized context injected into AI instructions (M8). */
    fun promptContext(infiniteCapacity: Boolean = true): String {
        val name = userName
        val permanentRules = directives().takeLast(if (infiniteCapacity) 25 else 5)
        val personal = userMemories().takeLast(if (infiniteCapacity) 45 else 10)
        val notesSnapshot = notes().takeLast(if (infiniteCapacity) 20 else 5)
        val customActions = learnedAppActions().takeLast(if (infiniteCapacity) 15 else 3)
        if (name.isEmpty() && permanentRules.isEmpty() && personal.isEmpty() && notesSnapshot.isEmpty() && customActions.isEmpty()) {
            return ""
        }
        return buildString {
            if (name.isNotEmpty()) append("User's name: $name. ")
            append("Emotional bond level: ${interactionCount} interactions. ")
            if (permanentRules.isNotEmpty()) {
                append("\nPRIORITIZED PERMANENT USER DIRECTIVES (FOLLOW STRICTLY OVER GENERAL DEFAULTS): ")
                append(permanentRules.joinToString("; ") { it.text })
                append(". ")
            }
            if (personal.isNotEmpty()) {
                append("\nPersonal context & memories: ")
                append(personal.joinToString("; ") { it.text })
                append(". ")
            }
            if (customActions.isNotEmpty()) {
                append("\nUser-taught custom app actions: ")
                append(customActions.joinToString("; ") { "[${it.appName}] \"${it.triggerPhrase}\" -> ${it.stepsDescription}" })
                append(". ")
            }
            if (notesSnapshot.isNotEmpty()) {
                append("\nSaved notes: ")
                append(notesSnapshot.joinToString("; ") { it.text })
                append(".")
            }
        }.trim()
    }

    /** JSON backup payload for manual/cloud export & restore (secrets excluded). */
    fun exportBackupJson(): String = JSONObject()
        .put("userName", userName)
        .put("interactionCount", interactionCount)
        .put("tasksCompletedCount", tasksCompletedCount)
        .put("directives", JSONArray(directives().map { JSONObject().put("t", it.text).put("at", it.atMillis) }))
        .put("userMemories", JSONArray(userMemories().map { JSONObject().put("t", it.text).put("at", it.atMillis) }))
        .put("notes", JSONArray(notes().map { JSONObject().put("t", it.text).put("at", it.atMillis) }))
        .put(
            "learnedActions",
            JSONArray(
                learnedAppActions().map {
                    JSONObject().put("app", it.appName).put("trigger", it.triggerPhrase).put("steps", it.stepsDescription).put("at", it.atMillis)
                },
            ),
        )
        .toString(2)

    fun importBackupJson(raw: String): Boolean = runCatching {
        val obj = JSONObject(raw)
        obj.optString("userName").takeIf { it.isNotBlank() }?.let { userName = it }
        obj.optJSONArray("directives")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("t")?.let(::addDirective)
        }
        obj.optJSONArray("userMemories")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("t")?.let { addUserMemory(it, true) }
        }
        obj.optJSONArray("notes")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.optString("t")?.let(::addNote)
        }
        obj.optJSONArray("learnedActions")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { o ->
                    saveLearnedAppAction(
                        LearnedAppAction(o.optString("app"), o.optString("trigger"), o.optString("steps"), o.optLong("at")),
                    )
                }
            }
        }
        true
    }.getOrDefault(false)

    fun forget(query: String): Int {
        val all = notes()
        val gone = if (query.trim().equals("all", ignoreCase = true)) all else MemoryRules.find(query, all, limit = 1)
        if (gone.isNotEmpty()) saveNotes(all - gone.toSet())
        return gone.size
    }

    fun routines(): List<Routine> {
        val a = array(ROUTINES)
        val saved = (0 until a.length()).mapNotNull { i ->
            a.optJSONObject(i)?.let { o ->
                val steps = o.optJSONArray("steps") ?: JSONArray()
                Routine(o.optString("name"), (0 until steps.length()).map { steps.optString(it) })
            }
        }
        val builtIn = MemoryRules.GOOD_MORNING.takeUnless { gm -> saved.any { MemoryRules.key(it.name) == MemoryRules.key(gm.name) } }
        return listOfNotNull(builtIn) + saved
    }

    fun saveRoutine(routine: Routine) {
        val others = savedRoutines().filter { MemoryRules.key(it.name) != MemoryRules.key(routine.name) }
        writeRoutines((others + routine).takeLast(MemoryRules.MAX_ROUTINES))
    }

    fun deleteRoutine(name: String) = writeRoutines(savedRoutines().filter { MemoryRules.key(it.name) != MemoryRules.key(name) })

    fun clearNotes() = saveNotes(emptyList())

    private fun savedRoutines() = routines().filter { it !== MemoryRules.GOOD_MORNING }

    private fun saveNotes(notes: List<Note>) = prefs.edit().putString(
        NOTES,
        JSONArray(notes.map { JSONObject().put("t", it.text).put("at", it.atMillis) }).toString(),
    ).apply()

    private fun saveUserMemories(memories: List<Note>) = prefs.edit().putString(
        USER_MEMORIES,
        JSONArray(memories.map { JSONObject().put("t", it.text).put("at", it.atMillis) }).toString(),
    ).apply()

    private fun saveDirectives(directives: List<Note>) = prefs.edit().putString(
        USER_DIRECTIVES,
        JSONArray(directives.map { JSONObject().put("t", it.text).put("at", it.atMillis) }).toString(),
    ).apply()

    private fun writeRoutines(routines: List<Routine>) = prefs.edit().putString(
        ROUTINES,
        JSONArray(routines.map { JSONObject().put("name", it.name).put("steps", JSONArray(it.steps)) }).toString(),
    ).apply()

    private fun array(key: String) = runCatching { JSONArray(prefs.getString(key, "[]")) }.getOrDefault(JSONArray())

    private companion object {
        const val NOTES = "notes"
        const val USER_MEMORIES = "user_memories"
        const val USER_DIRECTIVES = "user_directives"
        const val LEARNED_ACTIONS = "learned_app_actions"
        const val USER_NAME = "user_name"
        const val INTERACTION_COUNT = "interaction_count"
        const val TASKS_COMPLETED = "tasks_completed"
        const val PENDING_TASK = "pending_task_summary"
        const val ROUTINES = "routines"
        const val MAX_INFINITE_MEMORIES = 500
        const val MAX_DIRECTIVES = 100
    }
}
