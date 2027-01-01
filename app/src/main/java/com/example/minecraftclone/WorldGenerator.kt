package com.example.minecraftclone

import kotlin.math.abs
import kotlin.math.pow

class WorldGenerator(val seed: Int) {
    companion object {
        const val SEA_LEVEL = 0
        const val MIN_HEIGHT = -10
        // Solid layers under the surface. Few layers save memory on weak phones.
        const val GROUND_DEPTH = 6
    }

    val biomeMapper = BiomeMapper(seed)
    private val terrainNoise = PerlinNoise(seed + 10)
    private val detailNoise = PerlinNoise(seed + 30)
    private val treeNoise = PerlinNoise(seed + 40)
    private val caveNoiseA = PerlinNoise(seed + 50)
    private val caveNoiseB = PerlinNoise(seed + 60)
    private val oreNoise = PerlinNoise(seed + 80)
    private val structureNoise = PerlinNoise(seed + 90)
    private val stoneNoise = PerlinNoise(seed + 100)
    private val gravelNoise = PerlinNoise(seed + 110)
    private val clayNoise = PerlinNoise(seed + 120)
    private val obsidianNoise = PerlinNoise(seed + 130)
    private val mossNoise = PerlinNoise(seed + 140)
    private val flowerNoise = PerlinNoise(seed + 150)
    private val basaltNoise = PerlinNoise(seed + 160)

    private val heightCache = HashMap<Long, Int>()
    // The cache must not grow without end while the player travels.
    private val maxHeightCache = 200_000

    fun surfaceHeight(x: Int, z: Int): Int {
        val key = (x.toLong() shl 32) xor (z.toLong() and 0xFFFFFFFFL)
        heightCache[key]?.let { return it }
        if (heightCache.size > maxHeightCache) heightCache.clear()

        val b = biomeMapper.biomeAt(x, z)
        val s = 0.015
        val n = terrainNoise.fbm(x * s, z * s, 5)
        val d = detailNoise.noise(x * 0.08, z * 0.08) * 3

        val mountainFactor = when (b) {
            Biome.MOUNTAINS -> (n * 1.5 + 0.5).coerceIn(0.0, 1.0).pow(1.5)
            Biome.PLAINS -> 0.15
            Biome.FOREST -> 0.15
            Biome.DESERT -> 0.10
            Biome.TUNDRA -> 0.20
            Biome.OCEAN -> 0.0
        }

        val height = b.baseHeight + n * 8.0 * (0.5 + mountainFactor * 2.0) + d
        // Ocean floors must stay below sea level, so do not clamp to 0 here.
        val result = height.toInt().coerceAtLeast(MIN_HEIGHT)
        heightCache[key] = result
        return result
    }

    // Top block of a column: sand on a beach, grass on plains, snow on peaks.
    private fun topBlock(b: Biome, h: Int): BlockType = when (b) {
        Biome.OCEAN -> BlockType.SAND
        Biome.DESERT -> BlockType.SAND
        // A solid snow cap on the high peaks, not a thin layer.
        Biome.MOUNTAINS -> when {
            h > 22 -> BlockType.SNOW_BLOCK
            h <= SEA_LEVEL + 2 -> BlockType.SAND
            else -> BlockType.STONE
        }
        Biome.TUNDRA -> when {
            h > 15 -> BlockType.SNOW
            h <= SEA_LEVEL + 2 -> BlockType.SAND
            else -> BlockType.DIRT
        }
        Biome.PLAINS, Biome.FOREST ->
            if (h <= SEA_LEVEL + 1) BlockType.SAND else BlockType.GRASS
    }

