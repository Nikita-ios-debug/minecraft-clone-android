package com.example.minecraftclone

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

// One colour set for every screen, so the whole app looks the same.
object Palette {
    val DEEP: Int = 0xFF08101F.toInt()
    val CARD: Int = 0xF20E1B31.toInt()
    val CARD_SOFT: Int = 0xCC152A45.toInt()
    val CHIP: Int = 0xB30B1626.toInt()
    val STROKE: Int = 0x6675C3FF.toInt()
    val TEXT: Int = 0xFFFFFFFF.toInt()
    val TEXT_DIM: Int = 0xFF9DB4D2.toInt()
    val ACCENT: Int = 0xFF2FBF62.toInt()
    val BLUE: Int = 0xFF2C6FB7.toInt()
    val DANGER: Int = 0xFFB93B3B.toInt()
    val BUTTON: Int = 0xB3122138.toInt()
    val BUTTON_PRESSED: Int = 0xE6264A78.toInt()
}

fun Context.dp(value: Float): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

// A darker copy of a colour, used for the pressed state of a button.
fun darken(color: Int, factor: Float = 0.76f): Int {
    val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
    val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
    val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
    return Color.argb(Color.alpha(color), r, g, b)
}

// Rounded panel or button background.
fun Context.rounded(fill: Int, radiusDp: Float, stroke: Int = 0, strokeDp: Float = 0f): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(fill)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != 0) setStroke(dp(strokeDp).coerceAtLeast(1), stroke)
    }

// Fill for the normal state and a darker fill for the pressed state.
fun Context.pressable(
    fill: Int,
    pressed: Int = darken(fill),
    radiusDp: Float = 14f,
    stroke: Int = Palette.STROKE,
    strokeDp: Float = 1f
): StateListDrawable = StateListDrawable().apply {
    addState(intArrayOf(android.R.attr.state_pressed), rounded(pressed, radiusDp, stroke, strokeDp))
    addState(intArrayOf(android.R.attr.state_enabled), rounded(fill, radiusDp, stroke, strokeDp))
    addState(intArrayOf(), rounded(Color.argb(110, Color.red(fill), Color.green(fill), Color.blue(fill)),
        radiusDp, stroke, strokeDp))
}

// Button used by the menu, the pause screen and every dialog.
fun Context.panelButton(
    text: CharSequence,
    fill: Int = Palette.BLUE,
    textSizeSp: Float = 16f
): Button = Button(this).apply {
    this.text = text
    setTextColor(Palette.TEXT)
    textSize = textSizeSp
    isAllCaps = false
    stateListAnimator = null
    minWidth = 0
    minHeight = 0
    minimumWidth = 0
    minimumHeight = 0
    gravity = Gravity.CENTER
    includeFontPadding = false
    background = pressable(fill, darken(fill), 14f, Palette.STROKE, 1f)
    setPadding(dp(14f), dp(11f), dp(14f), dp(11f))
}

// Round button for the game controls. The icon is a text glyph.
fun Context.iconButton(icon: String, description: String, iconSizeSp: Float, fill: Int = Palette.BUTTON): Button =
    Button(this).apply {
        text = icon
        contentDescription = description
        setTextColor(Palette.TEXT)
        textSize = iconSizeSp
        isAllCaps = false
        stateListAnimator = null
        minWidth = 0
        minHeight = 0
        minimumWidth = 0
        minimumHeight = 0
        setPadding(0, 0, 0, 0)
        includeFontPadding = false
        background = pressable(fill, Palette.BUTTON_PRESSED, 100f, Palette.STROKE, 1.5f)
    }

fun Context.titleText(text: CharSequence, sizeSp: Float): TextView = TextView(this).apply {
    this.text = text
    setTextColor(Palette.TEXT)
    textSize = sizeSp
    gravity = Gravity.CENTER
    setPadding(0, 0, 0, dp(8f))
}

// The dark panel that holds a group of settings or buttons.
fun Context.card(radiusDp: Float = 22f): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = rounded(Palette.CARD, radiusDp, Palette.STROKE, 1.5f)
    setPadding(dp(18f), dp(16f), dp(18f), dp(16f))
}

// Small dim caption above a group of rows.
fun Context.sectionLabel(text: String): TextView = TextView(this).apply {
    this.text = text
    setTextColor(Palette.TEXT_DIM)
    textSize = 12f
    letterSpacing = 0.1f
    setPadding(0, dp(12f), 0, dp(6f))
}

// Number or state shown on the right side of a settings row.
fun Context.valueText(text: String): TextView = TextView(this).apply {
    this.text = text
    setTextColor(Palette.TEXT)
    textSize = 13f
    gravity = Gravity.CENTER
    background = rounded(Palette.CHIP, 10f, Palette.STROKE, 1f)
    setPadding(dp(10f), dp(3f), dp(10f), dp(3f))
}

// Every dialog uses the rounded dark theme, on every Android version.
fun Context.dialogBuilder(): AlertDialog.Builder =
    AlertDialog.Builder(ContextThemeWrapper(this, R.style.Theme_MinecraftClone_Dialog))

// A long dialog list must scroll on a small screen.
fun Context.scrollWrap(content: View): ScrollView = ScrollView(this).apply {
    isFillViewport = true
    addView(content)
}

// Full screen without the system bars, cutout allowed, shared by menu and game.
fun Activity.applyImmersive() {
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    // The window makes its decor view here. The insets controller needs it,
    // and this call can come before setContentView.
    val decor = window.decorView
    // Draw over the notch and the gesture bar area.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
    // No grey scrim behind the gesture bar (Android 10 and newer).
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isNavigationBarContrastEnforced = false
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        window.setDecorFitsSystemWindows(false)
        // Read the controller from the view: window.insetsController crashes
        // when the decor view is not ready yet.
        decor.windowInsetsController?.let {
            it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    } else {
        @Suppress("DEPRECATION")
        decor.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
    }
}

fun Context.toast(text: CharSequence) {
    Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
}
