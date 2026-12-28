package com.example.minecraftclone

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Keeps the last errors in a file, so a crash can be read later.
object CrashLog {
    private const val NAME = "errors.log"
    private const val MAX_CHARS = 60_000
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            write(app, "Crash in ${thread.name}: ${error.javaClass.simpleName}: ${error.message}")
            error.stackTrace.firstOrNull()?.let { write(app, " at $it") }
            previous?.uncaughtException(thread, error)
        }
    }

    // Short note, for errors that do not stop the game.
    fun note(context: Context, message: String) {
        write(context.applicationContext, message)
    }

    private fun write(context: Context, message: String) {
        try {
            val file = File(context.filesDir, NAME)
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            var text = if (file.exists()) file.readText() else ""
            text += "$stamp  $message\n"
            // Keep the file small: the newest lines matter.
            if (text.length > MAX_CHARS) text = text.takeLast(MAX_CHARS)
            file.writeText(text)
        } catch (e: Exception) {
            Log.e("CrashLog", "Cannot write the log: ${e.message}")
        }
    }
}
