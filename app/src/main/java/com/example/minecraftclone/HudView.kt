package com.example.minecraftclone

import android.content.Context
import android.graphics.Bitmap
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
    private val iconPaint = Paint().apply { isFilterBitmap = false }
    private val iconRect = RectF()

    private var playerX = 0f
    private var playerY = 0f
    private var playerZ = 0f
    private var time = 0.25f
    private var clock = "06:00"
    private var biomeName = "Равнины"
    private var blockName = "Трава"
    private var fps = 60
    private var blockCount = 0
    private var facing = "С"
    private var speed = 0f
    private var targetName = ""
    private var qualityName = "Среднее"
    private var soundOn = true
    private var day = 1
    private var showHud = true
    private var showFps = true
    private var worldName = ""
    private var underwater = false
    private var savedAt = 0L
    private var showCoords = true
    private var creative = false
    private var placed = 0
    private var broken = 0
    private var distance = 0f
    private var selectedIcon: Bitmap? = null

    override fun onDraw(canvas: Canvas) {
        if (!showHud) return
        val left = 12f * density
        val top = 30f * density
        val lineHeight = 21f * density
        // The panel is as wide as the widest line needs.
        var widest = 0f
        val lines = buildLines()
        for (line in lines) widest = maxOf(widest, paint.measureText(line))
        val iconSize = 34f * density
        val right = left + widest + 24f * density + (if (selectedIcon != null) iconSize + 8f * density else 0f)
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

        // The picture of the block in the hand, on the right side of the panel.
        selectedIcon?.let { icon ->
            val ix = right - iconSize - 10f * density
            val iy = top + 10f * density
            iconRect.set(ix, iy, ix + iconSize, iy + iconSize)
            canvas.drawBitmap(icon, null, iconRect, iconPaint)
        }
    }

    private fun buildLines(): List<String> {
        val hour = (time * 24).toInt()
        val emoji = if (hour in 6..19) "☀" else "☾"
        val lines = ArrayList<String>(13)
        if (worldName.isNotEmpty()) lines.add("Мир: %s".format(worldName))
        if (showCoords) lines.add("XYZ: %.1f, %.1f, %.1f".format(playerX, playerY, playerZ))
        lines.add("%s %s  %s  день %d".format(emoji, clock, biomeName, day))
        lines.add("%s  %.1f м/с%s".format(facing, speed, if (underwater) "  🌊" else ""))
        lines.add("%s x%d".format(blockName, blockCount))
        if (targetName.isNotEmpty()) lines.add("Цель: %s".format(targetName))
        if (showFps) lines.add("FPS: %d".format(fps))
        if (creative) lines.add("Режим: творческий")
        lines.add("Пройдено: %d м".format(distance.toInt()))
        lines.add("Собрано: %d  Сломано: %d".format(placed, broken))
        lines.add("Графика: %s  Звук: %s".format(qualityName, if (soundOn) "вкл" else "выкл"))
        if (savedAt > 0L) {
            val seconds = ((System.currentTimeMillis() - savedAt) / 1000).coerceAtLeast(0)
            lines.add("Сохранено: %d с назад".format(seconds))
        }
        return lines
    }

    fun update(
        px: Float, py: Float, pz: Float, time: Float, clock: String, biome: Biome,
        block: BlockType, fps: Int, blockCount: Int, facing: String, speed: Float,
        target: String, quality: Int, soundOn: Boolean, day: Int,
        showHud: Boolean, showFps: Boolean, worldName: String, underwater: Boolean,
        savedAt: Long, showCoords: Boolean, creative: Boolean,
        placed: Int, broken: Int, distance: Float
    ) {
        playerX = px; playerY = py; playerZ = pz
        this.time = time
        this.clock = clock
        biomeName = biome.displayName
        blockName = block.displayName
        this.fps = fps
        this.blockCount = blockCount
        this.facing = facing
        this.speed = speed
        targetName = target
        qualityName = when (quality) {
            0 -> "Низкое"
            1 -> "Среднее"
            else -> "Высокое"
        }
        this.soundOn = soundOn
        this.day = day
        this.showHud = showHud
        this.showFps = showFps
        this.worldName = worldName
        this.underwater = underwater
        this.savedAt = savedAt
        this.showCoords = showCoords
        this.creative = creative
        this.placed = placed
        this.broken = broken
        this.distance = distance
        selectedIcon = TexturePack.bitmap(context, TexturePack.icon(block))
        invalidate()
    }
}
