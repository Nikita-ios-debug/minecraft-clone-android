package com.example.minecraftclone

import android.app.Activity
import android.widget.ScrollView
import android.widget.TextView

// Short help text: controls and game rules.
object HelpDialog {
    private val lines = listOf(
        "Управление",
        "• Левый джойстик — ходьба.",
        "• Правый джойстик — обзор.",
        "• ⤒ — прыжок, в воде — плыть вверх.",
        "• 🏃 — бег (работает при движении вперёд).",
        "• ⛏ — держи, чтобы сломать блок.",
        "• 🧱 — поставить выбранный блок.",
        "• 🔨 — крафт, 🛠 — инструменты, 🔥 — печь.",
        "• 🏠 — на спавн, ☰ — пауза и настройки.",
        "• Геймпад: левый стик — ходьба, правый — обзор.",
        "• Геймпад: A — прыжок, X или LT — сломать, B или RT — поставить.",
        "• Геймпад: Y или L3 — бег, L1/R1 — выбор блока, Start — пауза.",
        "",
        "Правила",
        "• Коренную породу сломать нельзя.",
        "• Днём животные убегают, ночью выходят зомби.",
        "• Вода замедляет и даёт плыть вверх.",
        "• Творческий режим в настройках: блоки не тратятся.",
        "• Мир сохраняется сам каждые 30 секунд.",
        "• Смену языка и чувствительность стиков ищи в настройках."
    )

    fun show(activity: Activity) {
        val text = TextView(activity).apply {
            setPadding(activity.dp(20f), activity.dp(12f), activity.dp(20f), activity.dp(8f))
            textSize = 15f
            setTextColor(android.graphics.Color.WHITE)
            setLineSpacing(activity.dp(3f).toFloat(), 1f)
            this.text = lines.joinToString("\n") { T.t(it) }
        }
        val scroll = ScrollView(activity).apply { addView(text) }
        activity.dialogBuilder()
            .setTitle(T.t("❓ Управление"))
            .setView(scroll)
            .setPositiveButton(T.t("Понятно"), null)
            .show()
    }
}
