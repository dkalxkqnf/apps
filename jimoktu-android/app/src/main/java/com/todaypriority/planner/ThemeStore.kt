package com.todaypriority.planner

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat

/** 포인트 색 한 벌 (비비드 8 + 파스텔 5). */
data class Accent(
    val id: String,
    @StringRes val labelRes: Int,
    val key: Int,
    val keyDeep: Int,
    val onKey: Int,
    val hero: List<Int>,
    val pastel: Boolean = false,
    val heroText: Int = Color.WHITE
)

/** 배경 스타일 한 벌 (화이트 · 크림 · 파스텔 · 다크). */
data class BgStyle(
    val id: String,
    @StringRes val labelRes: Int,
    val ground: Int,
    val text: Int,
    val quiet: Int,
    val faint: Int,
    val dark: Boolean = false
)

/** 포인트 색과 배경을 합쳐 실제로 칠할 색을 계산한 결과. */
data class Colors(
    val accent: Accent,
    val bg: BgStyle,
    val key: Int,
    val keyDeep: Int,
    val onKey: Int,
    val ground: Int,
    val card: Int,
    val fill: Int,
    val text: Int,
    val quiet: Int,
    val faint: Int,
    val accentSoft: Int,
    val ink: Int,
    val hero: List<Int>,
    val heroText: Int,
    val dark: Boolean
)

/**
 * 색(포인트) · 배경 선택 저장소와 화면 색 적용 도구.
 *
 * 색을 바꾸는 방법: 화면 트리를 한 번 훑으면서 res/values/colors.xml 의 기준 색
 * (@color/key, @color/fill …)으로 칠해진 부분만 계산된 색으로 바꿔 줍니다.
 * 히어로(그라데이션)는 글자색을 그대로 두려고 건너뛰고 따로 그라데이션을 새로 넣습니다.
 *
 * SharedPreferences 에 기기에만 저장하며 서버로 보내지 않습니다.
 */
object ThemeStore {
    private const val PREFS_NAME = "theme_prefs"
    private const val KEY_ACCENT = "theme_id"
    private const val KEY_BG = "bg_id"
    const val DEFAULT_ACCENT = "coral"
    const val DEFAULT_BG = "cream"

    private fun color(hex: String): Int = Color.parseColor(hex)

    val accents: List<Accent> = listOf(
        Accent(
            id = "coral", labelRes = R.string.theme_coral,
            key = color("#FF7A59"), keyDeep = color("#B03A18"), onKey = color("#FFFFFF"),
            hero = listOf(color("#FF9A76"), color("#FF7A59"), color("#F4607E"))
        ),
        Accent(
            id = "red", labelRes = R.string.theme_red,
            key = color("#E11D48"), keyDeep = color("#9F1239"), onKey = color("#FFFFFF"),
            hero = listOf(color("#F2607C"), color("#E11D48"), color("#BE123C"))
        ),
        Accent(
            id = "navy", labelRes = R.string.theme_navy,
            key = color("#1E3A8A"), keyDeep = color("#172554"), onKey = color("#FFFFFF"),
            hero = listOf(color("#3B5BB5"), color("#1E3A8A"), color("#172554"))
        ),
        Accent(
            id = "charcoal", labelRes = R.string.theme_charcoal,
            key = color("#1F2937"), keyDeep = color("#111827"), onKey = color("#FFFFFF"),
            hero = listOf(color("#4B5563"), color("#1F2937"), color("#0F172A"))
        ),
        Accent(
            id = "sage", labelRes = R.string.theme_sage,
            key = color("#2E9E72"), keyDeep = color("#166B4B"), onKey = color("#FFFFFF"),
            hero = listOf(color("#5CC49A"), color("#2E9E72"), color("#1F7D59"))
        ),
        Accent(
            id = "sky", labelRes = R.string.theme_sky,
            key = color("#2563EB"), keyDeep = color("#1D4ED8"), onKey = color("#FFFFFF"),
            hero = listOf(color("#5B9BF5"), color("#2563EB"), color("#1D4ED8"))
        ),
        Accent(
            id = "lilac", labelRes = R.string.theme_lilac,
            key = color("#7C3AED"), keyDeep = color("#5B21B6"), onKey = color("#FFFFFF"),
            hero = listOf(color("#9D7BF2"), color("#7C3AED"), color("#6D28D9"))
        ),
        Accent(
            id = "rose", labelRes = R.string.theme_rose,
            key = color("#DB2777"), keyDeep = color("#9D174D"), onKey = color("#FFFFFF"),
            hero = listOf(color("#EC6BA6"), color("#DB2777"), color("#BE185D"))
        ),
        Accent(
            id = "babyPink", labelRes = R.string.theme_baby_pink,
            key = color("#F48FB1"), keyDeep = color("#C2185B"), onKey = color("#5A1732"),
            hero = listOf(color("#FBD3E2"), color("#F7B6CE"), color("#F4A0BE")),
            pastel = true, heroText = color("#6B1A3A")
        ),
        Accent(
            id = "lavender", labelRes = R.string.theme_lavender,
            key = color("#B39DDB"), keyDeep = color("#6A4C9C"), onKey = color("#33265A"),
            hero = listOf(color("#DCD2F0"), color("#C6B5E6"), color("#B39DDB")),
            pastel = true, heroText = color("#33265A")
        ),
        Accent(
            id = "mint", labelRes = R.string.theme_mint,
            key = color("#6EE7B7"), keyDeep = color("#065F46"), onKey = color("#064E3B"),
            hero = listOf(color("#C7F5E3"), color("#9BEBCF"), color("#6EE7B7")),
            pastel = true, heroText = color("#064E3B")
        ),
        Accent(
            id = "butter", labelRes = R.string.theme_butter,
            key = color("#FDBA74"), keyDeep = color("#7C2D12"), onKey = color("#7C2D12"),
            hero = listOf(color("#FEE3C8"), color("#FDD0A5"), color("#FDBA74")),
            pastel = true, heroText = color("#7C2D12")
        ),
        Accent(
            id = "soda", labelRes = R.string.theme_soda,
            key = color("#7DD3FC"), keyDeep = color("#0C4A6E"), onKey = color("#0C4A6E"),
            hero = listOf(color("#DFF3FE"), color("#BEE9FD"), color("#7DD3FC")),
            pastel = true, heroText = color("#0C4A6E")
        )
    )

