package com.example.minecraftclone

import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

data class ChunkKey(val x: Int, val z: Int)

class World {
    val blockSize = 1.0f
    val chunkSize = 16
    private val blocks = ConcurrentHashMap<BlockPosition, BlockType>()

    // Concurrent set: the GL thread adds blocks while the UI thread saves.
    val modifiedBlocks: MutableSet<BlockPosition> =
        Collections.newSetFromMap(ConcurrentHashMap<BlockPosition, Boolean>())

    // Blocks from the save file. They wait for their chunk to be generated.
    // This way terrain generation cannot overwrite them.
    private val pendingMods = ConcurrentHashMap<BlockPosition, BlockType>()

    fun chunkKey(pos: BlockPosition): ChunkKey =
        ChunkKey(Math.floorDiv(pos.x, chunkSize), Math.floorDiv(pos.z, chunkSize))

    fun getBlock(pos: BlockPosition): BlockType = blocks[pos] ?: BlockType.AIR

    fun setBlock(type: BlockType, pos: BlockPosition, markModified: Boolean = true) {
        if (type == BlockType.AIR) blocks.remove(pos) else blocks[pos] = type
        if (markModified) modifiedBlocks.add(pos)
    }

    fun addPendingMod(pos: BlockPosition, type: BlockType) {
        pendingMods[pos] = type
    }

    // Call after the chunk is generated so saved blocks win over the terrain.
    fun applyPendingMods(key: ChunkKey) {
        if (pendingMods.isEmpty()) return
        val applied = ArrayList<BlockPosition>()
        for ((pos, type) in pendingMods) {
            if (chunkKey(pos) == key) {
                setBlock(type, pos, true)
                applied.add(pos)
            }
        }
        for (pos in applied) pendingMods.remove(pos)
    }

    // Every change of this world, ready to be written to the save file.
    fun allModifications(): Map<BlockPosition, BlockType> {
        val result = HashMap<BlockPosition, BlockType>()
        for (pos in modifiedBlocks) result[pos] = getBlock(pos)
        for ((pos, type) in pendingMods) result[pos] = type
        return result
    }

    fun isSolid(pos: BlockPosition): Boolean = getBlock(pos).isSolid

    fun blocksInChunk(key: ChunkKey): List<Pair<BlockPosition, BlockType>> {
        val minX = key.x * chunkSize; val minZ = key.z * chunkSize
        val maxX = minX + chunkSize; val maxZ = minZ + chunkSize
        return blocks.entries
            .filter { it.key.x in minX until maxX && it.key.z in minZ until maxZ }
            .map { it.key to it.value }
    }
}
