package com.todaypriority.planner

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

/**
 * 기기 옮기기용 백업 코드.
 *
 * 지목투의 모든 기록(나의 목표 · 날짜별 점수 · 쉬어가는 날 · 최종 목표와 달별 점수 · 오늘 할 일 ·
 * 감사 일기 · 생각 조각 · 페이지 제목 · 색/배경)을 하나의 JSON으로 묶어 "JIMOKTU1:" + Base64 문자열로
 * 만듭니다. 이 문자열을 클립보드에 복사해 카톡 등으로 옮긴 뒤, 다른 기기의 [불러오기]에서 그대로
 * 복원합니다. 웹앱(localStorage)의 백업 코드와 같은 JSON 모양을 씁니다.
 *
 * 서버로 보내는 것은 없고, 기기 안에서만 만들고 읽습니다.
 */
object BackupStore {
    const val PREFIX = "JIMOKTU1:"
    private const val APP_ID = "jimoktu"
    private const val TYPE_BACKUP = "backup"
    private const val VERSION = 1

    private const val TODO_PREFS = "todo_priority_prefs"
    private const val GOAL_PREFS = "goal_priority_prefs"
    private const val JOURNAL_PREFS = "journal_prefs"
    private const val THEME_PREFS = "theme_prefs"

    private val DAY_RE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val MONTH_RE = Regex("^\\d{4}-\\d{1,2}$")

    /** 백업 코드가 잘못됐을 때 사용자에게 보여 줄 한국어 메시지를 담습니다. */
    class BackupException(message: String) : Exception(message)

    private data class GoalBackup(
        val id: String,
        val text: String,
        val memo: String,
        val scores: JSONObject
    )

    private fun prefs(context: Context, name: String): SharedPreferences =
        context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    // ---------- 내보내기 ----------

    /** 지금 기기의 지목투 기록 전체를 백업 코드 문자열로 만듭니다. */
    fun exportCode(context: Context): String {
        val data = JSONObject()

        // 나의 목표
        data.put("goalText", GoalStore.loadGoal(context))

        // 날짜별 점수 · 쉬어가는 날
        val goalPrefs = prefs(context, GOAL_PREFS)
        val dayScores = JSONObject()
        val restDays = JSONArray()
        for (key in goalPrefs.all.keys) {
            if (key.startsWith("score_")) {
                val day = key.removePrefix("score_")
                val ds = GoalStore.loadScore(context, day) ?: continue
                dayScores.put(day, JSONObject().put("score", ds.score).put("memo", ds.memo))
            } else if (key.startsWith("rest_") && goalPrefs.getBoolean(key, false)) {
                restDays.put(key.removePrefix("rest_"))
            }
        }
        data.put("dayScores", dayScores)
        data.put("restDays", restDays)

        // 최종 목표 + 달별 점수
        val finalGoals = JSONArray()
        for (g in GoalStore.loadFinalGoals(context)) {
            val scores = JSONObject()
            GoalStore.loadFinalScores(context, g.id).forEach { (k, v) -> scores.put(k, v) }
            finalGoals.put(
                JSONObject()
                    .put("id", g.id)
                    .put("text", g.text)
                    .put("memo", g.memo)
                    .put("scores", scores)
            )
        }
        data.put("finalGoals", finalGoals)

        // 오늘 할 일
        val todos = JSONArray()
        for (t in TodoStore.load(context)) todos.put(t.toJson())
        data.put("todos", todos)

        // 감사 일기 · 생각 조각
        val gratitude = JSONArray()
        for (e in JournalStore.loadGratitude(context)) {
            gratitude.put(
                JSONObject()
                    .put("id", e.id)
                    .put("date", e.date)
                    .put("text", e.text)
                    .put("createdAt", e.createdAt)
                    .put("updatedAt", e.updatedAt)
            )
        }
        data.put("gratitude", gratitude)

        val notes = JSONArray()
        for (e in JournalStore.loadNotes(context)) {
            notes.put(
                JSONObject()
                    .put("id", e.id)
                    .put("text", e.text)
                    .put("createdAt", e.createdAt)
                    .put("updatedAt", e.updatedAt)
            )
        }
        data.put("notes", notes)
        data.put("notesTitle", JournalStore.noteTitle(context))

        // 색 · 배경
        data.put(
            "theme",
            JSONObject()
                .put("accent", ThemeStore.currentAccent(context).id)
                .put("bg", ThemeStore.currentBg(context).id)
        )

        val root = JSONObject()
            .put("app", APP_ID)
            .put("type", TYPE_BACKUP)
            .put("version", VERSION)
            .put("platform", "android")
            .put("exportedAt", java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US)
                .format(java.util.Date()))
            .put("data", data)

        val encoded = Base64.encodeToString(
            root.toString().toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
        return PREFIX + encoded
    }

