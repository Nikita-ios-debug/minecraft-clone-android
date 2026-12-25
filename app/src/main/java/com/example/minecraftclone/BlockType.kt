package com.example.minecraftclone

import android.graphics.Color

enum class BlockType(val id: Int, val displayName: String) {
    AIR(0, "Воздух"),
    GRASS(1, "Трава"),
    DIRT(2, "Земля"),
    STONE(3, "Камень"),
    WOOD(4, "Дерево"),
    LEAVES(5, "Листва"),
    SAND(6, "Песок"),
    WATER(7, "Вода"),
    GLASS(8, "Стекло"),
    BRICK(9, "Кирпич"),
    SNOW(10, "Снег"),
    COAL(11, "Уголь"),
    IRON(12, "Железо"),
    GOLD(13, "Золото"),
    DIAMOND(14, "Алмаз"),
    SANDSTONE(15, "Песчаник"),
    TALL_GRASS(16, "Трава высокая");

    val isSolid: Boolean
        get() = this != AIR && this != WATER && this != TALL_GRASS

    val isTransparent: Boolean
        get() = this == AIR || this == WATER || this == GLASS ||
                this == LEAVES || this == TALL_GRASS

    fun baseColor(): Int = when (this) {
        AIR -> Color.TRANSPARENT
        GRASS -> Color.rgb(76, 175, 80)
        DIRT -> Color.rgb(121, 85, 56)
        STONE -> Color.rgb(140, 140, 140)
        WOOD -> Color.rgb(109, 76, 45)
        LEAVES -> Color.rgb(56, 142, 60)
        SAND -> Color.rgb(238, 224, 170)
        WATER -> Color.argb(200, 64, 140, 235)
        GLASS -> Color.argb(90, 200, 235, 255)
        BRICK -> Color.rgb(178, 76, 62)
        SNOW -> Color.rgb(245, 250, 255)
        COAL -> Color.rgb(40, 40, 40)
        IRON -> Color.rgb(210, 175, 150)
        GOLD -> Color.rgb(250, 210, 70)
        DIAMOND -> Color.rgb(90, 230, 240)
        SANDSTONE -> Color.rgb(220, 205, 150)
        TALL_GRASS -> Color.rgb(90, 190, 70)
    }

    fun generateTextureBytes(): ByteArray {
        val size = 32
        val pixels = IntArray(size * size)
        val base = baseColor()
        val r0 = Color.red(base)
        val g0 = Color.green(base)
        val b0 = Color.blue(base)
        val a0 = Color.alpha(base)
        val rnd = java.util.Random(id.toLong() * 12345)

        for (i in 0 until size * size) {
            val n = (rnd.nextFloat() - 0.5f) * 0.22f
            val r = (r0 * (1f + n)).toInt().coerceIn(0, 255)
            val g = (g0 * (1f + n)).toInt().coerceIn(0, 255)
            val b = (b0 * (1f + n)).toInt().coerceIn(0, 255)
            pixels[i] = Color.argb(a0, r, g, b)
        }

        when (this) {
            GRASS -> {
                for (y in 0 until size) for (x in 0 until size) {
                    if (y > size * 0.7f) {
                        val c = Color.rgb(121, 85, 56)
                        val n = (rnd.nextFloat() - 0.5f) * 0.2f
                        pixels[y * size + x] = Color.argb(255,
                            (Color.red(c) * (1 + n)).toInt().coerceIn(0, 255),
                            (Color.green(c) * (1 + n)).toInt().coerceIn(0, 255),
                            (Color.blue(c) * (1 + n)).toInt().coerceIn(0, 255))
                    }
                }
            }
            BRICK -> {
                for (y in 0 until size) for (x in 0 until size) {
                    if (y % 8 == 0 || (x + (y / 8) * 8) % 16 == 0) {
                        pixels[y * size + x] = Color.rgb(90, 40, 30)
                    }
                }
            }
            WOOD -> {
                for (y in 0 until size) for (x in 0 until size) {
                    if (x % 6 == 2) {
                        pixels[y * size + x] = Color.rgb(60, 40, 20)
                    }
                }
            }
            COAL, IRON, GOLD, DIAMOND -> {
                val colors = when (this) {
                    COAL -> arrayOf(Color.rgb(30, 30, 30), Color.rgb(50, 50, 50))
                    IRON -> arrayOf(Color.rgb(180, 140, 120), Color.rgb(230, 210, 200))
                    GOLD -> arrayOf(Color.rgb(200, 160, 40), Color.rgb(255, 240, 150))
                    DIAMOND -> arrayOf(Color.rgb(60, 200, 210), Color.rgb(200, 255, 255))
                    else -> arrayOf(Color.WHITE, Color.WHITE)
                }
                for (i in 0 until 80) {
                    val x = rnd.nextInt(size)
                    val y = rnd.nextInt(size)
                    pixels[y * size + x] = colors[rnd.nextInt(colors.size)]
                }
            }
            LEAVES -> {
                for (i in 0 until 100) {
                    val x = rnd.nextInt(size)
                    val y = rnd.nextInt(size)
                    pixels[y * size + x] = Color.argb(255, 30, 90, 30)
                }
            }
            SANDSTONE -> {
                for (y in 0 until size) for (x in 0 until size) {
                    if (y % 4 == 0) {
                        pixels[y * size + x] = Color.rgb(190, 175, 130)
                    }
                }
            }
            TALL_GRASS -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val isBlade = (x % 4 == 1) && (y > 4)
                    pixels[y * size + x] = if (isBlade) {
                        Color.argb(255, 70, 170, 60)
                    } else {
                        Color.argb(0, 0, 0, 0)
                    }
                }
            }
            GLASS -> {
                for (y in 0 until size) for (x in 0 until size) {
                    if (x == 0 || y == 0 || x == size - 1 || y == size - 1) {
                        pixels[y * size + x] = Color.argb(255, 150, 220, 240)
                    } else if ((x == 2 && y == 2) || (x == size - 3 && y == size - 3)) {
                        pixels[y * size + x] = Color.argb(255, 255, 255, 255)
                    } else {
                        pixels[y * size + x] = Color.argb(60, 180, 230, 255)
                    }
                }
            }
            WATER -> {
                for (y in 0 until size) for (x in 0 until size) {
                    val wave = Math.sin(x * 0.5 + y * 0.3).toFloat() * 0.1f
                    pixels[y * size + x] = Color.argb(200,
                        (64 + 64 * wave).toInt().coerceIn(0, 255),
                        (140 + 64 * wave).toInt().coerceIn(0, 255),
                        (235 + 64 * wave).toInt().coerceIn(0, 255))
                }
            }
            else -> {}
        }

        val buf = ByteArray(size * size * 4)
        for (i in 0 until size * size) {
            val c = pixels[i]
            buf[i * 4] = Color.red(c).toByte()
            buf[i * 4 + 1] = Color.green(c).toByte()
            buf[i * 4 + 2] = Color.blue(c).toByte()
            buf[i * 4 + 3] = Color.alpha(c).toByte()
        }
        return buf
    }

    companion object {
        fun fromId(id: Int): BlockType = values().firstOrNull { it.id == id } ?: AIR
    }
}