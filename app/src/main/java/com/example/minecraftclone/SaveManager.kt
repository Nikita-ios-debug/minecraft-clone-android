package com.example.minecraftclone

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object SaveManager {
    private const val KEY_DATA = "save_data"
    // A save that cannot be read is kept here instead of being lost for good.
    private const val KEY_BROKEN = "save_data_broken"

    private fun prefs(context: Context, worldId: String) =
        context.getSharedPreferences(WorldStore.prefsName(worldId), Context.MODE_PRIVATE)

    fun save(
        context: Context, worldId: String, world: World, player: Player,
        selected: BlockType, seed: Int, blockCounts: IntArray = IntArray(0)
    ) {
        val prefs = prefs(context, worldId)
        val root = JSONObject()
        val mods = JSONArray()
        for ((pos, type) in world.allModifications()) {
            val obj = JSONObject()
            obj.put("x", pos.x); obj.put("y", pos.y); obj.put("z", pos.z)
            obj.put("t", type.id)
            mods.put(obj)
        }
        root.put("mods", mods)
        root.put("px", player.x.toDouble())
        root.put("py", player.y.toDouble())
        root.put("pz", player.z.toDouble())
        root.put("yaw", player.yaw.toDouble())
        root.put("pitch", player.pitch.toDouble())
        root.put("sel", selected.id)
        root.put("seed", seed)
        // Block supply of the inventory. Without it every block count resets on start.
        val inv = JSONArray()
        for (c in blockCounts) inv.put(c)
        root.put("inv", inv)
        prefs.edit().putString(KEY_DATA, root.toString()).apply()
    }

    fun hasSave(context: Context, worldId: String): Boolean =
        prefs(context, worldId).contains(KEY_DATA)

    // Older versions kept one save in "minecraft_save_v2". Move it into the
    // first world file once, so an old player keeps the world.
    fun migrateLegacy(context: Context, worldId: String) {
        val legacy = context.getSharedPreferences("minecraft_save_v2", Context.MODE_PRIVATE)
        val data = legacy.getString(KEY_DATA, null) ?: return
        val target = prefs(context, worldId)
        if (target.contains(KEY_DATA)) return
        target.edit().putString(KEY_DATA, data).apply()
    }

    fun delete(context: Context, worldId: String) {
        prefs(context, worldId).edit().clear().apply()
    }

    fun clear(context: Context, worldId: String) {
        val prefs = prefs(context, worldId)
        val broken = prefs.getString(KEY_BROKEN, null)
        prefs.edit().clear().apply()
        if (broken != null) prefs.edit().putString(KEY_BROKEN, broken).apply()
    }

    data class SaveData(
        val modified: List<Triple<BlockPosition, BlockType, Boolean>>,
        val px: Float, val py: Float, val pz: Float,
        val yaw: Float, val pitch: Float,
        val selected: BlockType, val seed: Int,
        val blockCounts: IntArray
    )

    fun load(context: Context, worldId: String): SaveData? {
        val prefs = prefs(context, worldId)
        val s = prefs.getString(KEY_DATA, null) ?: return null
        return try {
            val root = JSONObject(s)
            val mods = mutableListOf<Triple<BlockPosition, BlockType, Boolean>>()
            val arr = root.optJSONArray("mods") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val p = BlockPosition(o.optInt("x", 0), o.optInt("y", 0), o.optInt("z", 0))
                val t = BlockType.fromId(o.optInt("t", 0))
                mods.add(Triple(p, t, true))
            }
            val counts = IntArray(BlockType.values().size) { 0 }
            root.optJSONArray("inv")?.let { inv ->
                for (i in 0 until minOf(inv.length(), counts.size)) counts[i] = inv.optInt(i, 0)
            }
            SaveData(
                mods,
                root.optDouble("px", 0.0).toFloat(),
                root.optDouble("py", 30.0).toFloat(),
                root.optDouble("pz", 0.0).toFloat(),
                root.optDouble("yaw", 0.0).toFloat(),
                root.optDouble("pitch", 0.0).toFloat(),
                BlockType.fromId(root.optInt("sel", 1)),
                root.optInt("seed", 0),
                counts
            )
        } catch (e: Exception) {
            // Keep the unreadable data: the next save would overwrite it.
            android.util.Log.e("SaveManager", "Cannot read the save: ${e.message}")
            prefs.edit().putString(KEY_BROKEN, s).apply()
            null
        }
    }
}