    val backgrounds: List<BgStyle> = listOf(
        BgStyle(
            id = "white", labelRes = R.string.bg_white,
            ground = color("#FFFFFF"), text = color("#23262B"),
            quiet = color("#6B7280"), faint = color("#9CA3AF")
        ),
        BgStyle(
            id = "cream", labelRes = R.string.bg_cream,
            ground = color("#FAF6F0"), text = color("#2B2420"),
            quiet = color("#7A6E65"), faint = color("#B0A49B")
        ),
        BgStyle(
            id = "pastel", labelRes = R.string.bg_pastel,
            ground = color("#FFFFFF"), text = color("#23262B"),
            quiet = color("#66707C"), faint = color("#A6AFBA")
        ),
        BgStyle(
            id = "dark", labelRes = R.string.bg_dark,
            ground = color("#16181D"), text = color("#F2F3F5"),
            quiet = color("#B4BAC4"), faint = color("#7C838F"), dark = true
        )
    )

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun accent(id: String): Accent = accents.firstOrNull { it.id == id } ?: accents.first()

    fun background(id: String): BgStyle = backgrounds.firstOrNull { it.id == id } ?: backgrounds[1]

    fun currentAccent(context: Context): Accent =
        accent(prefs(context).getString(KEY_ACCENT, DEFAULT_ACCENT).orEmpty())

    /** 예전 버전에서 '다크'가 색 하나였어서, 그 값이 남아 있으면 배경 '다크'로 옮겨 줍니다. */
    fun currentBg(context: Context): BgStyle {
        val saved = prefs(context).getString(KEY_BG, null)
        if (!saved.isNullOrBlank()) return background(saved)
        return if (prefs(context).getString(KEY_ACCENT, "").orEmpty() == "dark") backgrounds[3] else background(DEFAULT_BG)
    }

    fun selectAccent(context: Context, id: String) {
        prefs(context).edit().putString(KEY_ACCENT, accent(id).id).apply()
    }

    fun selectBg(context: Context, id: String) {
        prefs(context).edit().putString(KEY_BG, background(id).id).apply()
    }

    /** 포인트 색 + 배경을 합쳐 실제로 칠할 색을 계산합니다. */
    fun colors(context: Context): Colors {
        val a = currentAccent(context)
        val b = currentBg(context)
        val card = if (b.dark) color("#1F232A") else Color.WHITE
        val ground = if (b.id == "pastel") blend(a.key, Color.WHITE, 0.90f) else b.ground
        val fill = if (b.dark) color("#2A2F37") else blend(a.key, card, 0.91f)
        val soft = if (b.dark) blend(a.key, card, 0.80f) else blend(a.key, ground, 0.86f)
        return Colors(
            accent = a,
            bg = b,
            key = a.key,
            keyDeep = a.keyDeep,
            onKey = a.onKey,
            ground = ground,
            card = card,
            fill = fill,
            text = b.text,
            quiet = b.quiet,
            faint = b.faint,
            accentSoft = soft,
            ink = if (b.dark) a.key else if (a.pastel) a.keyDeep else a.key,
            hero = a.hero,
            heroText = if (a.pastel) a.heroText else Color.WHITE,
            dark = b.dark
        )
    }

