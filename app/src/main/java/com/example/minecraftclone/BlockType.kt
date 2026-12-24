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
    BRICK(9, "Кирпич");

    val isSolid: Boolean
        get() = this != AIR && this != WATER

    val isTransparent: Boolean
        get() = this == AIR || this == WATER || this == GLASS || this == LEAVES

    fun baseColor(): Int = when (this) {
        AIR -> Color.TRANSPARENT
        GRASS -> Color.rgb(64, 166, 51)
        DIRT -> Color.rgb(115, 77, 38)
        STONE -> Color.rgb(128, 128, 128)
        WOOD -> Color.rgb(102, 64, 26)
        LEAVES -> Color.rgb(38, 140, 38)
        SAND -> Color.rgb(230, 217, 153)
        WATER -> Color.argb(179, 51, 102, 230)
        GLASS -> Color.argb(77, 204, 242, 255)
        BRICK -> Color.rgb(166, 64, 51)
    }

    fun generateTextureBytes(): ByteArray {
        val size = 16
        val pixels = IntArray(size * size)
        val base = baseColor() 
        val r0 = Color.red(base)
        val g0 = Color.green(base)
        val b0 = Color.blue(base)
        val a0 = Color.alpha(base)
        val rnd = java.util.Random(id.toLong() * 12345)
        for (i in 0 until size * size) {
            val n = (rnd.nextFloat() - 0.5f) * 0.16f
            val r = (r0 * (1f + n)).toInt().coerceIn(0, 255)
            val g = (g0 * (1f + n)).toInt().coerceIn(0, 255)
            val b = (b0 * (1f + n)).toInt().coerceIn(0, 255)
            pixels[i] = Color.argb(a0, r, g, b)
        }
        if (this == BRICK) {
            for (y in 0 until size) for (x in 0 until size) {
                if (y % 4 == 0 || (x + (y / 4) * 4) % 8 == 0)
                    pixels[y * size + x] = Color.argb(255, 77, 77, 77)
            }
        } else if (this == WOOD) {
            for (y in 0 until size) for (x in 0 until size) {
                if (x % 4 == 2)
                    pixels[y * size + x] = Color.argb(255, 77, 46, 13)
            }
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
