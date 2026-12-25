package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast

class MainMenuActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_menu)

        // Градиентный фон: небо → земля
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

        versionText.text = "v4.0"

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
}