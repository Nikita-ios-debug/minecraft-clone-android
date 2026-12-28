package com.example.minecraftclone

import android.content.Context
import android.graphics.Color
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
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

        panel.addView(label(context, "Угол обзора"))
        val fovBar = SeekBar(context).apply {
            max = 40
            progress = (Settings.fov(context) - 60f).toInt().coerceIn(0, 40)
        }
        val fovText = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            text = "${60 + fovBar.progress}°"
        }
        fovBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                Settings.setFov(context, 60f + progress)
                fovText.text = "${60 + progress}°"
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        panel.addView(fovBar)
        panel.addView(fovText)

        panel.addView(label(context, "Громкость звука"))
        val volumeBar = SeekBar(context).apply {
            max = 100
            progress = (Settings.volume(context) * 100f).toInt().coerceIn(0, 100)
        }
        val volumeText = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            text = "${volumeBar.progress}%"
        }
        volumeBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                Settings.setVolume(context, progress / 100f)
                volumeText.text = "$progress%"
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        panel.addView(volumeBar)
        panel.addView(volumeText)

        panel.addView(label(context, "Громкость музыки"))
        val musicBar = SeekBar(context).apply {
            max = 100
            progress = (Settings.musicVolume(context) * 100f).toInt().coerceIn(0, 100)
        }
        val musicText = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            text = "${musicBar.progress}%"
        }
        musicBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                Settings.setMusicVolume(context, progress / 100f)
                SoundManager.musicVolume = Settings.musicVolume(context)
                SoundManager.applyMusicVolume()
                musicText.text = "$progress%"
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        panel.addView(musicBar)
        panel.addView(musicText)

        panel.addView(label(context, "Дальность прорисовки"))
        val distanceBar = SeekBar(context).apply {
            max = 6
            val value = Settings.renderDistance(context)
            progress = if (value in 2..8) value - 2 else 0
        }
        val distanceText = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            text = distanceText(distanceBar.progress)
        }
        distanceBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                // 0 means "the same as the quality level".
                Settings.setRenderDistance(context, if (progress == 0) 0 else progress + 2)
                distanceText.text = distanceText(progress)
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        panel.addView(distanceBar)
        panel.addView(distanceText)

        panel.addView(label(context, "Длина суток"))
        val dayBar = SeekBar(context).apply {
            max = 18
            progress = (Settings.dayMinutes(context) - 2f).toInt().coerceIn(0, 18)
        }
        val dayText = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            text = "${2 + dayBar.progress} мин"
        }
        dayBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                Settings.setDayMinutes(context, 2f + progress)
                dayText.text = "${2 + progress} мин"
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        panel.addView(dayBar)
        panel.addView(dayText)

        panel.addView(checkBox(context, "Звук", Settings.sound(context)) { Settings.setSound(context, it) },
            blockParams(context))
        panel.addView(checkBox(context, "Инвертировать обзор по вертикали", Settings.invertY(context)) {
            Settings.setInvertY(context, it)
        }, blockParams(context))
        panel.addView(checkBox(context, "Показывать панель информации", Settings.showHud(context)) {
            Settings.setShowHud(context, it)
        }, blockParams(context))
        panel.addView(checkBox(context, "Показывать FPS", Settings.showFps(context)) {
            Settings.setShowFps(context, it)
        }, blockParams(context))
        panel.addView(checkBox(context, "Показывать координаты", Settings.showCoords(context)) {
            Settings.setShowCoords(context, it)
        }, blockParams(context))
        panel.addView(checkBox(context, "Творческий режим (блоки не тратятся)", Settings.creative(context)) {
            Settings.setCreative(context, it)
        }, blockParams(context))
        panel.addView(checkBox(context, "Автосохранение каждые 30 секунд", Settings.autoSave(context)) {
            Settings.setAutoSave(context, it)
        }, blockParams(context))
        panel.addView(checkBox(context, "Ночные враги (зомби)", Settings.enemies(context)) {
            Settings.setEnemies(context, it)
        }, blockParams(context))
        panel.addView(checkBox(context, "Авто-прыжок на ступеньку", Settings.autoJump(context)) {
            Settings.setAutoJump(context, it)
        }, blockParams(context))
        panel.addView(checkBox(context, "Вибрация при разрушении блока", Settings.vibration(context)) {
            Settings.setVibration(context, it)
            Vibrate.enabled = it
        }, blockParams(context))

        val resetButton = context.panelButton("Сбросить настройки", Color.rgb(96, 52, 52), 16f)
        resetButton.setOnClickListener {
            Settings.reset(context)
            quality = Settings.quality(context)
            qualityButton.text = qualityText(quality)
            bar.progress = ((Settings.sensitivity(context) - 0.3f) / 2.7f * 270f).toInt()
            fovBar.progress = (Settings.fov(context) - 60f).toInt()
            volumeBar.progress = (Settings.volume(context) * 100f).toInt()
            musicBar.progress = (Settings.musicVolume(context) * 100f).toInt()
            distanceBar.progress = 0
            distanceText.text = distanceText(0)
            dayBar.progress = (Settings.dayMinutes(context) - 2f).toInt()
            context.toast("Настройки сброшены")
        }
        panel.addView(resetButton, blockParams(context))

        // The list is long on a small screen, so it scrolls.
        val scroll = ScrollView(context).apply { addView(panel) }

        android.app.AlertDialog.Builder(context)
            .setTitle("⚙ Настройки")
            .setView(scroll)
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

    private fun checkBox(context: Context, text: String, checked: Boolean, onChange: (Boolean) -> Unit): CheckBox =
        CheckBox(context).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 16f
            isChecked = checked
            setOnCheckedChangeListener { _, value -> onChange(value) }
        }

    private fun blockParams(context: Context) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = context.dp(8f) }

    private fun qualityText(level: Int): String = when (level) {
        0 -> "Низкое (дальность 3)"
        1 -> "Среднее (дальность 4)"
        else -> "Высокое (дальность 6)"
    }

    private fun distanceText(progress: Int): String =
        if (progress == 0) "Как в качестве графика" else "${progress + 2} чанка"

    private fun sensitivityText(progress: Int): String {
        val value = 0.3f + progress / 270f * 2.7f
        return "%.1f×".format(value)
    }
}
