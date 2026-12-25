package com.example.minecraftclone

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

class InventoryView(context: Context) : View(context) {
    val blockTypes = listOf(
        BlockType.GRASS, BlockType.DIRT, BlockType.STONE, BlockType.WOOD,
        BlockType.LEAVES, BlockType.SAND, BlockType.BRICK, BlockType.GLASS,
        BlockType.SNOW, BlockType.COAL, BlockType.IRON, BlockType.GOLD,
        BlockType.DIAMOND, BlockType.SANDSTONE, BlockType.TALL_GRASS
    )

    var selectedIndex = 0
        set(value) {
            field = value.coerceIn(0, blockTypes.size - 1)
            invalidate()
        }

    val selectedType: BlockType get() = blockTypes[selectedIndex]

    private val cellSize = 80f
    private val padding = 10f
    private val rows = 2
    private val cols = 8

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(160, 10, 20, 35)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            (cols * (cellSize + padding) + padding).toInt(),
            (rows * (cellSize + padding) + padding).toInt()
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 20f, 20f, bgPaint)
        for ((i, type) in blockTypes.withIndex()) {
            val col = i % cols
            val row = i / cols
            val x = padding + col * (cellSize + padding)
            val y = padding + row * (cellSize + padding)
            fillPaint.color = type.baseColor()
            canvas.drawRoundRect(x, y, x + cellSize, y + cellSize, 12f, 12f, fillPaint)
            if (i == selectedIndex) {
                canvas.drawRoundRect(x, y, x + cellSize, y + cellSize, 12f, 12f, borderPaint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val col = ((event.x - padding) / (cellSize + padding)).toInt()
            val row = ((event.y - padding) / (cellSize + padding)).toInt()
            if (col in 0 until cols && row in 0 until rows) {
                val i = row * cols + col
                if (i in blockTypes.indices) {
                    selectedIndex = i
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }
}