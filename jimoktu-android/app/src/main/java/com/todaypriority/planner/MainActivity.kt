package com.todaypriority.planner

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.todaypriority.planner.databinding.ActivityMainBinding
import com.todaypriority.planner.databinding.DialogGoalBinding
import com.todaypriority.planner.databinding.ItemFinalGoalBinding
import com.todaypriority.planner.databinding.ItemTodoBinding
import com.todaypriority.planner.widget.PriorityWidgetProvider
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var formPriority: Int = 1
    private var todayScore: Int = 0
    private var updatingScoreUi: Boolean = false
    private var currentTab: Int = TAB_TODAY
    private var summaryYear: Int = Calendar.getInstance().get(Calendar.YEAR)

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Android 15+ 엣지투엣지 대응: 시스템 바만큼 내용을 안쪽으로 들입니다.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val isNight =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isNight
            isAppearanceLightNavigationBars = !isNight
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootScroll) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            view.updatePadding(
                left = bars.left,
                top = bars.top,
                right = bars.right,
                bottom = bars.bottom
            )
            insets
        }

        setupGoal()
        setupScore()
        setupRest()
        setupShare()
        setupBackup()
        setupChips()
        setupAddForm()
        setupTabs()
        setupPalette()
        setupFinal()

        renderGoal()
        selectTab(TAB_TODAY, rerender = false)
        refreshAll()
    }

    override fun onResume() {
        super.onResume()
        // 위젯에서 체크한 내용이 있거나 날짜가 바뀌었을 때 바로 반영합니다.
        refreshAll()
    }

    /** 화면에 보이는 것들을 모두 다시 그리고, 마지막에 고른 색을 입힙니다. */
    private fun refreshAll() {
        render()
        renderScore()
        renderRest()
        stylePriorityChips()
        when (currentTab) {
            TAB_GRATITUDE -> renderGratitude()
            TAB_NOTES -> renderNotes()
            TAB_FINAL -> renderFinal()
        }
        styleTabs()
        ThemeStore.apply(this, binding.root)
        bindHeroSub()
        val colors = ThemeStore.colors(this)
        binding.btnAdd.background = ThemeStore.rounded(this, colors.key, 14f)
    }

    /** 상단 「날짜 · 지(도) · 목(표) · 투(두리스트)」 — 지·목·투는 크고 굵게, 괄호 뜻풀이는 작고 살짝 연하게. */
    private fun bindHeroSub() {
        val dateText = SimpleDateFormat("M월 d일 EEEE", Locale.KOREAN).format(Date())
        val full = getString(R.string.hero_sub_format, dateText)
        val sb = SpannableStringBuilder(full)
        val colors = ThemeStore.colors(this)
        val soft = ThemeStore.heroSoftColor(colors)
        val faint = Color.argb(
            (255 * 0.82f).toInt(),
            Color.red(soft), Color.green(soft), Color.blue(soft)
        )
        val meanStart = full.indexOf("지(도)")
        if (meanStart >= 0) {
            val tokens = listOf("지(도)", " · ", "목(표)", " · ", "투(두리스트)")
            var i = meanStart
            for (tok in tokens) {
                val a = i
                val b = i + tok.length
                if (tok == " · ") {
                    sb.setSpan(RelativeSizeSpan(0.9f), a, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(ForegroundColorSpan(faint), a, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                } else {
                    sb.setSpan(RelativeSizeSpan(1.15f), a, a + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(StyleSpan(Typeface.BOLD), a, a + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(ForegroundColorSpan(colors.heroText), a, a + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(RelativeSizeSpan(0.78f), a + 1, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(ForegroundColorSpan(faint), a + 1, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                i = b
            }
        }
        binding.heroSub.text = sb
    }

    // ---------- 탭 ----------

    private var editingNoteTitle: Boolean = false

    private fun setupTabs() {
        binding.tabToday.setOnClickListener { selectTab(TAB_TODAY) }
        binding.tabGratitude.setOnClickListener { selectTab(TAB_GRATITUDE) }
        binding.tabNotes.setOnClickListener { selectTab(TAB_NOTES) }
        binding.tabFinal.setOnClickListener { selectTab(TAB_FINAL) }
        setupSwipe()
    }

    /** 화면을 좌우로 넘겨 옆 페이지로 이동합니다. */
    private fun setupSwipe() {
        var startX = 0f
        var startY = 0f
        binding.rootScroll.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                }
                MotionEvent.ACTION_UP -> {
                    val dx = event.rawX - startX
                    val dy = event.rawY - startY
                    if (Math.abs(dx) > ThemeStore.dp(this, 64f) && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                        val next = if (dx < 0) currentTab + 1 else currentTab - 1
                        if (next in TAB_TODAY..TAB_FINAL) {
                            selectTab(next)
                            return@setOnTouchListener true
                        }
                    }
                }
            }
            false
        }
    }

    private fun selectTab(tab: Int, rerender: Boolean = true) {
        currentTab = tab
        binding.todayContainer.visibility = if (tab == TAB_TODAY) View.VISIBLE else View.GONE
        binding.gratitudeContainer.visibility = if (tab == TAB_GRATITUDE) View.VISIBLE else View.GONE
        binding.notesContainer.visibility = if (tab == TAB_NOTES) View.VISIBLE else View.GONE
        binding.finalContainer.visibility = if (tab == TAB_FINAL) View.VISIBLE else View.GONE
        if (rerender) {
            when (tab) {
                TAB_GRATITUDE -> renderGratitude()
                TAB_NOTES -> renderNotes()
                TAB_FINAL -> {
                    GoalStore.ensureFinalSeed(this)
                    renderFinal()
                }
            }
        }
        styleTabs()
        ThemeStore.apply(this, binding.root)
        val colors = ThemeStore.colors(this)
        binding.btnAdd.background = ThemeStore.rounded(this, colors.key, 14f)
        binding.rootScroll.scrollTo(0, 0)
    }

    private fun styleTabs() {
        val colors = ThemeStore.colors(this)
        val tabs = listOf(
            TAB_TODAY to binding.tabToday,
            TAB_GRATITUDE to binding.tabGratitude,
            TAB_NOTES to binding.tabNotes,
            TAB_FINAL to binding.tabFinal
        )
        tabs.forEach { (tab, view) ->
            val selected = currentTab == tab
            view.background = ThemeStore.pill(this, if (selected) colors.card else Color.TRANSPARENT)
            view.setTextColor(if (selected) colors.ink else colors.quiet)
        }
        binding.tabNotes.text = JournalStore.noteTitle(this)
    }

    // ---------- 감사 일기 · 생각 조각 공통 UI ----------

    private fun journalCard(): LinearLayout {
        val colors = ThemeStore.colors(this)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeStore.rounded(this@MainActivity, colors.card, 20f)
            setPadding(
                ThemeStore.dp(this@MainActivity, 16f), ThemeStore.dp(this@MainActivity, 14f),
                ThemeStore.dp(this@MainActivity, 16f), ThemeStore.dp(this@MainActivity, 14f)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = ThemeStore.dp(this@MainActivity, 10f) }
        }
    }

    private fun journalInput(colors: Colors, hintText: String, minLines: Int): EditText =
        EditText(this).apply {
            setTextColor(colors.text)
            setHintTextColor(colors.faint)
            hint = hintText
            textSize = 15f
            this.minLines = minLines
            maxLines = 8
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            background = ThemeStore.rounded(this@MainActivity, colors.fill, 16f)
            setPadding(
                ThemeStore.dp(this@MainActivity, 14f), ThemeStore.dp(this@MainActivity, 12f),
                ThemeStore.dp(this@MainActivity, 14f), ThemeStore.dp(this@MainActivity, 12f)
            )
        }

    private fun journalButton(label: String, primary: Boolean, colors: Colors): TextView =
        TextView(this).apply {
            text = label
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(if (primary) colors.onKey else colors.quiet)
            background = ThemeStore.pill(this@MainActivity, if (primary) colors.key else colors.fill)
            setPadding(
                ThemeStore.dp(this@MainActivity, 16f), ThemeStore.dp(this@MainActivity, 11f),
                ThemeStore.dp(this@MainActivity, 16f), ThemeStore.dp(this@MainActivity, 11f)
            )
            isClickable = true
            isFocusable = true
        }

    private fun addWithTopMargin(parent: LinearLayout, view: View, marginTopDp: Float) {
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = ThemeStore.dp(this@MainActivity, marginTopDp) }
        parent.addView(view, lp)
    }

    private fun journalHeading(container: LinearLayout, title: String, countText: String, colors: Colors) {
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleView = TextView(this).apply {
            text = title
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colors.text)
        }
        head.addView(titleView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val countView = TextView(this).apply {
            text = countText
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colors.key)
            background = ThemeStore.pill(this@MainActivity, colors.accentSoft)
            setPadding(
                ThemeStore.dp(this@MainActivity, 10f), ThemeStore.dp(this@MainActivity, 3f),
                ThemeStore.dp(this@MainActivity, 10f), ThemeStore.dp(this@MainActivity, 3f)
            )
        }
        head.addView(countView)
        container.addView(head)
    }

    private fun journalSub(container: LinearLayout, subText: String, colors: Colors) {
        container.addView(TextView(this).apply {
            text = subText
            textSize = 12f
            setTextColor(colors.quiet)
            setPadding(0, ThemeStore.dp(this@MainActivity, 4f), 0, 0)
        })
    }

    /** 감사 일기·생각 조각 한 개 카드 (본문 + 수정/삭제) */
    private fun entryCard(
        text: String,
        createdAt: String,
        updatedAt: String,
        colors: Colors,
        onUpdate: (String) -> Unit,
        onDelete: () -> Unit,
        onRefresh: () -> Unit
    ): LinearLayout {
        val card = journalCard()
        val timeText = listOf(
            createdAt.take(16).replace("T", " "),
            if (updatedAt.isNotEmpty()) "수정됨" else ""
        ).filter { it.isNotEmpty() }.joinToString(" · ")
        card.addView(TextView(this).apply {
            this.text = timeText
            textSize = 11f
            setTextColor(colors.quiet)
        })
        card.addView(TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(colors.text)
            setPadding(0, ThemeStore.dp(this@MainActivity, 6f), 0, ThemeStore.dp(this@MainActivity, 6f))
        })
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        val editBtn = journalButton(getString(R.string.fg_edit), false, colors).apply {
            setOnClickListener {
                val edit = EditText(this@MainActivity).apply {
                    setText(text)
                    setTextColor(colors.text)
                    textSize = 15f
                    minLines = 2
                    maxLines = 8
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    background = ThemeStore.rounded(this@MainActivity, colors.fill, 16f)
                    setPadding(
                        ThemeStore.dp(this@MainActivity, 14f), ThemeStore.dp(this@MainActivity, 12f),
                        ThemeStore.dp(this@MainActivity, 14f), ThemeStore.dp(this@MainActivity, 12f)
                    )
                }
                val ok = journalButton(getString(R.string.fg_save), true, colors).apply {
                    setOnClickListener { onUpdate(edit.text.toString()) }
                }
                val no = journalButton(getString(R.string.cancel), false, colors).apply {
                    setOnClickListener { onRefresh() }
                }
                card.removeAllViews()
                card.addView(edit)
                addWithTopMargin(card, ok, 8f)
                addWithTopMargin(card, no, 6f)
            }
        }
        val delBtn = journalButton(getString(R.string.fg_delete), false, colors).apply {
            setOnClickListener { onDelete() }
        }
        val editLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = ThemeStore.dp(this@MainActivity, 6f) }
        actions.addView(editBtn, editLp)
        actions.addView(delBtn)
        card.addView(actions)
        return card
    }

    // ---------- 감사 일기 ----------

    private fun renderGratitude() {
        val box = binding.gratitudeContainer
        box.removeAllViews()
        val colors = ThemeStore.colors(this)
        val entries = JournalStore.loadGratitude(this)

        journalHeading(
            box, getString(R.string.gratitude_title),
            getString(R.string.journal_count_format, entries.size), colors
        )
        journalSub(box, getString(R.string.gratitude_sub), colors)

        val formCard = journalCard()
        val input = journalInput(colors, getString(R.string.gratitude_input_hint), 3)
        formCard.addView(input)
        listOf(
            R.string.gratitude_preset_1,
            R.string.gratitude_preset_2,
            R.string.gratitude_preset_3
        ).forEach { res ->
            val chip = journalButton(getString(res), false, colors).apply {
                textSize = 13f
                setOnClickListener { input.setText(getString(res)); input.setSelection(input.text.length) }
            }
            addWithTopMargin(formCard, chip, 6f)
        }
        val saveBtn = journalButton(getString(R.string.gratitude_save), true, colors).apply {
            setOnClickListener {
                val value = input.text.toString().trim()
                if (value.isEmpty()) return@setOnClickListener
                JournalStore.addGratitude(this@MainActivity, value)
                Toast.makeText(this@MainActivity, R.string.gratitude_saved_toast, Toast.LENGTH_SHORT).show()
                renderGratitude()
            }
        }
        addWithTopMargin(formCard, saveBtn, 8f)
        box.addView(formCard)

        if (entries.isEmpty()) {
            box.addView(TextView(this).apply {
                text = getString(R.string.gratitude_empty)
                gravity = Gravity.CENTER
                textSize = 13f
                setTextColor(colors.quiet)
                setPadding(0, ThemeStore.dp(this@MainActivity, 18f), 0, ThemeStore.dp(this@MainActivity, 18f))
            })
            return
        }
        var lastDate = ""
        entries.forEach { e ->
            if (e.date != lastDate) {
                lastDate = e.date
                val label = e.date + if (e.date == GoalStore.dayKey(0)) " · 오늘" else ""
                box.addView(TextView(this).apply {
                    text = label
                    textSize = 12f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(colors.quiet)
                    setPadding(
                        ThemeStore.dp(this@MainActivity, 4f), ThemeStore.dp(this@MainActivity, 12f),
                        0, ThemeStore.dp(this@MainActivity, 2f)
                    )
                })
            }
            box.addView(entryCard(
                e.text, e.createdAt, e.updatedAt, colors,
                onUpdate = { v -> JournalStore.updateGratitude(this@MainActivity, e.id, v); renderGratitude() },
                onDelete = { JournalStore.deleteGratitude(this@MainActivity, e.id); renderGratitude() },
                onRefresh = { renderGratitude() }
            ))
        }
    }

    // ---------- 생각 조각 ----------

    private fun renderNotes() {
        val box = binding.notesContainer
        box.removeAllViews()
        val colors = ThemeStore.colors(this)
        val title = JournalStore.noteTitle(this)
        binding.tabNotes.text = title

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(TextView(this).apply {
            text = title
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(colors.text)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(journalButton(getString(R.string.notes_title_edit), false, colors).apply {
            setOnClickListener { editingNoteTitle = true; renderNotes() }
        })
        box.addView(head)
        journalSub(box, getString(R.string.notes_sub), colors)

        if (editingNoteTitle) {
            val card = journalCard()
            val input = EditText(this).apply {
                setText(title)
                setTextColor(colors.text)
                hint = getString(R.string.notes_title_hint)
                setHintTextColor(colors.faint)
                textSize = 15f
                maxLines = 1
                inputType = InputType.TYPE_CLASS_TEXT
                background = ThemeStore.rounded(this@MainActivity, colors.fill, 16f)
                setPadding(
                    ThemeStore.dp(this@MainActivity, 14f), ThemeStore.dp(this@MainActivity, 12f),
                    ThemeStore.dp(this@MainActivity, 14f), ThemeStore.dp(this@MainActivity, 12f)
                )
            }
            card.addView(input)
            listOf(
                R.string.notes_title_preset_1,
                R.string.notes_title_preset_2,
                R.string.notes_title_preset_3
            ).forEach { res ->
                addWithTopMargin(card, journalButton(getString(res), false, colors).apply {
                    textSize = 13f
                    setOnClickListener { input.setText(getString(res)); input.setSelection(input.text.length) }
                }, 6f)
            }
            addWithTopMargin(card, journalButton(getString(R.string.fg_save), true, colors).apply {
                setOnClickListener {
                    val value = input.text.toString().trim()
                    if (value.isEmpty()) return@setOnClickListener
                    JournalStore.saveNoteTitle(this@MainActivity, value)
                    editingNoteTitle = false
                    renderNotes()
                    styleTabs()
                }
            }, 8f)
            addWithTopMargin(card, journalButton(getString(R.string.cancel), false, colors).apply {
                setOnClickListener { editingNoteTitle = false; renderNotes() }
            }, 6f)
            box.addView(card)
        }

        val formCard = journalCard()
        val input = journalInput(colors, getString(R.string.notes_input_hint), 4)
        formCard.addView(input)
        addWithTopMargin(formCard, journalButton(getString(R.string.fg_save), true, colors).apply {
            setOnClickListener {
                val value = input.text.toString().trim()
                if (value.isEmpty()) return@setOnClickListener
                JournalStore.addNote(this@MainActivity, value)
                Toast.makeText(this@MainActivity, R.string.notes_saved_toast, Toast.LENGTH_SHORT).show()
                renderNotes()
            }
        }, 8f)
        box.addView(formCard)

        val notes = JournalStore.loadNotes(this)
        if (notes.isEmpty()) {
            box.addView(TextView(this).apply {
                text = getString(R.string.notes_empty)
                gravity = Gravity.CENTER
                textSize = 13f
                setTextColor(colors.quiet)
                setPadding(0, ThemeStore.dp(this@MainActivity, 18f), 0, ThemeStore.dp(this@MainActivity, 18f))
            })
            return
        }
        notes.forEach { n ->
            box.addView(entryCard(
                n.text, n.createdAt, n.updatedAt, colors,
                onUpdate = { v -> JournalStore.updateNote(this@MainActivity, n.id, v); renderNotes() },
                onDelete = { JournalStore.deleteNote(this@MainActivity, n.id); renderNotes() },
                onRefresh = { renderNotes() }
            ))
        }
    }

    // ---------- 색(포인트) · 배경 ----------

    private fun setupPalette() {
        buildAccentRow()
        buildBgRow()
    }

    private fun buildAccentRow() {
        binding.paletteRow.removeAllViews()
        val current = ThemeStore.currentAccent(this)
        val size = ThemeStore.dp(this, 32f)
        val gap = ThemeStore.dp(this, 4f)
        ThemeStore.accents.forEach { accent ->
            val selected = accent.id == current.id
            val swatch = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    setMargins(gap, gap, gap, gap)
                }
                gravity = Gravity.CENTER
                text = if (selected) "✓" else ""
                setTextColor(accent.onKey)
                textSize = 11f
                isClickable = true
                isFocusable = true
                contentDescription = getString(R.string.swatch_desc, getString(accent.labelRes))
                background = ThemeStore.oval(
                    this@MainActivity,
                    accent.key,
                    if (selected) accent.keyDeep else ThemeStore.blend(accent.key, accent.onKey, 0.35f),
                    if (selected) 2.5f else 1.5f
                )
                setOnClickListener { chooseAccent(accent.id) }
            }
            binding.paletteRow.addView(swatch)
        }
    }

    private fun buildBgRow() {
        binding.bgRow.removeAllViews()
        val colors = ThemeStore.colors(this)
        val current = colors.bg
        val gap = ThemeStore.dp(this, 4f)
        ThemeStore.backgrounds.forEach { bg ->
            val selected = bg.id == current.id
            val dotColor = if (bg.id == "pastel") {
                ThemeStore.blend(colors.accent.key, Color.WHITE, 0.90f)
            } else {
                bg.ground
            }
            val chip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    ThemeStore.dp(this@MainActivity, 40f)
                ).apply { setMargins(gap, gap, gap, gap) }
                setPadding(
                    ThemeStore.dp(this@MainActivity, 12f), 0,
                    ThemeStore.dp(this@MainActivity, 12f), 0
                )
                isClickable = true
                isFocusable = true
                contentDescription = getString(R.string.bg_desc, getString(bg.labelRes))
                setOnClickListener { chooseBg(bg.id) }
                background = chipBackground(colors, bg.id == current.id)
            }
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ThemeStore.dp(this@MainActivity, 14f),
                    ThemeStore.dp(this@MainActivity, 14f)
                )
                background = ThemeStore.oval(this@MainActivity, dotColor, colors.faint, 1f)
            }
            val label = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = ThemeStore.dp(this@MainActivity, 6f) }
                text = getString(bg.labelRes)
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(if (selected) colors.ink else colors.quiet)
            }
            chip.addView(dot)
            chip.addView(label)
            binding.bgRow.addView(chip)
        }
    }

    private fun chipBackground(colors: Colors, selected: Boolean): GradientDrawable {
        val drawable = ThemeStore.pill(
            this,
            if (selected) colors.accentSoft else colors.card
        )
        drawable.setStroke(
            ThemeStore.dp(this, 1f),
            if (selected) colors.key else colors.faint
        )
        return drawable
    }

    private fun chooseAccent(id: String) {
        ThemeStore.selectAccent(this, id)
        setupPalette()
        refreshAll()
        PriorityWidgetProvider.updateAll(this)
        val accent = ThemeStore.currentAccent(this)
        Toast.makeText(
            this,
            getString(R.string.accent_saved, getString(accent.labelRes)),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun chooseBg(id: String) {
        ThemeStore.selectBg(this, id)
        setupPalette()
        refreshAll()
        PriorityWidgetProvider.updateAll(this)
        val bg = ThemeStore.currentBg(this)
        Toast.makeText(
            this,
            getString(R.string.bg_saved, getString(bg.labelRes)),
            Toast.LENGTH_SHORT
        ).show()
    }

    // ---------- 나의 목표 배너 ----------

    private fun setupGoal() {
        binding.goalBox.setOnClickListener { showGoalDialog() }
        binding.goalText.setOnClickListener { showGoalDialog() }
        binding.goalActionBadge.setOnClickListener { showGoalDialog() }
        renderGoal()
    }

    // 목표가 비어 있으면 직접 적어 보라는 안내와 '✏️ 목표 작성',
    // 저장된 목표가 있으면 그 문구와 '✏️ 수정' 배지를 보여 줍니다.
    private fun renderGoal() {
        val goal = GoalStore.loadGoal(this).trim()
        if (goal.isEmpty()) {
            binding.goalText.text = getString(R.string.goal_default)
            binding.goalSub.text = getString(R.string.goal_examples)
            binding.goalActionBadge.text = getString(R.string.goal_action_write)
        } else {
            binding.goalText.text = goal
            binding.goalSub.text = getString(R.string.goal_tap_hint)
            binding.goalActionBadge.text = getString(R.string.goal_action_edit)
        }
    }

    private fun showGoalDialog() {
        val savedGoal = GoalStore.loadGoal(this).trim()
        val dialogBinding = DialogGoalBinding.inflate(layoutInflater)
        dialogBinding.goalInput.setText(savedGoal)
        dialogBinding.goalInput.setSelection(dialogBinding.goalInput.text.length)

        val fill: (String) -> Unit = { preset ->
            dialogBinding.goalInput.setText(preset)
            dialogBinding.goalInput.setSelection(dialogBinding.goalInput.text.length)
        }
        dialogBinding.preset1.setOnClickListener { fill(getString(R.string.goal_preset_1)) }
        dialogBinding.preset2.setOnClickListener { fill(getString(R.string.goal_preset_2)) }
        dialogBinding.preset3.setOnClickListener { fill(getString(R.string.goal_preset_3)) }
        dialogBinding.preset4.setOnClickListener { fill(getString(R.string.goal_preset_4)) }

        val dialog = AlertDialog.Builder(this)
            .setTitle(
                if (savedGoal.isEmpty()) R.string.goal_dialog_title_write
                else R.string.goal_dialog_title_edit
            )
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.save) { _, _ ->
                GoalStore.saveGoal(this, dialogBinding.goalInput.text?.toString().orEmpty())
                renderGoal()
                PriorityWidgetProvider.updateAll(this)
            }
            .setNegativeButton(R.string.cancel, null)
            .create()

        // 다이얼로그가 뜨면 바로 입력칸에 커서를 두고 키보드를 올립니다.
        dialog.setOnShowListener {
            dialogBinding.goalInput.requestFocus()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
            dialogBinding.goalInput.post {
                getSystemService(InputMethodManager::class.java)
                    ?.showSoftInput(dialogBinding.goalInput, InputMethodManager.SHOW_IMPLICIT)
            }
        }
        dialog.show()
    }

    // ---------- 오늘의 목표 달성 점수 ----------

    private fun scoreButtons(): List<TextView> = listOf(
        binding.score1, binding.score2, binding.score3, binding.score4, binding.score5,
        binding.score6, binding.score7, binding.score8, binding.score9, binding.score10
    )

    private fun setupScore() {
        scoreButtons().forEachIndexed { index, button ->
            button.setOnClickListener {
                todayScore = index + 1
                GoalStore.saveScore(
                    this,
                    GoalStore.dayKey(0),
                    todayScore,
                    binding.scoreMemo.text?.toString().orEmpty()
                )
                renderScore()
                ThemeStore.apply(this, binding.root)
            }
        }
        binding.scoreMemo.doAfterTextChanged { text ->
            if (updatingScoreUi || todayScore !in 1..10) return@doAfterTextChanged
            GoalStore.saveScore(
                this,
                GoalStore.dayKey(0),
                todayScore,
                text?.toString().orEmpty()
            )
            renderTrend()
        }
    }

    private fun renderScore() {
        val saved = GoalStore.loadScore(this, GoalStore.dayKey(0))
        todayScore = saved?.score ?: 0

        val memo = saved?.memo.orEmpty()
        if (binding.scoreMemo.text?.toString() != memo) {
            updatingScoreUi = true
            binding.scoreMemo.setText(memo)
            updatingScoreUi = false
        }

        scoreButtons().forEachIndexed { index, button ->
            val selected = (index + 1) == todayScore
            button.setBackgroundResource(if (selected) R.drawable.bg_chip_sel else R.drawable.bg_chip)
            button.setTextColor(
                ContextCompat.getColor(this, if (selected) R.color.on_key else R.color.quiet)
            )
        }

        val streak = GoalStore.streak(this)
        binding.streakText.text = if (streak > 0) {
            getString(R.string.streak_format, streak)
        } else {
            getString(R.string.streak_none)
        }

        renderTrend()
    }

    private fun renderTrend() {
        binding.trendRow.removeAllViews()
        val density = resources.displayMetrics.density
        val dayLabels = arrayOf("일", "월", "화", "수", "목", "금", "토")
        var sum = 0
        var count = 0

        for (offset in -6..0) {
            val entry = GoalStore.loadScore(this, GoalStore.dayKey(offset))
            if (entry != null) {
                sum += entry.score
                count++
            }

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val scoreLbl = TextView(this).apply {
                text = entry?.score?.toString().orEmpty()
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.quiet))
            }
            col.addView(scoreLbl)

            val barHeight = ((if (entry != null) 6 + entry.score * 3 else 4) * density).toInt()
            val bar = View(this).apply {
                layoutParams = LinearLayout.LayoutParams((10 * density).toInt(), barHeight)
                setBackgroundResource(
                    if (entry != null) R.drawable.bg_trend_bar_on else R.drawable.bg_trend_bar_off
                )
            }
            col.addView(bar)

            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            val label = if (offset == 0) {
                getString(R.string.today_label)
            } else {
                dayLabels[cal.get(Calendar.DAY_OF_WEEK) - 1]
            }
            val dayLbl = TextView(this).apply {
                text = label
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(
                    ContextCompat.getColor(
                        this@MainActivity,
                        if (offset == 0) R.color.key else R.color.quiet
                    )
                )
                if (offset == 0) setTypeface(typeface, Typeface.BOLD)
            }
            col.addView(dayLbl)

            binding.trendRow.addView(col)
        }

        binding.trendSummary.text = if (count > 0) {
            getString(R.string.trend_summary, sum.toDouble() / count, count)
        } else {
            getString(R.string.trend_none)
        }
    }

    // ---------- 쉬어가는 날 푸터 ----------

    private fun setupRest() {
        binding.restBtn.setOnClickListener {
            val day = GoalStore.dayKey(0)
            GoalStore.setRestDay(this, day, !GoalStore.isRestDay(this, day))
            renderRest()
            ThemeStore.apply(this, binding.root)
        }
        renderRest()
    }

    private fun renderRest() {
        val on = GoalStore.isRestDay(this, GoalStore.dayKey(0))
        binding.restMsg.text = getString(
            if (on) R.string.rest_message_active else R.string.rest_message
        )
        binding.restBtn.text = getString(if (on) R.string.rest_chip_active else R.string.rest_chip)
        binding.restBtn.setBackgroundResource(if (on) R.drawable.bg_chip_sel else R.drawable.bg_chip)
        binding.restBtn.setTextColor(
            ContextCompat.getColor(this, if (on) R.color.on_key else R.color.quiet)
        )
    }

    // ---------- 카톡·친구에게 공유 ----------

    /** 카톡·문자 등으로 지목투 주소를 보낼 수 있게 공유 시트를 띄웁니다. */
    private fun setupShare() {
        binding.shareBtn.setOnClickListener {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_title))
                putExtra(Intent.EXTRA_TEXT, getString(R.string.share_text) + "\n" + SHARE_URL)
            }
            try {
                startActivity(Intent.createChooser(send, getString(R.string.share_btn)))
            } catch (e: Exception) {
                Toast.makeText(this, SHARE_URL, Toast.LENGTH_LONG).show()
            }
        }
    }

    // ---------- 기기 옮기기 · 백업 ----------

    private fun setupBackup() {
        binding.backupCopyBtn.setOnClickListener { copyBackupCode() }
        binding.backupImportBtn.setOnClickListener { showImportDialog() }
    }

    /** 모든 기록을 백업 코드로 만들어 클립보드에 복사합니다. */
    private fun copyBackupCode() {
        val code = try {
            BackupStore.exportCode(this)
        } catch (e: Exception) {
            Toast.makeText(this, R.string.backup_copy_failed, Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard == null) {
            Toast.makeText(this, R.string.backup_copy_failed, Toast.LENGTH_SHORT).show()
            return
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("지목투 백업 코드", code))
        Toast.makeText(this, R.string.backup_copied, Toast.LENGTH_LONG).show()
    }

    /** 백업 코드를 붙여넣는 창 → 확인을 받은 뒤 복원합니다. */
    private fun showImportDialog() {
        val colors = ThemeStore.colors(this)
        val input = EditText(this).apply {
            hint = getString(R.string.backup_import_hint)
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            minLines = 4
            maxLines = 8
            textSize = 13f
            setPadding(
                ThemeStore.dp(this@MainActivity, 14f), ThemeStore.dp(this@MainActivity, 12f),
                ThemeStore.dp(this@MainActivity, 14f), ThemeStore.dp(this@MainActivity, 12f)
            )
            background = ThemeStore.rounded(this@MainActivity, colors.fill, 14f)
            setTextColor(colors.text)
            setHintTextColor(colors.faint)
        }
        val wrapper = FrameLayout(this).apply {
            setPadding(
                ThemeStore.dp(this@MainActivity, 22f), ThemeStore.dp(this@MainActivity, 14f),
                ThemeStore.dp(this@MainActivity, 22f), ThemeStore.dp(this@MainActivity, 4f)
            )
            addView(input)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.backup_import_title)
            .setMessage(R.string.backup_import_message)
            .setView(wrapper)
            .setPositiveButton(R.string.backup_import_ok, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            input.requestFocus()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val data = try {
                    BackupStore.parse(input.text?.toString().orEmpty())
                } catch (e: BackupStore.BackupException) {
                    Toast.makeText(this, e.message ?: getString(R.string.backup_restore_failed), Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                } catch (e: Exception) {
                    Toast.makeText(this, R.string.backup_restore_failed, Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                dialog.dismiss()
                confirmRestore(data)
            }
            input.post {
                getSystemService(InputMethodManager::class.java)
                    ?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
            }
        }
        dialog.show()
    }

    /** 기기의 지금 기록을 백업 내용으로 바꿔도 되는지 한 번 더 묻습니다. */
    private fun confirmRestore(data: JSONObject) {
        val summary = try {
            BackupStore.summary(data)
        } catch (e: Exception) {
            getString(R.string.backup_restore_failed)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.backup_confirm_title)
            .setMessage(getString(R.string.backup_confirm_message, summary))
            .setPositiveButton(R.string.backup_confirm_ok) { _, _ ->
                try {
                    BackupStore.restore(this, data)
                } catch (e: Exception) {
                    Toast.makeText(this, R.string.backup_restore_failed, Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                // 화면·위젯을 모두 새 내용으로 다시 그립니다.
                renderGoal()
                refreshAll()
                PriorityWidgetProvider.updateAll(this)
                Toast.makeText(this, R.string.backup_imported, Toast.LENGTH_LONG).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---------- 할 일 추가/목록 ----------

    private fun setupChips() {
        binding.chipP1.setOnClickListener {
            formPriority = 1
            stylePriorityChips()
        }
        binding.chipP2.setOnClickListener {
            formPriority = 2
            stylePriorityChips()
        }
        binding.chipP3.setOnClickListener {
            formPriority = 3
            stylePriorityChips()
        }
        stylePriorityChips()
    }

    private fun stylePriorityChips() {
        styleChip(binding.chipP1, formPriority == 1)
        styleChip(binding.chipP2, formPriority == 2)
        styleChip(binding.chipP3, formPriority == 3)
    }

    private fun styleChip(view: TextView, selected: Boolean) {
        view.setBackgroundResource(if (selected) R.drawable.bg_chip_sel else R.drawable.bg_chip)
        view.setTextColor(
            ContextCompat.getColor(this, if (selected) R.color.on_key else R.color.quiet)
        )
    }

    private fun setupAddForm() {
        binding.btnAdd.setOnClickListener { addItem() }
        binding.inputTitle.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO) {
                addItem()
                true
            } else {
                false
            }
        }
    }

    private fun addItem() {
        val text = binding.inputTitle.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) {
            binding.inputTitle.requestFocus()
            return
        }
        val memo = binding.inputMemo.text?.toString()?.trim().orEmpty()
        TodoStore.add(
            context = this,
            text = text,
            memo = memo,
            priority = formPriority
        )
        binding.inputTitle.setText("")
        binding.inputMemo.setText("")
        binding.inputTitle.clearFocus()
        binding.inputMemo.clearFocus()
        getSystemService(InputMethodManager::class.java)
            ?.hideSoftInputFromWindow(binding.inputTitle.windowToken, 0)
        refresh()
    }

    private fun refresh() {
        refreshAll()
        PriorityWidgetProvider.updateAll(this)
    }

    private fun render() {
        val all = TodoStore.load(this)
        val active = all.filter { !it.done }
            .sortedWith(compareBy<TodoItem> { it.priority }.thenBy { it.createdAt })
        val done = all.filter { it.done }
            .sortedWith(compareByDescending<TodoItem> { it.createdAt })

        val total = all.size
        val doneCount = done.size
        val remainCount = active.size

        // 상단 통계 (큰 숫자 + 작은 '남음')
        val hero = SpannableStringBuilder(remainCount.toString())
        val suffixStart = hero.length
        hero.append(getString(R.string.hero_remain_suffix))
        hero.setSpan(
            RelativeSizeSpan(0.5f),
            suffixStart,
            hero.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        hero.setSpan(
            ForegroundColorSpan(ThemeStore.heroSoftColor(ThemeStore.colors(this))),
            suffixStart,
            hero.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        binding.heroNum.text = hero
        binding.heroStatSub.text = getString(R.string.hero_stat, doneCount, total)
        binding.progressBar.max = 100
        binding.progressBar.progress = if (total > 0) (doneCount * 100 / total) else 0

        // 지금 할 일
        binding.activeList.removeAllViews()
        binding.activeCount.text = getString(R.string.count_items, active.size)
        if (active.isEmpty()) {
            binding.emptyActive.visibility = View.VISIBLE
            binding.emptyActive.text = getString(
                if (total == 0) R.string.empty_none else R.string.empty_all_done
            )
        } else {
            binding.emptyActive.visibility = View.GONE
            active.forEach { item ->
                binding.activeList.addView(buildRow(item, binding.activeList))
            }
        }

        // 해낸 일
        binding.doneCount.text = getString(R.string.count_items, done.size)
        binding.doneList.removeAllViews()
        if (done.isEmpty()) {
            binding.doneCard.visibility = View.GONE
        } else {
            binding.doneCard.visibility = View.VISIBLE
            done.forEach { item ->
                binding.doneList.addView(buildRow(item, binding.doneList))
            }
        }
    }

    private fun buildRow(item: TodoItem, parent: LinearLayout): View {
        val row = ItemTodoBinding.inflate(LayoutInflater.from(this), parent, false)
        val colors = ThemeStore.colors(this)

        row.rowText.text = item.text
        if (item.memo.isBlank()) {
            row.rowMemo.visibility = View.GONE
        } else {
            row.rowMemo.visibility = View.VISIBLE
            row.rowMemo.text = item.memo
        }

        if (item.done) {
            row.rowText.setTextColor(colors.quiet)
            row.rowText.paintFlags = row.rowText.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            row.check.setBackgroundResource(R.drawable.bg_check_done)
            row.check.text = getString(R.string.check_mark)
            row.check.setTextColor(colors.onKey)
            row.delBtn.alpha = 0.7f
        } else {
            row.rowText.setTextColor(colors.text)
            row.check.setBackgroundResource(R.drawable.bg_check_empty)
            row.check.text = ""
            row.delBtn.alpha = 1f
        }

        row.prioBadge.text = getString(R.string.priority_badge, item.priority)
        row.prioBadge.setBackgroundResource(PriorityStyle.badgeBg(item.priority))
        row.prioBadge.setTextColor(
            ContextCompat.getColor(this, PriorityStyle.badgeText(item.priority))
        )

        row.root.setOnClickListener {
            TodoStore.toggle(this, item.id)
            refresh()
        }
        row.prioBadge.setOnClickListener {
            TodoStore.cyclePriority(this, item.id)
            refresh()
        }
        row.delBtn.setOnClickListener {
            TodoStore.delete(this, item.id)
            refresh()
        }
        return row.root
    }

    // ---------- 최종 목표 ----------

    private fun setupFinal() {
        binding.btnAddGoal.setOnClickListener {
            askText(
                getString(R.string.fg_dialog_add_title),
                "",
                getString(R.string.fg_input_hint)
            ) { text ->
                GoalStore.addFinalGoal(this, text)
                renderFinal()
                ThemeStore.apply(this, binding.root)
                Toast.makeText(this, R.string.final_added, Toast.LENGTH_SHORT).show()
            }
        }
        binding.sumPrev.setOnClickListener {
            summaryYear -= 1
            renderSummary()
        }
        binding.sumNext.setOnClickListener {
            summaryYear += 1
            renderSummary()
        }
    }

    private fun renderFinal() {
        val goals = GoalStore.loadFinalGoals(this)
        binding.finalList.removeAllViews()
        binding.finalCount.text = getString(R.string.count_items, goals.size)
        binding.finalEmpty.visibility = if (goals.isEmpty()) View.VISIBLE else View.GONE
        goals.forEachIndexed { index, goal ->
            binding.finalList.addView(buildFinalCard(goal, index + 1))
        }
        renderSummary()
    }

    /** 모든 최종 목표를 합친 이번 달 종합 점수와 1~12월 평균 막대. */
    private fun renderSummary() {
        val year = summaryYear
        val goals = GoalStore.loadFinalGoals(this)
        val sums = IntArray(13)
        val counts = IntArray(13)
        goals.forEach { goal ->
            val scores = GoalStore.loadFinalScores(this, goal.id)
            for (m in 1..12) {
                val value = scores[GoalStore.scoreKey(year, m)] ?: 0
                if (value in 1..10) {
                    sums[m] += value
                    counts[m] += 1
                }
            }
        }

        val month = Calendar.getInstance().get(Calendar.MONTH) + 1
        binding.sumYear.text = getString(R.string.fg_year_format, year)
        val recorded = counts[month]
        binding.sumAvg.text = if (recorded > 0) {
            String.format(Locale.US, "%.1f점", sums[month].toDouble() / recorded)
        } else {
            "–"
        }
        binding.sumSub.text = if (recorded > 0) {
            getString(R.string.sum_sub_format, month, goals.size, recorded, sums[month])
        } else {
            getString(R.string.sum_sub_none, month)
        }

        val values = (1..12).map { m ->
            if (counts[m] > 0) sums[m].toFloat() / counts[m] else 0f
        }
        fillChart(binding.sumChart, values, month, decimals = true, onPick = null)

        var total = 0
        var totalCount = 0
        for (m in 1..12) {
            total += sums[m]
            totalCount += counts[m]
        }
        binding.sumFoot.text = if (totalCount > 0) {
            getString(R.string.sum_foot_format, year, total.toDouble() / totalCount, totalCount)
        } else {
            getString(R.string.sum_foot_none, year)
        }
    }

    private fun buildFinalCard(goal: GoalStore.FinalGoal, number: Int): View {
        val colors = ThemeStore.colors(this)
        val row = ItemFinalGoalBinding.inflate(LayoutInflater.from(this), binding.finalList, false)

        row.fgNum.text = getString(R.string.fg_num_format, number)
        row.fgTitle.text = goal.text
        row.fgMemo.setText(goal.memo)
        row.fgAvg.text = ""
        row.fgSaveBtn.background = ThemeStore.rounded(this, colors.key, 999f)
        row.fgSavedTag.visibility = View.INVISIBLE

        var year = Calendar.getInstance().get(Calendar.YEAR)
        var month = Calendar.getInstance().get(Calendar.MONTH) + 1
        // 칩을 매번 새로 그리기 때문에, 마지막에 정의하는 다시 그리기 함수를
        // 칩 클릭 리스너가 부를 수 있도록 변수로 둡니다.
        var repaint: () -> Unit = {}
        val scores = arrayOf(GoalStore.loadFinalScores(this, goal.id))

        fun monthValues(): List<Float> = (1..12).map { m ->
            (scores[0][GoalStore.scoreKey(year, m)] ?: 0).toFloat()
        }

        fun paintAvg() {
            var sum = 0
            var count = 0
            for (m in 1..12) {
                val value = scores[0][GoalStore.scoreKey(year, m)] ?: 0
                if (value in 1..10) {
                    sum += value
                    count++
                }
            }
            row.fgAvg.text = if (count > 0) {
                getString(R.string.fg_avg_format, year, sum.toDouble() / count, count)
            } else {
                getString(R.string.fg_avg_none, year)
            }
        }

        fun paintChart() {
            fillChart(
                row.fgChart,
                monthValues(),
                month,
                decimals = false
            ) { picked ->
                month = picked
                repaint()
            }
        }

        fun paintScores() {
            val nowColors = ThemeStore.colors(this)
            row.fgScores.removeAllViews()
            row.fgScoreLabel.text = getString(R.string.fg_score_label, year, month)
            val gap = ThemeStore.dp(this, 2f)
            val chipHeight = ThemeStore.dp(this, 44f)
            val current = scores[0][GoalStore.scoreKey(year, month)] ?: 0
            for (line in 0 until 2) {
                val lineView = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                for (col in 0 until 5) {
                    val value = line * 5 + col + 1
                    val selected = value == current
                    val chip = TextView(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, chipHeight, 1f).apply {
                            setMargins(gap, gap, gap, gap)
                        }
                        gravity = Gravity.CENTER
                        text = value.toString()
                        textSize = 14f
                        setTypeface(typeface, Typeface.BOLD)
                        setTextColor(if (selected) nowColors.onKey else nowColors.quiet)
                        background = ThemeStore.rounded(
                            this@MainActivity,
                            if (selected) nowColors.key else nowColors.fill,
                            12f
                        )
                        contentDescription = getString(R.string.fg_score_desc, month, value)
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            scores[0] = GoalStore.saveFinalScore(
                                this@MainActivity,
                                goal.id,
                                year,
                                month,
                                value
                            )
                            repaint()
                            renderSummary()
                            Toast.makeText(
                                this@MainActivity,
                                getString(R.string.fg_score_saved, month, value),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    lineView.addView(chip)
                }
                row.fgScores.addView(lineView)
            }
        }

        repaint = {
            row.fgYearText.text = getString(R.string.fg_year_format, year)
            paintChart()
            paintScores()
            paintAvg()
        }

        repaint()

        row.fgYearPrev.setOnClickListener {
            year -= 1
            repaint()
        }
        row.fgYearNext.setOnClickListener {
            year += 1
            repaint()
        }

        // 메모는 타이핑하는 대로 저장하고, [저장]을 누르면 확인 표시를 보여 줍니다.
        row.fgMemo.doAfterTextChanged { text ->
            GoalStore.saveFinalMemo(this, goal.id, text?.toString().orEmpty())
        }

        row.fgSaveBtn.setOnClickListener {
            GoalStore.saveFinalMemo(this, goal.id, row.fgMemo.text?.toString().orEmpty())
            row.fgMemo.clearFocus()
            getSystemService(InputMethodManager::class.java)
                ?.hideSoftInputFromWindow(row.fgMemo.windowToken, 0)
            row.fgSavedTag.visibility = View.VISIBLE
            row.fgSavedTag.postDelayed({
                if (row.fgSavedTag.isAttachedToWindow) {
                    row.fgSavedTag.visibility = View.INVISIBLE
                }
            }, 2000)
            Toast.makeText(this, R.string.saved_toast, Toast.LENGTH_SHORT).show()
        }

        row.fgEditBtn.setOnClickListener {
            askText(
                getString(R.string.fg_dialog_edit_title),
                goal.text,
                getString(R.string.fg_input_hint)
            ) { text ->
                if (text.isNotBlank()) {
                    GoalStore.updateFinalGoalText(this, goal.id, text)
                    renderFinal()
                    ThemeStore.apply(this, binding.root)
                }
            }
        }

        row.fgDeleteBtn.setOnClickListener {
            AlertDialog.Builder(this)
                .setMessage(R.string.fg_delete_confirm)
                .setPositiveButton(R.string.fg_delete) { _, _ ->
                    GoalStore.deleteFinalGoal(this, goal.id)
                    renderFinal()
                    ThemeStore.apply(this, binding.root)
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        return row.root
    }

    /**
     * 1~12월 세로 막대 그래프. 막대 위에 점수, 아래에 월.
     * onPick 이 있으면 막대를 눌러 그 달을 고를 수 있습니다.
     */
    private fun fillChart(
        container: LinearLayout,
        values: List<Float>,
        selected: Int,
        decimals: Boolean,
        onPick: ((Int) -> Unit)?
    ) {
        val colors = ThemeStore.colors(this)
        container.removeAllViews()
        val chartHeight = ThemeStore.dp(this, 74f)
        val barWidth = ThemeStore.dp(this, 14f)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        for (m in 1..12) {
            val value = values.getOrElse(m - 1) { 0f }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                if (onPick != null) {
                    isClickable = true
                    isFocusable = true
                    contentDescription = if (value >= 1f) {
                        getString(R.string.fg_month_desc, m, Math.round(value))
                    } else {
                        getString(R.string.fg_month_desc_none, m)
                    }
                    setOnClickListener { onPick(m) }
                }
            }

            val scoreLbl = TextView(this).apply {
                text = when {
                    value < 1f -> ""
                    decimals -> String.format(Locale.US, "%.1f", value)
                    else -> Math.round(value).toString()
                }
                textSize = 9f
                gravity = Gravity.CENTER
                maxLines = 1
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(if (m == selected) colors.ink else colors.quiet)
            }
            col.addView(scoreLbl)

            val barArea = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    chartHeight
                )
            }
            val barHeight = if (value >= 1f) {
                maxOf(ThemeStore.dp(this, 4f), (value / 10f * chartHeight).toInt())
            } else {
                ThemeStore.dp(this, 2f)
            }
            val bar = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    barWidth,
                    barHeight,
                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                )
                background = ThemeStore.rounded(
                    this@MainActivity,
                    if (value >= 1f) ThemeStore.barColor(colors) else colors.fill,
                    4f
                )
            }
            barArea.addView(bar)
            col.addView(barArea)

            val monthLbl = TextView(this).apply {
                text = m.toString()
                textSize = 9f
                gravity = Gravity.CENTER
                setTextColor(if (m == selected) colors.ink else colors.faint)
                setTypeface(typeface, if (m == selected) Typeface.BOLD else Typeface.NORMAL)
            }
            col.addView(monthLbl)

            row.addView(col)
        }

        container.addView(row)
    }

    // ---------- 글자 입력 다이얼로그 ----------

    private fun askText(title: String, initial: String, hint: String, onOk: (String) -> Unit) {
        val colors = ThemeStore.colors(this)
        val input = EditText(this).apply {
            setText(initial)
            setSelection(this.text.length)
            this.hint = hint
            inputType = InputType.TYPE_CLASS_TEXT
            maxLines = 2
            minHeight = ThemeStore.dp(this@MainActivity, 48f)
            setPadding(
                ThemeStore.dp(this@MainActivity, 14f),
                ThemeStore.dp(this@MainActivity, 12f),
                ThemeStore.dp(this@MainActivity, 14f),
                ThemeStore.dp(this@MainActivity, 12f)
            )
            background = ThemeStore.rounded(this@MainActivity, colors.fill, 14f)
            setTextColor(colors.text)
            setHintTextColor(colors.faint)
            textSize = 15f
        }
        val wrapper = FrameLayout(this).apply {
            setPadding(
                ThemeStore.dp(this@MainActivity, 22f),
                ThemeStore.dp(this@MainActivity, 14f),
                ThemeStore.dp(this@MainActivity, 22f),
                ThemeStore.dp(this@MainActivity, 4f)
            )
            addView(input)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(wrapper)
            .setPositiveButton(R.string.save) { _, _ ->
                val text = input.text?.toString()?.trim().orEmpty()
                if (text.isNotEmpty()) onOk(text)
            }
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            input.requestFocus()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
            input.post {
                getSystemService(InputMethodManager::class.java)
                    ?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
            }
        }
        dialog.show()
    }

    companion object {
        private const val TAB_TODAY = 0
        private const val TAB_GRATITUDE = 1
        private const val TAB_NOTES = 2
        private const val TAB_FINAL = 3
        private const val SHARE_URL = "https://dkalxkqnf.github.io/apps/todo/"
    }
}
