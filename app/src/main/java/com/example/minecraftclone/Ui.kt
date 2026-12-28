package com.example.minecraftclone

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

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

fun Context.toast(text: CharSequence) {
    Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
}

// Full screen without the system bars. Shared by the menu and the game.
fun Activity.applyImmersive() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        window.setDecorFitsSystemWindows(false)
        window.insetsController?.let {
            it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    } else {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
    }
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
}
