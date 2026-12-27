package com.example.minecraftclone

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.window.OnBackInvokedDispatcher

class MainActivity : Activity() {

    private lateinit var surfaceView: GameSurfaceView
    private lateinit var engine: GameEngine
    private lateinit var joystickLeft: JoystickView
    private lateinit var joystickRight: JoystickView
    private lateinit var inventory: InventoryView
    private lateinit var hud: HudView
    private lateinit var root: FrameLayout
    private lateinit var pauseOverlay: PauseOverlay
    private lateinit var jumpBtn: Button
    private lateinit var breakBtn: Button
    private lateinit var placeBtn: Button
    private lateinit var runBtn: Button
    private lateinit var homeBtn: Button
    private lateinit var craftBtn: Button
    private lateinit var pauseBtn: Button
    private var runActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setupEdgeToEdge()
        SoundManager.init(this)

        val world = WorldStore.current(this)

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
        engine = GameEngine(this, surfaceView, joystickLeft, inventory, hud,
            world.id, world.seed)

        jumpBtn = makeButton("⤒") {
            surfaceView.queueEvent { engine.player.jump() }
            SoundManager.playJump()
        }
        // Block changes touch world data and GL buffers, so they run on the GL thread.
        breakBtn = makeButton("⛏")
        // The break button works while it is held: cracks grow, then the block falls.
        breakBtn.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> surfaceView.queueEvent { engine.beginBreak() }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    surfaceView.queueEvent { engine.endBreak() }
            }
            true
        }
        placeBtn = makeButton("🧱") { surfaceView.queueEvent { engine.placeBlock() } }
        runBtn = makeButton("🏃") {
            runActive = !runActive
            engine.setRunMode(runActive)
            runBtn.alpha = if (runActive) 1f else 0.6f
        }
        homeBtn = makeButton("🏠") { surfaceView.queueEvent { engine.teleportToSpawn() } }
        craftBtn = makeButton("🔨") { openCraft() }
        pauseBtn = makeButton("☰") { showPause() }

        root.addView(jumpBtn)
        root.addView(breakBtn)
        root.addView(placeBtn)
        root.addView(runBtn)
        root.addView(homeBtn)
        root.addView(craftBtn)
        root.addView(pauseBtn)

        val crosshair = TextView(this).apply {
            text = "+"
            textSize = 30f
            setTextColor(android.graphics.Color.WHITE)
            gravity = Gravity.CENTER
            setShadowLayer(3f, 1f, 1f, android.graphics.Color.BLACK)
        }
        root.addView(crosshair, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))

        pauseOverlay = PauseOverlay(this)
        pauseOverlay.onResume = { hidePause() }
        pauseOverlay.onSave = {
            saveNow()
            android.widget.Toast.makeText(this, "Мир сохранён", android.widget.Toast.LENGTH_SHORT).show()
        }
        pauseOverlay.onSettings = {
            SettingsDialog.show(this) { applySettings() }
        }
        pauseOverlay.onMenu = { saveAndExit() }
        root.addView(pauseOverlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        setContentView(root)

        engine.setLookJoystick(joystickRight)
        surfaceView.setRenderer(engine)

        layoutForOrientation()
        applySettings()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) { togglePause() }
        }

        Thread {
            engine.initialize()
            runOnUiThread { surfaceView.onResume() }
        }.start()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) togglePause()
    }

    private fun togglePause() {
        if (pauseOverlay.isPaused) hidePause() else showPause()
    }

    private fun showPause() {
        surfaceView.queueEvent { engine.endBreak() }
        pauseOverlay.showPause()
    }

    private fun hidePause() {
        pauseOverlay.hidePause()
    }

    private fun openCraft() {
        CraftDialog.show(
            this,
            { type -> engine.blockCounts.get(type.id) },
            { recipe, done -> engine.craft(recipe, done) }
        )
    }

    private fun applySettings() {
        if (!::engine.isInitialized) return
        engine.sensitivity = Settings.sensitivity(this)
        SoundManager.enabled = Settings.sound(this)
    }

    private fun saveNow() {
        if (!::engine.isInitialized || !engine.isReady) return
        val t = Thread { engine.saveWorld() }
        t.start()
        try {
            t.join(800)
        } catch (_: InterruptedException) {
        }
    }

    private fun saveAndExit() {
        saveNow()
        finish()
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

    // All sizes in dp. The controls sit in the corners and leave the middle free.
    private fun layoutForOrientation() {
        val shortSide = minOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        val screenDp = (shortSide / resources.displayMetrics.density).toInt()

        val jsDp = (screenDp * 0.36f).toInt().coerceIn(140, 240)
        val js = dp(jsDp.toFloat())

        joystickLeft.layoutParams = FrameLayout.LayoutParams(js, js, Gravity.BOTTOM or Gravity.START).apply {
            setMargins(dp(16f), 0, 0, dp(14f))
        }
        joystickRight.layoutParams = FrameLayout.LayoutParams(js, js, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, dp(16f), dp(14f))
        }

        inventory.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = dp(10f)
        }

        val action = dp(54f)
        val edge = dp(18f)
        val aboveJoystick = js + dp(22f)

        breakBtn.layoutParams = FrameLayout.LayoutParams(action, action, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, edge, aboveJoystick)
        }
        placeBtn.layoutParams = FrameLayout.LayoutParams(action, action, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, edge + action + dp(10f), aboveJoystick)
        }
        jumpBtn.layoutParams = FrameLayout.LayoutParams(action, action, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, edge + (action + dp(10f)) * 2, aboveJoystick)
        }

        val top = dp(14f)
        val topSize = dp(44f)
        pauseBtn.layoutParams = FrameLayout.LayoutParams(topSize, topSize, Gravity.TOP or Gravity.END).apply {
            setMargins(0, top, dp(12f), 0)
        }
        craftBtn.layoutParams = FrameLayout.LayoutParams(topSize, topSize, Gravity.TOP or Gravity.END).apply {
            setMargins(0, top, dp(12f) + topSize + dp(8f), 0)
        }
        runBtn.layoutParams = FrameLayout.LayoutParams(topSize, topSize, Gravity.TOP or Gravity.END).apply {
            setMargins(0, top, dp(12f) + (topSize + dp(8f)) * 2, 0)
        }
        homeBtn.layoutParams = FrameLayout.LayoutParams(topSize, topSize, Gravity.TOP or Gravity.END).apply {
            setMargins(0, top, dp(12f) + (topSize + dp(8f)) * 3, 0)
        }

        hud.post { hud.invalidate() }
        root.requestLayout()
    }

    private fun makeButton(text: String, onClick: () -> Unit = {}): Button {
        return Button(this).apply {
            this.text = text
            setTextColor(android.graphics.Color.WHITE)
            textSize = 24f
            isAllCaps = false
            stateListAnimator = null
            minHeight = 0
            minimumHeight = 0
            background = rounded(android.graphics.Color.argb(150, 20, 34, 54), 14f,
                android.graphics.Color.argb(150, 140, 200, 255), 1.5f)
            setOnClickListener { onClick() }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::surfaceView.isInitialized) surfaceView.onResume()
        applySettings()
    }

    override fun onPause() {
        super.onPause()
        if (::surfaceView.isInitialized) surfaceView.onPause()
        // Save on a worker thread, but wait for it a short time, so the data is
        // not lost when Android kills the process after onPause.
        saveNow()
    }
}
