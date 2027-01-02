package com.example.minecraftclone

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// Dark overlay with the pause buttons. The game keeps drawing behind it.
class PauseOverlay(context: Context) : FrameLayout(context) {

    var onResume: (() -> Unit)? = null
    var onSave: (() -> Unit)? = null
    var onSettings: (() -> Unit)? = null
    var onHelp: (() -> Unit)? = null
    var onStats: (() -> Unit)? = null
    var onLog: (() -> Unit)? = null
    var onHome: (() -> Unit)? = null
    var onMenu: (() -> Unit)? = null

    private val infoText = TextView(context).apply {
        setTextColor(Palette.TEXT_DIM)
        textSize = 13f
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, context.dp(10f))
    }

    private val card = context.card(24f)

    init {
        setBackgroundColor(Color.argb(190, 3, 8, 16))
        isClickable = true
        visibility = GONE

        val heading = TextView(context).apply {
            text = T.t("ПАУЗА")
            setTextColor(Palette.TEXT)
            textSize = 22f
            letterSpacing = 0.18f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, context.dp(6f))
        }
        card.addView(heading)
        card.addView(infoText)

        // Play again takes the full width, the rest sits in two columns.
        card.addView(wide(context, T.t("▶  Продолжить"), Palette.ACCENT) { onResume?.invoke() })
        card.addView(pair(context,
            T.t("💾  Сохранить") to { onSave?.invoke() },
            T.t("📊  Статистика") to { onStats?.invoke() }))
        card.addView(pair(context,
            T.t("⚙  Настройки") to { onSettings?.invoke() },
            T.t("❓  Помощь") to { onHelp?.invoke() }))
        card.addView(pair(context,
            T.t("🏠  На спавн") to { onHome?.invoke() },
            T.t("🚪  В меню") to { onMenu?.invoke() }, Palette.DANGER))
        // One tap sends errors.log to the developer, from the phone.
        card.addView(wide(context, T.t("📄  Отправить лог"), Palette.BLUE) { onLog?.invoke() })

        // Centred card that scrolls when the screen is short, for example
        // in landscape on a small phone.
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(context.dp(16f), context.dp(16f), context.dp(16f), context.dp(16f))
        }
        column.addView(card, LinearLayout.LayoutParams(cardWidth(context), LinearLayout.LayoutParams.WRAP_CONTENT))

        val scroll = ScrollView(context).apply {
            isFillViewport = true
            addView(column)
        }
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    private fun cardWidth(context: Context): Int {
        val screenDp = (context.resources.displayMetrics.widthPixels /
            context.resources.displayMetrics.density).toInt()
        return context.dp(minOf(340, maxOf(240, screenDp - 48)).toFloat())
    }

    private fun wide(context: Context, text: String, fill: Int, action: () -> Unit): Button {
        val b = context.panelButton(text, fill, 17f)
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, context.dp(52f))
        params.bottomMargin = context.dp(10f)
        b.layoutParams = params
        b.setOnClickListener {
            SoundManager.playClick()
            action()
        }
        return b
    }

    private fun pair(
        context: Context,
        left: Pair<String, () -> Unit>,
        right: Pair<String, () -> Unit>,
        rightFill: Int = Palette.BLUE
    ): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val leftButton = context.panelButton(left.first, Palette.BLUE, 14f)
        leftButton.setOnClickListener {
            SoundManager.playClick()
            left.second()
        }
        val rightButton = context.panelButton(right.first, rightFill, 14f)
        rightButton.setOnClickListener {
            SoundManager.playClick()
            right.second()
        }
        val leftParams = LinearLayout.LayoutParams(0, context.dp(50f), 1f)
        leftParams.marginEnd = context.dp(8f)
        row.addView(leftButton, leftParams)
        row.addView(rightButton, LinearLayout.LayoutParams(0, context.dp(50f), 1f))
        val rowParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        rowParams.bottomMargin = context.dp(10f)
        row.layoutParams = rowParams
        return row
    }

    // World name, time and frame rate under the title.
    fun setInfo(text: String) {
        infoText.text = text
    }

    fun showPause() {
        visibility = VISIBLE
        bringToFront()
    }

    fun hidePause() {
        visibility = GONE
    }

    val isPaused: Boolean get() = visibility == VISIBLE
}