    // ---------- 불러오기 ----------

    /**
     * 붙여넣은 백업 코드를 풀어 data JSONObject를 돌려줍니다.
     * "JIMOKTU1:" + Base64, Base64만, 또는 JSON 원문을 모두 받아 줍니다.
     * 형식이 틀리면 BackupException을 던집니다.
     */
    fun parse(code: String): JSONObject {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) throw BackupException("백업 코드를 붙여넣어 주세요.")

        val jsonText: String
        if (trimmed.startsWith("{")) {
            jsonText = trimmed
        } else {
            var payload = trimmed.replace(Regex("\\s+"), "")
            if (payload.startsWith(PREFIX, ignoreCase = true)) {
                payload = payload.substring(PREFIX.length)
            }
            if (payload.isEmpty()) throw BackupException("백업 코드를 붙여넣어 주세요.")
            jsonText = try {
                String(Base64.decode(payload, Base64.DEFAULT), Charsets.UTF_8)
            } catch (e: Exception) {
                throw BackupException("백업 코드를 읽을 수 없어요. 코드가 잘리지 않았는지 확인해 주세요.")
            }
        }

        val root = try {
            JSONObject(jsonText)
        } catch (e: Exception) {
            throw BackupException("백업 코드가 올바르지 않아요.")
        }
        if (!APP_ID.equals(root.optString("app"), ignoreCase = true) ||
            root.optString("type") != TYPE_BACKUP
        ) {
            throw BackupException("지목투 백업 코드가 아니에요.")
        }
        val version = root.optInt("version", 0)
        if (version < 1 || version > VERSION) {
            throw BackupException("이 버전에서는 읽을 수 없는 백업이에요.")
        }
        return root.optJSONObject("data") ?: throw BackupException("백업 내용이 비어 있어요.")
    }

    /** 확인 창에 보여 줄 요약 — "할 일 3개 · 최종 목표 2개 · ..." */
    fun summary(data: JSONObject): String {
        val parts = ArrayList<String>()
        parts.add("할 일 ${sanitizeTodos(data.optJSONArray("todos"), System.currentTimeMillis()).length()}개")
        parts.add("최종 목표 ${sanitizeFinalGoals(data.optJSONArray("finalGoals"), System.currentTimeMillis()).size}개")
        parts.add("날짜 점수 ${sanitizeDayScores(data.optJSONObject("dayScores")).length()}일")
        parts.add("감사 일기 ${sanitizeGratitude(data.optJSONArray("gratitude"), GoalStore.dayKey(0)).length()}개")
        parts.add("생각 조각 ${sanitizeNotes(data.optJSONArray("notes"), System.currentTimeMillis()).length()}개")
        return parts.joinToString(" · ")
    }

    /**
     * 확인을 받은 뒤 실제로 기기의 지목투 기록을 백업 내용으로 바꿉니다.
     * 기존 지목투 저장소 네 곳을 비우고 백업 내용으로 다시 채웁니다.
     */
    fun restore(context: Context, data: JSONObject) {
        val now = System.currentTimeMillis()
        val todos = sanitizeTodos(data.optJSONArray("todos"), now)
        val goals = sanitizeFinalGoals(data.optJSONArray("finalGoals"), now)
        val dayScores = sanitizeDayScores(data.optJSONObject("dayScores"))
        val restDays = sanitizeRestDays(data.optJSONArray("restDays"))
        val gratitude = sanitizeGratitude(data.optJSONArray("gratitude"), GoalStore.dayKey(0))
        val notes = sanitizeNotes(data.optJSONArray("notes"), now)

        val goalText = data.optString("goalText").trim()
        val notesTitle = data.optString("notesTitle").trim()
        val theme = data.optJSONObject("theme")

        // 오늘 할 일
        prefs(context, TODO_PREFS).edit()
            .clear()
            .putString("items", todos.toString())
            .commit()

        // 나의 목표 · 날짜별 점수 · 쉬어가는 날 · 최종 목표
        val goalEdit = prefs(context, GOAL_PREFS).edit().clear()
        if (goalText.isNotEmpty()) goalEdit.putString("goal_text", goalText)
        for (day in dayScores.keys()) {
            val o = dayScores.getJSONObject(day)
            goalEdit.putString("score_$day", "${o.getInt("score")}|${o.optString("memo")}")
        }
        for (day in restDays) goalEdit.putBoolean("rest_$day", true)
        val fgArray = JSONArray()
        for (g in goals) {
            fgArray.put(JSONObject().put("id", g.id).put("text", g.text).put("memo", g.memo))
            if (g.scores.length() > 0) {
                goalEdit.putString("final_scores_${g.id}", g.scores.toString())
            }
        }
        goalEdit.putString("final_goals", fgArray.toString())
        goalEdit.commit()

        // 감사 일기 · 생각 조각
        val journalEdit = prefs(context, JOURNAL_PREFS).edit().clear()
            .putString("gratitude_entries", gratitude.toString())
            .putString("note_entries", notes.toString())
        if (notesTitle.isNotEmpty()) journalEdit.putString("notes_title", notesTitle)
        journalEdit.commit()

        // 색 · 배경 (모르는 값이면 기본값으로)
        val accentId = ThemeStore.accent(theme?.optString("accent").orEmpty()).id
        val bgId = ThemeStore.background(theme?.optString("bg").orEmpty()).id
        prefs(context, THEME_PREFS).edit().clear()
            .putString("theme_id", accentId)
            .putString("bg_id", bgId)
            .commit()
    }

    // ---------- 값 다듬기 (잘못된 값은 버리거나 안전한 값으로 바꿉니다) ----------

    private fun sanitizeTodos(arr: JSONArray?, now: Long): JSONArray {
        val out = JSONArray()
        if (arr == null) return out
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val text = o.optString("text").trim()
            if (text.isEmpty()) continue
            var id = o.optString("id").trim()
            if (id.isEmpty()) id = "$now-$i"
            val createdAt = o.optLong("createdAt", 0L).let {
                if (it <= 0L) now - 1000L * (arr.length() - i) else it
            }
            out.put(
                TodoItem(
                    id = id,
                    text = text.take(500),
                    memo = o.optString("memo").take(500),
                    priority = o.optInt("priority", 1).coerceIn(1, 3),
                    done = o.optBoolean("done", false),
                    createdAt = createdAt
                ).toJson()
            )
        }
        return out
    }

    private fun sanitizeFinalGoals(arr: JSONArray?, now: Long): List<GoalBackup> {
        val out = ArrayList<GoalBackup>()
        if (arr == null) return out
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val text = o.optString("text").trim()
            if (text.isEmpty()) continue
            var id = o.optString("id").trim()
            if (id.isEmpty() || seen.contains(id)) {
                id = "fg$now$i"
                if (seen.contains(id)) id = "fg$now-$i"
            }
            seen.add(id)
            val scores = JSONObject()
            val rawScores = o.optJSONObject("scores")
            if (rawScores != null) {
                for (k in rawScores.keys()) {
                    if (!MONTH_RE.matches(k)) continue
                    val v = rawScores.optInt(k, 0)
                    if (v in 1..10) scores.put(k, v)
                }
            }
            out.add(GoalBackup(id, text.take(500), o.optString("memo"), scores))
        }
        return out
    }

    private fun sanitizeDayScores(obj: JSONObject?): JSONObject {
        val out = JSONObject()
        if (obj == null) return out
        for (day in obj.keys()) {
            if (!DAY_RE.matches(day)) continue
            var score = 0
            var memo = ""
            when (val v = obj.opt(day)) {
                is JSONObject -> {
                    score = v.optInt("score", 0)
                    memo = v.optString("memo").replace("|", " ").replace("\n", " ").trim()
                }
                is Number -> score = v.toInt()
            }
            if (score in 1..10) {
                out.put(day, JSONObject().put("score", score).put("memo", memo))
            }
        }
        return out
    }

    private fun sanitizeRestDays(arr: JSONArray?): List<String> {
        val out = ArrayList<String>()
        if (arr == null) return out
        for (i in 0 until arr.length()) {
            val day = arr.optString(i).trim()
            if (DAY_RE.matches(day)) out.add(day)
        }
        return out
    }

    private fun sanitizeGratitude(arr: JSONArray?, today: String): JSONArray {
        val out = JSONArray()
        if (arr == null) return out
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val text = o.optString("text").trim()
            if (text.isEmpty()) continue
            var id = o.optString("id").trim()
            if (id.isEmpty()) id = "gb${System.currentTimeMillis()}$i"
            var date = o.optString("date").trim()
            if (!DAY_RE.matches(date)) date = today
            out.put(
                JSONObject()
                    .put("id", id)
                    .put("date", date)
                    .put("text", text.take(1000))
                    .put("createdAt", o.optString("createdAt"))
                    .put("updatedAt", o.optString("updatedAt"))
            )
        }
        return out
    }

    private fun sanitizeNotes(arr: JSONArray?, now: Long): JSONArray {
        val out = JSONArray()
        if (arr == null) return out
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val text = o.optString("text").trim()
            if (text.isEmpty()) continue
            var id = o.optString("id").trim()
            if (id.isEmpty()) id = "nb$now$i"
            out.put(
                JSONObject()
                    .put("id", id)
                    .put("text", text.take(2000))
                    .put("createdAt", o.optString("createdAt"))
                    .put("updatedAt", o.optString("updatedAt"))
            )
        }
        return out
    }
}
