package com.todaypriority.planner.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.todaypriority.planner.GoalStore
import com.todaypriority.planner.MainActivity
import com.todaypriority.planner.PriorityStyle
import com.todaypriority.planner.R
import com.todaypriority.planner.ThemeStore
import com.todaypriority.planner.TodoItem
import com.todaypriority.planner.TodoStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 홈 화면 4x2 위젯.
 * 오늘 남은 할 일을 1순위 → 2순위 → 3순위 순으로 최대 3개 보여 주고,
 * 항목을 누르면 앱을 열지 않고도 바로 완료 체크됩니다.
 */
class PriorityWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE) {
            val id = intent.getStringExtra(EXTRA_ITEM_ID) ?: return
            TodoStore.toggle(context, id)
            updateAll(context)
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.todaypriority.planner.widget.ACTION_TOGGLE"
        const val EXTRA_ITEM_ID = "extra_item_id"
        private const val ROW_COUNT = 3

        private val ROW_IDS = intArrayOf(R.id.widgetRow0, R.id.widgetRow1, R.id.widgetRow2)
        private val CHECK_IDS =
            intArrayOf(R.id.widgetCheck0, R.id.widgetCheck1, R.id.widgetCheck2)
        private val TEXT_IDS =
            intArrayOf(R.id.widgetText0, R.id.widgetText1, R.id.widgetText2)
        private val BADGE_IDS =
            intArrayOf(R.id.widgetBadge0, R.id.widgetBadge1, R.id.widgetBadge2)

        /** 설치된 모든 위젯을 현재 데이터로 다시 그립니다. */
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, PriorityWidgetProvider::class.java)
            )
            ids.forEach { widgetId ->
                updateWidget(context, manager, widgetId)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val colors = ThemeStore.colors(context)
            val views = RemoteViews(context.packageName, R.layout.widget_priority)

            // 고른 배경이 다크면 위젯 바탕도 어둡게, 그 밖에는 흰 카드로 그립니다.
            views.setInt(
                R.id.widgetRoot,
                "setBackgroundResource",
                if (colors.dark) R.drawable.widget_bg_dark else R.drawable.widget_bg
            )
            views.setTextColor(R.id.widgetTitle, colors.text)
            views.setTextColor(R.id.widgetDate, colors.quiet)
            views.setTextColor(R.id.widgetGoal, colors.key)
            views.setTextColor(R.id.widgetCount, colors.quiet)
            views.setTextColor(R.id.widgetFooterText, colors.key)
            views.setTextColor(R.id.widgetEmpty, colors.quiet)
            TEXT_IDS.forEach { views.setTextColor(it, colors.text) }

            val today = SimpleDateFormat("M월 d일 EEEE", Locale.KOREAN).format(Date())
            views.setTextViewText(R.id.widgetDate, today)

            // 사용자가 직접 적은 나의 목표를 위젯 상단에 표시합니다.
            val goal = GoalStore.loadGoal(context)
            views.setTextViewText(
                R.id.widgetGoal,
                if (goal.isBlank()) context.getString(R.string.widget_goal_default) else goal
            )

            // 헤더·푸터를 누르면 앱 열기
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetHeader, openPendingIntent)
            views.setOnClickPendingIntent(R.id.widgetFooter, openPendingIntent)

            val all = TodoStore.load(context)
            val active = all.filter { !it.done }
                .sortedWith(compareBy<TodoItem> { it.priority }.thenBy { it.createdAt })

            views.setTextViewText(
                R.id.widgetCount,
                context.getString(R.string.widget_count, active.size)
            )

            if (active.isEmpty()) {
                for (i in 0 until ROW_COUNT) {
                    views.setViewVisibility(ROW_IDS[i], View.GONE)
                }
                views.setViewVisibility(R.id.widgetEmpty, View.VISIBLE)
                views.setTextViewText(
                    R.id.widgetEmpty,
                    context.getString(
                        if (all.isEmpty()) R.string.widget_empty_none
                        else R.string.widget_empty_all_done
                    )
                )
            } else {
                views.setViewVisibility(R.id.widgetEmpty, View.GONE)
                for (i in 0 until ROW_COUNT) {
                    if (i < active.size) {
                        val item = active[i]
                        views.setViewVisibility(ROW_IDS[i], View.VISIBLE)
                        views.setTextViewText(TEXT_IDS[i], item.text)
                        views.setTextViewText(
                            BADGE_IDS[i],
                            context.getString(R.string.priority_badge, item.priority)
                        )
                        views.setInt(
                            BADGE_IDS[i],
                            "setBackgroundResource",
                            PriorityStyle.widgetBadgeBg(item.priority)
                        )
                        views.setTextColor(
                            BADGE_IDS[i],
                            ContextCompat.getColor(context, PriorityStyle.badgeText(item.priority))
                        )

                        // 항목을 누르면 완료 체크 (앱을 열지 않음)
                        val toggleIntent =
                            Intent(context, PriorityWidgetProvider::class.java).apply {
                                action = ACTION_TOGGLE
                                putExtra(EXTRA_ITEM_ID, item.id)
                            }
                        val togglePendingIntent = PendingIntent.getBroadcast(
                            context,
                            100 + i,
                            toggleIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(ROW_IDS[i], togglePendingIntent)
                        views.setOnClickPendingIntent(CHECK_IDS[i], togglePendingIntent)
                    } else {
                        views.setViewVisibility(ROW_IDS[i], View.GONE)
                    }
                }
            }

            manager.updateAppWidget(widgetId, views)
        }
    }
}
