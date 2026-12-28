package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainMenuActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersive()
        CrashLog.install(this)
        setContentView(R.layout.activity_menu)

        val root = findViewById<FrameLayout>(R.id.menuRoot)
        root.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.rgb(20, 34, 66),
                Color.rgb(58, 110, 165),
                Color.rgb(127, 179, 224),
                Color.rgb(79, 140, 70),
                Color.rgb(30, 64, 28)
            )
        )

        val btnPlay = findViewById<Button>(R.id.btnPlay)
        val btnWorlds = findViewById<Button>(R.id.btnWorlds)
        val btnSettings = findViewById<Button>(R.id.btnSettings)
        val btnAbout = findViewById<Button>(R.id.btnAbout)
        val btnQuit = findViewById<Button>(R.id.btnQuit)
        val versionText = findViewById<TextView>(R.id.versionText)
        versionText.text = getString(R.string.menu_version)
        // The play button shows which world will open.
        val current = WorldStore.current(this)
        btnPlay.text = "▶  Играть — ${current.name}"

        btnPlay.setOnClickListener {
            SoundManager.playClick()
            WorldStore.current(this)
            startActivity(Intent(this, MainActivity::class.java))
        }

        btnWorlds.setOnClickListener {
            SoundManager.playClick()
            showWorlds()
        }
        btnSettings.setOnClickListener {
            SoundManager.playClick()
            SettingsDialog.show(this)
        }
        btnAbout.setOnClickListener {
            SoundManager.playClick()
            showAbout()
        }
        btnQuit.setOnClickListener { finishAffinity() }
    }

    // World list with tap to play, long press to rename or delete.
    private fun showWorlds() {
        val currentId = WorldStore.current(this).id
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(12f), dp(20f), dp(8f))
        }
        val scroll = ScrollView(this).apply { addView(panel) }

        fun refresh() {
            panel.removeAllViews()
            // The world in use stays on top of the list.
            val list = WorldStore.listSorted(this)
            if (list.isEmpty()) {
                panel.addView(TextView(this).apply {
                    text = "Миров пока нет. Нажми «＋ Новый мир»."
                    setTextColor(Color.WHITE)
                    textSize = 15f
                })
            }
            for (world in list) {
                val mark = if (world.id == currentId) "▶ " else ""
                val edits = SaveManager.editCount(this, world.id)
                val size = WorldStore.sizeKb(this, world.id)
                val button = panelButton(
                    "$mark${world.name}  (сид ${world.seed}, правок: $edits, $size КБ)",
                    textSizeSp = 15f
                )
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

        AlertDialog.Builder(this)
            .setTitle("🌍 Миры")
            .setView(scroll)
            .setPositiveButton("＋ Новый мир") { _, _ -> createWorld() }
            .setNeutralButton("Сброс мира") { _, _ -> resetWorld() }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    // Rename or delete one world.
    private fun worldActions(world: WorldInfo, onDone: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(world.name)
            .setItems(arrayOf("✏ Переименовать", "💾 Сохранить копию", "🗑 Удалить мир")) { _, which ->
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
        }
        val box = FrameLayout(this).apply { setPadding(dp(20f), dp(8f), dp(20f), dp(4f)) }
        box.addView(input, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        AlertDialog.Builder(this)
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
        AlertDialog.Builder(this)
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
        }
        // A random seed is already in the field: the player can keep or change it.
        val seedInput = EditText(this).apply {
            hint = "Сид (необязательно, число)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
            setSingleLine()
            setText((java.util.Random().nextInt(1_000_000)).toString())
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(8f), dp(20f), dp(4f))
        }
        box.addView(input, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        box.addView(seedInput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        AlertDialog.Builder(this)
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
        AlertDialog.Builder(this)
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
        val text = TextView(this).apply {
            setPadding(dp(20f), dp(12f), dp(20f), dp(8f))
            textSize = 15f
            setTextColor(Color.WHITE)
            setLineSpacing(dp(3f).toFloat(), 1f)
            this.text = """
                BlockCraft — воксельная песочница на Kotlin и OpenGL ES.

                ${getString(R.string.menu_version)}
                Миров на устройстве: $worlds

                Свои текстуры блоков, звуки, крафт, животные,
                смена дня и ночи, сохранение миров.

                Автор: Nikita-ios-debug
            """.trimIndent()
        }
        AlertDialog.Builder(this)
            .setTitle("ℹ Об игре")
            .setView(text)
            .setPositiveButton("Закрыть", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        // The player can pick another world in the list: keep the play button right.
        val current = WorldStore.current(this)
        findViewById<Button>(R.id.btnPlay).text = "▶  Играть — ${current.name}"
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
