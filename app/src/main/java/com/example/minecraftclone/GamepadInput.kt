package com.example.minecraftclone

import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.sqrt

// One place for the sticks and triggers of any gamepad: Xbox, PlayStation and
// generic controllers report their right stick and triggers on different axes.
// The game reads moveX/moveY/lookX/lookY from the GL thread; the UI thread writes them.
class GamepadInput {
    @Volatile var moveX = 0f
        private set
    @Volatile var moveY = 0f
        private set
    @Volatile var lookX = 0f
        private set
    @Volatile var lookY = 0f
        private set
    @Volatile var triggerBreak = false
        private set
    @Volatile var triggerPlace = false
        private set

    private var stickX = 0f
    private var stickY = 0f
    private var hatX = 0f
    private var hatY = 0f
    private var keyX = 0f
    private var keyY = 0f

    // Reads one generic motion event. Returns false when it is not from a gamepad.
    fun onMotion(event: MotionEvent): Boolean {
        if (!isGamepad(event)) return false

        stickX = dead(event.getAxisValue(MotionEvent.AXIS_X))
        stickY = dead(event.getAxisValue(MotionEvent.AXIS_Y))
        hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X).coerceIn(-1f, 1f)
        hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y).coerceIn(-1f, 1f)

        val rx = event.getAxisValue(MotionEvent.AXIS_RX)
        val ry = event.getAxisValue(MotionEvent.AXIS_RY)
        val z = event.getAxisValue(MotionEvent.AXIS_Z)
        val rz = event.getAxisValue(MotionEvent.AXIS_RZ)

        // Dedicated trigger axes, used by many controllers.
        val dLeft = maxOf(event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE))
        val dRight = maxOf(event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS))

        // PlayStation style: RX/RY rest at -1 and are the triggers, Z/RZ is the right stick.
        val rxIsTrigger = rx < -0.7f && ry < -0.7f
        // Xbox style: Z/RZ rest at -1 and are the triggers, RX/RY is the right stick.
        val zIsTrigger = z < -0.7f && rz < -0.7f
        // Generic style: RX/RY are unused, Z/RZ is the right stick.
        val rxCentered = abs(rx) < 0.05f && abs(ry) < 0.05f

        var lx: Float
        var ly: Float
        var leftTrig = dLeft
        var rightTrig = dRight
        if (rxIsTrigger) {
            lx = z
            ly = rz
            leftTrig = maxOf(leftTrig, rx)
            rightTrig = maxOf(rightTrig, ry)
        } else if (rxCentered && !zIsTrigger) {
            lx = z
            ly = rz
        } else {
            lx = rx
            ly = ry
            if (zIsTrigger) {
                leftTrig = maxOf(leftTrig, z)
                rightTrig = maxOf(rightTrig, rz)
            }
        }

        lookX = dead(lx)
        lookY = dead(ly)
        // A trigger rests at -1 or at 0 and goes to +1 when pressed.
        triggerBreak = leftTrig > 0.5f
        triggerPlace = rightTrig > 0.5f
        updateMove()
        return true
    }

    // D-pad handled as keys (most controllers send key events for it).
    fun setKeyDpad(x: Float, y: Float) {
        keyX = x
        keyY = y
        updateMove()
    }

    fun reset() {
        stickX = 0f; stickY = 0f
        hatX = 0f; hatY = 0f
        keyX = 0f; keyY = 0f
        lookX = 0f; lookY = 0f
        triggerBreak = false
        triggerPlace = false
        updateMove()
    }

    private fun updateMove() {
        moveX = (stickX + hatX + keyX).coerceIn(-1f, 1f)
        moveY = (stickY + hatY + keyY).coerceIn(-1f, 1f)
    }

    // Small dead zone, then the rest of the range is spread over the full speed.
    private fun dead(v: Float): Float {
        val a = abs(v)
        if (a < DEAD_ZONE) return 0f
        val scaled = ((a - DEAD_ZONE) / (1f - DEAD_ZONE)).coerceIn(0f, 1f)
        return if (v < 0f) -scaled else scaled
    }

    companion object {
        const val DEAD_ZONE = 0.15f

        fun isGamepad(event: MotionEvent): Boolean =
            event.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
                event.isFromSource(InputDevice.SOURCE_JOYSTICK)

        fun isGamepad(event: KeyEvent): Boolean =
            event.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
                event.isFromSource(InputDevice.SOURCE_JOYSTICK)

        // True when a connected input device is a gamepad or a joystick.
        // Some phones list a virtual device with the gamepad source: skip virtual
        // devices. A real gamepad has A/B/X/Y keys, or a stick, or a d-pad.
        fun isGamepadDevice(device: InputDevice): Boolean {
            if (device.id < 0 || device.isVirtual) return false
            val padSource = InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_JOYSTICK
            if ((device.sources and padSource) == 0) return false
            if (device.hasKeys(
                    KeyEvent.KEYCODE_BUTTON_A,
                    KeyEvent.KEYCODE_BUTTON_B,
                    KeyEvent.KEYCODE_BUTTON_X,
                    KeyEvent.KEYCODE_BUTTON_Y,
                    KeyEvent.KEYCODE_BUTTON_1,
                    KeyEvent.KEYCODE_BUTTON_2
                ).any { it }) return true
            val hasStick = device.motionRanges.any {
                it.source and padSource != 0 && (
                    it.axis == MotionEvent.AXIS_X || it.axis == MotionEvent.AXIS_Y ||
                        it.axis == MotionEvent.AXIS_RX || it.axis == MotionEvent.AXIS_RY ||
                        it.axis == MotionEvent.AXIS_Z || it.axis == MotionEvent.AXIS_RZ)
            }
            if (hasStick) return true
            return device.hasKeys(
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT
            ).any { it }
        }

        // Short log of all input devices, to check on a phone with:
        // adb logcat -s BlockCraftInput
        fun logInputDevices() {
            for (id in InputDevice.getDeviceIds()) {
                val d = InputDevice.getDevice(id) ?: continue
                val padKeys = intArrayOf(
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B,
                    KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
                    KeyEvent.KEYCODE_BUTTON_1, KeyEvent.KEYCODE_BUTTON_2
                ).count { d.hasKeys(it)[0] }
                val dpad = d.hasKeys(
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT
                ).any { it }
                Log.i(TAG, "id=$id name=${d.name} virtual=${d.isVirtual} " +
                    "sources=0x${Integer.toHexString(d.sources)} padKeys=$padKeys " +
                    "dpad=$dpad axes=${d.motionRanges.size} gamepad=${isGamepadDevice(d)}")
            }
        }

        const val TAG = "BlockCraftInput"

        // Check the devices connected now: true when at least one gamepad is on.
        fun hasConnectedGamepad(): Boolean {
            for (id in InputDevice.getDeviceIds()) {
                val device = InputDevice.getDevice(id) ?: continue
                if (isGamepadDevice(device)) return true
            }
            return false
        }

        // Length of the movement stick, for the sprint threshold.
        fun magnitude(x: Float, y: Float): Float = sqrt(x * x + y * y)
    }
}
