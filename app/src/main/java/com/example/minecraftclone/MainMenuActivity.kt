package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class MainMenuActivity : Activity() {

    private lateinit var playButton: Button
    private lateinit var worldButton: Button
    private lateinit var playerNameView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersive()
        CrashLog.install(this)

        val wide = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        val root = FrameLayout(this)
        root.addView(MenuBackdropView(this), FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.setOnApplyWindowInsetsListener { view, insets ->
            val top: Int
            val bottom: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                top = bars.top
                bottom = bars.bottom
            } else {
                @Suppress("DEPRECATION")
                top = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                bottom = insets.systemWindowInsetBottom
            }
            view.setPadding(0, top, 0, bottom)
            insets
        }

        // Left side in landscape, top part in portrait: logo, name, tagline.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val logo = ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher)
            adjustViewBounds = true
            contentDescription = getString(R.string.app_name)
        }
        val logoSize = dp(if (wide) 64f else 84f)
        header.addView(logo, LinearLayout.LayoutParams(logoSize, logoSize))

        val title = TextView(this).apply {
            text = getString(R.string.menu_title)
            setTextColor(Palette.TEXT)
            textSize = if (wide) 34f else 36f
            isAllCaps = false
            letterSpacing = 0.06f
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            gravity = Gravity.CENTER
            setShadowLayer(8f, 0f, 3f, Color.BLACK)
            setPadding(0, dp(if (wide) 6f else 10f), 0, 0)
        }
        header.addView(title)

        val subtitle = TextView(this).apply {
            text = getString(R.string.menu_subtitle)
            setTextColor(Palette.TEXT_DIM)
            textSize = 11f
            letterSpacing = 0.22f
            gravity = Gravity.CENTER
            setShadowLayer(6f, 0f, 2f, Color.BLACK)
            setPadding(0, dp(2f), 0, dp(if (wide) 8f else 18f))
        }
        header.addView(subtitle)

        playerNameView = TextView(this).apply {
            setTextColor(Palette.ACCENT)
            textSize = 14f
            gravity = Gravity.CENTER
            setShadowLayer(6f, 0f, 2f, Color.BLACK)
            setPadding(0, 0, 0, dp(if (wide) 10f else 18f))
        }
        header.addView(playerNameView)

        val card = card(24f)

        playButton = panelButton(getString(R.string.menu_play), Palette.ACCENT, 19f).apply {
            setTextColor(Palette.TEXT)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setOnClickListener {
                SoundManager.playClick()
                WorldStore.current(this@MainMenuActivity)
                startActivity(Intent(this@MainMenuActivity, MainActivity::class.java))
            }
        }
        val playParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58f))
        playParams.bottomMargin = dp(10f)
        card.addView(playButton, playParams)

        worldButton = panelButton(getString(R.string.menu_worlds), Palette.BLUE, 15f).apply {
            setOnClickListener {
                SoundManager.playClick()
                showWorlds()
            }
        }
        val settingsButton = panelButton(getString(R.string.menu_settings), Palette.BLUE, 15f).apply {
            setOnClickListener {
                SoundManager.playClick()
                SettingsDialog.show(this@MainMenuActivity)
            }
        }
        card.addView(pair(worldButton, settingsButton))

        val aboutButton = panelButton(getString(R.string.menu_about), Palette.BLUE, 15f).apply {
            setOnClickListener {
                SoundManager.playClick()
                showAbout()
            }
        }
        val quitButton = panelButton(getString(R.string.menu_quit), Palette.DANGER, 15f).apply {
            setOnClickListener { finishAffinity() }
        }
        card.addView(pair(aboutButton, quitButton))

        val footer = TextView(this).apply {
            text = "${getString(R.string.menu_version)}   ·   ${getString(R.string.menu_credits)}"
            setTextColor(Palette.TEXT_DIM)
            textSize = 11f
            gravity = Gravity.CENTER
            setShadowLayer(6f, 0f, 2f, Color.BLACK)
            setPadding(0, dp(16f), 0, 0)
        }

        val side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        side.addView(card, LinearLayout.LayoutParams(
            cardWidth(wide), LinearLayout.LayoutParams.WRAP_CONTENT))
        side.addView(footer)

        // Landscape puts the name and the buttons side by side, portrait one under another.
        val container = LinearLayout(this).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = if (wide) Gravity.CENTER_VERTICAL else Gravity.CENTER
            setPadding(dp(if (wide) 28f else 20f), dp(if (wide) 10f else 18f),
                dp(if (wide) 28f else 20f), dp(if (wide) 10f else 18f))
        }
        if (wide) {
            container.addView(header, LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val sideParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            sideParams.marginStart = dp(16f)
            container.addView(side, sideParams)
        } else {
            container.addView(header)
            container.addView(side)
        }
        root.addView(container, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setContentView(root)
        updatePlayButton()
        updatePlayerName()
        if (!Settings.hasPlayerName(this)) askPlayerName()
    }

    // One-time question on the first start: the nickname stays on the phone.
    private fun askPlayerName() {
        val input = EditText(this).apply {
            hint = getString(R.string.player_hint)
            inputType = InputType.TYPE_CLASS_TEXT
            filters = arrayOf(InputFilter.LengthFilter(16))
            setSingleLine()
            setTextColor(Palette.TEXT)
            setHintTextColor(Palette.TEXT_DIM)
        }
        val box = FrameLayout(this).apply { setPadding(dp(16f), dp(4f), dp(16f), 0) }
        box.addView(input, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        dialogBuilder()
            .setTitle(getString(R.string.player_title))
            .setView(box)
            .setCancelable(false)
            .setPositiveButton(getString(R.string.player_save)) { _, _ ->
                val name = input.text.toString().trim().ifBlank { getString(R.string.player_default) }
                Settings.setPlayerName(this, name)
                updatePlayerName()
            }
            .show()
    }

    private fun updatePlayerName() {
        playerNameView.text =
            "${getString(R.string.player_label)}: ${Settings.playerName(this)}"
    }

    // Width of the button card: one column in portrait, half of the screen in landscape.
    private fun cardWidth(wide: Boolean): Int {
        val screenDp = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()
        val room = if (wide) screenDp / 2 - 56 else screenDp - 48
        val limit = if (wide) 420 else 340
        return dp(minOf(limit, maxOf(240, room)).toFloat())
    }

    // Two buttons in one row.
    private fun pair(left: Button, right: Button): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val leftParams = LinearLayout.LayoutParams(0, dp(50f), 1f)
        leftParams.marginEnd = dp(8f)
        row.addView(left, leftParams)
        row.addView(right, LinearLayout.LayoutParams(0, dp(50f), 1f))
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        params.bottomMargin = dp(10f)
        row.layoutParams = params
        return row
    }

    private fun updatePlayButton() {
        val current = WorldStore.current(this)
        playButton.text = "${getString(R.string.menu_play).trim()}  —  ${current.name}"
        worldButton.text = "${getString(R.string.menu_worlds).trim()}  (${
            WorldStore.count(this)})"
    }

    // World list with tap to play, long press to rename or delete.
    private fun showWorlds() {
        val currentId = WorldStore.current(this).id
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4f), 0, dp(4f))
        }
        val scroll = scrollWrap(panel)

        fun refresh() {
            panel.removeAllViews()
            // The world in use stays on top of the list.
            val list = WorldStore.listSorted(this)
            if (list.isEmpty()) {
                panel.addView(TextView(this).apply {
                    text = "Миров пока нет. Нажми «＋ Новый мир»."
                    setTextColor(Palette.TEXT_DIM)
                    textSize = 15f
                })
            }
            for (world in list) {
                val mark = if (world.id == currentId) "▶ " else ""
                val edits = SaveManager.editCount(this, world.id)
                val size = WorldStore.sizeKb(this, world.id)
                val button = panelButton(
                    "$mark${world.name}\nсид ${world.seed}  ·  правок $edits  ·  $size КБ",
                    if (world.id == currentId) Palette.ACCENT else Palette.BLUE, 14f
                )
                button.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                button.setOnClickListener {
                    SoundManager.playClick()
                    Settings.setWorldId(this, world.id)
                    startActivity(Intent(this, MainActivity::class.java))
                }
                button.setOnLongClickListener {
                    worldActions(world) { refresh() }
                    true
                }
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                )
                params.bottomMargin = dp(8f)
                panel.addView(button, params)
            }
        }
        refresh()

        dialogBuilder()
            .setTitle("🌍 Миры")
            .setView(scroll)
            .setPositiveButton("＋ Новый мир") { _, _ -> createWorld() }
            .setNeutralButton("Сброс мира") { _, _ -> resetWorld() }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    // Rename or delete one world.
    private fun worldActions(world: WorldInfo, onDone: () -> Unit) {
        dialogBuilder()
            .setTitle(world.name)
            .setItems(arrayOf("✏  Переименовать", "💾  Сохранить копию", "🗑  Удалить мир")) { _, which ->
                when (which) {
                    0 -> renameWorld(world, onDone)
                    1 -> {
                        val ok = SaveManager.backup(this, world.id)
                        toast(if (ok) "Копия мира сохранена" else "Пока нечего копировать")
                    }
                    else -> deleteWorld(world, onDone)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun renameWorld(world: WorldInfo, onDone: () -> Unit) {
        val input = EditText(this).apply {
            hint = "Название мира"
            setText(world.name)
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine()
            setTextColor(Palette.TEXT)
            setHintTextColor(Palette.TEXT_DIM)
        }
        val box = FrameLayout(this).apply { setPadding(0, dp(4f), 0, dp(4f)) }
        box.addView(input, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        dialogBuilder()
            .setTitle("Переименовать мир")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                WorldStore.rename(this, world.id, input.text.toString().trim())
                onDone()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun deleteWorld(world: WorldInfo, onDone: () -> Unit) {
        dialogBuilder()
            .setTitle("Удалить мир")
            .setMessage("Удалить мир «${world.name}» вместе с постройками? Это нельзя отменить.")
            .setPositiveButton("Удалить") { _, _ ->
                WorldStore.delete(this, world.id)
                toast("Мир удалён")
                onDone()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun createWorld() {
        val input = EditText(this).apply {
            hint = "Название мира"
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine()
            setTextColor(Palette.TEXT)
            setHintTextColor(Palette.TEXT_DIM)
        }
        // A random seed is already in the field: the player can keep or change it.
        val seedInput = EditText(this).apply {
            hint = "Сид (необязательно, число)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
            setSingleLine()
            setText((java.util.Random().nextInt(1_000_000)).toString())
            setTextColor(Palette.TEXT)
            setHintTextColor(Palette.TEXT_DIM)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4f), 0, dp(4f))
        }
        box.addView(input, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        box.addView(seedInput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        dialogBuilder()
            .setTitle("Новый мир")
            .setView(box)
            .setPositiveButton("Создать") { _, _ ->
                val name = input.text.toString().trim()
                val seed = seedInput.text.toString().trim().toIntOrNull()
                val world = WorldStore.create(this, name.ifBlank { "Мир ${WorldStore.count(this) + 1}" }, seed)
                Settings.setWorldId(this, world.id)
                startActivity(Intent(this, MainActivity::class.java))
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun resetWorld() {
        val world = WorldStore.current(this)
        dialogBuilder()
            .setTitle("Сброс мира")
            .setMessage("Удалить постройки в мире «${world.name}»? Мир будет сгенерирован заново.")
            .setPositiveButton("Сбросить") { _, _ ->
                SaveManager.clear(this, world.id)
                toast("Мир сброшен")
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showAbout() {
        val worlds = WorldStore.count(this)
        val card = card(20f).apply {
            addView(TextView(this@MainMenuActivity).apply {
                text = getString(R.string.menu_title)
                setTextColor(Palette.TEXT)
                textSize = 22f
                letterSpacing = 0.08f
                gravity = Gravity.CENTER
            })
            addView(TextView(this@MainMenuActivity).apply {
                text = "Воксельная песочница на Kotlin и OpenGL ES."
                setTextColor(Palette.TEXT_DIM)
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(0, dp(6f), 0, dp(14f))
            })
            addView(TextView(this@MainMenuActivity).apply {
                text = """
                    ${getString(R.string.menu_version)}
                    Миров на устройстве: $worlds

                    Свои текстуры блоков, звуки, крафт, животные,
                    смена дня и ночи, сохранение миров.

                    Автор: Nikita-ios-debug
                """.trimIndent()
                setTextColor(Palette.TEXT)
                textSize = 14f
                setLineSpacing(dp(4f).toFloat(), 1f)
            })
        }
        dialogBuilder()
            .setTitle("ℹ Об игре")
            .setView(scrollWrap(card))
            .setPositiveButton("Закрыть", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        // The player can pick another world in the list: keep the play button right.
        updatePlayButton()
        updatePlayerName()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    // Back once shows a hint, back twice in two seconds leaves the game.
    private var lastBack = 0L

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val now = System.currentTimeMillis()
        if (now - lastBack < 2000) {
            finishAffinity()
        } else {
            lastBack = now
            toast("Нажми «Назад» ещё раз, чтобы выйти")
        }
    }
}
