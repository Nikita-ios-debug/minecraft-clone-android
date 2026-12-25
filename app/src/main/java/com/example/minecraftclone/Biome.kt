package com.example.minecraftclone

enum class Biome(val displayName: String, val baseHeight: Int, val treeDensity: Double) {
    PLAINS("Равнины", 4, 0.005),
    FOREST("Лес", 5, 0.030),
    DESERT("Пустыня", 4, 0.0),
    MOUNTAINS("Горы", 12, 0.002),
    TUNDRA("Тундра", 3, 0.001),
    OCEAN("Океан", -2, 0.0);

    fun surfaceBlock(): BlockType = when (this) {
        PLAINS, FOREST -> BlockType.GRASS
        DESERT -> BlockType.SAND
        MOUNTAINS -> BlockType.STONE
        TUNDRA -> BlockType.DIRT
        OCEAN -> BlockType.SAND
    }

    fun subSurfaceBlock(): BlockType = when (this) {
        PLAINS, FOREST -> BlockType.DIRT
        DESERT -> BlockType.SAND
        MOUNTAINS -> BlockType.STONE
        TUNDRA -> BlockType.DIRT
        OCEAN -> BlockType.SAND
    }
}

class BiomeMapper(seed: Int) {
    private val tempNoise = PerlinNoise(seed + 1)
    private val humNoise = PerlinNoise(seed + 2)
    private val heightNoise = PerlinNoise(seed + 3)

    fun biomeAt(x: Int, z: Int): Biome {
        val s = 0.008
        val t = tempNoise.fbm(x * s, z * s, 3)
        val h = humNoise.fbm(x * s, z * s, 3)
        val hf = heightNoise.fbm(x * s * 1.5, z * s * 1.5, 3)

        return when {
            hf > 0.45 -> Biome.MOUNTAINS
            hf < -0.35 -> Biome.OCEAN
            t < -0.3 -> Biome.TUNDRA
            t > 0.35 && h < -0.1 -> Biome.DESERT
            h > 0.15 -> Biome.FOREST
            else -> Biome.PLAINS
        }
    }
}