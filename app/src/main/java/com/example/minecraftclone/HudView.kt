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

    override fun onDraw(canvas: Canvas) {
        val w = 360f
        val h = 160f
        canvas.drawRoundRect(20f, 60f, 20f + w, 60f + h, 12f, 12f, bgPaint)

        val lines = listOf(
            "XYZ: %.1f, %.1f, %.1f".format(playerX, playerY, playerZ),
            "Biome: $biomeName",
            "Block: $blockName",
            "FPS: $fps"
        )
        var ty = 60f + 40f
        for (line in lines) {
            canvas.drawText(line, 40f, ty, paint)
            ty += 36f
        }
    }

    fun update(px: Float, py: Float, pz: Float, time: Float, biome: Biome, block: BlockType, fps: Int) {
        playerX = px
        playerY = py
        playerZ = pz
        this.time = time
        biomeName = biome.displayName
        blockName = block.displayName
        this.fps = fps
        invalidate()
    }
}