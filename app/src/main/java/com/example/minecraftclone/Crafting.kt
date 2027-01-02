package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

data class Recipe(
    val input: BlockType,
    val inputCount: Int,
    val output: BlockType,
    val outputCount: Int
) {
    val title: String get() = "$inputCount ${input.displayName} → $outputCount ${output.displayName}"
}

// Simple crafting: blocks turn into other blocks. No new item system needed.
object Crafting {
    val recipes = listOf(
        Recipe(BlockType.WOOD, 1, BlockType.PLANKS, 4),
        Recipe(BlockType.SAND, 2, BlockType.GLASS, 1),
        Recipe(BlockType.SAND, 2, BlockType.SANDSTONE, 1),
        Recipe(BlockType.STONE, 2, BlockType.BRICK, 1),
        Recipe(BlockType.DIRT, 3, BlockType.GRASS, 1),
        Recipe(BlockType.COBBLESTONE, 2, BlockType.STONE, 1),
        Recipe(BlockType.GLASS, 1, BlockType.SAND, 1),
        Recipe(BlockType.SNOW, 2, BlockType.GLASS, 1),
        Recipe(BlockType.LEAVES, 4, BlockType.DIRT, 1),
        Recipe(BlockType.GRAVEL, 2, BlockType.SAND, 1),
        Recipe(BlockType.GRAVEL, 2, BlockType.COBBLESTONE, 2),
        Recipe(BlockType.SAND, 3, BlockType.CLAY, 1),
        Recipe(BlockType.CLAY, 2, BlockType.BRICK, 1),
        Recipe(BlockType.ICE, 1, BlockType.WATER, 2),
        Recipe(BlockType.MOSS_STONE, 2, BlockType.COBBLESTONE, 2),
        // 10.0 blocks
        Recipe(BlockType.STONE, 2, BlockType.STONE_BRICK, 2),
        Recipe(BlockType.STONE_BRICK, 2, BlockType.CARVED_STONE, 1),
        Recipe(BlockType.MOSS_STONE, 2, BlockType.MOSSY_COBBLE, 2),
        Recipe(BlockType.COBBLESTONE, 3, BlockType.MOSSY_COBBLE, 2),
        Recipe(BlockType.OBSIDIAN, 1, BlockType.BASALT, 4),
        Recipe(BlockType.IRON, 3, BlockType.ANVIL, 1),
        Recipe(BlockType.PLANKS, 6, BlockType.BOOKSHELF, 1),
        Recipe(BlockType.TALL_GRASS, 4, BlockType.HAY, 1),
        Recipe(BlockType.SNOW, 3, BlockType.SNOW_BLOCK, 1),
        Recipe(BlockType.GRASS, 2, BlockType.DIRT_PATH, 2),
        Recipe(BlockType.DIRT, 2, BlockType.DIRT_PATH, 1),
        Recipe(BlockType.WOOD, 1, BlockType.TORCH, 4),
        Recipe(BlockType.PLANKS, 1, BlockType.TORCH, 4),
        // 10.3 block
        Recipe(BlockType.COBBLESTONE, 8, BlockType.FURNACE, 1)
    )

    // Three groups, so a long list is easy to read.
    private val build = setOf(
        BlockType.PLANKS, BlockType.GLASS, BlockType.SANDSTONE, BlockType.BRICK,
        BlockType.COBBLESTONE, BlockType.STONE, BlockType.STONE_BRICK,
        BlockType.CARVED_STONE, BlockType.MOSSY_COBBLE, BlockType.BASALT,
        BlockType.ANVIL, BlockType.SNOW_BLOCK, BlockType.TORCH, BlockType.FURNACE
    )
    private val decor = setOf(
        BlockType.WOOL_WHITE, BlockType.WOOL_RED, BlockType.WOOL_BLUE,
        BlockType.WOOL_YELLOW, BlockType.WOOL_BLACK, BlockType.BOOKSHELF,
        BlockType.HAY, BlockType.DIRT_PATH, BlockType.GRASS
    )

    fun category(recipe: Recipe): Int = when (recipe.output) {
        in build -> 1
        in decor -> 2
        else -> 0
    }
}

