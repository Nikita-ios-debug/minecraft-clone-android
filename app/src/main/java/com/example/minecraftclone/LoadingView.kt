package com.example.minecraftclone

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import kotlin.math.max
import kotlin.math.min

// Splash screen at the app start: blocky logo, progress bar and percent.
// Everything is drawn by code, no pictures.
class LoadingView(context: Context) : View(context) {

    // Shown percent, 1..100.
    var percent: Int = 1
        set(value) {
            val v = value.coerceIn(1, 100)
            if (v != field) {
                field = v
                invalidate()
            }
        }

    private val density = resources.displayMetrics.density
    private val scaled = resources.displayMetrics.scaledDensity

    private val shadowPaint = Paint().apply { color = Color.rgb(8, 8, 8) }
    private val facePaint = Paint().apply { color = Color.rgb(168, 168, 168) }
    private val topPaint = Paint().apply { color = Color.rgb(206, 206, 206) }
    private val lowPaint = Paint().apply { color = Color.rgb(120, 120, 120) }
    private val borderPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = max(2f, 2f * density)
        color = Color.rgb(235, 235, 235)
    }
    private val fillPaint = Paint().apply { color = Color.rgb(242, 242, 242) }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(242, 242, 242)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = 16f * scaled
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawColor(Color.rgb(26, 26, 26))

        drawTitle(canvas, w, h)
        drawBar(canvas, w, h)
    }

    // Block letters made of square pixels: BLOCKCRAFT.
    private fun drawTitle(canvas: Canvas, w: Float, h: Float) {
        val cols = TITLE.length * 6 - 1
        val pixel = min(w * 0.84f / cols, h * 0.24f / 7f)
        val left = (w - cols * pixel) / 2f
        val top = h * 0.30f - 7f * pixel / 2f
        val off = pixel * 0.55f

        // Shadow first, then the faces, so no shadow lies on a letter.
        for ((i, letter) in TITLE.withIndex()) {
            val rows = GLYPHS[letter] ?: continue
            val baseX = left + i * 6 * pixel
            for (row in 0 until 7) {
                val bits = rows[row]
                for (col in 0 until 5) {
                    if (bits and (1 shl (4 - col)) == 0) continue
                    val x = baseX + col * pixel + off
                    val y = top + row * pixel + off
                    canvas.drawRect(x, y, x + pixel, y + pixel, shadowPaint)
                }
            }
        }
        for ((i, letter) in TITLE.withIndex()) {
            val rows = GLYPHS[letter] ?: continue
            val baseX = left + i * 6 * pixel
            for (row in 0 until 7) {
                val bits = rows[row]
                val paint = when (row) {
                    0 -> topPaint
                    6 -> lowPaint
                    else -> facePaint
                }
                for (col in 0 until 5) {
                    if (bits and (1 shl (4 - col)) == 0) continue
                    val x = baseX + col * pixel
                    val y = top + row * pixel
                    canvas.drawRect(x, y, x + pixel, y + pixel, paint)
                }
            }
        }
    }

    // White frame, growing fill and the percent number under it.
    private fun drawBar(canvas: Canvas, w: Float, h: Float) {
        val barW = min(w * 0.62f, 560f * density)
        val barH = max(12f * density, h * 0.032f)
        val x0 = (w - barW) / 2f
        val y0 = h * 0.62f
        val pad = max(3f * density, barH * 0.22f)
        val innerW = barW - pad * 2f
        val innerH = barH - pad * 2f

        val fillW = max(pad, innerW * percent / 100f)
        canvas.drawRect(x0 + pad, y0 + pad, x0 + pad + fillW, y0 + pad + innerH, fillPaint)
        canvas.drawRect(x0, y0, x0 + barW, y0 + barH, borderPaint)

        val text = "$percent%"
        val metrics = textPaint.fontMetrics
        val baseline = y0 + barH + max(10f * density, barH * 0.9f) - metrics.ascent
        canvas.drawText(text, w / 2f, baseline, textPaint)
    }

    companion object {
        private const val TITLE = "BLOCKCRAFT"

        // 5x7 pixel letters, one row of bits per line.
        private val GLYPHS: Map<Char, IntArray> = mapOf(
            'B' to intArrayOf(0b11110, 0b10001, 0b10001, 0b11110, 0b10001, 0b10001, 0b11110),
            'L' to intArrayOf(0b10000, 0b10000, 0b10000, 0b10000, 0b10000, 0b10000, 0b11111),
            'O' to intArrayOf(0b01110, 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01110),
            'C' to intArrayOf(0b01110, 0b10001, 0b10000, 0b10000, 0b10000, 0b10001, 0b01110),
            'K' to intArrayOf(0b10001, 0b10010, 0b10100, 0b11000, 0b10100, 0b10010, 0b10001),
            'R' to intArrayOf(0b11110, 0b10001, 0b10001, 0b11110, 0b10100, 0b10010, 0b10001),
            'A' to intArrayOf(0b01110, 0b10001, 0b10001, 0b11111, 0b10001, 0b10001, 0b10001),
            'F' to intArrayOf(0b11111, 0b10000, 0b10000, 0b11110, 0b10000, 0b10000, 0b10000),
            'T' to intArrayOf(0b11111, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100)
        )
    }
}
