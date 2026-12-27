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
        BlockType.DIAMOND, BlockType.SANDSTONE, BlockType.TALL_GRASS,
        BlockType.PLANKS, BlockType.WATER
    )

    // How many blocks of each type the player holds. Set by the game.
    var countProvider: ((BlockType) -> Int)? = null

    var selectedIndex = 0
        set(value) {
            field = value.coerceIn(0, blockTypes.size - 1)
            invalidate()
        }

    val selectedType: BlockType get() = blockTypes[selectedIndex]

    private val rows = 2
    private val cols = 9
    private val density = resources.displayMetrics.density
    private val padding = 5f * density
    // Base cell is 36 dp. The real size follows the measured width.
    private val baseCell = 36f * density
    private var cellSize = 0f

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(170, 10, 20, 35)
    }
    private val borderSubtle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(90, 160, 210, 255)
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    // Block pictures: the same PNG files the world uses.
    private val iconPaint = Paint().apply { isFilterBitmap = false }
    private val iconRect = RectF()

    private val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 11f * density
        isFakeBoldText = true
        setShadowLayer(2f, 1f, 1f, Color.BLACK)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desireW = (cols * (baseCell + padding) + padding).toInt()
        val desireH = (rows * (baseCell + padding) + padding).toInt()
        setMeasuredDimension(
            View.resolveSize(desireW, widthMeasureSpec),
            View.resolveSize(desireH, heightMeasureSpec)
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        cellSize = ((w - padding * (cols + 1)) / cols).coerceAtLeast(1f)
    }

    override fun onDraw(canvas: Canvas) {
        val radius = 10f * density
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(rect, radius, radius, bgPaint)
        canvas.drawRoundRect(rect, radius, radius, borderSubtle)

        for ((i, type) in blockTypes.withIndex()) {
            val col = i % cols
            val row = i / cols
            val x = padding + col * (cellSize + padding)
            val y = padding + row * (cellSize + padding)
            val icon = TexturePack.bitmap(context, TexturePack.icon(type))
            if (icon != null) {
                iconRect.set(x, y, x + cellSize, y + cellSize)
                canvas.drawBitmap(icon, null, iconRect, iconPaint)
            } else {
                fillPaint.color = type.baseColor()
                canvas.drawRoundRect(x, y, x + cellSize, y + cellSize, 6f, 6f, fillPaint)
            }

            val count = countProvider?.invoke(type) ?: 0
            if (count > 0) {
                val text = if (count > 999) "999+" else count.toString()
                canvas.drawText(text, x + cellSize - countPaint.measureText(text) - 2f,
                    y + cellSize - 3f, countPaint)
            } else if (count <= 0) {
                canvas.drawRect(x, y, x + cellSize, y + cellSize,
                    Paint().apply { color = Color.argb(120, 0, 0, 0) })
            }

            val isSelected = i == selectedIndex
            canvas.drawRoundRect(x, y, x + cellSize, y + cellSize, 6f, 6f,
                if (isSelected) borderPaint else borderSubtle)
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
