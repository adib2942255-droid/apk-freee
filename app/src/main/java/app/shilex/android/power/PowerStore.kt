package app.shilex.android.power

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class QuickNote(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val body: String,
    val pinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

data class HabitItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: String = "Daily",
    val doneToday: Boolean = false,
    val streak: Int = 0,
    val lastDoneDay: String = "",
)

data class ClipEntry(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val pinned: Boolean = false,
    val savedAt: Long = System.currentTimeMillis(),
)

data class SpeedContact(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val phone: String,
)

/**
 * Durable device-local store for RABBIT AI Power Hub data:
 * Notes, Daily Habits & Streaks, Clipboard History, and Emergency / Speed Contacts.
 */
class PowerStore(context: Context) {
    private val prefs = context.getSharedPreferences("rabbit_power_hub", Context.MODE_PRIVATE)

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // ─── Notes ─────────────────────────────────────────────────────────────────────
    fun loadNotes(): List<QuickNote> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_NOTES, "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            QuickNote(
                id = o.optString("id"),
                title = o.optString("title"),
                body = o.optString("body"),
                pinned = o.optBoolean("pinned", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            )
        }.sortedWith(compareByDescending<QuickNote> { it.pinned }.thenByDescending { it.createdAt })
    }.getOrDefault(emptyList())

    fun saveNotes(list: List<QuickNote>) {
        val arr = JSONArray()
        list.forEach { n ->
            arr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("title", n.title)
                    .put("body", n.body)
                    .put("pinned", n.pinned)
                    .put("createdAt", n.createdAt)
            )
        }
        prefs.edit().putString(KEY_NOTES, arr.toString()).apply()
    }

    // ─── Habits ────────────────────────────────────────────────────────────────────
    fun loadHabits(): List<HabitItem> = runCatching {
        val today = todayKey()
        val raw = prefs.getString(KEY_HABITS, null)
        if (raw == null) {
            return listOf(
                HabitItem(title = "Drink 8 glasses of water", category = "Health"),
                HabitItem(title = "25-min deep focus session", category = "Study"),
                HabitItem(title = "Backup important notes", category = "Tech"),
                HabitItem(title = "Evening walk / stretch", category = "Health"),
            ).also { saveHabits(it) }
        }
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val lastDay = o.optString("lastDoneDay", "")
            val done = o.optBoolean("doneToday", false) && lastDay == today
            HabitItem(
                id = o.optString("id"),
                title = o.optString("title"),
                category = o.optString("category", "Daily"),
                doneToday = done,
                streak = o.optInt("streak", 0),
                lastDoneDay = lastDay,
            )
        }
    }.getOrDefault(emptyList())

    fun saveHabits(list: List<HabitItem>) {
        val arr = JSONArray()
        list.forEach { h ->
            arr.put(
                JSONObject()
                    .put("id", h.id)
                    .put("title", h.title)
                    .put("category", h.category)
                    .put("doneToday", h.doneToday)
                    .put("streak", h.streak)
                    .put("lastDoneDay", h.lastDoneDay)
            )
        }
        prefs.edit().putString(KEY_HABITS, arr.toString()).apply()
    }

    fun toggleHabit(list: List<HabitItem>, id: String): List<HabitItem> {
        val today = todayKey()
        return list.map { h ->
            if (h.id != id) h
            else if (!h.doneToday) {
                h.copy(doneToday = true, streak = h.streak + 1, lastDoneDay = today)
            } else {
                h.copy(doneToday = false, streak = (h.streak - 1).coerceAtLeast(0), lastDoneDay = "")
            }
        }.also { saveHabits(it) }
    }

    // ─── Clipboard History ─────────────────────────────────────────────────────────
    fun loadClips(): List<ClipEntry> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_CLIPS, "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ClipEntry(
                id = o.optString("id"),
                text = o.optString("text"),
                pinned = o.optBoolean("pinned", false),
                savedAt = o.optLong("savedAt", System.currentTimeMillis()),
            )
        }.sortedWith(compareByDescending<ClipEntry> { it.pinned }.thenByDescending { it.savedAt })
    }.getOrDefault(emptyList())

    fun saveClips(list: List<ClipEntry>) {
        val trimmed = list.take(40)
        val arr = JSONArray()
        trimmed.forEach { c ->
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("text", c.text)
                    .put("pinned", c.pinned)
                    .put("savedAt", c.savedAt)
            )
        }
        prefs.edit().putString(KEY_CLIPS, arr.toString()).apply()
    }

    fun addClip(existing: List<ClipEntry>, text: String): List<ClipEntry> {
        val clean = text.trim()
        if (clean.isEmpty()) return existing
        if (existing.any { it.text == clean }) return existing
        return (listOf(ClipEntry(text = clean)) + existing).take(40).also { saveClips(it) }
    }

    // ─── Speed Contacts ────────────────────────────────────────────────────────────
    fun loadContacts(): List<SpeedContact> = runCatching {
        val arr = JSONArray(prefs.getString(KEY_CONTACTS, "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SpeedContact(
                id = o.optString("id"),
                label = o.optString("label"),
                phone = o.optString("phone"),
            )
        }
    }.getOrDefault(emptyList())

    fun saveContacts(list: List<SpeedContact>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("label", c.label)
                    .put("phone", c.phone)
            )
        }
        prefs.edit().putString(KEY_CONTACTS, arr.toString()).apply()
    }

    private companion object {
        const val KEY_NOTES = "notes_json"
        const val KEY_HABITS = "habits_json"
        const val KEY_CLIPS = "clips_json"
        const val KEY_CONTACTS = "contacts_json"
    }
}
