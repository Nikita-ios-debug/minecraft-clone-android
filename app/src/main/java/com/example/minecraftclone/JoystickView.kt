package com.example.minecraftclone

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View

class JoystickView(context: Context) : View(context) {
    var vector = FloatArray(2)
    var magnitude: Float = 0f
        private set

    private val density = resources.displayMetrics.density
    private val stickRadius = 34f * density
    private val strokeWidth = 3f * density

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(100, 20, 30, 50)
        style = Paint.Style.FILL
    }
    private val baseStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(180, 120, 200, 255)
        style = Paint.Style.STROKE
        strokeWidth = this@JoystickView.strokeWidth
    }
    private val stickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 150, 220, 255)
        style = Paint.Style.FILL
    }
    private val stickGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(60, 200, 240, 255)
        style = Paint.Style.FILL
    }

    private var stickX = 0f
    private var stickY = 0f
    // The gradient is built once per size, not on every frame.
    private var gradient: RadialGradient? = null
    private var gradientRadius = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (stickX == 0f) {
            stickX = w / 2f
            stickY = h / 2f
        }
        gradient = null
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = Math.min(width, height) / 2f - 8f * density
        if (r <= 0f) return

        if (gradient == null || gradientRadius != r) {
            gradient = RadialGradient(cx, cy, r,
                intArrayOf(Color.argb(60, 40, 60, 90), Color.argb(160, 10, 20, 40)),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
            gradientRadius = r
        }
        basePaint.shader = gradient
        canvas.drawCircle(cx, cy, r, basePaint)
        canvas.drawCircle(cx, cy, r, baseStroke)

        canvas.drawCircle(stickX, stickY, stickRadius * 1.5f, stickGlow)
        canvas.drawCircle(stickX, stickY, stickRadius, stickPaint)
    }

    fun reset() {
        stickX = width / 2f
        stickY = height / 2f
        vector[0] = 0f
        vector[1] = 0f
        magnitude = 0f
        invalidate()
    }

    // Leaving the game must not leave the stick pushed.
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != View.VISIBLE) reset()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        reset()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val cx = width / 2f
        val cy = height / 2f
        val r = Math.min(width, height) / 2f - stickRadius
        if (r <= 0f) return false

        if (event.action == MotionEvent.ACTION_DOWN) {
            val d = Math.sqrt(
                ((event.x - cx) * (event.x - cx) + (event.y - cy) * (event.y - cy)).toDouble()
            ).toFloat()
            if (d > r + stickRadius) return false
        }

        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                var dx = event.x - cx
                var dy = event.y - cy
                val d = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                if (d > r) { dx = dx / d * r; dy = dy / d * r }
                stickX = cx + dx; stickY = cy + dy
                var nx = dx / r
                var ny = dy / r
                // Small dead zone: a light touch does not make the player drift.
                val m = Math.sqrt((nx * nx + ny * ny).toDouble()).toFloat()
                if (m < DEAD_ZONE) {
                    nx = 0f; ny = 0f
                }
                vector[0] = nx; vector[1] = ny
                magnitude = if (nx == 0f && ny == 0f) 0f else m
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                stickX = cx; stickY = cy
                vector[0] = 0f; vector[1] = 0f
                magnitude = 0f
                invalidate()
            }
        }
        return true
    }

    companion object {
        const val DEAD_ZONE = 0.08f
    }
}
