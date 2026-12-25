package com.example.minecraftclone

import kotlin.math.cos
import kotlin.math.sin

class Player(var x: Float = 0f, var y: Float = 20f, var z: Float = 0f) {
    var vx = 0f; var vy = 0f; var vz = 0f
    var yaw = 0f; var pitch = 0f
    var isGrounded = false
    var inWater = false

    private val walkSpeed = 5f
    private val runSpeed = 8f
    private val swimSpeed = 3f
    private val jumpForce = 9f
    private val gravity = -25f
    private val waterGravity = -5f

    fun spawn(px: Float, py: Float, pz: Float) {
        x = px; y = py; z = pz; vx = 0f; vy = 0f; vz = 0f
    }

    fun rotate(dYaw: Float, dPitch: Float) {
        yaw -= dYaw
        pitch = (pitch - dPitch).coerceIn(-1.4f, 1.4f)
    }

    fun move(dirX: Float, dirZ: Float, run: Boolean) {
        val speed = when {
            inWater -> swimSpeed
            run -> runSpeed
            else -> walkSpeed
        }
        val fwdX = -sin(yaw); val fwdZ = -cos(yaw)
        val rgtX = cos(yaw); val rgtZ = -sin(yaw)
        var mvX = 0f; var mvZ = 0f
        if (dirZ < 0f) { mvX += fwdX; mvZ += fwdZ }
        if (dirZ > 0f) { mvX -= fwdX; mvZ -= fwdZ }
        if (dirX > 0f) { mvX += rgtX; mvZ += rgtZ }
        if (dirX < 0f) { mvX -= rgtX; mvZ -= rgtZ }
        val len = kotlin.math.sqrt(mvX * mvX + mvZ * mvZ)
        if (len > 0f) { mvX /= len; mvZ /= len }
        val targetVX = mvX * speed; val targetVZ = mvZ * speed
        vx += (targetVX - vx) * 0.25f
        vz += (targetVZ - vz) * 0.25f
    }

    fun jump() {
        if (inWater) {
            vy = 4f
        } else if (isGrounded) {
            vy = jumpForce
            isGrounded = false
        }
    }

    fun forwardVector(): FloatArray {
        val cp = cos(pitch)
        return floatArrayOf(-sin(yaw) * cp, sin(pitch), -cos(yaw) * cp)
    }

    fun eyePos(): FloatArray = floatArrayOf(x, y + 0.7f, z)

    fun gravityStep(dt: Float) {
        vy += (if (inWater) waterGravity else gravity) * dt
        if (inWater) vy *= 0.9f
    }
}