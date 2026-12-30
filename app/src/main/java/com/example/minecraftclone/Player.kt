package com.example.minecraftclone

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class Player(var x: Float = 0f, var y: Float = 20f, var z: Float = 0f) {
    var vx = 0f; var vy = 0f; var vz = 0f
    var yaw = 0f; var pitch = 0f
    var isGrounded = false
    var inWater = false
    // Multiplier of the walk and run speed from the move stick setting.
    var moveScale = 1f

    fun spawn(px: Float, py: Float, pz: Float) {
        x = px; y = py; z = pz
        vx = 0f; vy = 0f; vz = 0f
        isGrounded = false
    }

    fun rotate(dYaw: Float, dPitch: Float) {
        yaw -= dYaw
        // Keep the yaw small, so it never grows into a huge number in a long game.
        if (yaw > Math.PI.toFloat()) yaw -= (2 * Math.PI).toFloat()
        if (yaw < -Math.PI.toFloat()) yaw += (2 * Math.PI).toFloat()
        pitch = (pitch - dPitch).coerceIn(-PITCH_LIMIT, PITCH_LIMIT)
    }

    fun move(dirX: Float, dirZ: Float, run: Boolean) {
        // Sprint only works when the player pushes forward.
        val speed = when {
            inWater -> SWIM_SPEED
            run && dirZ < -0.1f -> RUN_SPEED
            else -> WALK_SPEED
        }
        val fwdX = -sin(yaw); val fwdZ = -cos(yaw)
        val rgtX = cos(yaw); val rgtZ = -sin(yaw)
        var mvX = 0f; var mvZ = 0f
        if (dirZ < 0f) { mvX += fwdX; mvZ += fwdZ }
        if (dirZ > 0f) { mvX -= fwdX; mvZ -= fwdZ }
        if (dirX > 0f) { mvX += rgtX; mvZ += rgtZ }
        if (dirX < 0f) { mvX -= rgtX; mvZ -= rgtZ }
        val len = sqrt(mvX * mvX + mvZ * mvZ)
        if (len > 0f) { mvX /= len; mvZ /= len }
        val targetVX = mvX * speed * moveScale; val targetVZ = mvZ * speed * moveScale
        // Less control in the air, so a jump keeps its direction.
        val accel = if (isGrounded || inWater) GROUND_ACCEL else AIR_ACCEL
        vx += (targetVX - vx) * accel
        vz += (targetVZ - vz) * accel
    }

    // Returns true when the jump really started, so the sound matches the action.
    fun jump(): Boolean {
        if (inWater) {
            vy = SWIM_UP
            return true
        }
        if (isGrounded) {
            vy = JUMP_FORCE
            isGrounded = false
            return true
        }
        return false
    }

    fun forwardVector(): FloatArray {
        val cp = cos(pitch)
        return floatArrayOf(-sin(yaw) * cp, sin(pitch), -cos(yaw) * cp)
    }

    // Same direction into a ready array: no new object every frame.
    fun forwardInto(out: FloatArray) {
        val cp = cos(pitch)
        out[0] = -sin(yaw) * cp
        out[1] = sin(pitch)
        out[2] = -cos(yaw) * cp
    }

    fun eyePos(): FloatArray = floatArrayOf(x, y + EYE_HEIGHT, z)

    fun eyeInto(out: FloatArray) {
        out[0] = x
        out[1] = y + EYE_HEIGHT
        out[2] = z
    }

    fun gravityStep(dt: Float) {
        vy += (if (inWater) WATER_GRAVITY else GRAVITY) * dt
        if (inWater) vy *= 0.9f
        // Do not let a long fall build a huge speed: the collision step would tunnel.
        vy = vy.coerceIn(-MAX_FALL, MAX_FALL)
    }

    fun speed(): Float = sqrt(vx * vx + vz * vz)

    fun isMoving(): Boolean = speed() > 0.5f

    // Compass letter for the HUD: yaw 0 looks to -Z, which is north.
    fun facing(): String {
        val deg = Math.toDegrees(yaw.toDouble())
        val names = arrayOf(T.t("С"), T.t("СВ"), T.t("В"), T.t("ЮВ"), T.t("Ю"), T.t("ЮЗ"), T.t("З"), T.t("СЗ"))
        val index = (((deg % 360) + 360) % 360 / 45.0).toInt() % 8
        return names[index]
    }

    companion object {
        const val WALK_SPEED = 5f
        const val RUN_SPEED = 8f
        const val SWIM_SPEED = 3f
        const val JUMP_FORCE = 9f
        const val SWIM_UP = 4f
        const val GRAVITY = -25f
        const val WATER_GRAVITY = -5f
        const val GROUND_ACCEL = 0.25f
        const val AIR_ACCEL = 0.08f
        const val PITCH_LIMIT = 1.4f
        const val EYE_HEIGHT = 1.6f
        const val RADIUS = 0.3f
        const val HEIGHT = 1.8f
        const val MAX_FALL = 40f
        const val REACH = 5.5f
    }
}
