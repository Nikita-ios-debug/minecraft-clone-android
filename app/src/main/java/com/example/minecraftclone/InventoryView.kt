package com.example.minecraftclone

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

class InventoryView(context: Context) : View(context) {
    val blockTypes = listOf(
        BlockType.GRASS, BlockType.DIRT, BlockType.STONE, BlockType.WOOD,
        BlockType.LEAVES, BlockType.SAND, BlockType.BRICK, BlockType.GLASS
    )
    var selectedIndex = 0
        set(value) {
            field = value.coerceIn(0, blockTypes.size - 1)
            invalidate()
        }
    val selectedType: BlockType get() = blockTypes[selectedIndex]

    private val cellSize = 60f
    private val padding = 8f
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = (blockTypes.size * (cellSize + padding) + padding).toInt()
        val h = (cellSize + padding * 2).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.argb(128, 0, 0, 0))
        for ((i, type) in blockTypes.withIndex()) {
            val x = padding + i * (cellSize + padding)
            val y = padding
            fillPaint.color = type.baseColor()
            canvas.drawRoundRect(x, y, x + cellSize, y + cellSize, 8f, 8f, fillPaint)
            if (i == selectedIndex) {
                canvas.drawRoundRect(x, y, x + cellSize, y + cellSize, 8f, 8f, borderPaint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val i = ((event.x - padding) / (cellSize + padding)).toInt()
            if (i in blockTypes.indices) {
                selectedIndex = i
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
