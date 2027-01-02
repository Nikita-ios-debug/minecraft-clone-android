package com.example.minecraftclone

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

class InventoryView(context: Context) : View(context) {
    // Every block of the game. The all-blocks panel shows this whole list,
    // and the save file stores the picked block by its name.
    val blockTypes = listOf(
        BlockType.GRASS, BlockType.DIRT, BlockType.STONE, BlockType.COBBLESTONE,
        BlockType.WOOD, BlockType.PLANKS, BlockType.LEAVES, BlockType.SAND,
        BlockType.SANDSTONE, BlockType.BRICK, BlockType.GLASS, BlockType.SNOW,
        BlockType.COAL, BlockType.IRON, BlockType.GOLD, BlockType.DIAMOND,
        BlockType.TALL_GRASS, BlockType.FLOWER, BlockType.CACTUS, BlockType.WATER,
        BlockType.BEDROCK, BlockType.GRAVEL, BlockType.CLAY, BlockType.ICE,
        BlockType.OBSIDIAN, BlockType.MOSS_STONE,
        // 10.0 blocks
        BlockType.STONE_BRICK, BlockType.CARVED_STONE, BlockType.MOSSY_COBBLE,
        BlockType.BASALT, BlockType.ANVIL, BlockType.BOOKSHELF,
        BlockType.HAY, BlockType.SNOW_BLOCK, BlockType.DIRT_PATH,
        BlockType.WOOL_WHITE, BlockType.WOOL_RED, BlockType.WOOL_BLUE,
        BlockType.WOOL_YELLOW, BlockType.WOOL_BLACK, BlockType.TORCH,
        // 10.3 block
        BlockType.FURNACE
    )

    // How many blocks of each type the player holds. Set by the game.
    var countProvider: ((BlockType) -> Int)? = null

    // Called when the player picks another block.
    var onSelect: ((BlockType) -> Unit)? = null

    // The bottom row has one slot per block. A slot keeps the index of its block
    // in blockTypes. Choosing a block in the all-blocks panel puts it into the
    // selected slot.
    private val slotCount = 9
    private val slotIndexes = IntArray(slotCount) { it }

    private var selectedSlot = 0

    // Index of the selected block in blockTypes.
    var selectedIndex: Int
        get() = slotIndexes[selectedSlot]
        set(value) {
            val v = value.coerceIn(0, blockTypes.size - 1)
            val at = slotIndexes.indexOf(v)
            if (at >= 0) selectedSlot = at else slotIndexes[selectedSlot] = v
            invalidate()
        }

    val selectedType: BlockType get() = blockTypes[selectedIndex]

    // Put a block from the all-blocks panel into the selected slot.
    fun putInSelectedSlot(type: BlockType) {
        val index = blockTypes.indexOf(type)
        if (index < 0) return
        slotIndexes[selectedSlot] = index
        invalidate()
    }

    // Gamepad shoulder buttons move the pick along the bottom row.
    fun selectNext() = stepSlot(1)

    fun selectPrevious() = stepSlot(-1)

    private fun stepSlot(step: Int) {
        selectedSlot = (selectedSlot + step + slotCount) % slotCount
        invalidate()
        onSelect?.invoke(selectedType)
    }

    private val density = resources.displayMetrics.density
    private val padding = 4f * density
    private val outer = 6f * density
    // Base cell is 34 dp. The real size follows the measured width.
    private val baseCell = 34f * density
    private var cellSize = 0f

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.CARD }
    private val bgStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.STROKE
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    private val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.CHIP }
    private val selectedBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF24405F.toInt() }
    private val selectedStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.ACCENT
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
    }
    // Block pictures: the same PNG files the world uses.
    private val iconPaint = Paint().apply { isFilterBitmap = false }
    private val iconRect = RectF()
    // One dark layer for the cells with no blocks left. Reused every frame.
    private val emptyPaint = Paint().apply { color = Color.argb(130, 0, 0, 0) }
    // Pictures are loaded once, not on every frame.
    private val icons = arrayOfNulls<Bitmap>(blockTypes.size)

    private val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.TEXT
        textSize = 10f * density
        isFakeBoldText = true
    }
    private val countBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC000000.toInt() }
    private val countRect = RectF()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desireW = (slotCount * (baseCell + padding) + padding + outer * 2).toInt()
        val desireH = (baseCell + padding + outer * 2).toInt()
        setMeasuredDimension(
            View.resolveSize(desireW, widthMeasureSpec),
            View.resolveSize(desireH, heightMeasureSpec)
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        cellSize = ((w - padding * (slotCount + 1) - outer * 2) / slotCount).coerceAtLeast(1f)
    }

    override fun onDraw(canvas: Canvas) {
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val radius = 14f * density
        canvas.drawRoundRect(rect, radius, radius, bgPaint)
        canvas.drawRoundRect(rect, radius, radius, bgStroke)

        for (slot in 0 until slotCount) {
            val i = slotIndexes[slot]
            val type = blockTypes[i]
            val x = outer + padding + slot * (cellSize + padding)
            val y = outer + padding
            val cell = RectF(x, y, x + cellSize, y + cellSize)
            val isSelected = slot == selectedSlot
            val count = countProvider?.invoke(type) ?: 0

            canvas.drawRoundRect(cell, 7f * density, 7f * density,
                if (isSelected) selectedBg else cellPaint)

            val icon = iconFor(i, type)
            if (icon != null) {
                iconRect.set(cell)
                iconRect.inset(cellSize * 0.1f, cellSize * 0.1f)
                canvas.drawBitmap(icon, null, iconRect, iconPaint)
            } else {
                fillPaint.color = type.baseColor()
                iconRect.set(cell)
                iconRect.inset(cellSize * 0.15f, cellSize * 0.15f)
                canvas.drawRoundRect(iconRect, 5f, 5f, fillPaint)
            }

            if (count <= 0) {
                canvas.save()
                val path = android.graphics.Path().apply {
                    addRoundRect(cell, 7f * density, 7f * density, android.graphics.Path.Direction.CW)
                }
                canvas.clipPath(path)
                canvas.drawRect(cell, emptyPaint)
                canvas.restore()
            } else {
                val text = if (count > 999) "999+" else count.toString()
                val tw = countPaint.measureText(text)
                countRect.set(cell.right - tw - 8f * density, cell.bottom - 14f * density,
                    cell.right, cell.bottom)
                canvas.drawRoundRect(countRect, 6f * density, 6f * density, countBg)
                canvas.drawText(text, countRect.left + 4f * density,
                    countRect.bottom - 3.5f * density, countPaint)
            }

            if (isSelected) {
                iconRect.set(cell)
                iconRect.inset(1f * density, 1f * density)
                canvas.drawRoundRect(iconRect, 7f * density, 7f * density, selectedStroke)
            }
        }
    }

    private fun iconFor(index: Int, type: BlockType): Bitmap? {
        icons[index]?.let { return it }
        val bmp = TexturePack.bitmap(context, TexturePack.icon(type))
        icons[index] = bmp
        return bmp
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val col = ((event.x - outer - padding) / (cellSize + padding)).toInt()
            val row = ((event.y - outer - padding) / (cellSize + padding)).toInt()
            if (col in 0 until slotCount && row == 0) {
                selectedSlot = col
                invalidate()
                onSelect?.invoke(selectedType)
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
