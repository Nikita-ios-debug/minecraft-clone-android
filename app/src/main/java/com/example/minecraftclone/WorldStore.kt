package com.example.minecraftclone

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Random

data class WorldInfo(val id: String, val name: String, val seed: Int)

// The list of worlds. Every world keeps its own save file.
object WorldStore {
    private const val PREFS = "worlds"
    private const val KEY = "list"
    private var counter = 0

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun list(context: Context): MutableList<WorldInfo> {
        val text = prefs(context).getString(KEY, null) ?: return mutableListOf()
        val result = mutableListOf<WorldInfo>()
        try {
            val arr = JSONArray(text)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                if (id.isEmpty()) continue
                result.add(WorldInfo(id, o.optString("name", "Мир"), o.optInt("seed", 0)))
            }
        } catch (e: Exception) {
            android.util.Log.e("WorldStore", "Cannot read the world list: ${e.message}")
        }
        return result
    }

    private fun store(context: Context, worlds: List<WorldInfo>) {
        val arr = JSONArray()
        for (w in worlds) {
            val o = JSONObject()
            o.put("id", w.id)
            o.put("name", w.name)
            o.put("seed", w.seed)
            arr.put(o)
        }
        prefs(context).edit().putString(KEY, arr.toString()).apply()
    }

    fun create(context: Context, name: String, seed: Int? = null): WorldInfo {
        // The counter keeps two worlds created in the same millisecond apart.
        counter++
        val world = WorldInfo(
            "w" + System.currentTimeMillis() + "_" + counter,
            name.ifBlank { "Мир" },
            seed ?: Random().nextInt(1_000_000)
        )
        val all = list(context)
        all.add(world)
        store(context, all)
        return world
    }

    fun delete(context: Context, id: String) {
        val all = list(context)
        all.removeAll { it.id == id }
        store(context, all)
        SaveManager.delete(context, id)
        if (Settings.worldId(context) == id) Settings.setWorldId(context, "")
    }

    fun rename(context: Context, id: String, name: String) {
        val all = list(context)
        val index = all.indexOfFirst { it.id == id }
        if (index < 0) return
        all[index] = all[index].copy(name = name.ifBlank { all[index].name })
        store(context, all)
    }

    // How much space the saved blocks of one world take, in kilobytes.
    fun sizeKb(context: Context, id: String): Int {
        val text = SaveManager.dataSize(context, id)
        return (text / 1024).coerceAtLeast(0)
    }

    // The world in use first, then the rest as they were made.
    fun listSorted(context: Context): List<WorldInfo> {
        val all = list(context)
        val usedId = Settings.worldId(context)
        return all.sortedByDescending { if (it.id == usedId) 1 else 0 }
    }

    fun exists(context: Context, id: String): Boolean = list(context).any { it.id == id }

    fun count(context: Context): Int = list(context).size

    // Prefs file name of one world's save.
    fun prefsName(id: String): String = "world_$id"

    // The world the game opens: the last one used, or a new "Мир 1".
    fun current(context: Context): WorldInfo {
        val all = list(context)
        val savedId = Settings.worldId(context)
        all.firstOrNull { it.id == savedId }?.let { return it }
        val world = all.firstOrNull() ?: create(context, "Мир 1")
        Settings.setWorldId(context, world.id)
        SaveManager.migrateLegacy(context, world.id)
        return world
    }
}
