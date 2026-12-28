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

    private val bitmaps = HashMap<String, Bitmap>()
    private val bytes = HashMap<String, ByteArray>()

    fun bitmap(context: Context, name: String): Bitmap? {
        bitmaps[name]?.let { return it }
        val bmp = load(context, name) ?: return null
        bitmaps[name] = bmp
        return bmp
    }

    // RGBA bytes, top row first, ready for glTexImage2D.
    fun rgba(context: Context, name: String): ByteArray? {
        bytes[name]?.let { return it }
        val bmp = bitmap(context, name) ?: return null
        val pixels = IntArray(SIZE * SIZE)
        bmp.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        bleed(pixels)
        val out = ByteArray(SIZE * SIZE * 4)
        for (i in pixels.indices) {
            val p = pixels[i]
            out[i * 4] = (p shr 16 and 0xFF).toByte()
            out[i * 4 + 1] = (p shr 8 and 0xFF).toByte()
            out[i * 4 + 2] = (p and 0xFF).toByte()
            out[i * 4 + 3] = (p ushr 24 and 0xFF).toByte()
        }
        bytes[name] = out
        return out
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
