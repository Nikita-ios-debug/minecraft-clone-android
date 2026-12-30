package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// All blocks of the game in one panel. A tap puts the block into the
// selected slot of the bottom row.
object BlockPickerDialog {
    fun show(
        activity: Activity,
        types: List<BlockType>,
        selected: BlockType,
        onPick: (BlockType) -> Unit
    ) {
        val cols = 6
        val cell = activity.dp(46f)
        val margin = activity.dp(3f)

        val grid = GridLayout(activity).apply { columnCount = cols }
        var dialog: AlertDialog? = null

        for (type in types) {
            val view = ImageView(activity).apply {
                contentDescription = type.displayName
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(activity.dp(6f), activity.dp(6f), activity.dp(6f), activity.dp(6f))
                background = activity.rounded(
                    if (type == selected) Palette.ACCENT else Palette.CHIP, 10f, Palette.STROKE, 1f)
                val bmp = TexturePack.bitmap(activity, TexturePack.icon(type))
                if (bmp != null) setImageBitmap(bmp) else setBackgroundColor(type.baseColor())
                setOnClickListener {
                    SoundManager.playClick()
                    onPick(type)
                    dialog?.dismiss()
                }
            }
            val params = GridLayout.LayoutParams().apply {
                width = cell
                height = cell
                setMargins(margin, margin, margin, margin)
            }
            grid.addView(view, params)
        }

        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(TextView(activity).apply {
            text = T.t("Нажмите на блок: он встанет в выбранный слот внизу.")
            setTextColor(Palette.TEXT_DIM)
            textSize = 13f
            setPadding(activity.dp(4f), 0, activity.dp(4f), activity.dp(8f))
        })
        root.addView(ScrollView(activity).apply {
            addView(grid, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        })

        dialog = activity.dialogBuilder()
            .setTitle(T.t("🧱 Все блоки"))
            .setView(root)
            .setPositiveButton(T.t("Закрыть"), null)
            .show()
    }
}