    // Block at a height of a column whose surface height and biome are known.
    private fun blockAt(x: Int, y: Int, z: Int, h: Int, b: Biome): BlockType {
        if (y > h) {
            if (y <= SEA_LEVEL) {
                // The water of the cold tundra freezes at the surface.
                if (y == SEA_LEVEL && b == Biome.TUNDRA) return BlockType.ICE
                return BlockType.WATER
            }
            return BlockType.AIR
        }
        if (y == h) {
            // Wet clay sits on the sand of a low shore.
            if (h <= SEA_LEVEL + 2 && b != Biome.MOUNTAINS &&
                clayNoise.noise3D(x * 0.12, 0.0, z * 0.12) > 0.45
            ) {
                return BlockType.CLAY
            }
            return topBlock(b, h)
        }

        if (y > h - 4) {
            // Pockets of gravel under the grass and the sand.
            if (gravelNoise.noise3D(x * 0.18, y * 0.18, z * 0.18) > 0.55) {
                return BlockType.GRAVEL
            }
            return when (b) {
                Biome.MOUNTAINS -> BlockType.STONE
                else -> BlockType.DIRT
            }
        }

        if (y > 1 && y < h - 4) {
            val worm = caveNoiseA.noise3D(x * 0.05, y * 0.08, z * 0.05)
            val room = caveNoiseB.noise3D(x * 0.08, y * 0.08, z * 0.08)
            if (worm > 0.35 || room > 0.55) return BlockType.AIR
        }

        if (y < h - 3) {
            // A lower frequency makes wide veins instead of single blocks.
            val ore = oreNoise.noise3D(x * 0.16, y * 0.16, z * 0.16)
            if (ore > 0.6) {
                return when {
                    y < 4 && ore > 0.85 -> BlockType.DIAMOND
                    y < 8 && ore > 0.80 -> BlockType.GOLD
                    y < 14 && ore > 0.75 -> BlockType.IRON
                    y < 20 && ore > 0.70 -> BlockType.COAL
                    else -> BlockType.STONE
                }
            }
            // Grey stone patches break up the underground walls.
            if (stoneNoise.noise3D(x * 0.12, y * 0.12, z * 0.12) > 0.55) {
                return BlockType.COBBLESTONE
            }
            // Moss grows on the old stone walls of a cave.
            if (mossNoise.noise3D(x * 0.07, y * 0.07, z * 0.07) > 0.62) {
                return BlockType.MOSS_STONE
            }
            // Obsidian appears only in the deepest layer, near the bedrock.
            if (y <= 2 && obsidianNoise.noise3D(x * 0.2, y * 0.2, z * 0.2) > 0.7) {
                return BlockType.OBSIDIAN
            }
            // Dark volcanic stone sits in the deep rock of the mountains.
            if (b == Biome.MOUNTAINS && y < h - 6 &&
                basaltNoise.noise3D(x * 0.1, y * 0.1, z * 0.1) > 0.55
            ) {
                return BlockType.BASALT
            }
        }
        return BlockType.STONE
    }

    fun generateBlock(pos: BlockPosition): BlockType {
        val b = biomeMapper.biomeAt(pos.x, pos.z)
        val h = surfaceHeight(pos.x, pos.z)
        return blockAt(pos.x, pos.y, pos.z, h, b)
    }

    // Deterministic hash of a grid cell: the same tree grows in the same place.
    private fun cellHash(cx: Int, cz: Int): Long {
        var h = cx * 374761393L + cz * 668265263L + seed * 1442695041L
        h = (h xor (h ushr 13)) * 1274126177L
        return h xor (h ushr 16)
    }

    // One tree at most per grid cell, at a random point inside the cell.
    // Forest cells are small and almost always full, so forests are dense.
    private fun cellSize(b: Biome): Int = when (b) {
        // Step 7 and a crown radius of 2: two trees stay at least 5 blocks
        // apart, so their crowns never merge into one solid mass.
        Biome.FOREST -> 7
        Biome.MOUNTAINS -> 7
        Biome.PLAINS -> 8
        Biome.TUNDRA -> 9
        else -> 0
    }

    private fun treeChance(b: Biome): Double = when (b) {
        Biome.FOREST -> 0.85
        Biome.MOUNTAINS -> 0.25
        Biome.PLAINS -> 0.22
        Biome.TUNDRA -> 0.30
        else -> 0.0
    }

    // True inside or close to a generated building: no trees grow there.
    private fun nearStructure(x: Int, z: Int): Boolean {
        val cx = Math.floorDiv(x, 16)
        val cz = Math.floorDiv(z, 16)
        for (dxc in -1..1) {
            for (dzc in -1..1) {
                val centerX = (cx + dxc) * 16 + 8
                val centerZ = (cz + dzc) * 16 + 8
                val n = structureNoise.noise(centerX * 0.005, centerZ * 0.005)
                val biome = biomeMapper.biomeAt(centerX, centerZ)
                val reach = when {
                    n > 0.65 && (biome == Biome.PLAINS || biome == Biome.FOREST) -> 11
                    n > 0.70 && biome == Biome.DESERT -> 5
                    n > 0.55 && n < 0.62 && biome == Biome.MOUNTAINS -> 5
                    else -> 0
                }
                if (reach > 0 && abs(x - centerX) <= reach && abs(z - centerZ) <= reach) {
                    return true
                }
            }
        }
        return false
    }

