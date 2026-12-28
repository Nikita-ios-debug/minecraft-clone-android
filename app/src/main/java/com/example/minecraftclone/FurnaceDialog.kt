package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

// The furnace screen: ore turns into an ingot, sand into glass.
object FurnaceDialog {
    fun show(
        activity: Activity,
        count: (BlockType) -> Int,
        itemCount: (ItemType) -> Int,
        smelt: (SmeltRecipe, (Boolean) -> Unit) -> Unit
    ) {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(activity.dp(16f), activity.dp(12f), activity.dp(16f), activity.dp(8f))
        }
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(activity).apply { addView(list) })

        // The screen is built again after every smelt, so the numbers stay right.
        var build: () -> Unit = {}
        build = {
            list.removeAllViews()
            for (recipe in Items.smeltRecipes) {
                val have = count(recipe.input)
                val can = have >= recipe.inputCount
                val outItem = recipe.outputItem
                val outCount = if (outItem != null) itemCount(outItem) else
                    recipe.outputBlock?.let { count(it) } ?: 0
                val label = "${recipe.title}   (есть: $have, готово: $outCount)"
                val b = activity.panelButton(label, textSizeSp = 15f)
                b.isEnabled = can
                b.alpha = if (can) 1f else 0.45f
                b.setOnClickListener {
                    smelt(recipe) { ok ->
                        activity.runOnUiThread {
                            if (ok) {
                                SoundManager.playCraft()
                                Toast.makeText(activity, "Готово: ${recipe.outputName}",
                                    Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(activity, "Не хватает: ${recipe.input.displayName}",
                                    Toast.LENGTH_SHORT).show()
                            }
                            build()
                        }
                    }
                }
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                params.bottomMargin = activity.dp(8f)
                list.addView(b, params)
            }
            list.addView(TextView(activity).apply {
                text = "Печь работает без топлива. Слитки нужны для железных инструментов."
                setTextColor(Color.parseColor("#8FA6C8"))
                textSize = 13f
            })
        }
        build()

        AlertDialog.Builder(activity)
            .setTitle("🔥 Печь")
            .setView(root)
            .setPositiveButton("Закрыть", null)
            .show()
    }
}
