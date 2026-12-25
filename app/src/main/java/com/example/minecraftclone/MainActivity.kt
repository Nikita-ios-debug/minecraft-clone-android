package com.example.minecraftclone

import android.app.Activity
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
    private var runActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)

        surfaceView = GameSurfaceView(this)
        surfaceView.setEGLContextClientVersion(3)
        surfaceView.preserveEGLContextOnPause = true
        surfaceView.setEGLConfigChooser(8, 8, 8, 8, 24, 0)
        root.addView(surfaceView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT))

        joystick = JoystickView(this)
        val jsSize = 400
        val jsParams = FrameLayout.LayoutParams(jsSize, jsSize, Gravity.BOTTOM or Gravity.START)
        jsParams.setMargins(40, 0, 0, 80)
        root.addView(joystick, jsParams)

        inventory = InventoryView(this)
        val invParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.END)
        invParams.setMargins(0, 0, 20, 20)
        root.addView(inventory, invParams)

        hud = HudView(this)
        val hudParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT)
        root.addView(hud, hudParams)
        hud.isClickable = false
        hud.isFocusable = false

        val buttonSize = 180
        val jumpBtn = makeButton("⤒") { engine.player.jump(); SoundManager.playJump() }
        val jumpParams = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.BOTTOM or Gravity.END)
        jumpParams.setMargins(0, 0, 40, 280)
        root.addView(jumpBtn, jumpParams)

        val breakBtn = makeButton("⛏") { engine.breakBlock() }
        val breakParams = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.BOTTOM or Gravity.END)
        breakParams.setMargins(0, 0, 40, 480)
        root.addView(breakBtn, breakParams)

        val placeBtn = makeButton("🧱") { engine.placeBlock() }
        val placeParams = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.BOTTOM or Gravity.END)
        placeParams.setMargins(0, 0, 230, 280)
        root.addView(placeBtn, placeParams)

        val runBtn = makeButton("🏃") {
            runActive = !runActive
            engine.setRunMode(runActive)
        }
        val runParams = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.TOP or Gravity.END)
        runParams.setMargins(0, 60, 40, 0)
        root.addView(runBtn, runParams)

        val homeBtn = makeButton("🏠") { engine.teleportToSpawn() }
        val homeParams = FrameLayout.LayoutParams(buttonSize, buttonSize, Gravity.TOP or Gravity.END)
        homeParams.setMargins(0, 260, 40, 0)
        root.addView(homeBtn, homeParams)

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

        Thread {
            engine.initialize()
            runOnUiThread {
                surfaceView.onResume()
            }
        }.start()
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