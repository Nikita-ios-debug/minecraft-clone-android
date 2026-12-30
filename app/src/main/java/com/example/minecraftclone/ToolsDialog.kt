package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// The tool bag: choose the tool for the hand and look at the points left.
object ToolsDialog {
    fun show(
        activity: Activity,
        count: (ItemType) -> Int,
        durability: (ItemType) -> Int,
        held: ItemType?,
        onPick: (ItemType?) -> Unit
    ) {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, activity.dp(4f), 0, activity.dp(4f))
        }

        // Ingots and other plain material, one short line.
        val materials = ItemType.values().filter { !it.isTool && count(it) > 0 }
        if (materials.isNotEmpty()) {
            root.addView(TextView(activity).apply {
                text = materials.joinToString("   ") { "${it.displayName} x${count(it)}" }
                setTextColor(Palette.TEXT_DIM)
                textSize = 13f
                setPadding(0, 0, 0, activity.dp(8f))
            })
        }

        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(activity).apply { addView(list) })

        var dialog: AlertDialog? = null
        var shown = 0
        for (type in ItemType.values()) {
            if (!type.isTool) continue
            val have = count(type)
            if (have <= 0) continue
            shown++
            val points = durability(type)
            val mark = if (type == held) T.t("   ✔ в руке") else ""
            val row = activity.panelButton(
                "${type.icon} ${type.displayName}\n" +
                    T.f("прочность {}/{}", points, type.durability) + "   x$have$mark",
                if (type == held) Palette.ACCENT else Palette.BLUE, 14f)
            row.gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
            row.setOnClickListener {
                SoundManager.playClick()
                // A second tap puts the tool away.
                onPick(if (type == held) null else type)
                dialog?.dismiss()
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.bottomMargin = activity.dp(8f)
            list.addView(row, params)
        }

        if (shown == 0) {
            list.addView(TextView(activity).apply {
                text = T.t("Инструментов нет. Сделайте их в крафте: 3 доски или 3 булыжника.")
                setTextColor(Color.WHITE)
                textSize = 15f
            })
        }

        if (held != null) {
            val away = activity.panelButton(T.t("Убрать инструмент"), Palette.DANGER, 14f)
            away.setOnClickListener {
                SoundManager.playClick()
                onPick(null)
                dialog?.dismiss()
            }
            root.addView(away)
        }

        dialog = activity.dialogBuilder()
            .setTitle(T.t("🛠 Инструменты"))
            .setView(root)
            .setPositiveButton(T.t("Закрыть"), null)
            .show()
    }
}
