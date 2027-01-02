package com.example.minecraftclone

import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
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

    // Opens the Android share sheet with errors.log, so the phone can send it.
    fun share(context: Context) {
        try {
            val file = File(context.filesDir, NAME)
            if (!file.exists()) {
                file.parentFile?.mkdirs()
                file.writeText(T.t("Лог пуст: ошибок не было\n"))
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.logs", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, T.t("BlockCraft: лог ошибок"))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(send, T.t("Отправить лог")))
        } catch (e: Exception) {
            Toast.makeText(context, "Не удалось отправить лог: ${e.message}", Toast.LENGTH_LONG).show()
        }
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
