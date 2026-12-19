package com.todaypriority.planner

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 나의 목표 문구, 날짜별 목표 달성 점수(1~10점), 최종 목표와 달별 점수 저장소.
 * SharedPreferences에 기기에만 저장합니다. 서버·계정·클라우드 동기화는 없습니다.
 */
object GoalStore {
    private const val PREFS_NAME = "goal_priority_prefs"
    private const val KEY_GOAL = "goal_text"
    private const val KEY_SCORE_PREFIX = "score_"
    private const val KEY_REST_PREFIX = "rest_"
    private const val KEY_FINAL_GOALS = "final_goals"
    private const val KEY_FINAL_SCORE_PREFIX = "final_scores_"

    data class DayScore(val score: Int, val memo: String)

    /** 최종 목표 한 개. 긴 진행 현황 메모는 여러 줄을 그대로 담습니다. */
    data class FinalGoal(val id: String, val text: String, val memo: String)

    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 오늘 기준 offsetDays(어제=-1) 날짜를 yyyy-MM-dd 키로 돌려줍니다. */
    fun dayKey(offsetDays: Int = 0): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return dayFormat.format(cal.time)
    }

    fun loadGoal(context: Context): String = prefs(context).getString(KEY_GOAL, "").orEmpty()

    fun saveGoal(context: Context, goal: String) {
        prefs(context).edit().putString(KEY_GOAL, goal.trim()).apply()
    }

    fun loadScore(context: Context, day: String): DayScore? {
        val raw = prefs(context).getString(KEY_SCORE_PREFIX + day, null) ?: return null
        val parts = raw.split("|", limit = 2)
        val score = parts.getOrNull(0)?.toIntOrNull() ?: return null
        if (score !in 1..10) return null
        return DayScore(score, parts.getOrNull(1).orEmpty())
    }

    fun saveScore(context: Context, day: String, score: Int, memo: String) {
        val safeMemo = memo.replace("|", " ").replace("\n", " ").trim()
        prefs(context).edit()
            .putString(KEY_SCORE_PREFIX + day, "${score.coerceIn(1, 10)}|$safeMemo")
            .apply()
    }

    /** 오늘부터 거꾸로 연속으로 점수를 매긴 날 수. 오늘 아직 없으면 어제까지 셉니다. */
    fun streak(context: Context): Int {
        var offset = if (loadScore(context, dayKey(0)) != null) 0 else -1
        var count = 0
        while (count < 3660) {
            if (loadScore(context, dayKey(offset)) == null) break
            count++
            offset--
        }
        return count
    }

    fun isRestDay(context: Context, day: String): Boolean =
        prefs(context).getBoolean(KEY_REST_PREFIX + day, false)

    fun setRestDay(context: Context, day: String, rest: Boolean) {
        prefs(context).edit().putBoolean(KEY_REST_PREFIX + day, rest).apply()
    }

    // ---------- 최종 목표 ----------

    fun loadFinalGoals(context: Context): List<FinalGoal> {
        val raw = prefs(context).getString(KEY_FINAL_GOALS, null) ?: return emptyList()
        val out = ArrayList<FinalGoal>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").orEmpty()
                val text = obj.optString("text").orEmpty()
                if (id.isBlank() || text.isBlank()) continue
                out.add(FinalGoal(id, text, obj.optString("memo").orEmpty()))
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return out
    }

    private fun saveFinalGoals(context: Context, goals: List<FinalGoal>) {
        val arr = JSONArray()
        goals.forEach { goal ->
            val obj = JSONObject()
            obj.put("id", goal.id)
            obj.put("text", goal.text)
            obj.put("memo", goal.memo)
            arr.put(obj)
        }
        prefs(context).edit().putString(KEY_FINAL_GOALS, arr.toString()).apply()
    }

    /** 처음 열었을 때만 예시 목표 두 개를 넣어 둡니다. 지우면 다시 생기지 않습니다. */
    fun ensureFinalSeed(context: Context) {
        if (prefs(context).contains(KEY_FINAL_GOALS)) return
        saveFinalGoals(
            context,
            listOf(
                FinalGoal("fg_seed_1", context.getString(R.string.fg_seed_1), ""),
                FinalGoal("fg_seed_2", context.getString(R.string.fg_seed_2), "")
            )
        )
    }

    fun addFinalGoal(context: Context, text: String): List<FinalGoal> {
        val list = loadFinalGoals(context).toMutableList()
        list.add(
            FinalGoal(
                id = "fg${System.currentTimeMillis()}",
                text = text.trim(),
                memo = ""
            )
        )
        saveFinalGoals(context, list)
        return list
    }

    fun updateFinalGoalText(context: Context, id: String, text: String): List<FinalGoal> {
        val list = loadFinalGoals(context).map { if (it.id == id) it.copy(text = text.trim()) else it }
        saveFinalGoals(context, list)
        return list
    }

    fun saveFinalMemo(context: Context, id: String, memo: String): List<FinalGoal> {
        val list = loadFinalGoals(context).map { if (it.id == id) it.copy(memo = memo) else it }
        saveFinalGoals(context, list)
        return list
    }

    fun deleteFinalGoal(context: Context, id: String): List<FinalGoal> {
        val list = loadFinalGoals(context).filterNot { it.id == id }
        saveFinalGoals(context, list)
        prefs(context).edit().remove(KEY_FINAL_SCORE_PREFIX + id).apply()
        return list
    }

    /** 최종 목표 하나의 달별 점수. 키는 "2026-1"처럼 연도-월입니다. */
    fun loadFinalScores(context: Context, id: String): Map<String, Int> {
        val raw = prefs(context).getString(KEY_FINAL_SCORE_PREFIX + id, null) ?: return emptyMap()
        val out = LinkedHashMap<String, Int>()
        try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.optInt(key, 0)
                if (value in 1..10) out[key] = value
            }
        } catch (e: Exception) {
            return emptyMap()
        }
        return out
    }

    fun scoreKey(year: Int, month: Int): String = "$year-$month"

    fun saveFinalScore(context: Context, id: String, year: Int, month: Int, score: Int): Map<String, Int> {
        val updated = LinkedHashMap(loadFinalScores(context, id))
        updated[scoreKey(year, month)] = score.coerceIn(1, 10)
        val obj = JSONObject()
        updated.forEach { (key, value) -> obj.put(key, value) }
        prefs(context).edit().putString(KEY_FINAL_SCORE_PREFIX + id, obj.toString()).apply()
        return updated
    }
}