    /** 창 배경·상태바·히어로·카드·칩까지 고른 색으로 다시 칠합니다. */
    fun apply(activity: Activity, root: View) {
        val c = colors(activity)
        val window = activity.window
        window.setBackgroundDrawable(ColorDrawable(c.ground))
        @Suppress("DEPRECATION")
        window.statusBarColor = c.ground
        @Suppress("DEPRECATION")
        window.navigationBarColor = c.ground
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !c.dark
            isAppearanceLightNavigationBars = !c.dark
        }

        root.setBackgroundColor(c.ground)
        if (root is ViewGroup) recolorGroup(root, activity, c)

        // 히어로는 따로 칠합니다. 파스텔 색이면 히어로 글자를 짙게 바꿔 대비를 지킵니다.
        activity.findViewById<View>(R.id.heroCard)?.background =
            gradient(activity, c.hero[0], c.hero[1], c.hero[2], 24f)
        val soft = heroSoftColor(c)
        listOf(R.id.heroTitle, R.id.heroNum, R.id.goalText).forEach { id ->
            (activity.findViewById<View>(id) as? TextView)?.setTextColor(c.heroText)
        }
        listOf(R.id.heroSub, R.id.heroStatSub, R.id.goalLabel, R.id.goalSub).forEach { id ->
            (activity.findViewById<View>(id) as? TextView)?.setTextColor(soft)
        }
        (activity.findViewById<View>(R.id.goalActionBadge) as? TextView)?.setTextColor(c.keyDeep)
    }

    /** 히어로 안의 흐린 글자색(날짜·안내문). */
    fun heroSoftColor(c: Colors): Int =
        if (c.accent.pastel) blend(c.heroText, c.hero[1], 0.28f) else 0xE0FFFFFF.toInt()

    private fun recolorGroup(group: ViewGroup, context: Context, c: Colors) {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            // 히어로는 자기 글자색(흰색/짙은색)을 그대로 두어야 해서 건너뜁니다.
            if (child.id == R.id.heroCard) continue
            recolorView(child, context, c)
            if (child is ViewGroup) recolorGroup(child, context, c)
        }
    }

    private fun recolorView(view: View, context: Context, c: Colors) {
        if (view is TextView) {
            mapText(view.currentTextColor, context, c)?.let { view.setTextColor(it) }
        }
        val background = view.background
        if (background is GradientDrawable) {
            val drawable = background.mutate() as GradientDrawable
            val colors = drawable.colors
            if (colors != null && colors.size >= 2) {
                drawable.colors = IntArray(colors.size) { mapBackground(colors[it], context, c) ?: colors[it] }
            } else {
                val solid = drawable.color?.defaultColor
                if (solid != null) {
                    mapBackground(solid, context, c)?.let { drawable.setColor(it) }
                }
            }
        }
    }

    private fun mapText(color: Int, context: Context, c: Colors): Int? = when (color) {
        ContextCompat.getColor(context, R.color.text) -> c.text
        ContextCompat.getColor(context, R.color.quiet) -> c.quiet
        ContextCompat.getColor(context, R.color.faint) -> c.faint
        ContextCompat.getColor(context, R.color.key) -> c.ink
        ContextCompat.getColor(context, R.color.on_key) -> c.onKey
        else -> null
    }

    private fun mapBackground(color: Int, context: Context, c: Colors): Int? = when (color) {
        ContextCompat.getColor(context, R.color.card) -> c.card
        ContextCompat.getColor(context, R.color.fill) -> c.fill
        ContextCompat.getColor(context, R.color.key) -> c.key
        ContextCompat.getColor(context, R.color.accent_soft) -> c.accentSoft
        ContextCompat.getColor(context, R.color.ground) -> c.ground
        else -> null
    }

    fun dp(context: Context, value: Float): Int =
        (value * context.resources.displayMetrics.density + 0.5f).toInt()

    fun rounded(context: Context, color: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(color)
        }

    fun pill(context: Context, color: Int): GradientDrawable = rounded(context, color, 999f)

    fun oval(context: Context, color: Int, strokeColor: Int? = null, strokeDp: Float = 2f): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            if (strokeColor != null) setStroke(dp(context, strokeDp), strokeColor)
        }

    fun gradient(context: Context, start: Int, middle: Int, end: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(start, middle, end)
        ).apply {
            cornerRadius = dp(context, radiusDp).toFloat()
        }

    /** 막대 그래프 색. 파스텔 색은 흐려지지 않게 한 단계 진한 톤을 씁니다. */
    fun barColor(c: Colors): Int =
        if (c.dark) c.key else if (c.accent.pastel) blend(c.key, c.keyDeep, 0.45f) else c.key

    /** 두 색을 t(0=from, 1=to) 비율로 섞습니다. */
    fun blend(from: Int, to: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val r = (Color.red(from) + (Color.red(to) - Color.red(from)) * f).toInt()
        val g = (Color.green(from) + (Color.green(to) - Color.green(from)) * f).toInt()
        val b = (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * f).toInt()
        return Color.rgb(r, g, b)
    }
}
