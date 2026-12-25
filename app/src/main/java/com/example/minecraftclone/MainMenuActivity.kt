package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

class MainMenuActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_menu)

        val btnPlay = findViewById<Button>(R.id.btnPlay)
        val btnReset = findViewById<Button>(R.id.btnReset)
        val btnQuit = findViewById<Button>(R.id.btnQuit)
        val versionText = findViewById<TextView>(R.id.versionText)

        versionText.text = "v3.0"

        btnPlay.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
        }

        btnReset.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Сброс мира")
                .setMessage("Удалить сохранение? Мир будет сгенерирован заново (новый seed).")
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