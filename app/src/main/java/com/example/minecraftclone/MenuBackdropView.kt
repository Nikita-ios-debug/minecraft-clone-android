package com.example.minecraftclone

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

// A voxel landscape drawn in code behind the main menu.
// No image files: the sky, the sun, the stars, the clouds and the blocks are all shapes.
class MenuBackdropView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val block = Paint()
    private val sky = Paint()
    private val skyShader = Paint()
    private val glow = Paint()
    private val vignette = Paint()

    // x, y, radius, phase
    private val stars = ArrayList<FloatArray>()
    // x, y, width, speed
    private val clouds = ArrayList<FloatArray>()

    private var sunX = 0f
    private var sunY = 0f
    private var groundTop = 0f
    private val startedAt = SystemClock.uptimeMillis()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val width = w.toFloat()
        val height = h.toFloat()
        // The sun sits above the button card in landscape, clear of the logo in portrait.
        val wide = width > height
        sunX = width * (if (wide) 0.62f else 0.78f)
        sunY = height * (if (wide) 0.16f else 0.20f)

        skyShader.shader = LinearGradient(
            0f, 0f, 0f, height,
            intArrayOf(
                0xFF050B18.toInt(),
                0xFF0C2743.toInt(),
                0xFF1A4C63.toInt(),
                0xFF2E6E54.toInt(),
                0xFF16321F.toInt()
            ),
            floatArrayOf(0f, 0.34f, 0.58f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        glow.shader = RadialGradient(
            sunX, sunY, max(width, height) * 0.42f,
            intArrayOf(0x66FFD9A0, 0x22FFD9A0, 0x00FFD9A0),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        vignette.shader = RadialGradient(
            width * 0.5f, height * 0.52f, max(width, height) * 0.78f,
            intArrayOf(0x00000000, 0x00000000, 0x66000000),
            floatArrayOf(0f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )

        stars.clear()
        val random = Random(7)
        repeat(70) {
            stars.add(
                floatArrayOf(
                    random.nextFloat() * width,
                    random.nextFloat() * height * 0.46f,
                    1f + random.nextFloat() * 2.2f,
                    random.nextFloat() * 6.28f
                )
            )
        }

        clouds.clear()
        val cloudRandom = Random(21)
        repeat(5) {
            clouds.add(
                floatArrayOf(
                    cloudRandom.nextFloat() * (width + height * 0.6f),
                    height * (0.10f + cloudRandom.nextFloat() * 0.26f),
                    height * (0.20f + cloudRandom.nextFloat() * 0.16f),
                    height * (0.008f + cloudRandom.nextFloat() * 0.010f)
                )
            )
        }

        groundTop = height * 0.62f
    }

    // Height of the voxel ground at a part of the width.
    private fun groundAt(t: Float): Float =
        groundTop + height * (0.045f * sin(t * 5.9f + 0.4f) + 0.018f * sin(t * 13.1f + 1.7f))

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val time = (SystemClock.uptimeMillis() - startedAt) / 1000f

        canvas.drawRect(0f, 0f, w, h, skyShader)

        // Warm sun light near the horizon.
        canvas.drawRect(0f, 0f, w, h, glow)
        fill.color = 0xFFFFE3B0.toInt()
        canvas.drawCircle(sunX, sunY, h * 0.045f, fill)
        fill.color = 0x88FFF4D0.toInt()
        canvas.drawCircle(sunX, sunY, h * 0.072f, fill)

        // Stars twinkle a little.
        for (star in stars) {
            val twinkle = 0.55f + 0.45f * sin(time * 1.6f + star[3])
            fill.color = Color.argb((170 * twinkle).toInt(), 255, 255, 245)
            canvas.drawCircle(star[0], star[1], star[2], fill)
        }

        // Blocky clouds drift slowly.
        for (cloud in clouds) {
            val span = w + cloud[2] * 2f
            drawCloud(canvas, (cloud[0] + time * cloud[3] * 12f) % span - cloud[2],
                cloud[1], cloud[2])
        }

        drawHills(canvas, w, h)
        drawGround(canvas, w, h)
        drawTrees(canvas, w, h)

        canvas.drawRect(0f, 0f, w, h, vignette)

        if (isShown) postInvalidateDelayed(50)
    }

    private fun drawCloud(canvas: Canvas, x: Float, y: Float, size: Float) {
        val unit = size / 4f
        block.color = 0x66FFFFFF
        canvas.drawRect(x, y + unit, x + size, y + unit * 1.8f, block)
        block.color = 0x99FFFFFF.toInt()
        canvas.drawRect(x + unit, y, x + unit * 3f, y + unit, block)
        canvas.drawRect(x + unit * 0.5f, y + unit * 0.5f, x + unit * 1.5f, y + unit * 1.5f, block)
        canvas.drawRect(x + unit * 2.5f, y + unit * 0.5f, x + unit * 3.5f, y + unit * 1.5f, block)
    }

    // Three layers of blocky hills, each one darker and closer than the last.
    private fun drawHills(canvas: Canvas, w: Float, h: Float) {
        val layers = intArrayOf(0x993B6A5A.toInt(), 0xCC244A44.toInt(), 0xE6142E2A.toInt())
        for (layer in layers.indices) {
            val top = h * (0.44f + layer * 0.06f)
            val amp = h * (0.10f - layer * 0.02f)
            val step = w / 34f
            block.color = layers[layer]
            var x = 0f
            while (x < w) {
                val t = (x / w) * 6.28f
                val wave = sin(t * (1.3f + layer * 0.4f) + layer) * 0.6f +
                    sin(t * 3.1f + layer * 1.7f) * 0.4f
                val y = top - amp * (wave + 1f) * 0.5f
                canvas.drawRect(x, y, x + step + 1f, h, block)
                x += step
            }
        }
    }

    // Grass blocks in the foreground, from the hill line down to the bottom edge.
    private fun drawGround(canvas: Canvas, w: Float, h: Float) {
        val step = w / 26f
        val cell = max(step, h / 12f)
        var x = 0f
        var index = 0
        while (x < w) {
            val top = groundAt((x + step * 0.5f) / w)
            var y = top
            var row = 0
            while (y < h) {
                val shade = 0.94f + 0.06f * (((index * 37 + row * 11) % 7) / 6f)
                block.color = darken(
                    when (row) {
                        0 -> 0xFF4E9C46.toInt()
                        1 -> 0xFF3C7A38.toInt()
                        2 -> 0xFF6B4A2F.toInt()
                        else -> 0xFF573A24.toInt()
                    }, shade
                )
                canvas.drawRect(x, y, x + cell + 1f, y + cell + 1f, block)
                // A lighter edge gives each block a top face.
                block.color = Color.argb(if (row < 2) 40 else 22, 255, 255, 255)
                canvas.drawRect(x, y, x + cell + 1f, y + cell * 0.16f, block)
                y += cell
                row++
            }
            x += step
            index++
        }
    }

    // Two simple voxel trees near the sides, so the middle stays free for the buttons.
    private fun drawTrees(canvas: Canvas, w: Float, h: Float) {
        for (p in floatArrayOf(0.09f, 0.92f)) {
            val bx = w * p
            val baseY = groundAt(p)
            val unit = h * 0.05f
            block.color = 0xFF4A3220.toInt()
            canvas.drawRect(bx - unit * 0.3f, baseY - unit * 2f, bx + unit * 0.3f, baseY, block)
            block.color = 0xFF2B5F34.toInt()
            canvas.drawRect(bx - unit * 1.2f, baseY - unit * 3.2f, bx + unit * 1.2f, baseY - unit * 1.9f, block)
            block.color = 0xFF3E8C4A.toInt()
            canvas.drawRect(bx - unit * 0.9f, baseY - unit * 3.9f, bx + unit * 0.9f, baseY - unit * 3.1f, block)
            canvas.drawRect(bx - unit * 0.45f, baseY - unit * 4.4f, bx + unit * 0.45f, baseY - unit * 3.8f, block)
        }
    }
}
