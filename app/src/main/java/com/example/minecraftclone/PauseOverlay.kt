package com.example.minecraftclone

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout

// Dark overlay with the pause buttons. The game keeps drawing behind it.
class PauseOverlay(context: Context) : FrameLayout(context) {

    var onResume: (() -> Unit)? = null
    var onSave: (() -> Unit)? = null
    var onSettings: (() -> Unit)? = null
    var onMenu: (() -> Unit)? = null

    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(context.dp(20f), context.dp(18f), context.dp(20f), context.dp(20f))
        background = context.rounded(Color.argb(240, 16, 28, 46), 20f,
            Color.argb(190, 130, 195, 255), 2f)
    }

    init {
        setBackgroundColor(Color.argb(160, 4, 10, 20))
        isClickable = true
        visibility = GONE

        panel.addView(context.titleText("ПАУЗА", 24f))
        panel.addView(button(context, "▶  Продолжить", Color.rgb(63, 140, 70)) { onResume?.invoke() })
        panel.addView(button(context, "💾  Сохранить") { onSave?.invoke() })
        panel.addView(button(context, "⚙  Настройки") { onSettings?.invoke() })
        panel.addView(button(context, "🚪  Выйти в меню") { onMenu?.invoke() })

        addView(panel, LayoutParams(context.dp(280f), LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    private fun button(context: Context, text: String, fill: Int = Color.rgb(46, 58, 79),
                       action: () -> Unit): Button {
        val b = context.panelButton(text, fill, 18f)
        b.height = context.dp(56f)
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, context.dp(52f)
        )
        params.bottomMargin = context.dp(10f)
        b.layoutParams = params
        b.setOnClickListener { action() }
        return b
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
