package com.example.minecraftclone

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory

// Pictures of the blocks: own PNG files in assets/textures, 16 x 16 pixels like Minecraft.
object TexturePack {
    const val SIZE = 16

    // Face numbers follow ChunkRenderer: 0 +X, 1 -X, 2 top, 3 bottom, 4 +Z, 5 -Z.
    fun name(type: BlockType, face: Int): String {
        val top = face == 2
        val bottom = face == 3
        return when (type) {
            BlockType.GRASS -> when {
                top -> "grass_top"
                bottom -> "dirt"
                else -> "grass_side"
            }
            BlockType.WOOD -> if (top || bottom) "wood_top" else "wood_side"
            BlockType.SANDSTONE -> if (top || bottom) "sandstone_top" else "sandstone_side"
            BlockType.COAL -> "coal_ore"
            BlockType.IRON -> "iron_ore"
            BlockType.GOLD -> "gold_ore"
            BlockType.DIAMOND -> "diamond_ore"
            BlockType.PLANKS -> "planks"
            BlockType.LEAVES -> "leaves"
            BlockType.DIRT -> "dirt"
            BlockType.STONE, BlockType.AIR -> "stone"
            BlockType.SAND -> "sand"
            BlockType.WATER -> "water"
            BlockType.GLASS -> "glass"
            BlockType.BRICK -> "brick"
            BlockType.SNOW -> "snow"
            BlockType.BEDROCK -> "bedrock"
            BlockType.TALL_GRASS -> "tall_grass"
            BlockType.COBBLESTONE -> "cobblestone"
            BlockType.FLOWER -> "flower"
            BlockType.CACTUS -> "cactus"
            BlockType.GRAVEL -> "gravel"
            BlockType.CLAY -> "clay"
            BlockType.ICE -> "ice"
            BlockType.OBSIDIAN -> "obsidian"
            BlockType.MOSS_STONE -> "moss_stone"
            BlockType.STONE_BRICK -> "stone_brick"
            BlockType.CARVED_STONE -> "carved_stone"
            BlockType.WOOL_WHITE -> "wool_white"
            BlockType.WOOL_RED -> "wool_red"
            BlockType.WOOL_BLUE -> "wool_blue"
            BlockType.WOOL_YELLOW -> "wool_yellow"
            BlockType.WOOL_BLACK -> "wool_black"
            BlockType.HAY -> "hay"
            BlockType.BOOKSHELF -> "bookshelf"
            BlockType.SNOW_BLOCK -> "snow_block"
            BlockType.DIRT_PATH -> "dirt_path"
            BlockType.MOSSY_COBBLE -> "mossy_cobble"
            BlockType.BASALT -> "basalt"
            BlockType.ANVIL -> "anvil"
            BlockType.TORCH -> "torch"
            BlockType.FURNACE -> "furnace"
        }
    }

    // The name of a type and face never changes: remember it once.
    private val nameCache = HashMap<Int, String>()

    fun cachedName(type: BlockType, face: Int): String =
        nameCache.getOrPut(type.id * 8 + face) { name(type, face) }

    // The inventory shows the side face: it says what the block is.
    fun icon(type: BlockType): String = name(type, 0)

    // Picture size of the block texture for a quality level.
    // Low and medium keep the 16 x 16 pixel art. High gives 512 x 512, ultra 1024 x 1024.
    fun sizeFor(quality: Int): Int = when {
        quality >= 3 -> 1024
        quality == 2 -> 512
        else -> SIZE
    }

    private val bitmaps = HashMap<String, Bitmap>()
    private val bytes = HashMap<String, ByteArray>()

    fun bitmap(context: Context, name: String): Bitmap? {
        bitmaps[name]?.let { return it }
        val bmp = load(context, name) ?: return null
        bitmaps[name] = bmp
        return bmp
    }

    // RGBA bytes, top row first, ready for glTexImage2D. Size is 16, 512 or 1024.
    fun rgba(context: Context, name: String, size: Int = SIZE): ByteArray? {
        val key = "$name@$size"
        synchronized(bytes) { bytes[key]?.let { return it } }
        val bmp = bitmap(context, name) ?: return null
        val pixels = IntArray(SIZE * SIZE)
        bmp.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        bleed(pixels)
        val out = if (size == SIZE) {
            ByteArray(SIZE * SIZE * 4).also { arr ->
                for (i in pixels.indices) {
                    val p = pixels[i]
                    arr[i * 4] = (p shr 16 and 0xFF).toByte()
                    arr[i * 4 + 1] = (p shr 8 and 0xFF).toByte()
                    arr[i * 4 + 2] = (p and 0xFF).toByte()
                    arr[i * 4 + 3] = (p ushr 24 and 0xFF).toByte()
                }
            }
        } else {
            detail(pixels, size, name.hashCode())
        }
        synchronized(bytes) { bytes[key] = out }
        return out
    }

