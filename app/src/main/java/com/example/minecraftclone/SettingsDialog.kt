package com.example.minecraftclone

import android.content.Context
import android.graphics.Color
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

// Settings screen, opened from the main menu and from the pause screen.
object SettingsDialog {
    fun show(context: Context, onClose: () -> Unit = {}) {
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(20f), context.dp(16f), context.dp(20f), context.dp(4f))
        }

        var quality = Settings.quality(context)
        val qualityButton = context.panelButton(qualityText(quality))
        qualityButton.setOnClickListener {
            quality = (quality + 1) % 3
            Settings.setQuality(context, quality)
            qualityButton.text = qualityText(quality)
        }
        panel.addView(label(context, "Качество графики"))
        panel.addView(qualityButton, blockParams(context))

        panel.addView(label(context, "Чувствительность обзора"))
        val bar = SeekBar(context).apply {
            max = 270
            progress = ((Settings.sensitivity(context) - 0.3f) / 2.7f * 270f).toInt().coerceIn(0, 270)
        }
        val valueText = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            text = sensitivityText(bar.progress)
        }
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                Settings.setSensitivity(context, 0.3f + progress / 270f * 2.7f)
                valueText.text = sensitivityText(progress)
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        panel.addView(bar)
        panel.addView(valueText)

        val sound = CheckBox(context).apply {
            text = "Звук"
            setTextColor(Color.WHITE)
            textSize = 16f
            isChecked = Settings.sound(context)
            setOnCheckedChangeListener { _, checked -> Settings.setSound(context, checked) }
        }
        panel.addView(sound, blockParams(context))

        android.app.AlertDialog.Builder(context)
            .setTitle("⚙ Настройки")
            .setView(panel)
            .setPositiveButton("Готово") { _, _ -> onClose() }
            .setOnCancelListener { onClose() }
            .show()
    }

    private fun label(context: Context, text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(Color.parseColor("#CFE3FF"))
        textSize = 14f
        setPadding(0, context.dp(10f), 0, context.dp(4f))
    }

    private fun blockParams(context: Context) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = context.dp(8f) }

    private fun qualityText(level: Int): String = when (level) {
        0 -> "Низкое (дальность 3)"
        1 -> "Среднее (дальность 4)"
        else -> "Высокое (дальность 6)"
    }

    private fun sensitivityText(progress: Int): String {
        val value = 0.3f + progress / 270f * 2.7f
        return "%.1f×".format(value)
    }
}
