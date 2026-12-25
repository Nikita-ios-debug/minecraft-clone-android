package com.example.minecraftclone

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

class HudView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 32f
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(100, 0, 0, 0)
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
        val w = 420f
        val h = 200f
        canvas.drawRoundRect(20f, 60f, 20f + w, 60f + h, 12f, 12f, bgPaint)

        val hour = (time * 24).toInt()
        val minute = ((time * 24 - hour) * 60).toInt()
        val emoji = if (hour in 6..19) "☀" else "☾"

        val lines = listOf(
            "XYZ: %.1f, %.1f, %.1f".format(playerX, playerY, playerZ),
            "%s %02d:%02d  %s".format(emoji, hour, minute, biomeName),
            "%s x%d".format(blockName, blockCount),
            "FPS: %d".format(fps)
        )
        var ty = 60f + 40f
        for (line in lines) {
            canvas.drawText(line, 40f, ty, paint)
            ty += 36f
        }
    }

    fun update(px: Float, py: Float, pz: Float, time: Float, biome: Biome, block: BlockType, fps: Int, blockCount: Int) {
        playerX = px
        playerY = py
        playerZ = pz
        this.time = time
        biomeName = biome.displayName
        blockName = block.displayName
        this.fps = fps
        this.blockCount = blockCount
        invalidate()
    }
}