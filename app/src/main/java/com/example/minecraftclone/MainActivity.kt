package com.example.minecraftclone

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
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

        setupEdgeToEdge()

        root = FrameLayout(this)

        surfaceView = GameSurfaceView(this)
        surfaceView.setEGLContextClientVersion(3)
        surfaceView.preserveEGLContextOnPause = true
        surfaceView.setEGLConfigChooser(8, 8, 8, 8, 24, 0)
        root.addView(surfaceView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        joystickLeft = JoystickView(this)
        root.addView(joystickLeft)

        inventory = InventoryView(this)
        root.addView(inventory)

        joystickRight = JoystickView(this)
        root.addView(joystickRight)

        hud = HudView(this)
        root.addView(hud, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        hud.isClickable = false
        hud.isFocusable = false

        // The engine exists before any button can be tapped.
        engine = GameEngine(this, surfaceView, joystickLeft, inventory, hud)

        // -1 means the player never picked a level: the engine then picks one by memory.
        val quality = getSharedPreferences("settings", MODE_PRIVATE).getInt("quality", -1)
        if (quality >= 0) engine.setQuality(quality)

        jumpBtn = makeButton("⤒") {
            surfaceView.queueEvent { engine.player.jump() }
            SoundManager.playJump()
        }
        // Block changes touch world data and GL buffers, so they run on the GL thread.
        breakBtn = makeButton("⛏") { surfaceView.queueEvent { engine.breakBlock() } }
        placeBtn = makeButton("🧱") { surfaceView.queueEvent { engine.placeBlock() } }
        runBtn = makeButton("🏃") {
            runActive = !runActive
            engine.setRunMode(runActive)
        }
        homeBtn = makeButton("🏠") { surfaceView.queueEvent { engine.teleportToSpawn() } }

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

        engine.setLookJoystick(joystickRight)
        surfaceView.setRenderer(engine)

        layoutForOrientation()

        Thread {
            engine.initialize()
            runOnUiThread { surfaceView.onResume() }
        }.start()
    }

    private fun setupEdgeToEdge() {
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

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) setupEdgeToEdge()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        layoutForOrientation()
    }

    // The same layout works in both orientations; the sizes follow the short side.
    private fun layoutForOrientation() {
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
        // Save on a worker thread, but wait for it a short time, so the data is
        // not lost when Android kills the process after onPause.
        if (::engine.isInitialized && engine.isReady) {
            val t = Thread { engine.saveWorld() }
            t.start()
            try {
                t.join(800)
            } catch (_: InterruptedException) {
            }
        }
    }
}
