package com.example.minecraftclone

import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

data class ChunkKey(val x: Int, val z: Int)

class World {
    val blockSize = 1.0f
    val chunkSize = 16

    // Blocks are grouped by chunk, so a chunk lookup never scans the whole map.
    private val chunks = ConcurrentHashMap<Long, ConcurrentHashMap<BlockPosition, BlockType>>()

    // Concurrent set: the GL thread adds blocks while the UI thread saves.
    val modifiedBlocks: MutableSet<BlockPosition> =
        Collections.newSetFromMap(ConcurrentHashMap<BlockPosition, Boolean>())

    // Blocks from the save file. They wait for their chunk to be generated.
    // This way terrain generation cannot overwrite them.
    // Grouped by chunk, so a chunk only scans its own pending blocks.
    private val pendingMods = ConcurrentHashMap<Long, ConcurrentHashMap<BlockPosition, BlockType>>()

    fun chunkKey(pos: BlockPosition): ChunkKey =
        ChunkKey(Math.floorDiv(pos.x, chunkSize), Math.floorDiv(pos.z, chunkSize))

    // Chunk whose generation is running now. Blocks written outside it are recorded,
    // so only the neighbours that really changed get rebuilt.
    private var generationOwner: Long? = null
    private val crossChunkWrites = ConcurrentHashMap.newKeySet<Long>()

    fun beginGeneration(key: ChunkKey) {
        crossChunkWrites.clear()
        generationOwner = chunkIndex(key)
    }

    fun endGeneration(): List<ChunkKey> {
        generationOwner = null
        if (crossChunkWrites.isEmpty()) return emptyList()
        val keys = crossChunkWrites.map { ChunkKey((it shr 32).toInt(), it.toInt()) }
        crossChunkWrites.clear()
        return keys
    }

    // Packed chunk index. One Long key means no object for every block lookup.
    private fun chunkIndex(x: Int, z: Int): Long =
        (Math.floorDiv(x, chunkSize).toLong() shl 32) xor
                (Math.floorDiv(z, chunkSize).toLong() and 0xFFFFFFFFL)

    private fun chunkIndex(key: ChunkKey): Long = chunkIndex(key.x * chunkSize, key.z * chunkSize)

    fun getBlock(pos: BlockPosition): BlockType =
        chunks[chunkIndex(pos.x, pos.z)]?.get(pos) ?: BlockType.AIR

    fun setBlock(type: BlockType, pos: BlockPosition, markModified: Boolean = true) {
        val index = chunkIndex(pos.x, pos.z)
        val owner = generationOwner
        if (owner != null && owner != index) crossChunkWrites.add(index)
        if (type == BlockType.AIR) {
            chunks[index]?.remove(pos)
        } else {
            chunks.getOrPut(index) { ConcurrentHashMap() }[pos] = type
        }
        if (markModified) modifiedBlocks.add(pos)
    }

    fun addPendingMod(pos: BlockPosition, type: BlockType) {
        pendingMods.getOrPut(chunkIndex(pos.x, pos.z)) { ConcurrentHashMap() }[pos] = type
    }

    // Call after the chunk is generated so saved blocks win over the terrain.
    fun applyPendingMods(key: ChunkKey) {
        if (pendingMods.isEmpty()) return
        val pending = pendingMods.remove(chunkIndex(key)) ?: return
        for ((pos, type) in pending) setBlock(type, pos, true)
    }

    // Every change of this world, ready to be written to the save file.
    fun allModifications(): Map<BlockPosition, BlockType> {
        val result = HashMap<BlockPosition, BlockType>()
        for (pos in modifiedBlocks) result[pos] = getBlock(pos)
        for (chunk in pendingMods.values) {
            for ((pos, type) in chunk) result[pos] = type
        }
        return result
    }

    fun isSolid(pos: BlockPosition): Boolean = getBlock(pos).isSolid

    fun blocksInChunk(key: ChunkKey): List<Pair<BlockPosition, BlockType>> {
        val chunk = chunks[chunkIndex(key)] ?: return emptyList()
        return chunk.entries.map { it.key to it.value }
    }
}
