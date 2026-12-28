package com.example.minecraftclone

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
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
    private lateinit var toolBtn: Button
    private lateinit var furnaceBtn: Button
    private lateinit var pauseBtn: Button
    private var runActive = false
    private var worldName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        applyImmersive()
        CrashLog.install(this)
        SoundManager.init(this)

        val world = WorldStore.current(this)
        worldName = world.name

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
        engine.worldName = world.name

        jumpBtn = makeButton("⤒", "Прыжок") {
            // The sound plays only when the jump really started.
            surfaceView.queueEvent { if (engine.player.jump()) SoundManager.playJump() }
        }
        // Block changes touch world data and GL buffers, so they run on the GL thread.
        breakBtn = makeButton("⛏", "Сломать блок")
        // The break button works while it is held: cracks grow, then the block falls.
        breakBtn.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    breakBtn.alpha = 0.6f
                    surfaceView.queueEvent { engine.beginBreak() }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    breakBtn.alpha = 1f
                    surfaceView.queueEvent { engine.endBreak() }
                }
            }
            true
        }
        placeBtn = makeButton("🧱", "Поставить блок") { surfaceView.queueEvent { engine.placeBlock() } }
        runBtn = makeButton("🏃", "Бег") {
            runActive = !runActive
            engine.setRunMode(runActive)
            runBtn.alpha = if (runActive) 1f else 0.6f
        }
        homeBtn = makeButton("🏠", "На спавн") { surfaceView.queueEvent { engine.teleportToSpawn() } }
        craftBtn = makeButton("🔨", "Крафт") { openCraft() }
        toolBtn = makeButton("🛠", "Инструменты") { openTools() }
        furnaceBtn = makeButton("🔥", "Печь") { openFurnace() }
        pauseBtn = makeButton("☰", "Пауза") { showPause() }

        root.addView(jumpBtn)
        root.addView(breakBtn)
        root.addView(placeBtn)
        root.addView(runBtn)
        root.addView(homeBtn)
        root.addView(craftBtn)
        root.addView(toolBtn)
        root.addView(furnaceBtn)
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
            toast("Мир сохранён")
        }
        pauseOverlay.onSettings = {
            SettingsDialog.show(this) { applySettings() }
        }
        pauseOverlay.onHelp = { HelpDialog.show(this) }
        pauseOverlay.onStats = {
            SoundManager.playClick()
            val text = if (::engine.isInitialized) engine.statsText() else "Мир ещё не готов"
            android.app.AlertDialog.Builder(this)
                .setTitle("📊 Статистика")
                .setMessage(text)
                .setPositiveButton("Закрыть", null)
                .show()
        }
        pauseOverlay.onHome = {
            // Ask first: the home button sits next to the other buttons.
            android.app.AlertDialog.Builder(this)
                .setTitle("🏠 На спавн")
                .setMessage("Вернуться на точку спавна?")
                .setPositiveButton("Вернуться") { _, _ ->
                    surfaceView.queueEvent { engine.teleportToSpawn() }
                    hidePause()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
        pauseOverlay.onMenu = { saveAndExit() }
        root.addView(pauseOverlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // Tapping a block in the inventory shows its name.
        inventory.onSelect = { type ->
            SoundManager.playClick()
            toast(type.displayName)
        }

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
        // The game stops while the pause screen is open.
        engine.setPaused(true)
        // Sprint is a held state: do not keep it after the pause.
        runActive = false
        engine.setRunMode(false)
        runBtn.alpha = 0.6f
        // A stick pushed before the pause must not stay pushed.
        joystickLeft.reset()
        joystickRight.reset()
        pauseOverlay.setInfo(engine.pauseInfo())
        pauseOverlay.showPause()
    }

    private fun hidePause() {
        pauseOverlay.hidePause()
        joystickLeft.reset()
        joystickRight.reset()
        engine.setPaused(false)
    }

    private fun openCraft() {
        CraftDialog.show(
            this,
            { type -> engine.blockCounts.get(type.id) },
            { recipe, done -> engine.craft(recipe, done) },
            { type -> engine.itemCount(type) },
            { recipe, done -> engine.craftTool(recipe, done) }
        )
    }

    // The tool bag: pick the tool for the hand.
    private fun openTools() {
        ToolsDialog.show(
            this,
            { type -> engine.itemCount(type) },
            { type -> engine.durabilityOf(type) },
            engine.heldTool,
            { type -> engine.selectTool(type) }
        )
    }

    // Only an aimed furnace opens: the block itself is the work place.
    private fun openFurnace() {
        if (engine.targetBlockType != BlockType.FURNACE) {
            toast("Наведите прицел на печь")
            return
        }
        FurnaceDialog.show(
            this,
            { type -> engine.blockCounts.get(type.id) },
            { type -> engine.itemCount(type) },
            { recipe, done -> engine.smelt(recipe, done) }
        )
    }

    // Every setting takes effect at once, without a restart.
    private fun applySettings() {
        if (!::engine.isInitialized) return
        engine.sensitivity = Settings.sensitivity(this)
        engine.setQuality(Settings.quality(this))
        engine.applyFov(Settings.fov(this))
        engine.invertY = Settings.invertY(this)
        engine.showHud = Settings.showHud(this)
        engine.showFps = Settings.showFps(this)
        engine.showCoords = Settings.showCoords(this)
        engine.creative = Settings.creative(this)
        engine.autoSave = Settings.autoSave(this)
        engine.setDayMinutes(Settings.dayMinutes(this))
        SoundManager.enabled = Settings.sound(this)
        SoundManager.volume = Settings.volume(this)
        SoundManager.musicVolume = Settings.musicVolume(this)
        SoundManager.applyMusicVolume()
        Vibrate.enabled = Settings.vibration(this)
        engine.autoJump = Settings.autoJump(this)
        engine.enemiesEnabled = Settings.enemies(this)
        engine.setRenderDistance(Settings.renderDistance(this))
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

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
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
        toolBtn.layoutParams = FrameLayout.LayoutParams(topSize, topSize, Gravity.TOP or Gravity.END).apply {
            setMargins(0, top, dp(12f) + (topSize + dp(8f)) * 4, 0)
        }
        furnaceBtn.layoutParams = FrameLayout.LayoutParams(topSize, topSize, Gravity.TOP or Gravity.END).apply {
            setMargins(0, top, dp(12f) + (topSize + dp(8f)) * 5, 0)
        }

        hud.post { hud.invalidate() }
        root.requestLayout()
    }

    private fun makeButton(text: String, description: String, onClick: () -> Unit = {}): Button {
        return Button(this).apply {
            this.text = text
            contentDescription = description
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
        if (::joystickLeft.isInitialized) joystickLeft.reset()
        if (::joystickRight.isInitialized) joystickRight.reset()
        applySettings()
    }

    override fun onPause() {
        super.onPause()
        if (::surfaceView.isInitialized) surfaceView.onPause()
        // Save on a worker thread, but wait for it a short time, so the data is
        // not lost when Android kills the process after onPause.
        saveNow()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::engine.isInitialized) {
            engine.shutdown()
        }
        SoundManager.release()
    }
}
