package com.example.minecraftclone

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

// Heads-up display: hearts at the top left, one chip per fact under them.
class HudView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val textSizePx = 13f * density

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.TEXT
        textSize = textSizePx
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.CHIP }
    private val chipStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.STROKE
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    private val rect = RectF()

    private var playerX = 0f
    private var playerY = 0f
    private var playerZ = 0f
    private var time = 0.25f
    private var clock = "06:00"
    private var biomeName = T.t("Равнины")
    private var blockName = T.t("Трава")
    private var fps = 60
    private var blockCount = 0
    private var facing = T.t("С")
    private var speed = 0f
    private var targetName = ""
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
    private var health = 20f
    private var toolName = ""
    private var qualityLevel = 1
    // How heavy the rain is: 0 = dry, 1 = heavy.
    private var rain = 0f
    private val rainStart = System.currentTimeMillis()
    private val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(110, 200, 225, 255)
        strokeWidth = 1.6f * density
        strokeCap = Paint.Cap.ROUND
    }
    // Fixed drops: x and y as a part of the screen, then the fall speed.
    private val rainDrops = ArrayList<FloatArray>(150).apply {
        val random = java.util.Random(11L)
        repeat(150) {
            add(floatArrayOf(random.nextFloat(), random.nextFloat(),
                900f + 500f * random.nextFloat()))
        }
    }

    // Hearts: ten of them, two health points each.
    private val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val heartPath = Path()

    override fun onDraw(canvas: Canvas) {
        val left = 14f * density
        var y = 12f * density

        // The player name is always on screen, like the hearts.
        val name = Settings.playerName(context).ifBlank { T.t("Игрок") }
        y = drawChip(canvas, T.f("Игрок: {}", name), left, y, Palette.TEXT) + 6f * density

        // Health is always on screen, even when the info chips are off.
        y = drawHearts(canvas, left, y) + 8f * density
        if (showHud) {
            for ((text, dim) in buildChips()) {
                y = drawChip(canvas, text, left, y, if (dim) Palette.TEXT_DIM else Palette.TEXT) + 5f * density
            }
        }
        // Rain covers the whole screen, also when the info chips are off.
        drawRain(canvas)
    }

    // Slanted drops that fall down the screen while it rains.
    private fun drawRain(canvas: Canvas) {
        if (rain <= 0.01f || width == 0 || height == 0) return
        val w = width.toFloat()
        val h = height.toFloat()
        val t = (System.currentTimeMillis() - rainStart) / 1000f
        val count = (150 * rain).toInt()
        val len = 36f * density
        val slant = 11f * density
        rainPaint.color = Color.argb((70 + 70 * rain).toInt(), 200, 225, 255)
        for (i in 0 until count) {
            val drop = rainDrops[i]
            val x = (drop[0] * (w + slant) + t * 120f) % (w + slant)
            val y = (drop[1] * (h + len) + t * drop[2]) % (h + len) - len
            canvas.drawLine(x, y, x - slant, y + len, rainPaint)
        }
        // The info chips come twice a second: keep the drops moving in between.
        postInvalidateDelayed(33)
    }

    // One rounded chip with a single line of text. Returns the bottom edge.
    private fun drawChip(canvas: Canvas, text: String, x: Float, y: Float, color: Int): Float {
        val padH = 11f * density
        val padV = 6f * density
        val fm = textPaint.fontMetrics
        val w = textPaint.measureText(text) + padH * 2f
        val h = (fm.descent - fm.ascent) + padV * 2f
        rect.set(x, y, x + w, y + h)
        val radius = h / 2f
        canvas.drawRoundRect(rect, radius, radius, chipPaint)
        canvas.drawRoundRect(rect, radius, radius, chipStroke)
        textPaint.color = color
        canvas.drawText(text, x + padH, y + padV - fm.ascent, textPaint)
        return y + h
    }

    // Hearts in one chip, with the exact number at the right.
    private fun drawHearts(canvas: Canvas, left: Float, top: Float): Float {
        val hearts = 10
        val w = 15f * density
        val h = 13f * density
        val gap = 3f * density
        val padH = 11f * density
        val padV = 6f * density
        val text = "${health.toInt()} / 20"
        val textW = textPaint.measureText(text) + 8f * density
        val totalW = hearts * w + (hearts - 1) * gap + padH * 2f + textW
        val totalH = h + padV * 2f

        rect.set(left, top, left + totalW, top + totalH)
        val radius = totalH / 2f
        canvas.drawRoundRect(rect, radius, radius, chipPaint)
        canvas.drawRoundRect(rect, radius, radius, chipStroke)

        val y = top + padV
        var x = left + padH
        val full = health / 20f * hearts
        for (i in 0 until hearts) {
            val fill = (full - i).coerceIn(0f, 1f)
            heartPath.reset()
            heartPath.moveTo(x + w / 2f, y + h)
            heartPath.cubicTo(x - w * 0.1f, y + h * 0.62f,
                x + w * 0.12f, y, x + w / 2f, y + h * 0.3f)
            heartPath.cubicTo(x + w * 0.88f, y, x + w * 1.1f, y + h * 0.62f, x + w / 2f, y + h)
            heartPath.close()

            heartPaint.color = Color.argb(190, 52, 16, 24)
            canvas.drawPath(heartPath, heartPaint)

            if (fill >= 0.99f) {
                heartPaint.color = Color.rgb(240, 66, 76)
                canvas.drawPath(heartPath, heartPaint)
            } else if (fill > 0.01f) {
                canvas.save()
                canvas.clipRect(x, y, x + w / 2f, y + h)
                heartPaint.color = Color.rgb(240, 66, 76)
                canvas.drawPath(heartPath, heartPaint)
                canvas.restore()
            }
            x += w + gap
        }

        val fm = textPaint.fontMetrics
        textPaint.color = Palette.TEXT
        canvas.drawText(text, x + 8f * density, top + padV - fm.ascent, textPaint)
        return top + totalH
    }

    // The info chips, most important first.
    private fun buildChips(): List<Pair<String, Boolean>> {
        val hour = (time * 24).toInt()
        val sun = if (hour in 6..19) "☀" else "☾"
        val chips = ArrayList<Pair<String, Boolean>>(10)
        chips.add(T.f("{}  {}   день {}   {}", sun, clock, day, biomeName) to false)
        if (speed > 0.05f || underwater) {
            chips.add("$facing   ${"%.1f".format(speed)} ${T.t("м/с")}${if (underwater) "   🌊" else ""}" to false)
        } else {
            chips.add("$facing${if (underwater) "   🌊" else ""}" to false)
        }
        chips.add("$blockName  x$blockCount" to false)
        if (toolName.isNotEmpty()) chips.add(T.f("В руке: {}", toolName) to false)
        if (targetName.isNotEmpty()) chips.add(T.f("Цель: {}", targetName) to true)
        if (showCoords) {
            chips.add("XYZ  ${"%.1f".format(playerX)}  ${"%.1f".format(playerY)}  ${"%.1f".format(playerZ)}" to true)
        }
        if (showFps) chips.add(T.f("FPS {}   {} м", fps, distance.toInt()) to true)
        if (creative) chips.add(T.t("Творческий режим") to true)
        if (qualityLevel < 2) {
            chips.add((if (qualityLevel == 0) T.t("Графика: низкая") else T.t("Графика: средняя")) to true)
        }
        if (worldName.isNotEmpty()) chips.add(T.f("Мир: {}", worldName) to true)
        if (placed > 0 || broken > 0) {
            chips.add(T.f("Поставил {}   сломал {}", placed, broken) to true)
        }
        if (rain > 0.05f) chips.add(T.t("🌧  дождь") to true)
        val sound = if (soundOn) T.t("звук вкл") else T.t("звук выкл")
        chips.add(sound to true)
        // The save note is short-lived: it only shows right after a save.
        if (savedAt > 0L) {
            val seconds = (System.currentTimeMillis() - savedAt) / 1000
            if (seconds in 0..5) chips.add(T.t("💾 сохранено") to true)
        }
        return chips
    }

    fun update(
        px: Float, py: Float, pz: Float, time: Float, clock: String, biome: Biome,
        block: BlockType, fps: Int, blockCount: Int, facing: String, speed: Float,
        target: String, quality: Int, soundOn: Boolean, day: Int,
        showHud: Boolean, showFps: Boolean, worldName: String, underwater: Boolean,
        savedAt: Long, showCoords: Boolean, creative: Boolean,
        placed: Int, broken: Int, distance: Float, health: Float,
        tool: String = "", rain: Float = 0f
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
        this.health = health
        toolName = tool
        qualityLevel = quality
        this.rain = rain.coerceIn(0f, 1f)
        invalidate()
    }
}
