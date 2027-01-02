package com.example.minecraftclone

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.input.InputManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowInsets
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
    private lateinit var allBlocksBtn: Button
    private lateinit var pauseBtn: Button
    private var runActive = false
    private val gamepad = GamepadInput()
    private val keyboardMouse = KeyboardMouseInput()
    private var kbBreakSent = false
    private var kbPlaceWas = false
    private var pointerCaptured = false
    private var padBreakKey = false
    private var padBreakSent = false
    private var padPlaceWas = false
    private var dpadUp = false
    private var dpadDown = false
    private var dpadLeft = false
    private var dpadRight = false
    // True when a gamepad is connected now, for the gamepad state check.
    private var gamepadConnected = false
    private var worldName = ""
    // Shown until the world is ready: the player always sees that the game works.
    private lateinit var loadingView: TextView
    // Shown over the game when a shader fails: the reason is on the screen.
    private lateinit var shaderErrorView: TextView
    // Space taken by the cutout and the system bars.
    private var insetLeft = 0
    private var insetTop = 0
    private var insetRight = 0
    private var insetBottom = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        applyImmersive()
        CrashLog.install(this)
        T.load(this)

        // The game needs OpenGL ES 3.0. On an older phone say so instead of
        // showing a black screen: the GL context cannot be created there.
        if (!supportsOpenGl3()) {
            CrashLog.note(this, T.t("Игра не запущена: телефон без OpenGL ES 3.0"))
            val message = TextView(this).apply {
                text = T.t("Телефон не поддерживает OpenGL ES 3.0.\nИгре нужна эта версия графики.")
                textSize = 18f
                gravity = Gravity.CENTER
                setTextColor(Palette.TEXT)
                setBackgroundColor(Palette.DEEP)
            }
            setContentView(message)
            return
        }
        SoundManager.init(this)

        val world = WorldStore.current(this)
        worldName = world.name

        root = FrameLayout(this)

        // The context version, the EGL config and preserveEGLContextOnPause are
        // set inside GameSurfaceView, before setRenderer starts the GL thread.
        surfaceView = GameSurfaceView(this)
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
        engine.gamepad = gamepad
        engine.keyboardMouse = keyboardMouse

        jumpBtn = makeButton("⤒", T.t("Прыжок")) {
            // The sound plays only when the jump really started.
            surfaceView.queueEvent { if (engine.player.jump()) SoundManager.playJump() }
        }
        // Block changes touch world data and GL buffers, so they run on the GL thread.
        breakBtn = makeButton("⛏", T.t("Сломать блок"))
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
        placeBtn = makeButton("🧱", T.t("Поставить блок")) { surfaceView.queueEvent { engine.placeBlock() } }
        runBtn = makeButton("🏃", T.t("Бег")) { toggleRun() }
        homeBtn = makeButton("🏠", T.t("На спавн")) { surfaceView.queueEvent { engine.teleportToSpawn() } }
        craftBtn = makeButton("🔨", T.t("Крафт")) { openCraft() }
        toolBtn = makeButton("🛠", T.t("Инструменты")) { openTools() }
        furnaceBtn = makeButton("🔥", T.t("Печь")) { openFurnace() }
        allBlocksBtn = makeButton("🎒", T.t("Все блоки")) { openAllBlocks() }
        pauseBtn = makeButton("☰", T.t("Пауза")) { showPause() }

        root.addView(jumpBtn)
        root.addView(breakBtn)
        root.addView(placeBtn)
        root.addView(runBtn)
        root.addView(homeBtn)
        root.addView(craftBtn)
        root.addView(toolBtn)
        root.addView(furnaceBtn)
        root.addView(allBlocksBtn)
        root.addView(pauseBtn)

        val crosshair = TextView(this).apply {
            text = "+"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setShadowLayer(4f, 1f, 1f, Color.BLACK)
        }
        root.addView(crosshair, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))

        pauseOverlay = PauseOverlay(this)
        pauseOverlay.onResume = { hidePause() }
        pauseOverlay.onSave = {
            saveNow()
            toast(T.t("Мир сохранён"))
        }
        pauseOverlay.onSettings = {
            SettingsDialog.show(this) { applySettings() }
        }
        pauseOverlay.onHelp = { HelpDialog.show(this) }
        pauseOverlay.onStats = {
            SoundManager.playClick()
            val text = if (::engine.isInitialized) engine.statsText() else T.t("Мир ещё не готов")
            dialogBuilder()
                .setTitle(T.t("📊 Статистика"))
                .setMessage(text)
                .setPositiveButton(T.t("Закрыть"), null)
                .show()
        }
        pauseOverlay.onHome = {
            // Ask first: the home button sits next to the other buttons.
            dialogBuilder()
                .setTitle(T.t("🏠 На спавн"))
                .setMessage(T.t("Вернуться на точку спавна?"))
                .setPositiveButton(T.t("Вернуться")) { _, _ ->
                    surfaceView.queueEvent { engine.teleportToSpawn() }
                    hidePause()
                }
                .setNegativeButton(T.t("Отмена"), null)
                .show()
        }
        pauseOverlay.onMenu = { saveAndExit() }
        pauseOverlay.onLog = { CrashLog.share(this) }
        root.addView(pauseOverlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // Tapping a block in the inventory shows its name.
        inventory.onSelect = { type ->
            SoundManager.playClick()
            toast(type.displayName)
        }

        setContentView(root)

        // Mouse: the pointer is captured in the game, so the view turns all the time.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            surfaceView.isFocusable = true
            surfaceView.isFocusableInTouchMode = true
            surfaceView.setOnCapturedPointerListener { _, event ->
                if (!pauseOverlay.isPaused) {
                    keyboardMouse.addMouseLook(event)
                    keyboardMouse.setButtons(event.buttonState)
                    syncMouseButtons()
                }
                true
            }
        }

        // The cutout and the gesture bar change the free space: lay out again.
        root.setOnApplyWindowInsetsListener { _, insets -> readInsets(insets); insets }

        engine.setLookJoystick(joystickRight)
        surfaceView.setRenderer(engine)

        layoutForOrientation()
        applySettings()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) { togglePause() }
        }

        loadingView = TextView(this).apply {
            text = T.t("Загрузка мира…") + "\n$worldName"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Palette.TEXT)
            setBackgroundColor(Palette.DEEP)
        }
        root.addView(loadingView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        Thread {
            var error: String? = null
            try {
                engine.initialize()
            } catch (e: Exception) {
                error = "${e.javaClass.simpleName}: ${e.message}"
                CrashLog.note(this, "World load failed: $error")
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                surfaceView.onResume()
                // The save names the selected block. A View must be changed on
                // the UI thread, not on the load thread.
                val savedSelected = engine.takeSavedSelected()
                if (savedSelected >= 0) inventory.selectedIndex = savedSelected
                if (engine.isReady) loadingView.visibility = ViewGroup.GONE
                else loadingView.text = T.t("Мир не загрузился") + "\n" +
                    (error ?: T.t("неизвестная ошибка"))
            }
        }.start()

        // The shader error sits on top of the picture. It is easy to read on
        // the sky, and it stays while a broken shader is retried.
        shaderErrorView = TextView(this).apply {
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(255, 215, 130))
            setBackgroundColor(Color.argb(215, 0, 0, 0))
            setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
            maxLines = 14
            ellipsize = android.text.TextUtils.TruncateAt.END
            visibility = ViewGroup.GONE
            isClickable = false
            isFocusable = false
        }
        // Below the pause menu: the menu covers the error, the game does not.
        root.addView(shaderErrorView, root.indexOfChild(pauseOverlay), FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START))
        // The message is written on the GL thread, so read it here again and again.
        val shaderWatch = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed) return
                val error = if (::engine.isInitialized) engine.shaderError else null
                // A frame without any drawn triangle says its own reason here.
                val status = if (::engine.isInitialized) engine.statusLine else null
                val message = error ?: status
                if (message == null) {
                    shaderErrorView.visibility = ViewGroup.GONE
                } else {
                    val text = message + T.t("\nЖурнал: пауза → 📄 Отправить лог")
                    if (shaderErrorView.text?.toString() != text) shaderErrorView.text = text
                    shaderErrorView.visibility = ViewGroup.VISIBLE
                }
                root.postDelayed(this, 700)
            }
        }
        root.postDelayed(shaderWatch, 700)

        // No frame in 15 seconds: the GL context did not start. 15 seconds is
        // short for a slow phone, so a slow start makes no false message.
        root.postDelayed({
            if (engine.framesDrawn == 0 && !isFinishing) {
                CrashLog.note(this, "Нет кадров за 15 с, EGL-конфиг: ${GameSurfaceView.chosenConfigInfo}")
                loadingView.visibility = ViewGroup.VISIBLE
                loadingView.text = T.t("OpenGL не запустился\nТелефону нужна поддержка OpenGL ES 3.0")
            }
        }, 15000)
    }

    // OpenGL ES 3.0: 0x30000. Old phones report 0x20000 or less.
    private fun supportsOpenGl3(): Boolean {
        return try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val version = am.deviceConfigurationInfo.reqGlEsVersion
            // 0 means "unknown": let the game try instead of blocking it.
            version == 0 || version >= 0x30000
        } catch (_: Exception) {
            true
        }
    }

    // Read the size of the cutout and the system bars on every Android version.
    private fun readInsets(insets: WindowInsets) {
        val left: Int
        val top: Int
        val right: Int
        val bottom: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            left = bars.left
            top = bars.top
            right = bars.right
            bottom = bars.bottom
        } else {
            @Suppress("DEPRECATION")
            left = insets.systemWindowInsetLeft
            @Suppress("DEPRECATION")
            top = insets.systemWindowInsetTop
            @Suppress("DEPRECATION")
            right = insets.systemWindowInsetRight
            @Suppress("DEPRECATION")
            bottom = insets.systemWindowInsetBottom
        }
        if (left != insetLeft || top != insetTop || right != insetRight || bottom != insetBottom) {
            insetLeft = left
            insetTop = top
            insetRight = right
            insetBottom = bottom
            layoutForOrientation()
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) togglePause()
    }

    private fun togglePause() {
        if (pauseOverlay.isPaused) hidePause() else showPause()
    }

    private fun toggleRun() {
        runActive = !runActive
        engine.setRunMode(runActive)
        runBtn.alpha = if (runActive) 1f else 0.6f
    }

    // Gamepad sticks and triggers arrive as generic motion events.
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        // A mouse in the game captures the pointer: the cursor hides and the view turns.
        if (KeyboardMouseInput.isMouse(event)) {
            if (!pauseOverlay.isPaused) captureMouse()
            return true
        }
        if (GamepadInput.isGamepad(event)) {
            if (gamepad.onMotion(event)) {
                if (!pauseOverlay.isPaused) syncGamepadTriggers()
                return true
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    // Buttons and the d-pad of a gamepad arrive as key events.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (GamepadInput.isGamepad(event) && handleGamepadKey(event)) return true
        if (KeyboardMouseInput.isKeyboard(event) && handleKeyboardKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    // Keyboard: WASD or arrows walk, Space jumps, Shift runs, Tab picks the next block.
    private fun handleKeyboardKey(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        val up = event.action == KeyEvent.ACTION_UP
        if (!down && !up) return false
        val code = event.keyCode
        val first = event.repeatCount == 0
        // On the pause screen the keys must not hit the game. Escape closes the pause.
        if (pauseOverlay.isPaused) {
            if (code == KeyEvent.KEYCODE_ESCAPE && down && first) {
                togglePause()
                return true
            }
            return false
        }
        if (keyboardMouse.setKey(code, down)) return true
        return when (code) {
            KeyEvent.KEYCODE_SPACE -> {
                // In water a held Space keeps swimming up.
                if (down && (first || event.repeatCount % 4 == 0)) {
                    surfaceView.queueEvent { if (engine.player.jump()) SoundManager.playJump() }
                }
                true
            }
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> {
                keyboardMouse.runHeld = down
                true
            }
            KeyEvent.KEYCODE_TAB -> {
                if (down && first) {
                    inventory.selectNext()
                    SoundManager.playClick()
                }
                true
            }
            KeyEvent.KEYCODE_ESCAPE -> {
                if (down && first) togglePause()
                true
            }
            else -> false
        }
    }

    // The mouse buttons: the left one breaks, the right one places a block.
    private fun syncMouseButtons() {
        val paused = pauseOverlay.isPaused
        val wantBreak = keyboardMouse.breakHeld && !paused
        if (wantBreak != kbBreakSent) {
            kbBreakSent = wantBreak
            if (wantBreak) surfaceView.queueEvent { engine.beginBreak() }
            else surfaceView.queueEvent { engine.endBreak() }
        }
        val place = keyboardMouse.placeHeld && !paused
        if (place && !kbPlaceWas) surfaceView.queueEvent { engine.placeBlock() }
        kbPlaceWas = place
    }

    private fun captureMouse() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            // Check the real state: the first request can fail before the window has focus.
            if (surfaceView.hasPointerCapture()) {
                pointerCaptured = true
                return
            }
            surfaceView.requestFocus()
            surfaceView.requestPointerCapture()
            pointerCaptured = surfaceView.hasPointerCapture()
        } catch (_: Exception) {
            pointerCaptured = false
        }
    }

    private fun releaseMouse() {
        pointerCaptured = false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !::surfaceView.isInitialized) return
        try {
            if (surfaceView.hasPointerCapture()) surfaceView.releasePointerCapture()
        } catch (_: Exception) {
        }
    }

    private fun handleGamepadKey(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        val up = event.action == KeyEvent.ACTION_UP
        if (!down && !up) return false
        val code = event.keyCode
        val first = event.repeatCount == 0

        // On the pause screen only Start works, the rest must not hit the game.
        if (pauseOverlay.isPaused) {
            return when (code) {
                KeyEvent.KEYCODE_BUTTON_START -> {
                    if (down && first) togglePause()
                    true
                }
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X,
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1,
                KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER -> true
                else -> false
            }
        }

        return when (code) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER -> {
                // In water a held A keeps swimming up.
                if (down && (first || event.repeatCount % 4 == 0)) {
                    surfaceView.queueEvent { if (engine.player.jump()) SoundManager.playJump() }
                }
                true
            }
            KeyEvent.KEYCODE_BUTTON_X -> {
                if (down) padBreakKey = true else if (up) padBreakKey = false
                updatePadBreak()
                true
            }
            KeyEvent.KEYCODE_BUTTON_B -> {
                if (down && first) surfaceView.queueEvent { engine.placeBlock() }
                true
            }
            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_THUMBL -> {
                if (down && first) toggleRun()
                true
            }
            KeyEvent.KEYCODE_BUTTON_L1 -> {
                if (down && first) {
                    inventory.selectPrevious()
                    SoundManager.playClick()
                }
                true
            }
            KeyEvent.KEYCODE_BUTTON_R1 -> {
                if (down && first) {
                    inventory.selectNext()
                    SoundManager.playClick()
                }
                true
            }
            KeyEvent.KEYCODE_BUTTON_START -> {
                if (down && first) togglePause()
                true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                dpadUp = down
                pushDpad()
                true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                dpadDown = down
                pushDpad()
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                dpadLeft = down
                pushDpad()
                true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                dpadRight = down
                pushDpad()
                true
            }
            else -> false
        }
    }

    private fun pushDpad() {
        val x = (if (dpadRight) 1f else 0f) - (if (dpadLeft) 1f else 0f)
        val y = (if (dpadDown) 1f else 0f) - (if (dpadUp) 1f else 0f)
        gamepad.setKeyDpad(x, y)
    }

    private fun resetDpad() {
        dpadUp = false; dpadDown = false; dpadLeft = false; dpadRight = false
        gamepad.setKeyDpad(0f, 0f)
    }

    // A plugged or unplugged gamepad: clear its buttons and tell the player.
    private fun resetGamepadState() {
        val wasBreaking = padBreakKey || padBreakSent
        padBreakKey = false
        padBreakSent = false
        padPlaceWas = false
        resetDpad()
        gamepad.reset()
        if (wasBreaking && ::surfaceView.isInitialized) {
            surfaceView.queueEvent { if (::engine.isInitialized) engine.endBreak() }
        }
    }

    // Check the gamepad connection again and show a message when it changed.
    private fun checkGamepadConnection() {
        GamepadInput.logInputDevices()
        val connected = GamepadInput.hasConnectedGamepad()
        if (connected == gamepadConnected) return
        gamepadConnected = connected
        resetGamepadState()
        toast(T.t(if (connected) "🎮 Геймпад подключён" else "🎮 Геймпад отключён"))
    }

    private val inputManager by lazy {
        getSystemService(Context.INPUT_SERVICE) as InputManager
    }
    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = checkGamepadConnection()
        override fun onInputDeviceRemoved(deviceId: Int) = checkGamepadConnection()
        override fun onInputDeviceChanged(deviceId: Int) = checkGamepadConnection()
    }

    // LT or X breaks, RT or B places.
    private fun syncGamepadTriggers() {
        updatePadBreak()
        val place = gamepad.triggerPlace
        if (place && !padPlaceWas) surfaceView.queueEvent { engine.placeBlock() }
        padPlaceWas = place
    }

    private fun updatePadBreak() {
        val want = padBreakKey || gamepad.triggerBreak
        if (want == padBreakSent) return
        padBreakSent = want
        if (want) surfaceView.queueEvent { engine.beginBreak() }
        else surfaceView.queueEvent { engine.endBreak() }
    }

    private fun showPause() {
        surfaceView.queueEvent { engine.endBreak() }
        releaseMouse()
        keyboardMouse.reset()
        kbBreakSent = false
        kbPlaceWas = false
        // The game stops while the pause screen is open.
        engine.setPaused(true)
        // Sprint is a held state: do not keep it after the pause.
        runActive = false
        engine.setRunMode(false)
        runBtn.alpha = 0.6f
        // A stick pushed before the pause must not stay pushed.
        joystickLeft.reset()
        joystickRight.reset()
        padBreakKey = false
        padBreakSent = false
        padPlaceWas = false
        resetDpad()
        gamepad.reset()
        pauseOverlay.setInfo(engine.pauseInfo())
        pauseOverlay.showPause()
    }

    private fun hidePause() {
        pauseOverlay.hidePause()
        joystickLeft.reset()
        joystickRight.reset()
        padBreakKey = false
        padBreakSent = false
        padPlaceWas = false
        resetDpad()
        gamepad.reset()
        keyboardMouse.reset()
        kbBreakSent = false
        kbPlaceWas = false
        engine.setPaused(false)
        if (!pauseOverlay.isPaused) captureMouse()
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

    // Every block of the game in one panel. The picked block goes into the
    // selected slot of the bottom row, so the row stays one line long.
    private fun openAllBlocks() {
        BlockPickerDialog.show(this, inventory.blockTypes, inventory.selectedType) { type ->
            inventory.putInSelectedSlot(type)
            toast(type.displayName)
        }
    }

    // Only an aimed furnace opens: the block itself is the work place.
    private fun openFurnace() {
        if (engine.targetBlockType != BlockType.FURNACE) {
            toast(T.t("Наведите прицел на печь"))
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
        // Ask the screen for the frame rate the player picked, and hold the
        // same rate in the game when the screen keeps its own mode.
        FrameRate.apply(this)
        engine.setFrameLimit(
            when (Settings.frameRate(this)) {
                0 -> 60
                1 -> 120
                else -> 0
            }
        )
        engine.sensitivity = Settings.sensitivity(this)
        engine.moveSensitivity = Settings.moveSensitivity(this)
        engine.padMoveSensitivity = Settings.padMoveSensitivity(this)
        engine.padLookSensitivity = Settings.padLookSensitivity(this)
        engine.mouseSensitivity = Settings.mouseSensitivity(this)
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
        applyImmersive()
        layoutForOrientation()
    }

    // The game is landscape only. Every button sits around a stick, like a gamepad:
    // the work buttons in a fan over the left stick, the action buttons in a
    // diamond over the right stick.
    private fun layoutForOrientation() {
        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels
        val shortDp = (minOf(screenW, metrics.heightPixels) / metrics.density).toInt()

        val stickDp = (shortDp * 0.34f).toInt().coerceIn(112, 176)
        val stick = dp(stickDp.toFloat())
        val gap = dp(10f)
        val bottom = dp(12f) + insetBottom
        val leftEdge = dp(14f) + insetLeft
        val rightEdge = dp(14f) + insetRight

        // Two sticks in the bottom corners.
        joystickLeft.layoutParams = FrameLayout.LayoutParams(stick, stick, Gravity.BOTTOM or Gravity.START).apply {
            setMargins(leftEdge, 0, 0, bottom)
        }
        joystickRight.layoutParams = FrameLayout.LayoutParams(stick, stick, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, rightEdge, bottom)
        }

        inventory.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = bottom + dp(4f)
        }

        val action = dp((shortDp * 0.15f).toInt().coerceIn(50, 68).toFloat())
        val small = (action * 0.88f).toInt()

        // Stick centres, measured from the bottom left corner of the screen.
        val leftCx = leftEdge + stick / 2
        val rightCx = screenW - rightEdge - stick / 2
        val cy = bottom + stick / 2

        // Craft, tools and furnace in a fan on the inner side of the left
        // stick, so the fan never leaves the screen.
        val radius = stick / 2 + gap + small / 2
        val fan = listOf(craftBtn to 0.0, toolBtn to 45.0, furnaceBtn to 90.0)
        for ((button, angle) in fan) {
            val rad = Math.toRadians(angle)
            val cx = leftCx + (radius * Math.cos(rad)).toInt()
            val by = cy + (radius * Math.sin(rad)).toInt()
            place(button, small, cx - small / 2, by - small / 2)
        }

        // Jump on top, run below, break on the right and place on the left,
        // all in a diamond over the right stick.
        val spread = (action * 0.62f).toInt()
        val diamondY = bottom + stick + gap + action / 2 + spread
        place(jumpBtn, action, rightCx - action / 2, diamondY + spread - action / 2)
        place(runBtn, action, rightCx - action / 2, diamondY - spread - action / 2)
        place(breakBtn, action, rightCx + spread - action / 2, diamondY - action / 2)
        place(placeBtn, action, rightCx - spread - action / 2, diamondY - action / 2)

        // The shader error keeps its place below the cutout, above the buttons.
        if (::shaderErrorView.isInitialized) {
            (shaderErrorView.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
                params.topMargin = dp(8f) + insetTop
                params.leftMargin = dp(8f) + insetLeft
                params.rightMargin = dp(8f) + insetRight
                shaderErrorView.layoutParams = params
            }
        }

        // Pause and home at the top right, below the cutout.
        val topEdge = dp(12f) + insetTop
        val topSize = dp(44f)
        pauseBtn.layoutParams = FrameLayout.LayoutParams(topSize, topSize, Gravity.TOP or Gravity.END).apply {
            setMargins(0, topEdge, rightEdge, 0)
        }
        homeBtn.layoutParams = FrameLayout.LayoutParams(topSize, topSize, Gravity.TOP or Gravity.END).apply {
            setMargins(0, topEdge, rightEdge + topSize + gap, 0)
        }
        allBlocksBtn.layoutParams = FrameLayout.LayoutParams(topSize, topSize, Gravity.TOP or Gravity.END).apply {
            setMargins(0, topEdge, rightEdge + (topSize + gap) * 2, 0)
        }

        hud.post { hud.invalidate() }
        root.requestLayout()
    }

    // Put a button at an exact spot, counted from the bottom left corner.
    private fun place(view: android.view.View, size: Int, left: Int, bottom: Int) {
        view.layoutParams = FrameLayout.LayoutParams(size, size, Gravity.BOTTOM or Gravity.START).apply {
            leftMargin = left
            bottomMargin = bottom
        }
    }

    private fun makeButton(text: String, description: String, onClick: () -> Unit = {}): Button {
        return iconButton(text, description, 24f).apply {
            setOnClickListener { onClick() }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::surfaceView.isInitialized) surfaceView.onResume()
        if (::joystickLeft.isInitialized) joystickLeft.reset()
        if (::joystickRight.isInitialized) joystickRight.reset()
        if (::engine.isInitialized) {
            padBreakKey = false
            padBreakSent = false
            padPlaceWas = false
            gamepad.reset()
        }
        inputManager.registerInputDeviceListener(deviceListener, null)
        // A gamepad can be connected while the game is paused: check it now.
        checkGamepadConnection()
        applySettings()
        if (!pauseOverlay.isPaused) captureMouse()
    }

    override fun onPause() {
        super.onPause()
        releaseMouse()
        keyboardMouse.reset()
        kbBreakSent = false
        kbPlaceWas = false
        inputManager.unregisterInputDeviceListener(deviceListener)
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
