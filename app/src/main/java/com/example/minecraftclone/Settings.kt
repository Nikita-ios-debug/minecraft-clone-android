package com.example.minecraftclone

import android.content.Context

// Player settings, kept in one place so both screens read the same values.
object Settings {
    private const val PREFS = "settings"

    // Quality: 0 = low, 1 = medium, 2 = high.
    fun quality(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt("quality", 1).coerceIn(0, 2)

    // False on the first start, before the player or the game picked a level.
    fun hasQuality(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).contains("quality")

    fun setQuality(context: Context, level: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt("quality", level.coerceIn(0, 2)).apply()
    }

    // Look sensitivity: 0.3 (slow) .. 3.0 (fast).
    fun sensitivity(context: Context): Float =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getFloat("sens", 1f).coerceIn(0.3f, 3f)

    fun setSensitivity(context: Context, value: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putFloat("sens", value.coerceIn(0.3f, 3f)).apply()
    }

    fun sound(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("sound", true)

    fun setSound(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("sound", on).apply()
    }

    // Id of the world the game opens.
    fun worldId(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("world_id", "") ?: ""

    fun setWorldId(context: Context, id: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("world_id", id).apply()
    }
}
