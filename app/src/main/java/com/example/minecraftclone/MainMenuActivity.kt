package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.hardware.input.InputManager
import android.view.View
import android.view.ViewGroup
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
    private lateinit var gamepadView: TextView
    private lateinit var skinPreview: SkinView
    private lateinit var skinButton: Button
    private var rootView: FrameLayout? = null
    private var worldsPage: View? = null
    private var worldsRefresh: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersive()
        startLoading()
    }

    // Splash screen first: percent grows from 1 to 100, then the menu appears.
    private fun startLoading() {
        val loading = LoadingView(this)
        setContentView(loading)
        val startAt = SystemClock.uptimeMillis()
        val duration = 2200L
        var ready = false
        var menu: FrameLayout? = null
        val tick = object : Runnable {
            override fun run() {
                val elapsed = SystemClock.uptimeMillis() - startAt
                val percent = (1 + elapsed * 99 / duration).toInt().coerceIn(1, 100)
                loading.percent = percent
                if (!ready && percent >= 10) {
                    ready = true
                    CrashLog.install(this@MainMenuActivity)
                    T.load(this@MainMenuActivity)
                }
                val built = menu
                if (built == null && ready && percent >= 60) {
                    val rootView = buildMenu()
                    menu = rootView
                    setContentView(rootView)
                    rootView.addView(loading, FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT))
                } else if (built != null && percent >= 100) {
                    built.removeView(loading)
                    finishMenu()
                    return
                }
                loading.postDelayed(this, 16L)
            }
        }
        loading.post(tick)
    }

    private fun finishMenu() {
        updatePlayButton()
        updatePlayerName()
        updateSkin()
        if (!Settings.hasPlayerName(this)) askPlayerName()
    }

    // Build the menu views. The caller sets them as the content view.
    private fun buildMenu(): FrameLayout {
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
            text = T.t("ВОКСЕЛЬНАЯ ПЕСОЧНИЦА")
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
            setPadding(0, 0, 0, dp(4f))
        }
        skinButton = panelButton(T.t("🎨  Скин"), Palette.BLUE, 12f).apply {
            setOnClickListener {
                SoundManager.playClick()
                showSkinPicker()
            }
        }
        skinPreview = SkinView(this)
        val skinColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        gamepadView = TextView(this).apply {
            setTextColor(Palette.ACCENT)
            textSize = 12f
            gravity = Gravity.CENTER
            setShadowLayer(6f, 0f, 2f, Color.BLACK)
            setPadding(0, 0, 0, dp(4f))
            visibility = View.GONE
        }
        skinColumn.addView(playerNameView)
        skinColumn.addView(gamepadView)
        skinColumn.addView(skinButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, dp(38f)))
        val skinRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(if (wide) 10f else 18f))
        }
        val previewParams = LinearLayout.LayoutParams(dp(64f), dp(64f))
        previewParams.marginEnd = dp(12f)
        skinRow.addView(skinPreview, previewParams)
        skinRow.addView(skinColumn)
        header.addView(skinRow)

        val card = card(24f)

        playButton = panelButton(T.t("▶  Играть"), Palette.ACCENT, 19f).apply {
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

        worldButton = panelButton(T.t("🌍  Миры"), Palette.BLUE, 15f).apply {
            setOnClickListener {
                SoundManager.playClick()
                showWorlds()
            }
        }
        val settingsButton = panelButton(T.t("⚙  Настройки"), Palette.BLUE, 15f).apply {
            setOnClickListener {
                SoundManager.playClick()
                SettingsDialog.show(this@MainMenuActivity) { updatePlayerName() }
            }
        }
        card.addView(pair(worldButton, settingsButton))

        val aboutButton = panelButton(T.t("ℹ  Об игре"), Palette.BLUE, 15f).apply {
            setOnClickListener {
                SoundManager.playClick()
                showAbout()
            }
        }
        val quitButton = panelButton(T.t("✕  Выход"), Palette.DANGER, 15f).apply {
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
        rootView = root
        return root
    }

    // One-time question on the first start: the nickname stays on the phone.
    private fun askPlayerName() {
        val input = EditText(this).apply {
            hint = T.t("Твой ник")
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
            .setTitle(T.t("Как тебя зовут?"))
            .setView(box)
            .setCancelable(false)
            .setPositiveButton(T.t("Сохранить")) { _, _ ->
                val name = input.text.toString().trim().ifBlank { T.t("Игрок") }
                Settings.setPlayerName(this, name)
                updatePlayerName()
            }
            .show()
    }

    private fun updatePlayerName() {
        playerNameView.text =
            T.f("Игрок: {}", Settings.playerName(this))
    }

    private fun updateSkin() {
        val skin = Skins.byId(Settings.skin(this))
        skinPreview.skin = skin
        skinButton.text = T.f("🎨  Скин: {}", skin.name)
    }

    // Skin picker: a small picture and a name for every skin.
    private fun showSkinPicker() {
        val current = Skins.byId(Settings.skin(this)).id
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
        }
        val dialog = dialogBuilder()
            .setTitle(T.t("🎨 Выбор скина"))
            .setView(scrollWrap(panel))
            .setNegativeButton(T.t("Закрыть"), null)
            .create()
        for (skin in Skins.all) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pressable(
                    if (skin.id == current) Palette.ACCENT else Palette.BUTTON)
                setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
                isClickable = true
            }
            val preview = SkinView(this).apply { this.skin = skin }
            val previewParams = LinearLayout.LayoutParams(dp(36f), dp(54f))
            previewParams.marginEnd = dp(12f)
            row.addView(preview, previewParams)
            row.addView(TextView(this).apply {
                text = if (skin.id == current) "✓  ${skin.name}" else skin.name
                setTextColor(Palette.TEXT)
                textSize = 16f
            })
            row.setOnClickListener {
                SoundManager.playClick()
                Settings.setSkin(this, skin.id)
                updateSkin()
                dialog.dismiss()
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.bottomMargin = dp(8f)
            panel.addView(row, params)
        }
        dialog.show()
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
        // Do not make a world here: the worlds page shows the empty state
        // until the player presses "Create world".
        val all = WorldStore.list(this)
        val current = all.firstOrNull { it.id == Settings.worldId(this) } ?: all.firstOrNull()
        playButton.text = if (current == null) {
            getString(R.string.menu_play).trim()
        } else {
            "${getString(R.string.menu_play).trim()}  —  ${current.name}"
        }
        worldButton.text = "${getString(R.string.menu_worlds).trim()}  (${WorldStore.count(this)})"
    }

    // Full-screen worlds page: header, one tab "Миры (N)", create button and the list.
    // Tap a world to play, long press to rename, copy, reset or delete.
    private fun showWorlds() {
        val parent = rootView ?: return
        closeWorldsPage()

        val page = FrameLayout(this).apply { isClickable = true }
        page.addView(MenuBackdropView(this), FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        page.addView(View(this).apply { setBackgroundColor(0xCC08101C.toInt()) },
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Header: back arrow and the title "ИГРА".
        val header = FrameLayout(this).apply {
            background = rounded(0xF2101826.toInt(), 0f)
            setPadding(dp(12f), 0, dp(12f), 0)
        }
        val back = TextView(this).apply {
            text = "‹"
            setTextColor(Palette.TEXT)
            textSize = 30f
            gravity = Gravity.CENTER
            includeFontPadding = false
            background = pressable(Palette.CHIP, darken(Palette.CHIP), 10f)
            setOnClickListener {
                SoundManager.playClick()
                closeWorldsPage()
            }
        }
        header.addView(back, FrameLayout.LayoutParams(dp(44f), dp(44f),
            Gravity.START or Gravity.CENTER_VERTICAL))
        header.addView(TextView(this).apply {
            text = T.t("ИГРА")
            setTextColor(Palette.TEXT)
            textSize = 18f
            letterSpacing = 0.12f
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        column.addView(header, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(54f)))

        // Only one tab here: the worlds. No Realms and no servers.
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(24f), dp(14f), dp(24f), 0)
        }
        val tabLabel = TextView(this).apply {
            setTextColor(Palette.TEXT)
            textSize = 15f
            gravity = Gravity.CENTER
            background = rounded(Palette.BUTTON, 6f, Palette.STROKE, 1f)
        }
        val tab = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tab.addView(tabLabel, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(46f)))
        tab.addView(View(this).apply { setBackgroundColor(Palette.TEXT) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3f)))
        tabs.addView(tab, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        tabs.addView(View(this), LinearLayout.LayoutParams(0, 1, 2f))
        column.addView(tabs)

        // Green create button under the tab, on the right side.
        val createRow = LinearLayout(this).apply {
            gravity = Gravity.END
            setPadding(dp(24f), dp(12f), dp(24f), 0)
        }
        createRow.addView(panelButton(T.t("Создать мир"), Palette.ACCENT, 15f).apply {
            setOnClickListener {
                SoundManager.playClick()
                createWorld()
            }
        }, LinearLayout.LayoutParams(dp(220f), dp(46f)))
        column.addView(createRow)

        // Big panel: empty state or the world rows.
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Palette.CARD, 6f, Palette.STROKE, 1f)
            setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
        }
        val panelHolder = FrameLayout(this).apply {
            setPadding(dp(24f), dp(12f), dp(24f), dp(20f))
        }
        panelHolder.addView(panel, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        column.addView(panelHolder, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        fun refresh() {
            panel.removeAllViews()
            // The world in use stays on top of the list.
            val list = WorldStore.listSorted(this)
            val currentId = Settings.worldId(this)
            tabLabel.text = T.f("🖼  Миры ({})", list.size)
            if (list.isEmpty()) {
                val empty = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
                }
                empty.addView(TextView(this).apply {
                    text = T.t("Здесь миров нет... пока!")
                    setTextColor(Palette.TEXT)
                    textSize = 17f
                    gravity = Gravity.CENTER
                })
                val picParams = LinearLayout.LayoutParams(dp(230f), dp(120f))
                picParams.topMargin = dp(14f)
                picParams.bottomMargin = dp(14f)
                empty.addView(EmptyWorldsView(this), picParams)
                empty.addView(TextView(this).apply {
                    text = T.t("Создайте мир с нуля кнопкой «Создать мир».")
                    setTextColor(Palette.TEXT_DIM)
                    textSize = 14f
                    gravity = Gravity.CENTER
                })
                panel.addView(empty, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT))
                return
            }
            val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            for (world in list) {
                val mark = if (world.id == currentId) "▶ " else ""
                val edits = SaveManager.editCount(this, world.id)
                val size = WorldStore.sizeKb(this, world.id)
                val button = panelButton(
                    mark + world.name + "\n" +
                        T.f("сид {}  ·  правок {}  ·  {} КБ", world.seed, edits, size),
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
                rows.addView(button, params)
            }
            panel.addView(scrollWrap(rows), LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT))
        }
        worldsRefresh = { refresh() }
        refresh()

        page.addView(column, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        parent.addView(page, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        worldsPage = page
    }

    private fun closeWorldsPage() {
        val page = worldsPage ?: return
        (page.parent as? ViewGroup)?.removeView(page)
        worldsPage = null
        worldsRefresh = null
    }

    // Rename, copy, reset or delete one world.
    private fun worldActions(world: WorldInfo, onDone: () -> Unit) {
        dialogBuilder()
            .setTitle(world.name)
            .setItems(arrayOf(
                T.t("✏  Переименовать"),
                T.t("💾  Сохранить копию"),
                T.t("🔄  Сбросить мир"),
                T.t("🗑  Удалить мир")
            )) { _, which ->
                when (which) {
                    0 -> renameWorld(world, onDone)
                    1 -> {
                        val ok = SaveManager.backup(this, world.id)
                        toast(if (ok) T.t("Копия мира сохранена") else T.t("Пока нечего копировать"))
                    }
                    2 -> resetWorld(world, onDone)
                    else -> deleteWorld(world, onDone)
                }
            }
            .setNegativeButton(T.t("Отмена"), null)
            .show()
    }

    private fun renameWorld(world: WorldInfo, onDone: () -> Unit) {
        val input = EditText(this).apply {
            hint = T.t("Название мира")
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
            .setTitle(T.t("Переименовать мир"))
            .setView(box)
            .setPositiveButton(T.t("Сохранить")) { _, _ ->
                WorldStore.rename(this, world.id, input.text.toString().trim())
                onDone()
            }
            .setNegativeButton(T.t("Отмена"), null)
            .show()
    }

    private fun deleteWorld(world: WorldInfo, onDone: () -> Unit) {
        dialogBuilder()
            .setTitle(T.t("Удалить мир"))
            .setMessage(T.f("Удалить мир «{}» вместе с постройками? Это нельзя отменить.", world.name))
            .setPositiveButton(T.t("Удалить")) { _, _ ->
                WorldStore.delete(this, world.id)
                toast(T.t("Мир удалён"))
                onDone()
            }
            .setNegativeButton(T.t("Отмена"), null)
            .show()
    }

    private fun createWorld() {
        val input = EditText(this).apply {
            hint = T.t("Название мира")
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine()
            setTextColor(Palette.TEXT)
            setHintTextColor(Palette.TEXT_DIM)
        }
        // A random seed is already in the field: the player can keep or change it.
        val seedInput = EditText(this).apply {
            hint = T.t("Сид (необязательно, число)")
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
            .setTitle(T.t("Новый мир"))
            .setView(box)
            .setPositiveButton(T.t("Создать")) { _, _ ->
                val name = input.text.toString().trim()
                val seed = seedInput.text.toString().trim().toIntOrNull()
                val world = WorldStore.create(this,
                    name.ifBlank { T.f("Мир {}", WorldStore.count(this) + 1) }, seed)
                Settings.setWorldId(this, world.id)
                startActivity(Intent(this, MainActivity::class.java))
            }
            .setNegativeButton(T.t("Отмена"), null)
            .show()
    }

    private fun resetWorld(world: WorldInfo, onDone: () -> Unit) {
        dialogBuilder()
            .setTitle(T.t("Сброс мира"))
            .setMessage(T.f("Удалить постройки в мире «{}»? Мир будет сгенерирован заново.", world.name))
            .setPositiveButton(T.t("Сбросить")) { _, _ ->
                SaveManager.clear(this, world.id)
                toast(T.t("Мир сброшен"))
                onDone()
            }
            .setNegativeButton(T.t("Отмена"), null)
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
                text = T.t("Воксельная песочница на Kotlin и OpenGL ES.")
                setTextColor(Palette.TEXT_DIM)
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(0, dp(6f), 0, dp(14f))
            })
            addView(TextView(this@MainMenuActivity).apply {
                text = getString(R.string.menu_version) + "\n" +
                    T.f("Миров на устройстве: {}", worlds) + "\n\n" +
                    T.t("Свои текстуры блоков, звуки, крафт, животные,\nсмена дня и ночи, сохранение миров.") +
                    "\n\n" + T.t("Автор: Nikita-ios-debug")
                setTextColor(Palette.TEXT)
                textSize = 14f
                setLineSpacing(dp(4f).toFloat(), 1f)
            })
        }
        dialogBuilder()
            .setTitle(T.t("ℹ Об игре"))
            .setView(scrollWrap(card))
            .setPositiveButton(T.t("Закрыть"), null)
            .show()
    }

    private val inputManager by lazy {
        getSystemService(Context.INPUT_SERVICE) as InputManager
    }
    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = updateGamepadState()
        override fun onInputDeviceRemoved(deviceId: Int) = updateGamepadState()
        override fun onInputDeviceChanged(deviceId: Int) = updateGamepadState()
    }

    // Show in the menu when a gamepad is connected.
    private fun updateGamepadState() {
        if (!::gamepadView.isInitialized) return
        val connected = GamepadInput.hasConnectedGamepad()
        gamepadView.visibility = if (connected) View.VISIBLE else View.GONE
        if (connected) gamepadView.text = T.t("🎮 Геймпад подключён")
    }

    override fun onResume() {
        super.onResume()
        // The player can pick another world in the list: keep the play button right.
        // The splash screen may still cover the not yet built menu.
        if (::playButton.isInitialized) {
            updatePlayButton()
            updatePlayerName()
            updateSkin()
        }
        // The worlds page may be open: show the new list after a game or a dialog.
        worldsRefresh?.invoke()
        inputManager.registerInputDeviceListener(deviceListener, null)
        updateGamepadState()
    }

    override fun onPause() {
        super.onPause()
        inputManager.unregisterInputDeviceListener(deviceListener)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    // Back once shows a hint, back twice in two seconds leaves the game.
    private var lastBack = 0L

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (worldsPage != null) {
            closeWorldsPage()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastBack < 2000) {
            finishAffinity()
        } else {
            lastBack = now
            toast(T.t("Нажми «Назад» ещё раз, чтобы выйти"))
        }
    }
}
