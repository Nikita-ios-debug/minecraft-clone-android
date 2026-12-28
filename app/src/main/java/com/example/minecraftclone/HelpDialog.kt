package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.widget.ScrollView
import android.widget.TextView

// Short help text: controls and game rules.
object HelpDialog {
    fun show(activity: Activity) {
        val text = TextView(activity).apply {
            setPadding(activity.dp(20f), activity.dp(12f), activity.dp(20f), activity.dp(8f))
            textSize = 15f
            setTextColor(android.graphics.Color.WHITE)
            setLineSpacing(activity.dp(3f).toFloat(), 1f)
            text = """
                Управление
                • Левый джойстик — ходьба.
                • Правый джойстик — обзор.
                • ⤒ — прыжок, в воде — плыть вверх.
                • 🏃 — бег (работает при движении вперёд).
                • ⛏ — держи, чтобы сломать блок. На блоке растут трещины.
                • 🧱 — поставить выбранный блок.
                • 🔨 — крафт: блоки меняются на другие.
                • 🏠 — вернуться на точку спавна.
                • ☰ — пауза, сохранение и настройки.

                Правила
                • Блоки в инвентаре бесконечны, но сломанный блок добавляет запас.
                • Коренную породу сломать нельзя.
                • Ночью темно: ставьте блоки и стройте укрытие.
                • Вода замедляет и даёт плыть вверх.
                • Животные убегают, если подойти близко.
                • Кактусы растут в пустыне, цветы — на траве.
                • Гравий и глина лежат у воды, мох — в пещерах.
                • Обсидиан очень твёрдый: его копают дольше всех.
                • На тундровом озере вода замерзает в лёд.
                • Мир сохраняется сам каждые 30 секунд и при выходе.
                • Творческий режим в настройках: блоки не тратятся.
                • В паузе видно сид мира, номер дня и счётчики.
            """.trimIndent()
        }
        val scroll = ScrollView(activity).apply { addView(text) }
        AlertDialog.Builder(activity)
            .setTitle("❓ Управление")
            .setView(scroll)
            .setPositiveButton("Понятно", null)
            .show()
    }
}
