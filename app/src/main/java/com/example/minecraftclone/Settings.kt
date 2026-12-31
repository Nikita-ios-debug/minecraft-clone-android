package com.example.minecraftclone

import android.app.ActivityManager
import android.content.Context

// Player settings, kept in one place so both screens read the same values.
object Settings {
    private const val PREFS = "settings"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // Quality: 0 = low, 1 = medium, 2 = high, 3 = ultra.
    fun quality(context: Context): Int = prefs(context).getInt("quality", 1).coerceIn(0, 3)

    // False on the first start, before the player or the game picked a level.
    fun hasQuality(context: Context): Boolean = prefs(context).contains("quality")

    fun setQuality(context: Context, level: Int) {
        prefs(context).edit().putInt("quality", level.coerceIn(0, 3)).apply()
    }

    // Look sensitivity: 0.3 (slow) .. 3.0 (fast).
    fun sensitivity(context: Context): Float =
        prefs(context).getFloat("sens", 1f).coerceIn(0.3f, 3f)

    fun setSensitivity(context: Context, value: Float) {
        prefs(context).edit().putFloat("sens", value.coerceIn(0.3f, 3f)).apply()
    }

    // Move stick sensitivity: 0.5 (slow) .. 2.0 (fast), 1.0 is the normal speed.
    fun moveSensitivity(context: Context): Float =
        prefs(context).getFloat("move_sens", 1f).coerceIn(0.5f, 2f)

    fun setMoveSensitivity(context: Context, value: Float) {
        prefs(context).edit().putFloat("move_sens", value.coerceIn(0.5f, 2f)).apply()
    }

    // Gamepad move stick sensitivity: 0.5 (slow) .. 2.0 (fast), 1.0 is the normal speed.
    fun padMoveSensitivity(context: Context): Float =
        prefs(context).getFloat("pad_move_sens", 1f).coerceIn(0.5f, 2f)

    fun setPadMoveSensitivity(context: Context, value: Float) {
        prefs(context).edit().putFloat("pad_move_sens", value.coerceIn(0.5f, 2f)).apply()
    }

    // Gamepad look sensitivity: 0.3 (slow) .. 3.0 (fast).
    fun padLookSensitivity(context: Context): Float =
        prefs(context).getFloat("pad_look_sens", 1f).coerceIn(0.3f, 3f)

    fun setPadLookSensitivity(context: Context, value: Float) {
        prefs(context).edit().putFloat("pad_look_sens", value.coerceIn(0.3f, 3f)).apply()
    }

    // Mouse look sensitivity: 0.3 (slow) .. 3.0 (fast).
    fun mouseSensitivity(context: Context): Float =
        prefs(context).getFloat("mouse_sens", 1f).coerceIn(0.3f, 3f)

    fun setMouseSensitivity(context: Context, value: Float) {
        prefs(context).edit().putFloat("mouse_sens", value.coerceIn(0.3f, 3f)).apply()
    }

    fun sound(context: Context): Boolean = prefs(context).getBoolean("sound", true)

    fun setSound(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("sound", on).apply()
    }

    // Volume of the sound effects: 0 (off) .. 1 (loud).
    fun volume(context: Context): Float = prefs(context).getFloat("volume", 0.8f).coerceIn(0f, 1f)

    fun setVolume(context: Context, value: Float) {
        prefs(context).edit().putFloat("volume", value.coerceIn(0f, 1f)).apply()
    }

    // Volume of the music only: 0 (off) .. 1 (loud).
    fun musicVolume(context: Context): Float = prefs(context).getFloat("music", 0.5f).coerceIn(0f, 1f)

    fun setMusicVolume(context: Context, value: Float) {
        prefs(context).edit().putFloat("music", value.coerceIn(0f, 1f)).apply()
    }

    // Night enemies: zombies that hunt the player in the dark.
    fun enemies(context: Context): Boolean = prefs(context).getBoolean("enemies", true)

    fun setEnemies(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("enemies", on).apply()
    }

    // A short vibration when a block falls.
    fun vibration(context: Context): Boolean = prefs(context).getBoolean("vibrate", true)

    fun setVibration(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("vibrate", on).apply()
    }

    // Jump over one block by itself while the player keeps walking.
    fun autoJump(context: Context): Boolean = prefs(context).getBoolean("auto_jump", true)

    fun setAutoJump(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("auto_jump", on).apply()
    }

    // Total memory of the phone, in MB. Used for the quality and the chunk limit.
    fun totalMemoryMb(context: Context): Int = try {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        (info.totalMem / (1024 * 1024)).toInt()
    } catch (_: Exception) {
        2048
    }

