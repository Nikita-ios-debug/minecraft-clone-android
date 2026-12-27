package com.example.minecraftclone

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

class HudView(context: Context) : View(context) {
    // Sizes in dp, so the panel looks the same on every screen density.
    private val density = resources.displayMetrics.density
    private val textSizePx = 16f * density

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = textSizePx
        typeface = android.graphics.Typeface.MONOSPACE
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(140, 15, 25, 40)
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(120, 100, 180, 255)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }

    private var playerX = 0f
    private var playerY = 0f
    private var playerZ = 0f
    private var time = 0.25f
    private var biomeName = "Равнины"
    private var blockName = "Трава"
    private var fps = 60
    private var blockCount = 0

    override fun onDraw(canvas: Canvas) {
        val left = 12f * density
        val top = 30f * density
        val lineHeight = 21f * density
        // The panel is as wide as the widest line needs.
        var widest = 0f
        val lines = buildLines()
        for (line in lines) widest = maxOf(widest, paint.measureText(line))
        val right = left + widest + 24f * density
        val bottom = top + lines.size * lineHeight + 12f * density

        val radius = 10f * density
        val rect = RectF(left, top, right, bottom)
        canvas.drawRoundRect(rect, radius, radius, bgPaint)
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        var ty = top + 22f * density
        for (line in lines) {
            canvas.drawText(line, left + 12f * density, ty, paint)
            ty += lineHeight
        }
    }

    private fun buildLines(): List<String> {
        val hour = (time * 24).toInt()
        val minute = ((time * 24 - hour) * 60).toInt()
        val emoji = if (hour in 6..19) "☀" else "☾"
        return listOf(
            "XYZ: %.1f, %.1f, %.1f".format(playerX, playerY, playerZ),
            "%s %02d:%02d  %s".format(emoji, hour, minute, biomeName),
            "%s x%d".format(blockName, blockCount),
            "FPS: %d".format(fps)
        )
    }

    fun update(px: Float, py: Float, pz: Float, time: Float, biome: Biome,
               block: BlockType, fps: Int, blockCount: Int) {
        playerX = px; playerY = py; playerZ = pz
        this.time = time
        biomeName = biome.displayName
        blockName = block.displayName
        this.fps = fps
        this.blockCount = blockCount
        invalidate()
    }
}
