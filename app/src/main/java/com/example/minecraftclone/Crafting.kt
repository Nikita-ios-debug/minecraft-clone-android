package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.widget.Button
import android.widget.LinearLayout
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
        Recipe(BlockType.DIRT, 3, BlockType.GRASS, 1)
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

        for (recipe in Crafting.recipes) {
            val button = activity.panelButton(label(recipe), textSizeSp = 16f)
            button.setOnClickListener {
                craft(recipe) { ok ->
                    activity.runOnUiThread {
                        if (ok) {
                            Toast.makeText(activity, "Готово: ${recipe.output.displayName}", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(activity, "Не хватает: ${recipe.input.displayName}", Toast.LENGTH_SHORT).show()
                        }
                        for ((r, b) in buttons) b.text = label(r)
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

        AlertDialog.Builder(activity)
            .setTitle("🔨 Крафт")
            .setView(layout)
            .setPositiveButton("Закрыть", null)
            .show()
    }
}
