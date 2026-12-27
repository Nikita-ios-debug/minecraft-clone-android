package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast

class MainMenuActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupEdgeToEdge()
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
        val btnQuit = findViewById<Button>(R.id.btnQuit)
        val versionText = findViewById<TextView>(R.id.versionText)
        versionText.text = getString(R.string.menu_version)

        btnPlay.setOnClickListener {
            WorldStore.current(this)
            startActivity(Intent(this, MainActivity::class.java))
        }

        btnWorlds.setOnClickListener { showWorlds() }
        btnSettings.setOnClickListener { SettingsDialog.show(this) }
        btnQuit.setOnClickListener { finishAffinity() }
    }

    private fun showWorlds() {
        val worlds = WorldStore.list(this)
        val names = worlds.map { it.name }.toTypedArray()
        val currentId = WorldStore.current(this).id

        val builder = AlertDialog.Builder(this)
            .setTitle("🌍 Миры")
            .setItems(names) { _, index ->
                val world = worlds[index]
                Settings.setWorldId(this, world.id)
                startActivity(Intent(this, MainActivity::class.java))
            }
            .setPositiveButton("＋ Новый мир") { _, _ -> createWorld() }
            .setNeutralButton("Сброс мира") { _, _ -> resetWorld() }
            .setNegativeButton("Закрыть", null)

        if (names.isEmpty()) {
            builder.setMessage("Миров пока нет. Нажми «＋ Новый мир».")
        }
        builder.show()
        if (names.isNotEmpty()) {
            // Tell the player which world the game will open.
            val current = worlds.firstOrNull { it.id == currentId }
            if (current != null) Toast.makeText(this, "Текущий мир: ${current.name}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun createWorld() {
        val input = EditText(this).apply {
            hint = "Название мира"
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine()
        }
        val box = FrameLayout(this).apply { setPadding(dp(20f), dp(8f), dp(20f), dp(4f)) }
        box.addView(input, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))

        AlertDialog.Builder(this)
            .setTitle("Новый мир")
            .setView(box)
            .setPositiveButton("Создать") { _, _ ->
                val name = input.text.toString().trim()
                val world = WorldStore.create(this, name.ifBlank { "Мир ${WorldStore.list(this).size + 1}" })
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
                Toast.makeText(this, "Мир сброшен", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()

    private fun setupEdgeToEdge() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) setupEdgeToEdge()
    }
}
