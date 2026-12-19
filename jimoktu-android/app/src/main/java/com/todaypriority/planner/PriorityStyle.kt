package com.todaypriority.planner

/** 순위(1·2·3)에 따른 배지 색상 리소스 묶음. */
object PriorityStyle {
    fun badgeBg(priority: Int): Int = when (priority) {
        1 -> R.drawable.bg_badge_1
        2 -> R.drawable.bg_badge_2
        else -> R.drawable.bg_badge_3
    }

    fun badgeText(priority: Int): Int = when (priority) {
        1 -> R.color.red
        2 -> R.color.amber
        else -> R.color.green
    }

    fun widgetBadgeBg(priority: Int): Int = when (priority) {
        1 -> R.drawable.widget_badge_1
        2 -> R.drawable.widget_badge_2
        else -> R.drawable.widget_badge_3
    }
}
