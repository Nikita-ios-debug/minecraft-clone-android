package com.example.minecraftclone

import android.app.Activity
import android.content.res.Configuration
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var surfaceView: GameSurfaceView
    private lateinit var engine: GameEngine
    private lateinit var joystick: JoystickView
    private lateinit var inventory: InventoryView
    private lateinit var hud: HudView
    private lateinit var root: FrameLayout
    private lateinit var jumpBtn: Button
    private lateinit var breakBtn: Button
    private lateinit var placeBtn: Button
    private lateinit var runBtn: Button
    private lateinit var homeBtn: Button
    private var runActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        root = FrameLayout(this)

        surfaceView = GameSurfaceView(this)
        surfaceView.setEGLContextClientVersion(3)
        surfaceView.preserveEGLContextOnPause = true
        surfaceView.setEGLConfigChooser(8, 8, 8, 8, 24, 0)
        root.addView(surfaceView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT))

        joystick = JoystickView(this)
        root.addView(joystick)

        inventory = InventoryView(this)
        root.addView(inventory)

        hud = HudView(this)
        root.addView(hud, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT))
        hud.isClickable = false
        hud.isFocusable = false

        jumpBtn = makeButton("⤒") { engine.player.jump(); SoundManager.playJump() }
        breakBtn = makeButton("⛏") { engine.breakBlock() }
        placeBtn = makeButton("🧱") { engine.placeBlock() }
        runBtn = makeButton("🏃") {
            runActive = !runActive
            engine.setRunMode(runActive)
        }
        homeBtn = makeButton("🏠") { engine.teleportToSpawn() }

        root.addView(jumpBtn)
        root.addView(breakBtn)
        root.addView(placeBtn)
        root.addView(runBtn)
        root.addView(homeBtn)

        val crosshair = TextView(this).apply {
            text = "+"
            textSize = 32f
            setTextColor(android.graphics.Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(crosshair, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            Gravity.CENTER))

        setContentView(root)

        engine = GameEngine(this, surfaceView, joystick, inventory, hud)
        surfaceView.engine = engine
        surfaceView.setRenderer(engine)

        layoutForOrientation(resources.configuration.orientation)

        Thread {
            engine.initialize()
            runOnUiThread {
                surfaceView.onResume()
            }
        }.start()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        layoutForOrientation(newConfig.orientation)
    }

    private fun layoutForOrientation(orientation: Int) {
        val w = resources.displayMetrics.widthPixels
        val h = resources.displayMetrics.heightPixels
        val shortSide = minOf(w, h)

        val jsSize = (shortSide * 0.42f).toInt().coerceIn(240, 480)
        val jsParams = FrameLayout.LayoutParams(jsSize, jsSize, Gravity.BOTTOM or Gravity.START)
        jsParams.setMargins(40, 0, 0, 60)
        joystick.layoutParams = jsParams

        val invParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.END)
        invParams.setMargins(0, 0, 20, 20)
        inventory.layoutParams = invParams

        val buttonSize = (shortSide * 0.16f).toInt().coerceIn(110, 200)
        val margin = 30

        val jumpParams = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.BOTTOM or Gravity.END)
        jumpParams.setMargins(0, 0, margin, (buttonSize * 1.4f).toInt() + margin)
        jumpBtn.layoutParams = jumpParams

        val breakParams = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.BOTTOM or Gravity.END)
        breakParams.setMargins(0, 0, margin, (buttonSize * 2.6f).toInt() + margin)
        breakBtn.layoutParams = breakParams

        val placeParams = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.BOTTOM or Gravity.END)
        placeParams.setMargins(0, 0, (buttonSize * 1.3f).toInt() + margin, (buttonSize * 1.4f).toInt() + margin)
        placeBtn.layoutParams = placeParams

        val topY = 80
        val runParams = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.TOP or Gravity.END)
        runParams.setMargins(0, topY, margin, 0)
        runBtn.layoutParams = runParams

        val homeParams = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.TOP or Gravity.END)
        homeParams.setMargins(0, topY + buttonSize + 20, margin, 0)
        homeBtn.layoutParams = homeParams

        hud.post { hud.invalidate() }
        joystick.requestLayout()
        inventory.requestLayout()
        jumpBtn.requestLayout()
        breakBtn.requestLayout()
        placeBtn.requestLayout()
        runBtn.requestLayout()
        homeBtn.requestLayout()
        root.requestLayout()

        _ = orientation
    }

    private fun makeButton(text: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            this.text = text
            textSize = 28f
            alpha = 0.6f
            setOnClickListener { onClick() }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::surfaceView.isInitialized) surfaceView.onResume()
    }

    override fun onPause() {
        super.onPause()
        if (::surfaceView.isInitialized) surfaceView.onPause()
        if (::engine.isInitialized) engine.saveWorld()
    }
}