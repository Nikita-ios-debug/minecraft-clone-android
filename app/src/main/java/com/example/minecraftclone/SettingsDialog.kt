package com.example.minecraftclone

import android.content.Context
import android.view.Gravity
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

// Settings screen, opened from the main menu and from the pause screen.
object SettingsDialog {
    fun show(context: Context, onClose: () -> Unit = {}) {
        val panel = context.card(20f)

        // Graphics.
        panel.addView(context.sectionLabel("ГРАФИКА"))
        var quality = Settings.quality(context)
        val qualityButton = context.panelButton(qualityText(quality), Palette.BLUE, 15f)
        qualityButton.setOnClickListener {
            quality = (quality + 1) % 3
            Settings.setQuality(context, quality)
            qualityButton.text = qualityText(quality)
        }
        panel.addView(qualityButton, blockParams(context, 10f))

        val fovBar = slider(context, panel, "Угол обзора", 40,
            (Settings.fov(context) - 60f).toInt().coerceIn(0, 40), "${Settings.fov(context).toInt()}°") {
            Settings.setFov(context, 60f + it)
            "${60 + it}°"
        }

        val distanceBar = slider(context, panel, "Дальность прорисовки", 6, run {
            val value = Settings.renderDistance(context)
            if (value in 2..8) value - 2 else 0
        }, distanceText(run {
            val value = Settings.renderDistance(context)
            if (value in 2..8) value - 2 else 0
        })) {
            // 0 means "the same as the quality level".
            Settings.setRenderDistance(context, if (it == 0) 0 else it + 2)
            distanceText(it)
        }

        // Controls.
        panel.addView(context.sectionLabel("УПРАВЛЕНИЕ"))
        val sensBar = slider(context, panel, "Чувствительность обзора", 270,
            ((Settings.sensitivity(context) - 0.3f) / 2.7f * 270f).toInt().coerceIn(0, 270),
            sensitivityText(((Settings.sensitivity(context) - 0.3f) / 2.7f * 270f).toInt())) {
            Settings.setSensitivity(context, 0.3f + it / 270f * 2.7f)
            sensitivityText(it)
        }
        panel.addView(checkBox(context, "Инвертировать обзор по вертикали", Settings.invertY(context)) {
            Settings.setInvertY(context, it)
        }, checkParams())
        panel.addView(checkBox(context, "Авто-прыжок на ступеньку", Settings.autoJump(context)) {
            Settings.setAutoJump(context, it)
        }, checkParams())
        panel.addView(checkBox(context, "Вибрация при разрушении блока", Settings.vibration(context)) {
            Settings.setVibration(context, it)
            Vibrate.enabled = it
        }, checkParams())

        // Sound.
        panel.addView(context.sectionLabel("ЗВУК"))
        val volumeBar = slider(context, panel, "Громкость звука", 100,
            (Settings.volume(context) * 100f).toInt().coerceIn(0, 100),
            "${(Settings.volume(context) * 100f).toInt()}%") {
            Settings.setVolume(context, it / 100f)
            "$it%"
        }
        val musicBar = slider(context, panel, "Громкость музыки", 100,
            (Settings.musicVolume(context) * 100f).toInt().coerceIn(0, 100),
            "${(Settings.musicVolume(context) * 100f).toInt()}%") {
            Settings.setMusicVolume(context, it / 100f)
            SoundManager.musicVolume = Settings.musicVolume(context)
            SoundManager.applyMusicVolume()
            "$it%"
        }
        panel.addView(checkBox(context, "Звук", Settings.sound(context)) {
            Settings.setSound(context, it)
        }, checkParams())

        // World and screen.
        panel.addView(context.sectionLabel("МИР И ЭКРАН"))
        val dayBar = slider(context, panel, "Длина суток", 18,
            (Settings.dayMinutes(context) - 2f).toInt().coerceIn(0, 18),
            "${Settings.dayMinutes(context).toInt()} мин") {
            Settings.setDayMinutes(context, 2f + it)
            "${2 + it} мин"
        }
        panel.addView(checkBox(context, "Показывать информацию", Settings.showHud(context)) {
            Settings.setShowHud(context, it)
        }, checkParams())
        panel.addView(checkBox(context, "Показывать FPS", Settings.showFps(context)) {
            Settings.setShowFps(context, it)
        }, checkParams())
        panel.addView(checkBox(context, "Показывать координаты", Settings.showCoords(context)) {
            Settings.setShowCoords(context, it)
        }, checkParams())
        panel.addView(checkBox(context, "Творческий режим (блоки не тратятся)", Settings.creative(context)) {
            Settings.setCreative(context, it)
        }, checkParams())
        panel.addView(checkBox(context, "Автосохранение каждые 30 секунд", Settings.autoSave(context)) {
            Settings.setAutoSave(context, it)
        }, checkParams())
        panel.addView(checkBox(context, "Ночные враги (зомби)", Settings.enemies(context)) {
            Settings.setEnemies(context, it)
        }, checkParams())

        val resetButton = context.panelButton("↺  Сбросить настройки", Palette.DANGER, 15f)
        resetButton.setOnClickListener {
            Settings.reset(context)
            quality = Settings.quality(context)
            qualityButton.text = qualityText(quality)
            sensBar.progress = ((Settings.sensitivity(context) - 0.3f) / 2.7f * 270f).toInt()
            fovBar.progress = (Settings.fov(context) - 60f).toInt()
            volumeBar.progress = (Settings.volume(context) * 100f).toInt()
            musicBar.progress = (Settings.musicVolume(context) * 100f).toInt()
            distanceBar.progress = 0
            dayBar.progress = (Settings.dayMinutes(context) - 2f).toInt()
            context.toast("Настройки сброшены")
        }
        val resetParams = blockParams(context, 4f)
        resetParams.topMargin = context.dp(12f)
        panel.addView(resetButton, resetParams)

        // The list is long on a small screen, so it scrolls.
        context.dialogBuilder()
            .setTitle("⚙ Настройки")
            .setView(context.scrollWrap(panel))
            .setPositiveButton("Готово") { _, _ -> onClose() }
            .setOnCancelListener { onClose() }
            .show()
    }