    private fun isTreeAt(x: Int, z: Int): Boolean {
        val b = biomeMapper.biomeAt(x, z)
        val cell = cellSize(b)
        if (cell == 0) return false
        if (treeChance(b) == 0.0) return false
        val cx = Math.floorDiv(x, cell)
        val cz = Math.floorDiv(z, cell)
        val h = cellHash(cx, cz)
        // Random point inside the cell. The jitter is limited so that trees
        // in two neighbour cells keep a full crown of space between them.
        val maxOffset = (cell - 5).coerceAtLeast(1)
        val ox = ((h ushr 8) and 0xFFFF).toInt() % (maxOffset + 1)
        val oz = ((h ushr 24) and 0xFFFF).toInt() % (maxOffset + 1)
        if (x - cx * cell != ox || z - cz * cell != oz) return false
        // Random keep/drop roll, plus patches that make groves and clearings.
        val roll = ((h ushr 40) and 0xFFFF) / 65536.0
        val patch = treeNoise.noise(x * 0.06, z * 0.06) * 0.18
        return roll < (treeChance(b) + patch).coerceIn(0.0, 0.95)
    }

    // Build one tree, but write only the blocks that fall inside the chunk.
    // The same tree is built by every chunk it touches, so crowns are never cut.
    private fun buildTree(
        x: Int, baseY: Int, z: Int, world: World, biome: Biome,
        minX: Int, maxX: Int, minZ: Int, maxZ: Int
    ) {
        val rnd = java.util.Random(
            (x.toLong() * 3129871L) xor (z.toLong() * 116129781L) xor (biome.ordinal * 97L)
        )
        fun put(bx: Int, by: Int, bz: Int, type: BlockType) {
            if (bx < minX || bx > maxX || bz < minZ || bz > maxZ) return
            val p = BlockPosition(bx, by, bz)
            if (world.getBlock(p) == BlockType.AIR) world.setBlock(type, p, false)
        }

        if (biome == Biome.TUNDRA || biome == Biome.MOUNTAINS) {
            // Spruce: a tall bare trunk with a cone of leaves.
            val h = 6 + rnd.nextInt(4)
            for (dy in 0 until h) put(x, baseY + dy, z, BlockType.WOOD)
            var radius = 2
            var y = baseY + h - 1
            var step = 0
            while (y >= baseY + 3 && radius >= 1) {
                for (dx in -radius..radius) {
                    for (dz in -radius..radius) {
                        if (abs(dx) == radius && abs(dz) == radius) continue
                        put(x + dx, y, z + dz, BlockType.LEAVES)
                    }
                }
                y -= if (step % 2 == 0) 1 else 2
                radius = if (step >= 2) 1 else radius
                step++
                if (step > 8) break
            }
            put(x, baseY + h, z, BlockType.LEAVES)
            return
        }

        // Oak: trunk with a round crown on top.
        val h = when (biome) {
            Biome.FOREST -> 4 + rnd.nextInt(4)
            else -> 3 + rnd.nextInt(3)
        }
        for (dy in 0 until h) put(x, baseY + dy, z, BlockType.WOOD)
        val topY = baseY + h
        val radius = if (biome == Biome.FOREST) 2 else 2

        // Two wide layers, then a small cap.
        for (layer in -1..0) {
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    if (abs(dx) == radius && abs(dz) == radius && rnd.nextInt(3) == 0) continue
                    put(x + dx, topY + layer, z + dz, BlockType.LEAVES)
                }
            }
        }
        for (dx in -1..1) {
            for (dz in -1..1) {
                if (abs(dx) == 1 && abs(dz) == 1 && rnd.nextInt(2) == 0) continue
                put(x + dx, topY + 1, z + dz, BlockType.LEAVES)
            }
        }
        put(x, topY + 2, z, BlockType.LEAVES)
    }

    // Trees stand on a grid, so a forest never overlaps into one thick wall.
    // The area is padded by the crown radius: trees from the neighbour chunk
    // still grow their leaves into this chunk.
    private fun generateTrees(key: ChunkKey, world: World) {
        val minX = key.x * world.chunkSize
        val minZ = key.z * world.chunkSize
        val maxX = minX + world.chunkSize - 1
        val maxZ = minZ + world.chunkSize - 1
        val pad = 3
        for (x in (minX - pad)..(maxX + pad)) {
            for (z in (minZ - pad)..(maxZ + pad)) {
                if (!isTreeAt(x, z)) continue
                if (nearStructure(x, z)) continue
                val b = biomeMapper.biomeAt(x, z)
                if (b == Biome.OCEAN || b == Biome.DESERT) continue
                val h = surfaceHeight(x, z)
                if (h <= SEA_LEVEL + 1) continue
                // Keep trees off the snow cap and off bare rock.
                val top = topBlock(b, h)
                if (top != BlockType.GRASS && top != BlockType.DIRT && top != BlockType.SNOW) continue
                buildTree(x, h + 1, z, world, b, minX, maxX, minZ, maxZ)
            }
        }
    }

    fun generateChunk(key: ChunkKey, world: World) {
        val minX = key.x * world.chunkSize
        val minZ = key.z * world.chunkSize

        for (x in minX until minX + world.chunkSize) {
            for (z in minZ until minZ + world.chunkSize) {
                // Height and biome are the same for the whole column: read them once.
                val h = surfaceHeight(x, z)
                val b = biomeMapper.biomeAt(x, z)

                // Ground a few layers under the surface, then water up to sea level.
                val toY = maxOf(h, SEA_LEVEL)
                val fromY = maxOf(h - GROUND_DEPTH, MIN_HEIGHT)
                for (y in fromY..toY) {
                    val blk = blockAt(x, y, z, h, b)
                    if (blk != BlockType.AIR) {
                        world.setBlock(blk, BlockPosition(x, y, z), false)
                    }
                }
                // Unbreakable layer right under the ground: no empty pit under a deep hole.
                world.setBlock(BlockType.BEDROCK, BlockPosition(x, fromY - 1, z), false)

                if (b == Biome.MOUNTAINS && h > 22) {
                    world.setBlock(BlockType.SNOW, BlockPosition(x, h + 1, z), false)
                }
                if (b == Biome.TUNDRA && h > 15) {
                    world.setBlock(BlockType.SNOW, BlockPosition(x, h + 1, z), false)
                }
                // Snow drifts: low humps of snow on the tundra floor.
                if (b == Biome.TUNDRA && h in (SEA_LEVEL + 3)..15) {
                    val drift = detailNoise.noise(x * 0.11 + 7.0, z * 0.11)
                    if (drift > 0.45 && world.getBlock(BlockPosition(x, h + 1, z)) == BlockType.AIR) {
                        world.setBlock(BlockType.SNOW_BLOCK, BlockPosition(x, h + 1, z), false)
                    }
                }

                // Cacti grow on the desert sand only.
                if (b == Biome.DESERT && h > SEA_LEVEL && topBlock(b, h) == BlockType.SAND) {
                    val cactusNoise = detailNoise.noise(x * 0.35 + 40.0, z * 0.35)
                    if (cactusNoise > 0.62) {
                        val height = 2 + (Math.abs(x * 31 + z * 17) % 2)
                        for (dy in 1..height) {
                            val p = BlockPosition(x, h + dy, z)
                            if (world.getBlock(p) == BlockType.AIR) world.setBlock(BlockType.CACTUS, p, false)
                        }
                    }
                }

                if ((b == Biome.PLAINS || b == Biome.FOREST) && h > 1) {
                    val decorNoise = detailNoise.noise(x * 0.5, z * 0.5)
                    if (decorNoise > 0.5) {
                        val p = BlockPosition(x, h + 1, z)
                        if (world.getBlock(p) == BlockType.AIR) {
                            world.setBlock(BlockType.TALL_GRASS, p, false)
                        }
                    }
                    // A few flowers between the grass.
                    if (decorNoise < -0.55) {
                        val p = BlockPosition(x, h + 1, z)
                        if (world.getBlock(p) == BlockType.AIR) {
                            world.setBlock(BlockType.FLOWER, p, false)
                        }
                    }
                    // Flower fields: wide patches with flowers on most blocks.
                    val field = flowerNoise.noise(x * 0.03, z * 0.03)
                    if (field > 0.45 && decorNoise > -0.2) {
                        val p = BlockPosition(x, h + 1, z)
                        if (world.getBlock(p) == BlockType.AIR) {
                            world.setBlock(BlockType.FLOWER, p, false)
                        }
                    }
                }
            }
        }

        // Structures first: a tree never overwrites a house or a path.
        generateStructures(key, world)
        generateTrees(key, world)
        clearSpawnArea(key, world)
    }

    // Remove trees, houses and grass around the spawn point at once,
    // so the player never starts inside blocks.
    private fun clearSpawnArea(key: ChunkKey, world: World) {
        val h = surfaceHeight(0, 0)
        val fromY = maxOf(h, SEA_LEVEL) + 1
        val toY = fromY + 4
        val minX = key.x * world.chunkSize
        val minZ = key.z * world.chunkSize
        val x0 = maxOf(minX, -2)
        val x1 = minOf(minX + world.chunkSize - 1, 2)
        val z0 = maxOf(minZ, -2)
        val z1 = minOf(minZ + world.chunkSize - 1, 2)
        if (x0 > x1 || z0 > z1) return
        for (x in x0..x1) for (z in z0..z1) for (y in fromY..toY) {
            val p = BlockPosition(x, y, z)
            if (world.getBlock(p) != BlockType.AIR) world.setBlock(BlockType.AIR, p, false)
        }
    }

    private fun generateStructures(key: ChunkKey, world: World) {
        val centerX = key.x * 16 + 8
        val centerZ = key.z * 16 + 8
        val structNoise = structureNoise.noise(centerX * 0.005, centerZ * 0.005)
        val biome = biomeMapper.biomeAt(centerX, centerZ)

        if (structNoise > 0.65 && (biome == Biome.PLAINS || biome == Biome.FOREST)) {
            generateVillage(centerX, centerZ, world)
        } else if (structNoise > 0.70 && biome == Biome.DESERT) {
            generateDesertTemple(centerX, centerZ, world)
        } else if (structNoise > 0.55 && structNoise < 0.62 && biome == Biome.MOUNTAINS) {
            generateMine(centerX, centerZ, world)
        }
    }

    private fun generateVillage(cx: Int, cz: Int, world: World) {
        val baseH = surfaceHeight(cx, cz)
        if (baseH < 1) return
        val houseCount = (3..5).random()
        for (i in 0 until houseCount) {
            val angle = i * (2.0 * Math.PI / houseCount)
            val hx = cx + (Math.cos(angle) * 6).toInt()
            val hz = cz + (Math.sin(angle) * 6).toInt()
            val h = surfaceHeight(hx, hz)
            if (h < 1) continue
            buildHouse(hx, h, hz, world)
        }
        buildWell(cx, baseH, cz, world)
        // A dirt path from the well to every house.
        for (i in 0 until houseCount) {
            val angle = i * (2.0 * Math.PI / houseCount)
            for (step in 1..5) {
                val px = cx + (Math.cos(angle) * step).toInt()
                val pz = cz + (Math.sin(angle) * step).toInt()
                val py = surfaceHeight(px, pz)
                if (py > SEA_LEVEL && world.getBlock(px, py, pz) == BlockType.GRASS) {
                    world.setBlock(BlockType.DIRT, BlockPosition(px, py, pz), false)
                }
            }
        }
    }

    private fun buildHouse(x: Int, baseY: Int, z: Int, world: World) {
        for (dx in 0 until 4) {
            for (dz in 0 until 4) {
                for (dy in 0 until 3) {
                    if (dx == 0 || dx == 3 || dz == 0 || dz == 3) {
                        world.setBlock(BlockType.WOOD, BlockPosition(x + dx, baseY + dy, z + dz), false)
                    }
                }
            }
        }
        world.setBlock(BlockType.AIR, BlockPosition(x + 1, baseY, z), false)
        world.setBlock(BlockType.AIR, BlockPosition(x + 1, baseY + 1, z), false)
        // Clear the inside of the house: no leaves or trunks left in the room.
        for (dx in 0..3) for (dz in 0..3) for (dy in 0..3) {
            if (dx == 0 || dx == 3 || dz == 0 || dz == 3) continue
            world.setBlock(BlockType.AIR, BlockPosition(x + dx, baseY + dy, z + dz), false)
        }
        // A wooden floor inside the house.
        for (dx in 1..2) for (dz in 1..2) {
            world.setBlock(BlockType.PLANKS, BlockPosition(x + dx, baseY, z + dz), false)
        }

        // Windows on the other three walls.
        world.setBlock(BlockType.GLASS, BlockPosition(x + 1, baseY + 1, z + 3), false)
        world.setBlock(BlockType.GLASS, BlockPosition(x, baseY + 1, z + 1), false)
        world.setBlock(BlockType.GLASS, BlockPosition(x + 3, baseY + 1, z + 2), false)

        for (dx in -1..4) for (dz in -1..4) {
            world.setBlock(BlockType.BRICK, BlockPosition(x + dx, baseY + 3, z + dz), false)
        }
        for (dx in 0..3) for (dz in 0..3) {
            world.setBlock(BlockType.BRICK, BlockPosition(x + dx, baseY + 4, z + dz), false)
        }
        world.setBlock(BlockType.BRICK, BlockPosition(x + 1, baseY + 5, z + 1), false)
        world.setBlock(BlockType.BRICK, BlockPosition(x + 2, baseY + 5, z + 1), false)
        world.setBlock(BlockType.BRICK, BlockPosition(x + 1, baseY + 5, z + 2), false)
        world.setBlock(BlockType.BRICK, BlockPosition(x + 2, baseY + 5, z + 2), false)

        world.setBlock(BlockType.GLASS, BlockPosition(x + 2, baseY + 1, z + 1), false)
    }

    private fun buildWell(x: Int, baseY: Int, z: Int, world: World) {
        for (dx in -1..1) for (dz in -1..1) for (dy in -2..0) {
            val p = BlockPosition(x + dx, baseY + dy, z + dz)
            if (dx == 0 && dz == 0) {
                world.setBlock(BlockType.WATER, p, false)
            } else {
                world.setBlock(BlockType.STONE, p, false)
            }
        }
        for (dx in -1..1) for (dz in -1..1) {
            if (abs(dx) + abs(dz) == 2) {
                world.setBlock(BlockType.WOOD, BlockPosition(x + dx, baseY + 2, z + dz), false)
            }
        }
    }

    private fun generateDesertTemple(cx: Int, cz: Int, world: World) {
        val baseH = surfaceHeight(cx, cz)
        if (baseH < 1) return
        val size = 7
        for (layer in 0 until 4) {
            val half = (size - layer * 2) / 2
            for (dx in -half..half) for (dz in -half..half) {
                world.setBlock(BlockType.SANDSTONE,
                    BlockPosition(cx + dx, baseH + layer, cz + dz), false)
            }
        }
        // A doorway on the south side and the gold block in the middle.
        world.setBlock(BlockType.AIR, BlockPosition(cx, baseH, cz + 3), false)
        world.setBlock(BlockType.AIR, BlockPosition(cx, baseH + 1, cz + 3), false)
        world.setBlock(BlockType.AIR, BlockPosition(cx, baseH, cz), false)
        world.setBlock(BlockType.AIR, BlockPosition(cx, baseH + 1, cz), false)
        world.setBlock(BlockType.GOLD, BlockPosition(cx, baseH + 2, cz), false)
    }

    private fun generateMine(cx: Int, cz: Int, world: World) {
        val baseH = surfaceHeight(cx, cz)
        for (dx in -3..3) for (dy in 0..2) for (dz in -3..3) {
            val y = baseH - 5 - dy
            if (y < 1) continue
            if (dx == -3 || dx == 3 || dz == -3 || dz == 3) {
                if (dy == 0) {
                    world.setBlock(BlockType.WOOD, BlockPosition(cx + dx, y, cz + dz), false)
                }
            } else {
                world.setBlock(BlockType.AIR, BlockPosition(cx + dx, y, cz + dz), false)
            }
        }
        for (dx in -3..3 step 3) for (dz in -3..3 step 3) for (dy in 0..2) {
            world.setBlock(BlockType.WOOD, BlockPosition(cx + dx, baseH - 5 - dy, cz + dz), false)
        }
        for (dx in -2..2) for (dz in -2..2) {
            if (dx == 0 && dz == 0) continue
            val y = baseH - 6
            if (world.getBlock(BlockPosition(cx + dx, y, cz + dz)) == BlockType.STONE) {
                world.setBlock(BlockType.IRON, BlockPosition(cx + dx, y, cz + dz), false)
            }
        }
    }
}
