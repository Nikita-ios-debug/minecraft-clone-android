package com.example.minecraftclone

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

// Small pixel picture for the empty worlds page: sky, sun, hills, grass
// and the player character standing on the ground. Drawn in code only.
class EmptyWorldsView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val sky = Paint(Paint.ANTI_ALIAS_FLAG)
    private val block = Paint()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val ground = h * 0.72f

        // Sky and warm horizon.
        sky.shader = LinearGradient(
            0f, 0f, 0f, ground,
            intArrayOf(0xFF6FA8DE.toInt(), 0xFFF0C98E.toInt()),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, ground, sky)
        sky.shader = null

        // Square sun.
        rect(canvas, w * 0.54f, h * 0.16f, w * 0.10f, w * 0.10f, 0xFFFFF6CC.toInt())
        rect(canvas, w * 0.525f, h * 0.145f, w * 0.13f, w * 0.13f, 0x55FFF6CC)

        // Blocky clouds.
        cloud(canvas, w * 0.10f, h * 0.16f, w * 0.20f)
        cloud(canvas, w * 0.68f, h * 0.30f, w * 0.16f)

        // Distant hills.
        rect(canvas, 0f, h * 0.54f, w * 0.24f, ground - h * 0.54f, 0xFF5C8F72.toInt())
        rect(canvas, w * 0.80f, ground - h * 0.24f, w * 0.20f, h * 0.24f, 0xFF5C8F72.toInt())
        rect(canvas, w * 0.74f, ground - h * 0.14f, w * 0.26f, h * 0.14f, 0xFF4A7C5E.toInt())

        // Grass, dirt and a few lighter blocks in the dirt.
        rect(canvas, 0f, ground, w, h * 0.09f, 0xFF5DA24C.toInt())
        rect(canvas, 0f, ground + h * 0.09f, w, h - ground - h * 0.09f, 0xFF6B4A2F.toInt())
        val cell = h * 0.07f
        var x = 0f
        var index = 0
        while (x < w) {
            val y = ground + h * 0.09f + ((index % 2) * cell)
            if (y + cell * 0.5f < h) {
                rect(canvas, x + cell * 0.2f, y + cell * 0.2f, cell * 0.5f, cell * 0.5f,
                    0xFF573A24.toInt())
            }
            x += cell
            index++
        }

        // The player character from the chosen skin.
        val skin = Skins.byId(Settings.skin(context))
        val unit = h * 0.016f
        val ox = w * 0.44f
        val oy = ground - unit * 32f
        // Legs and shoes.
        rect(canvas, ox + 4 * unit, oy + 20 * unit, 4 * unit, 12 * unit, skin.pants)
        rect(canvas, ox + 8 * unit, oy + 20 * unit, 4 * unit, 12 * unit, skin.pants)
        rect(canvas, ox + 4 * unit, oy + 30 * unit, 4 * unit, 2 * unit, skin.shoes)
        rect(canvas, ox + 8 * unit, oy + 30 * unit, 4 * unit, 2 * unit, skin.shoes)
        // Arms.
        rect(canvas, ox, oy + 8 * unit, 4 * unit, 10 * unit, skin.shirt)
        rect(canvas, ox + 12 * unit, oy + 8 * unit, 4 * unit, 10 * unit, skin.shirt)
        rect(canvas, ox, oy + 18 * unit, 4 * unit, 2 * unit, skin.skinColor)
        rect(canvas, ox + 12 * unit, oy + 18 * unit, 4 * unit, 2 * unit, skin.skinColor)
        // Body.
        rect(canvas, ox + 4 * unit, oy + 8 * unit, 8 * unit, 12 * unit, skin.shirt)
        // Head, hair and face.
        rect(canvas, ox + 4 * unit, oy, 8 * unit, 8 * unit, skin.skinColor)
        rect(canvas, ox + 4 * unit, oy, 8 * unit, 2 * unit, skin.hair)
        rect(canvas, ox + 4 * unit, oy + 2 * unit, 1 * unit, 4 * unit, skin.hair)
        rect(canvas, ox + 11 * unit, oy + 2 * unit, 1 * unit, 4 * unit, skin.hair)
        rect(canvas, ox + 5 * unit, oy + 4 * unit, 1 * unit, 1 * unit, skin.eye)
        rect(canvas, ox + 10 * unit, oy + 4 * unit, 1 * unit, 1 * unit, skin.eye)
        rect(canvas, ox + 7 * unit, oy + 6 * unit, 2 * unit, 1 * unit, darken(skin.skinColor, 0.7f))

        // A small white block friend next to the player.
        val cx = ox + 22 * unit
        val cy = ground - 6 * unit
        rect(canvas, cx, cy, 6 * unit, 6 * unit, 0xFFF2F2F2.toInt())
        rect(canvas, cx + 1 * unit, cy + 2 * unit, 1 * unit, 1 * unit, 0xFF222222.toInt())
        rect(canvas, cx + 4 * unit, cy + 2 * unit, 1 * unit, 1 * unit, 0xFF222222.toInt())
        rect(canvas, cx + 2 * unit, cy - 1 * unit, 1 * unit, 1 * unit, 0xFFD94A3A.toInt())
        rect(canvas, cx + 3 * unit, cy - 1 * unit, 1 * unit, 1 * unit, 0xFFD94A3A.toInt())
    }

    private fun cloud(canvas: Canvas, x: Float, y: Float, width: Float) {
        val u = width / 4f
        block.color = 0xE6FFFFFF.toInt()
        rect(canvas, x, y + u, width, u * 0.8f, block.color)
        rect(canvas, x + u, y, u * 2f, u, block.color)
        rect(canvas, x + u * 0.5f, y + u * 0.5f, u, u, block.color)
        rect(canvas, x + u * 2.5f, y + u * 0.5f, u, u, block.color)
    }

    private fun rect(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int) {
        block.color = color
        canvas.drawRect(x, y, x + w, y + h, block)
    }
}