    // One label row with the value on the right, then the seek bar under it.
    private fun slider(
        context: Context,
        panel: LinearLayout,
        title: String,
        max: Int,
        initial: Int,
        initialText: String,
        onChange: (Int) -> String
    ): SeekBar {
        val head = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, context.dp(12f), 0, 0)
        }
        head.addView(TextView(context).apply {
            text = title
            setTextColor(Palette.TEXT)
            textSize = 14f
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val valueView = context.valueText(initialText)
        head.addView(valueView)
        panel.addView(head)

        val bar = SeekBar(context).apply {
            this.max = max
            progress = initial.coerceIn(0, max)
            setPadding(0, 0, 0, 0)
        }
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                valueView.text = onChange(progress)
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        panel.addView(bar, blockParams(context, 4f))
        return bar
    }

    private fun checkBox(context: Context, text: String, checked: Boolean, onChange: (Boolean) -> Unit): CheckBox =
        CheckBox(context).apply {
            this.text = text
            setTextColor(Palette.TEXT)
            textSize = 14f
            isChecked = checked
            setPadding(0, 0, 0, 0)
            setOnCheckedChangeListener { _, value -> onChange(value) }
        }

    private fun blockParams(context: Context, bottomDp: Float = 8f) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = context.dp(bottomDp) }

    private fun checkParams() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun qualityText(level: Int): String = when (level) {
        0 -> "Низкое (дальность 3)"
        1 -> "Среднее (дальность 4)"
        else -> "Высокое (дальность 6)"
    }

    private fun distanceText(progress: Int): String =
        if (progress == 0) "как в качестве" else "${progress + 2} чанка"

    private fun sensitivityText(progress: Int): String = "%.1f×".format(0.3f + progress / 270f * 2.7f)
}
