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
        }
    }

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
