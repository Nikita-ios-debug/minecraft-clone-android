package com.example.minecraftclone

import java.util.concurrent.ConcurrentHashMap

data class ChunkKey(val x: Int, val z: Int)

class World {
    val blockSize = 1.0f
    val chunkSize = 16
    private val blocks = ConcurrentHashMap<BlockPosition, BlockType>()
    val modifiedBlocks = mutableSetOf<BlockPosition>()

    fun chunkKey(pos: BlockPosition): ChunkKey =
        ChunkKey(Math.floorDiv(pos.x, chunkSize), Math.floorDiv(pos.z, chunkSize))

    fun getBlock(pos: BlockPosition): BlockType = blocks[pos] ?: BlockType.AIR

    fun setBlock(type: BlockType, pos: BlockPosition, markModified: Boolean = true) {
        if (type == BlockType.AIR) blocks.remove(pos) else blocks[pos] = type
        if (markModified) modifiedBlocks.add(pos)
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
