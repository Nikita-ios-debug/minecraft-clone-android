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
    private lateinit var joystickLeft: JoystickView
    private lateinit var joystickRight: JoystickView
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
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        joystickLeft = JoystickView(this)
        root.addView(joystickLeft)

        joystickRight = JoystickView(this)
        root.addView(joystickRight)

        inventory = InventoryView(this)
        root.addView(inventory)

        hud = HudView(this)
        root.addView(hud, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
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
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))

        setContentView(root)

        engine = GameEngine(this, surfaceView, joystickLeft, inventory, hud)
        engine.setLookJoystick(joystickRight)
        surfaceView.engine = engine
        surfaceView.setRenderer(engine)

        layoutForOrientation(resources.configuration.orientation)

        Thread {
            engine.initialize()
            runOnUiThread { surfaceView.onResume() }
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

        val jsSize = (shortSide * 0.40f).toInt().coerceIn(220, 460)

        val jsL = FrameLayout.LayoutParams(jsSize, jsSize, Gravity.BOTTOM or Gravity.START)
        jsL.setMargins(40, 0, 0, 60)
        joystickLeft.layoutParams = jsL

        val jsR = FrameLayout.LayoutParams(jsSize, jsSize, Gravity.BOTTOM or Gravity.END)
        jsR.setMargins(0, 0, 40, 220)
        joystickRight.layoutParams = jsR

        val inv = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.END)
        inv.setMargins(0, 0, 20, 20)
        inventory.layoutParams = inv

        val buttonSize = (shortSide * 0.13f).toInt().coerceIn(100, 170)
        val margin = 30

        val jump = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.BOTTOM or Gravity.END)
        jump.setMargins(0, 0, margin, (jsSize * 0.9f).toInt() + 220)
        jumpBtn.layoutParams = jump

        val brk = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.BOTTOM or Gravity.END)
        brk.setMargins(0, 0, margin, (jsSize * 1.4f).toInt() + 220)
        breakBtn.layoutParams = brk

        val plc = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.BOTTOM or Gravity.END)
        plc.setMargins(0, 0, (jsSize * 0.9f).toInt() + margin, (jsSize * 0.9f).toInt() + 220)
        placeBtn.layoutParams = plc

        val topY = 80
        val run = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.TOP or Gravity.END)
        run.setMargins(0, topY, margin, 0)
        runBtn.layoutParams = run

        val home = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.TOP or Gravity.END)
        home.setMargins(0, topY + buttonSize + 20, margin, 0)
        homeBtn.layoutParams = home

        hud.post { hud.invalidate() }
        root.requestLayout()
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