object CraftDialog {
    // count reads the live block supply. craft runs on the GL thread and calls back.
    // itemCount and craftTool do the same for the tools.
    fun show(
        activity: Activity,
        count: (BlockType) -> Int,
        craft: (Recipe, (Boolean) -> Unit) -> Unit,
        itemCount: (ItemType) -> Int = { 0 },
        craftTool: (ToolRecipe, (Boolean) -> Unit) -> Unit = { _, done -> done(false) }
    ) {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, activity.dp(4f), 0, activity.dp(4f))
        }

        // Category row.
        val categories = arrayOf(T.t("Все"), T.t("Постройка"), T.t("Декор"), T.t("Материалы"), T.t("Инстр."))
        var category = 0
        // The list is filled later, after the category row and the search field exist.
        var update: () -> Unit = {}
        val categoryRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val categoryButtons = ArrayList<Button>()
        for ((i, name) in categories.withIndex()) {
            val b = activity.panelButton(name, Palette.BUTTON, 12f)
            val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            params.marginEnd = activity.dp(4f)
            b.setOnClickListener {
                category = i
                SoundManager.playClick()
                update()
            }
            categoryButtons.add(b)
            categoryRow.addView(b, params)
        }
        root.addView(categoryRow)

        // Search field for a block name.
        val search = EditText(activity).apply {
            hint = T.t("Поиск по названию")
            setTextColor(Palette.TEXT)
            setHintTextColor(Palette.TEXT_DIM)
            textSize = 15f
            setSingleLine()
            setPadding(activity.dp(10f), activity.dp(8f), activity.dp(10f), activity.dp(8f))
            background = activity.rounded(Palette.CHIP, 12f, Palette.STROKE, 1f)
        }
        val searchParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        searchParams.topMargin = activity.dp(8f)
        root.addView(search, searchParams)

        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(activity).apply { addView(list) })

        fun matches(query: String, vararg names: String): Boolean =
            query.isEmpty() || names.any { it.lowercase().contains(query) }

        update = {
            for ((i, b) in categoryButtons.withIndex()) {
                b.background = activity.pressable(
                    if (i == category) Palette.ACCENT else Palette.BUTTON,
                    radiusDp = 12f)
                b.setTextColor(if (i == category) Palette.TEXT else Palette.TEXT_DIM)
            }
            list.removeAllViews()
            val query = search.text.toString().trim().lowercase()
            var shown = 0
            // 0 = all, 1 = build, 2 = decor, 3 = materials, 4 = tools.
            if (category != 4) {
                for (recipe in Crafting.recipes) {
                    val want = when (category) {
                        0 -> -1
                        3 -> 0
                        else -> category
                    }
                    if (want >= 0 && Crafting.category(recipe) != want) continue
                    if (!matches(query, recipe.title, recipe.input.displayName,
                            recipe.output.displayName)) continue
                    shown++
                    val can = count(recipe.input) >= recipe.inputCount
                    val b = activity.panelButton(T.f("{}   (есть: {})", recipe.title, count(recipe.input)),
                        textSizeSp = 15f)
                    b.isEnabled = can
                    b.alpha = if (can) 1f else 0.45f
                    b.setOnClickListener {
                        craft(recipe) { ok ->
                            report(activity, ok, recipe.output.displayName,
                                recipe.input.displayName) { update() }
                        }
                    }
                    // Long press makes five at once.
                    b.setOnLongClickListener {
                        repeat(5) {
                            craft(recipe) { ok ->
                                report(activity, ok, recipe.output.displayName,
                                    recipe.input.displayName) { update() }
                            }
                        }
                        true
                    }
                    val params = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    params.bottomMargin = activity.dp(8f)
                    list.addView(b, params)
                }
            }
            if (category == 0 || category == 4) {
                for (recipe in Items.toolRecipes) {
                    if (!matches(query, recipe.title, recipe.inputName,
                            recipe.output.displayName)) continue
                    shown++
                    val have = recipe.inputBlock?.let { count(it) } ?: itemCount(recipe.inputItem!!)
                    val can = have >= recipe.inputCount
                    val b = activity.panelButton(T.f("{}   (есть: {})", recipe.title, have), textSizeSp = 15f)
                    b.isEnabled = can
                    b.alpha = if (can) 1f else 0.45f
                    b.setOnClickListener {
                        craftTool(recipe) { ok ->
                            report(activity, ok, recipe.output.displayName,
                                recipe.inputName) { update() }
                        }
                    }
                    val params = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    params.bottomMargin = activity.dp(8f)
                    list.addView(b, params)
                }
            }
            if (shown == 0) {
                list.addView(android.widget.TextView(activity).apply {
                    text = T.t("Ничего не найдено")
                    setTextColor(Color.WHITE)
                    textSize = 15f
                })
            }
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                update()
            }
        })

        update()

        activity.dialogBuilder()
            .setTitle(T.t("🔨 Крафт"))
            .setView(root)
            .setPositiveButton(T.t("Закрыть"), null)
            .show()
    }

    // Small message after a craft. The list refreshes in both cases.
    private fun report(
        activity: Activity, ok: Boolean, outputName: String, inputName: String,
        after: () -> Unit
    ) {
        activity.runOnUiThread {
            if (ok) {
                SoundManager.playCraft()
                Toast.makeText(activity, T.f("Готово: {}", outputName), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(activity, T.f("Не хватает: {}", inputName), Toast.LENGTH_SHORT).show()
            }
            after()
        }
    }
}
