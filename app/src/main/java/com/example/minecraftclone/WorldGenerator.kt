package com.example.minecraftclone

import kotlin.math.max

class WorldGenerator(val seed: Int) {
    val biomeMapper = BiomeMapper(seed)
    private val terrainNoise = PerlinNoise(seed + 10)
    private val caveNoise = PerlinNoise(seed + 20)
    private val detailNoise = PerlinNoise(seed + 30)
    private val treeNoise = PerlinNoise(seed + 40)

    fun surfaceHeight(x: Int, z: Int): Int {
        val b = biomeMapper.biomeAt(x, z)
        val s = 0.02
        val n = terrainNoise.fbm(x * s, z * s, 4)
        val d = detailNoise.noise(x * 0.1, z * 0.1) * 2
        return max(0, (b.baseHeight + n * 6.0 + d).toInt())
    }

    fun generateBlock(pos: BlockPosition): BlockType {
        val b = biomeMapper.biomeAt(pos.x, pos.z)
        val h = surfaceHeight(pos.x, pos.z)
        if (pos.y > h) return if (b == Biome.OCEAN && pos.y <= 0) BlockType.WATER else BlockType.AIR
        if (pos.y == h) return if (b == Biome.OCEAN || h <= 1) BlockType.SAND else b.surfaceBlock()
        if (pos.y > h - 4) return b.subSurfaceBlock()
        if (pos.y > 1 && pos.y < h - 4) {
            val c = caveNoise.noise3D(pos.x * 0.06, pos.y * 0.12, pos.z * 0.06)
            if (c > 0.35) return BlockType.AIR
        }
        return BlockType.STONE
    }

    fun shouldGenerateTree(x: Int, z: Int): Boolean {
        val b = biomeMapper.biomeAt(x, z)
        if (b.treeDensity == 0.0) return false
        return treeNoise.noise(x * 0.3, z * 0.3) > (1.0 - b.treeDensity * 10)
    }

    fun buildTree(x: Int, baseY: Int, z: Int, world: World) {
        val h = (4..7).random()
        for (dy in 0 until h) {
            val p = BlockPosition(x, baseY + dy, z)
            if (world.getBlock(p) == BlockType.AIR) world.setBlock(BlockType.WOOD, p, false)
        }
        val topY = baseY + h
        for (dx in -2..2) for (dz in -2..2) for (dy in -1..2) {
            if (Math.abs(dx) + Math.abs(dz) + Math.abs(dy) > 3) continue
            if (dx == 0 && dz == 0 && dy < 2) continue
            val p = BlockPosition(x + dx, topY + dy, z + dz)
            if (world.getBlock(p) == BlockType.AIR) world.setBlock(BlockType.LEAVES, p, false)
        }
    }

    fun generateChunk(key: ChunkKey, world: World) {
        val minX = key.x * world.chunkSize
        val minZ = key.z * world.chunkSize
        for (x in minX until minX + world.chunkSize) {
            for (z in minZ until minZ + world.chunkSize) {
                val h = surfaceHeight(x, z)
                val b = biomeMapper.biomeAt(x, z)
                for (y in 0..max(h, 0)) {
                    val blk = generateBlock(BlockPosition(x, y, z))
                    if (blk != BlockType.AIR) world.setBlock(blk, BlockPosition(x, y, z), false)
                }
                if (b == Biome.OCEAN) {
                    for (y in max(h + 1, 0)..0)
                        world.setBlock(BlockType.WATER, BlockPosition(x, y, z), false)
                }
                if (shouldGenerateTree(x, z)) buildTree(x, h + 1, z, world)
            }
        }
    }
}