    // Real chunk limit of this phone. One chunk takes about 1.5 MB of mesh and
    // the same in block lists, so the count depends on the memory.
    fun maxChunks(context: Context): Int {
        val total = totalMemoryMb(context)
        val budgetMb = when {
            total < 3072 -> 150
            total < 6144 -> 300
            else -> 600
        }
        return (budgetMb.toLong() * 1024 * 1024 / CHUNK_COST_BYTES).toInt()
    }

    // Mesh and block lists of one loaded chunk, measured on a desktop JVM.
    const val CHUNK_COST_BYTES = 2_500_000L

    // How many chunks around the player stay loaded: 2 .. 12. It works on any quality level.
    fun renderDistance(context: Context): Int = prefs(context).getInt("render_distance", 0).coerceIn(0, 12)

    fun setRenderDistance(context: Context, value: Int) {
        prefs(context).edit().putInt("render_distance", value.coerceIn(0, 12)).apply()
    }

    // Frame rate: 0 = 60, 1 = 120, 2 = no limit (the fastest the screen allows).
    fun frameRate(context: Context): Int = prefs(context).getInt("frame_rate", 0).coerceIn(0, 2)

    fun setFrameRate(context: Context, value: Int) {
        prefs(context).edit().putInt("frame_rate", value.coerceIn(0, 2)).apply()
    }

    // Field of view in degrees: 60 (narrow) .. 100 (wide).
    fun fov(context: Context): Float = prefs(context).getFloat("fov", 75f).coerceIn(60f, 100f)

    fun setFov(context: Context, value: Float) {
        prefs(context).edit().putFloat("fov", value.coerceIn(60f, 100f)).apply()
    }

    // Invert the up and down look.
    fun invertY(context: Context): Boolean = prefs(context).getBoolean("invert_y", false)

    fun setInvertY(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("invert_y", on).apply()
    }

    // Show the information panel.
    fun showHud(context: Context): Boolean = prefs(context).getBoolean("show_hud", true)

    fun setShowHud(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("show_hud", on).apply()
    }

    // Show the frame rate line in the panel.
    fun showFps(context: Context): Boolean = prefs(context).getBoolean("show_fps", true)

    fun setShowFps(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("show_fps", on).apply()
    }

    // Length of one full day and night, in minutes: 2 .. 20.
    fun dayMinutes(context: Context): Float =
        prefs(context).getFloat("day_minutes", 4f).coerceIn(2f, 20f)

    fun setDayMinutes(context: Context, value: Float) {
        prefs(context).edit().putFloat("day_minutes", value.coerceIn(2f, 20f)).apply()
    }

    // Creative mode: the block supply does not go down and nothing is used up.
    fun creative(context: Context): Boolean = prefs(context).getBoolean("creative", false)

    fun setCreative(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("creative", on).apply()
    }

    // Save the world every 30 seconds.
    fun autoSave(context: Context): Boolean = prefs(context).getBoolean("auto_save", true)

    fun setAutoSave(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("auto_save", on).apply()
    }

    // Show the coordinates line in the information panel.
    fun showCoords(context: Context): Boolean = prefs(context).getBoolean("show_coords", true)

    fun setShowCoords(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("show_coords", on).apply()
    }

    // Id of the world the game opens.
    fun worldId(context: Context): String = prefs(context).getString("world_id", "") ?: ""

    fun setWorldId(context: Context, id: String) {
        prefs(context).edit().putString("world_id", id).apply()
    }

    // Player name: asked once on the first start, kept on the phone.
    fun playerName(context: Context): String =
        prefs(context).getString("player_name", "")?.trim().orEmpty()

    fun hasPlayerName(context: Context): Boolean = playerName(context).isNotEmpty()

    fun setPlayerName(context: Context, name: String) {
        prefs(context).edit().putString("player_name", name.trim()).apply()
    }

    // Language code: "ru" is the default.
    fun language(context: Context): String =
        prefs(context).getString("language", "ru")?.takeIf { code -> T.languages.any { it.code == code } } ?: "ru"

    fun setLanguage(context: Context, code: String) {
        prefs(context).edit().putString("language", code).apply()
    }

    // Chosen player skin id. The default is the first skin in the list.
    fun skin(context: Context): String =
        prefs(context).getString("skin", "").orEmpty()

    fun setSkin(context: Context, id: String) {
        prefs(context).edit().putString("skin", id).apply()
    }

    // Back to the first start values. The world choice, the name, the skin and the language stay.
    fun reset(context: Context) {
        val world = worldId(context)
        val name = playerName(context)
        val skinId = skin(context)
        val lang = language(context)
        prefs(context).edit().clear().apply()
        if (world.isNotEmpty()) setWorldId(context, world)
        if (name.isNotEmpty()) setPlayerName(context, name)
        if (skinId.isNotEmpty()) setSkin(context, skinId)
        setLanguage(context, lang)
    }
}
