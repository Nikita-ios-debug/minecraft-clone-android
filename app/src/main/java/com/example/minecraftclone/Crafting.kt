package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.widget.Button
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
        Recipe(BlockType.MOSS_STONE, 2, BlockType.COBBLESTONE, 2)
    )
}

object CraftDialog {
    // count reads the live block supply. craft runs on the GL thread and calls back.
    fun show(
        activity: Activity,
        count: (BlockType) -> Int,
        craft: (Recipe, (Boolean) -> Unit) -> Unit
    ) {
        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(activity.dp(16f), activity.dp(12f), activity.dp(16f), activity.dp(8f))
        }
        val buttons = mutableListOf<Pair<Recipe, Button>>()

        fun label(recipe: Recipe): String = "${recipe.title}   (есть: ${count(recipe.input)})"

        // A recipe the player cannot afford yet is dimmed and does nothing.
        fun refreshButtons() {
            for ((r, b) in buttons) {
                b.text = label(r)
                val can = count(r.input) >= r.inputCount
                b.isEnabled = can
                b.alpha = if (can) 1f else 0.45f
            }
        }

        for (recipe in Crafting.recipes) {
            val button = activity.panelButton(label(recipe), textSizeSp = 15f)
            button.setOnClickListener {
                craft(recipe) { ok ->
                    activity.runOnUiThread {
                        if (ok) {
                            SoundManager.playCraft()
                            Toast.makeText(activity, "Готово: ${recipe.output.displayName}", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(activity, "Не хватает: ${recipe.input.displayName}", Toast.LENGTH_SHORT).show()
                        }
                        refreshButtons()
                    }
                }
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.bottomMargin = activity.dp(8f)
            layout.addView(button, params)
            buttons.add(recipe to button)
        }
        refreshButtons()

        // The list can be long on a small screen, so it scrolls.
        val scroll = ScrollView(activity).apply { addView(layout) }

        AlertDialog.Builder(activity)
            .setTitle("🔨 Крафт (${Crafting.recipes.size})")
            .setView(scroll)
            .setPositiveButton("Закрыть", null)
            .show()
    }
}
