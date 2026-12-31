package com.example.minecraftclone

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

// Keyboard and mouse on a phone or tablet.
// WASD or the arrow keys walk, the mouse turns the view, the left button
// breaks a block and the right button places one.
// The UI thread writes the values, the GL thread reads them.
class KeyboardMouseInput {
    @Volatile var moveX = 0f
        private set
    @Volatile var moveY = 0f
        private set
    @Volatile var runHeld = false
    @Volatile var breakHeld = false
        private set
    @Volatile var placeHeld = false
        private set

    private var kUp = false
    private var kDown = false
    private var kLeft = false
    private var kRight = false

    private val lock = Any()
    private var lookDX = 0f
    private var lookDY = 0f

    // Movement keys. Returns true when the key belongs to the movement.
    fun setKey(code: Int, down: Boolean): Boolean {
        when (code) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> kUp = down
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> kDown = down
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> kLeft = down
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> kRight = down
            else -> return false
        }
        moveX = ((if (kRight) 1f else 0f) - (if (kLeft) 1f else 0f)).coerceIn(-1f, 1f)
        moveY = ((if (kDown) 1f else 0f) - (if (kUp) 1f else 0f)).coerceIn(-1f, 1f)
        return true
    }

    // Mouse motion for the look. A captured pointer gives relative movement
    // in getX() and getY().
    fun addMouseLook(event: MotionEvent) {
        var dx = event.x
        var dy = event.y
        if (dx == 0f && dy == 0f) {
            dx = event.getAxisValue(MotionEvent.AXIS_RELATIVE_X)
            dy = event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y)
        }
        if (dx != 0f || dy != 0f) {
            synchronized(lock) {
                lookDX += dx
                lookDY += dy
            }
        }
    }

    // The look movement since the last frame. The values go into out[0] and out[1].
    fun consumeLook(out: FloatArray) {
        synchronized(lock) {
            out[0] = lookDX
            out[1] = lookDY
            lookDX = 0f
            lookDY = 0f
        }
    }

    // Mouse buttons: primary is the left one, secondary is the right one.
    fun setButtons(buttons: Int) {
        breakHeld = (buttons and MotionEvent.BUTTON_PRIMARY) != 0
        placeHeld = (buttons and MotionEvent.BUTTON_SECONDARY) != 0
    }

    fun reset() {
        kUp = false; kDown = false; kLeft = false; kRight = false
        moveX = 0f; moveY = 0f
        runHeld = false
        breakHeld = false
        placeHeld = false
        synchronized(lock) {
            lookDX = 0f
            lookDY = 0f
        }
    }

    companion object {
        fun isKeyboard(event: KeyEvent): Boolean =
            event.isFromSource(InputDevice.SOURCE_KEYBOARD) && !GamepadInput.isGamepad(event)

        fun isMouse(event: MotionEvent): Boolean =
            event.isFromSource(InputDevice.SOURCE_MOUSE)
    }
}
