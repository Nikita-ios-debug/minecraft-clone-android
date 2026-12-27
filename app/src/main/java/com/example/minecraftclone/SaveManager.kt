package com.example.minecraftclone

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object SaveManager {
    private const val PREFS = "minecraft_save_v2"
    private const val KEY_DATA = "save_data"
    // A save that cannot be read is kept here instead of being lost for good.
    private const val KEY_BROKEN = "save_data_broken"

    fun save(
        context: Context, world: World, player: Player, selected: BlockType, seed: Int,
        blockCounts: IntArray = IntArray(0)
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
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

    data class SaveData(
        val modified: List<Triple<BlockPosition, BlockType, Boolean>>,
        val px: Float, val py: Float, val pz: Float,
        val yaw: Float, val pitch: Float,
        val selected: BlockType, val seed: Int,
        val blockCounts: IntArray
    )

    fun load(context: Context): SaveData? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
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