    // A 16 x 16 RGBA picture (the fallback from BlockType) scaled to the wanted size.
    fun upscale(src: ByteArray, size: Int): ByteArray {
        if (size == SIZE || src.size != SIZE * SIZE * 4) return src
        val pixels = IntArray(SIZE * SIZE)
        for (i in pixels.indices) {
            val r = src[i * 4].toInt() and 0xFF
            val g = src[i * 4 + 1].toInt() and 0xFF
            val b = src[i * 4 + 2].toInt() and 0xFF
            val a = src[i * 4 + 3].toInt() and 0xFF
            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        return detail(pixels, size, 12345)
    }

    // Fine picture for high and ultra: every pixel of the 16 x 16 art grows into a
    // block of small pixels. The colour stays, and a soft grain adds fine detail
    // that the 16 x 16 picture cannot show. Empty pixels stay empty.
    private fun detail(pixels: IntArray, size: Int, seed: Int): ByteArray {
        val out = ByteArray(size * size * 4)
        val shift = when {
            size >= 1024 -> 6
            size >= 512 -> 5
            else -> 0
        }
        for (y in 0 until size) {
            val sy = (y shr shift).coerceAtMost(SIZE - 1)
            for (x in 0 until size) {
                val p = pixels[sy * SIZE + (x shr shift).coerceAtMost(SIZE - 1)]
                val a = p ushr 24 and 0xFF
                if (a == 0) continue
                val o = (y * size + x) * 4
                // Two grain sizes: one per fine pixel, one per 4 x 4 group.
                val fine = grain(x, y, seed)
                val coarse = grain(x shr 2, y shr 2, seed * 31 + 7)
                val n = 1f + fine * 0.11f + coarse * 0.06f
                out[o] = ((p shr 16 and 0xFF) * n).toInt().coerceIn(0, 255).toByte()
                out[o + 1] = ((p shr 8 and 0xFF) * n).toInt().coerceIn(0, 255).toByte()
                out[o + 2] = ((p and 0xFF) * n).toInt().coerceIn(0, 255).toByte()
                out[o + 3] = a.toByte()
            }
        }
        // Keep the shift in use: the picture size must match the block size.
        if (shift == 0) return out
        return out
    }

    // Stable value in -1 .. 1 for one pixel position.
    private fun grain(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 97531
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return ((h and 0xFF) - 127.5f) / 127.5f
    }

    // Empty pixels (holes in leaves) have black colour after the PNG decode.
    // Mipmap averaging mixes that black into the edge and draws a dark rim far away.
    // Copy the colour of the visible neighbours into the empty pixels first.
    // The alpha stays zero, so the holes are still holes up close.
    private fun bleed(pixels: IntArray) {
        val neighbors = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        repeat(2) {
            val src = pixels.copyOf()
            for (y in 0 until SIZE) {
                for (x in 0 until SIZE) {
                    if ((src[y * SIZE + x] ushr 24) != 0) continue
                    var r = 0
                    var g = 0
                    var b = 0
                    var n = 0
                    for ((dx, dy) in neighbors) {
                        val q = src[((y + dy + SIZE) % SIZE) * SIZE + (x + dx + SIZE) % SIZE]
                        if ((q ushr 24) != 0) {
                            r += q shr 16 and 0xFF
                            g += q shr 8 and 0xFF
                            b += q and 0xFF
                            n++
                        }
                    }
                    if (n > 0) pixels[y * SIZE + x] = (r / n shl 16) or (g / n shl 8) or (b / n)
                }
            }
        }
    }

    private fun load(context: Context, name: String): Bitmap? = try {
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        context.assets.open("textures/$name.png").use { stream ->
            val src = BitmapFactory.decodeStream(stream, null, options)
            when {
                src == null -> null
                src.width == SIZE && src.height == SIZE -> src
                else -> Bitmap.createScaledBitmap(src, SIZE, SIZE, false)
            }
        }
    } catch (_: Exception) {
        null
    }
}
