package com.example.minecraftclone

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.widget.Button
import android.widget.TextView

fun Context.dp(value: Float): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

// Rounded panel or button background.
fun Context.rounded(fill: Int, radiusDp: Float, stroke: Int = 0, strokeDp: Float = 0f): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(fill)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != 0) setStroke(dp(strokeDp).coerceAtLeast(1), stroke)
    }

// Button used by the menu, the pause screen and the crafting screen.
fun Context.panelButton(
    text: CharSequence,
    fill: Int = Color.rgb(46, 58, 79),
    textSizeSp: Float = 18f
): Button = Button(this).apply {
    this.text = text
    setTextColor(Color.WHITE)
    textSize = textSizeSp
    isAllCaps = false
    stateListAnimator = null
    minHeight = 0
    minimumHeight = 0
    background = rounded(fill, 14f, Color.argb(150, 150, 205, 255), 1.5f)
    setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
}

fun Context.titleText(text: CharSequence, sizeSp: Float): TextView = TextView(this).apply {
    this.text = text
    setTextColor(Color.WHITE)
    textSize = sizeSp
    gravity = android.view.Gravity.CENTER
    setPadding(0, 0, 0, dp(10f))
}
