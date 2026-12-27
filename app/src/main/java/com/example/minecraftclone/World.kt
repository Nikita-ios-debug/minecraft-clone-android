package com.example.minecraftclone

import java.util.concurrent.ConcurrentHashMap

data class ChunkKey(val x: Int, val z: Int)

class World {
    val chunkSize = 16

    // Blocks are grouped by chunk, so a chunk lookup never scans the whole map.
    private val chunks = ConcurrentHashMap<Long, ConcurrentHashMap<BlockPosition, BlockType>>()

    // Player edits, grouped by chunk. Small on purpose: a chunk that unloads
    // moves its edits to pendingMods, so memory does not grow while travelling.
    private val edits = ConcurrentHashMap<Long, ConcurrentHashMap<BlockPosition, BlockType>>()

    // Blocks from the save file or from an unloaded chunk. They wait for their
    // chunk to be generated, so terrain generation cannot overwrite them.
    private val pendingMods = ConcurrentHashMap<Long, ConcurrentHashMap<BlockPosition, BlockType>>()

    // Chunk whose generation is running now. Blocks written outside it are recorded,
    // so only the neighbours that really changed get rebuilt.
    @Volatile
    private var generationOwner: Long? = null
    private val crossChunkWrites = ConcurrentHashMap.newKeySet<Long>()

    fun chunkKey(pos: BlockPosition): ChunkKey =
        ChunkKey(Math.floorDiv(pos.x, chunkSize), Math.floorDiv(pos.z, chunkSize))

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
        if (markModified) {
            edits.getOrPut(index) { ConcurrentHashMap() }[pos] = type
        }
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

    // Free the blocks of a chunk that is far away. The edits stay as pending,
    // so they come back with the terrain when the chunk loads again.
    fun unloadChunk(key: ChunkKey) {
        val index = chunkIndex(key)
        edits.remove(index)?.let { changed ->
            if (changed.isNotEmpty()) {
                pendingMods.getOrPut(index) { ConcurrentHashMap() }.putAll(changed)
            }
        }
        chunks.remove(index)
    }

    // Every change of this world, ready to be written to the save file.
    fun allModifications(): Map<BlockPosition, BlockType> {
        val result = HashMap<BlockPosition, BlockType>()
        for (chunk in edits.values) result.putAll(chunk)
        for (chunk in pendingMods.values) result.putAll(chunk)
        return result
    }

    fun isSolid(pos: BlockPosition): Boolean = getBlock(pos).isSolid

    fun blocksInChunk(key: ChunkKey): List<Pair<BlockPosition, BlockType>> {
        val chunk = chunks[chunkIndex(key)] ?: return emptyList()
        return chunk.entries.map { it.key to it.value }
    }
}
