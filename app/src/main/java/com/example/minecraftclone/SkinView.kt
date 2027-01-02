package com.example.minecraftclone

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

// Draws the chosen player skin as a small pixel character.
// The grid is 16 wide and 32 tall, like a classic block character.
class SkinView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    var skin: Skin = Skins.all[0]
        set(value) {
            field = value
            invalidate()
        }

    private val paint = Paint()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val unit = minOf(w / 16f, h / 32f)
        val ox = (w - unit * 16f) * 0.5f
        val oy = (h - unit * 32f) * 0.5f
        val s = skin

        // Legs, pants and shoes.
        rect(canvas, ox, oy, unit, 4, 20, 8, 32, s.pants)
        rect(canvas, ox, oy, unit, 8, 20, 12, 32, s.pants)
        rect(canvas, ox, oy, unit, 4, 30, 8, 32, s.shoes)
        rect(canvas, ox, oy, unit, 8, 30, 12, 32, s.shoes)
        // Belt.
        rect(canvas, ox, oy, unit, 4, 19, 12, 20, darken(s.pants, 0.7f))

        // Arms with sleeves and bare hands.
        rect(canvas, ox, oy, unit, 0, 8, 4, 18, s.shirt)
        rect(canvas, ox, oy, unit, 12, 8, 16, 18, s.shirt)
        rect(canvas, ox, oy, unit, 0, 18, 4, 20, s.skinColor)
        rect(canvas, ox, oy, unit, 12, 18, 16, 20, s.skinColor)

        // Body.
        rect(canvas, ox, oy, unit, 4, 8, 12, 20, s.shirt)
        // Collar.
        rect(canvas, ox, oy, unit, 6, 8, 10, 9, darken(s.shirt, 0.75f))

        // Head, hair and face.
        rect(canvas, ox, oy, unit, 4, 0, 12, 8, s.skinColor)
        rect(canvas, ox, oy, unit, 4, 0, 12, 2, s.hair)
        rect(canvas, ox, oy, unit, 4, 2, 5, 6, s.hair)
        rect(canvas, ox, oy, unit, 11, 2, 12, 6, s.hair)
        rect(canvas, ox, oy, unit, 5, 4, 6, 5, s.eye)
        rect(canvas, ox, oy, unit, 10, 4, 11, 5, s.eye)
        rect(canvas, ox, oy, unit, 7, 6, 9, 7, darken(s.skinColor, 0.7f))
    }

    private fun rect(
        canvas: Canvas, ox: Float, oy: Float, unit: Float,
        x1: Int, y1: Int, x2: Int, y2: Int, color: Int
    ) {
        paint.color = color
        canvas.drawRect(
            ox + x1 * unit, oy + y1 * unit,
            ox + x2 * unit, oy + y2 * unit,
            paint
        )
    }
}
