package com.todaypriority.planner

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * 감사 일기와 생각 조각(자유 메모) 저장소.
 * SharedPreferences에 기기에만 저장합니다. 서버·계정·클라우드 동기화는 없습니다.
 */
object JournalStore {
    private const val PREFS_NAME = "journal_prefs"
    private const val KEY_GRATITUDE = "gratitude_entries"
    private const val KEY_NOTES = "note_entries"
    private const val KEY_NOTES_TITLE = "notes_title"

    /** 감사 일기 한 줄. date 는 yyyy-MM-dd, createdAt/updatedAt 은 ISO 문자열입니다. */
    data class GratitudeEntry(
        val id: String,
        val date: String,
        val text: String,
        val createdAt: String,
        val updatedAt: String = ""
    )

    /** 생각 조각 메모 한 개. */
    data class NoteEntry(
        val id: String,
        val text: String,
        val createdAt: String,
        val updatedAt: String = ""
    )

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun nowIso(): String = java.text.SimpleDateFormat(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", java.util.Locale.US
    ).format(java.util.Date())

    private fun newId(prefix: String): String =
        prefix + UUID.randomUUID().toString().replace("-", "").take(10)

    // ---------- 감사 일기 ----------

    fun loadGratitude(context: Context): List<GratitudeEntry> {
        val raw = prefs(context).getString(KEY_GRATITUDE, null) ?: return emptyList()
        val out = ArrayList<GratitudeEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").orEmpty()
                val text = obj.optString("text").orEmpty()
                if (id.isBlank() || text.isBlank()) continue
                out.add(
                    GratitudeEntry(
                        id = id,
                        date = obj.optString("date").orEmpty(),
                        text = text,
                        createdAt = obj.optString("createdAt").orEmpty(),
                        updatedAt = obj.optString("updatedAt").orEmpty()
                    )
                )
            }
        } catch (e: Exception) {
            return emptyList()
        }
        // 최신 날짜 → 최신 시간 순
        return out.sortedWith(
            compareByDescending<GratitudeEntry> { it.date }.thenByDescending { it.createdAt }
        )
    }

    private fun saveGratitude(context: Context, list: List<GratitudeEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            val obj = JSONObject()
            obj.put("id", e.id)
            obj.put("date", e.date)
            obj.put("text", e.text)
            obj.put("createdAt", e.createdAt)
            obj.put("updatedAt", e.updatedAt)
            arr.put(obj)
        }
        prefs(context).edit().putString(KEY_GRATITUDE, arr.toString()).apply()
    }

    fun addGratitude(context: Context, text: String, date: String = GoalStore.dayKey(0)): List<GratitudeEntry> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return loadGratitude(context)
        val list = loadGratitude(context).toMutableList()
        list.add(
            GratitudeEntry(
                id = newId("g"),
                date = date,
                text = trimmed,
                createdAt = nowIso()
            )
        )
        saveGratitude(context, list)
        return loadGratitude(context)
    }

    fun updateGratitude(context: Context, id: String, text: String): List<GratitudeEntry> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return loadGratitude(context)
        val list = loadGratitude(context).map {
            if (it.id == id) it.copy(text = trimmed, updatedAt = nowIso()) else it
        }
        saveGratitude(context, list)
        return loadGratitude(context)
    }

    fun deleteGratitude(context: Context, id: String): List<GratitudeEntry> {
        val list = loadGratitude(context).filterNot { it.id == id }
        saveGratitude(context, list)
        return loadGratitude(context)
    }

    // ---------- 생각 조각 ----------

    fun loadNotes(context: Context): List<NoteEntry> {
        val raw = prefs(context).getString(KEY_NOTES, null) ?: return emptyList()
        val out = ArrayList<NoteEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").orEmpty()
                val text = obj.optString("text").orEmpty()
                if (id.isBlank() || text.isBlank()) continue
                out.add(
                    NoteEntry(
                        id = id,
                        text = text,
                        createdAt = obj.optString("createdAt").orEmpty(),
                        updatedAt = obj.optString("updatedAt").orEmpty()
                    )
                )
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return out.sortedByDescending { it.createdAt }
    }

    private fun saveNotes(context: Context, list: List<NoteEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            val obj = JSONObject()
            obj.put("id", e.id)
            obj.put("text", e.text)
            obj.put("createdAt", e.createdAt)
            obj.put("updatedAt", e.updatedAt)
            arr.put(obj)
        }
        prefs(context).edit().putString(KEY_NOTES, arr.toString()).apply()
    }

    fun addNote(context: Context, text: String): List<NoteEntry> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return loadNotes(context)
        val list = loadNotes(context).toMutableList()
        list.add(NoteEntry(id = newId("n"), text = trimmed, createdAt = nowIso()))
        saveNotes(context, list)
        return loadNotes(context)
    }

    fun updateNote(context: Context, id: String, text: String): List<NoteEntry> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return loadNotes(context)
        val list = loadNotes(context).map {
            if (it.id == id) it.copy(text = trimmed, updatedAt = nowIso()) else it
        }
        saveNotes(context, list)
        return loadNotes(context)
    }

    fun deleteNote(context: Context, id: String): List<NoteEntry> {
        val list = loadNotes(context).filterNot { it.id == id }
        saveNotes(context, list)
        return loadNotes(context)
    }

    // ---------- 생각 조각 페이지 제목 ----------

    fun noteTitle(context: Context): String {
        val saved = (prefs(context).getString(KEY_NOTES_TITLE, "") ?: "").trim()
        return saved.ifEmpty { context.getString(R.string.notes_title_default) }
    }

    fun saveNoteTitle(context: Context, title: String) {
        val trimmed = title.trim()
        if (trimmed.isNotEmpty()) prefs(context).edit().putString(KEY_NOTES_TITLE, trimmed).apply()
    }
}
