package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast

class MainMenuActivity : Activity() {

    private var quality = 1
    private lateinit var btnQuality: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setupEdgeToEdge()

        setContentView(R.layout.activity_menu)

        val root = findViewById<FrameLayout>(R.id.menuRoot)
        val bg = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.rgb(27, 42, 74),
                Color.rgb(58, 110, 165),
                Color.rgb(127, 179, 224),
                Color.rgb(79, 140, 70),
                Color.rgb(38, 80, 34)
            )
        )
        root.background = bg

        val btnPlay = findViewById<Button>(R.id.btnPlay)
        val btnReset = findViewById<Button>(R.id.btnReset)
        val btnQuit = findViewById<Button>(R.id.btnQuit)
        val versionText = findViewById<TextView>(R.id.versionText)
        btnQuality = findViewById(R.id.btnQuality)

        versionText.text = getString(R.string.menu_version)

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        quality = prefs.getInt("quality", 1)
        updateQualityText()

        btnQuality.setOnClickListener {
            quality = (quality + 1) % 3
            prefs.edit().putInt("quality", quality).apply()
            updateQualityText()
        }

        btnPlay.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
        }

        btnReset.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Сброс мира")
                .setMessage("Удалить сохранение? Мир будет сгенерирован заново.")
                .setPositiveButton("Сбросить") { _, _ ->
                    getSharedPreferences("minecraft_save_v2", MODE_PRIVATE).edit().clear().apply()
                    Toast.makeText(this, "Мир сброшен", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }

        btnQuit.setOnClickListener {
            finishAffinity()
        }
    }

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

    private fun updateQualityText() {
        btnQuality.text = when (quality) {
            0 -> getString(R.string.menu_quality_low)
            1 -> getString(R.string.menu_quality_medium)
            else -> getString(R.string.menu_quality_high)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) setupEdgeToEdge()
    }
}