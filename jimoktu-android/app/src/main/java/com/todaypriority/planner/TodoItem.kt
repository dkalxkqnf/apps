package com.todaypriority.planner

import org.json.JSONObject

/**
 * 할 일 한 건.
 * priority: 1(1순위) ~ 3(3순위)
 */
data class TodoItem(
    val id: String,
    val text: String,
    val memo: String = "",
    val priority: Int = 1,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("text", text)
        .put("memo", memo)
        .put("priority", priority)
        .put("done", done)
        .put("createdAt", createdAt)

    companion object {
        fun fromJson(obj: JSONObject): TodoItem = TodoItem(
            id = obj.optString("id", System.currentTimeMillis().toString()),
            text = obj.optString("text", ""),
            memo = obj.optString("memo", ""),
            priority = obj.optInt("priority", 1).coerceIn(1, 3),
            done = obj.optBoolean("done", false),
            createdAt = obj.optLong("createdAt", 0L)
        )
    }
}
