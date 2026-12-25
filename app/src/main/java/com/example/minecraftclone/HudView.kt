package com.example.minecraftclone

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

class HudView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 32f
        typeface = android.graphics.Typeface.MONOSPACE
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(140, 15, 25, 40)
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(120, 100, 180, 255)
        style = Paint.Style.STROKE
        strokeWidth = 3f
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
        val left = 24f
        val top = 60f
        val right = 500f
        val bottom = 320f
        val rect = RectF(left, top, right, bottom)
        canvas.drawRoundRect(rect, 20f, 20f, bgPaint)
        canvas.drawRoundRect(rect, 20f, 20f, borderPaint)

        val hour = (time * 24).toInt()
        val minute = ((time * 24 - hour) * 60).toInt()
        val emoji = if (hour in 6..19) "☀" else "☾"

        val lines = listOf(
            "XYZ: %.1f, %.1f, %.1f".format(playerX, playerY, playerZ),
            "%s %02d:%02d  %s".format(emoji, hour, minute, biomeName),
            "%s x%d".format(blockName, blockCount),
            "FPS: %d".format(fps)
        )
        var ty = top + 44f
        for (line in lines) {
            canvas.drawText(line, left + 24f, ty, paint)
            ty += 42f
        }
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