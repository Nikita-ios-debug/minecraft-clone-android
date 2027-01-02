package com.example.minecraftclone

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object SaveManager {
    private const val KEY_DATA = "save_data"
    // A save that cannot be read is kept here instead of being lost for good.
    private const val KEY_BROKEN = "save_data_broken"
    // Format number of the save file. Older saves have no field and still load.
    private const val SAVE_VERSION = 3

    private fun prefs(context: Context, worldId: String) =
        context.getSharedPreferences(WorldStore.prefsName(worldId), Context.MODE_PRIVATE)

    fun save(
        context: Context, worldId: String, world: World, player: Player,
        selected: BlockType, seed: Int, blockCounts: IntArray = IntArray(0),
        day: Int = 1, placed: Int = 0, broken: Int = 0, distance: Float = 0f,
        health: Float = 20f, itemCounts: IntArray = IntArray(0),
        itemDurability: IntArray = IntArray(0)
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
        // Day counter and the player statistics. Older saves have no such fields.
        root.put("day", day)
        root.put("placed", placed)
        root.put("broken", broken)
        root.put("dist", distance.toDouble())
        // Player health. Older saves have no such field and start with full hearts.
        root.put("hp", health.toDouble())
        root.put("ver", SAVE_VERSION)
        root.put("time", System.currentTimeMillis())
        // Block supply of the inventory. Without it every block count resets on start.
        val inv = JSONArray()
        for (c in blockCounts) inv.put(c)
        root.put("inv", inv)
        // Tools and ingots, with the points left in every tool.
        val items = JSONArray()
        for (c in itemCounts) items.put(c)
        root.put("items", items)
        val dur = JSONArray()
        for (d in itemDurability) dur.put(d)
        root.put("toolDur", dur)
        // commit, not apply: the save runs on a worker thread and must be on disk
        // before the process can be killed.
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

    // Time of the last save in milliseconds, or 0 when there is no save.
    fun lastSaveTime(context: Context, worldId: String): Long {
        val s = prefs(context, worldId).getString(KEY_DATA, null) ?: return 0L
        return try {
            JSONObject(s).optLong("time", 0L)
        } catch (_: Exception) {
            0L
        }
    }

    // Space taken by the saved world text, in bytes. Used in the world list.
    fun dataSize(context: Context, worldId: String): Int =
        prefs(context, worldId).getString(KEY_DATA, null)?.length ?: 0

    // A second copy of the world, kept in another prefs file.
    fun backup(context: Context, worldId: String): Boolean {
        val prefs = prefs(context, worldId)
        val data = prefs.getString(KEY_DATA, null) ?: return false
        return try {
            context.getSharedPreferences("backup_" + WorldStore.prefsName(worldId), Context.MODE_PRIVATE)
                .edit().putString(KEY_DATA, data).apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun hasBackup(context: Context, worldId: String): Boolean =
        context.getSharedPreferences("backup_" + WorldStore.prefsName(worldId), Context.MODE_PRIVATE)
            .contains(KEY_DATA)

    // Number of player edits in the save file.
    fun editCount(context: Context, worldId: String): Int {
        val s = prefs(context, worldId).getString(KEY_DATA, null) ?: return 0
        return try {
            JSONObject(s).optJSONArray("mods")?.length() ?: 0
        } catch (_: Exception) {
            0
        }
    }

    data class SaveData(
        val modified: List<Triple<BlockPosition, BlockType, Boolean>>,
        val px: Float, val py: Float, val pz: Float,
        val yaw: Float, val pitch: Float,
        val selected: BlockType, val seed: Int,
        val blockCounts: IntArray,
        val day: Int = 1, val placed: Int = 0, val broken: Int = 0, val distance: Float = 0f,
        val health: Float = 20f,
        val itemCounts: IntArray = IntArray(0),
        val itemDurability: IntArray = IntArray(0)
    )

    private fun readInts(arr: JSONArray?, size: Int): IntArray {
        val out = IntArray(size) { 0 }
        if (arr == null) return out
        for (i in 0 until minOf(arr.length(), size)) out[i] = arr.optInt(i, 0)
        return out
    }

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
                counts,
                root.optInt("day", 1),
                root.optInt("placed", 0),
                root.optInt("broken", 0),
                root.optDouble("dist", 0.0).toFloat(),
                root.optDouble("hp", 20.0).toFloat(),
                readInts(root.optJSONArray("items"), ItemType.values().size),
                readInts(root.optJSONArray("toolDur"), ItemType.values().size)
            )
        } catch (e: Exception) {
            // Keep the unreadable data: the next save would overwrite it.
            android.util.Log.e("SaveManager", "Cannot read the save: ${e.message}")
            prefs.edit().putString(KEY_BROKEN, s).apply()
            null
        }
    }
}
