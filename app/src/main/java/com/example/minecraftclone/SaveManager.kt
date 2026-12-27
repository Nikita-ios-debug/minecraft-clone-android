package com.example.minecraftclone

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object SaveManager {
    private const val PREFS = "minecraft_save_v2"
    private const val KEY_DATA = "save_data"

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
            val arr = root.getJSONArray("mods")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val p = BlockPosition(o.getInt("x"), o.getInt("y"), o.getInt("z"))
                val t = BlockType.fromId(o.getInt("t"))
                mods.add(Triple(p, t, true))
            }
            val counts = IntArray(BlockType.values().size) { 0 }
            root.optJSONArray("inv")?.let { inv ->
                for (i in 0 until minOf(inv.length(), counts.size)) counts[i] = inv.optInt(i, 0)
            }
            SaveData(
                mods,
                root.getDouble("px").toFloat(),
                root.getDouble("py").toFloat(),
                root.getDouble("pz").toFloat(),
                root.getDouble("yaw").toFloat(),
                root.getDouble("pitch").toFloat(),
                BlockType.fromId(root.getInt("sel")),
                root.getInt("seed"),
                counts
            )
        } catch (e: Exception) { null }
    }
}
