package com.todaypriority.planner

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

/**
 * 할 일 저장소. SharedPreferences에 JSON 문자열 하나로 기기에만 저장합니다.
 * 서버·계정·클라우드 동기화는 없습니다.
 */
object TodoStore {
    private const val PREFS_NAME = "todo_priority_prefs"
    private const val KEY_ITEMS = "items"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): List<TodoItem> {
        val raw = prefs(context).getString(KEY_ITEMS, null) ?: return emptyList()
        val out = ArrayList<TodoItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val item = TodoItem.fromJson(obj)
                if (item.text.isNotBlank()) out.add(item)
            }
        } catch (e: Exception) {
            return emptyList()
        }
        out.sortWith(
            compareBy<TodoItem> { it.done }
                .thenBy { it.priority }
                .thenByDescending { it.createdAt }
        )
        return out
    }

    fun add(
        context: Context,
        text: String,
        memo: String,
        priority: Int
    ): List<TodoItem> {
        val now = System.currentTimeMillis()
        val item = TodoItem(
            id = "$now-${(1000..9999).random()}",
            text = text,
            memo = memo,
            priority = priority.coerceIn(1, 3),
            done = false,
            createdAt = now
        )
        val list = load(context).toMutableList()
        list.add(item)
        save(context, list)
        return list
    }

    fun toggle(context: Context, id: String): List<TodoItem> {
        val list = load(context).map { if (it.id == id) it.copy(done = !it.done) else it }
        save(context, list)
        return list
    }

    fun cyclePriority(context: Context, id: String): List<TodoItem> {
        val list = load(context).map {
            if (it.id == id) {
                it.copy(priority = if (it.priority >= 3) 1 else it.priority + 1)
            } else {
                it
            }
        }
        save(context, list)
        return list
    }

    fun delete(context: Context, id: String): List<TodoItem> {
        val list = load(context).filterNot { it.id == id }
        save(context, list)
        return list
    }

    private fun save(context: Context, items: List<TodoItem>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        prefs(context).edit().putString(KEY_ITEMS, arr.toString()).apply()
    }
}
