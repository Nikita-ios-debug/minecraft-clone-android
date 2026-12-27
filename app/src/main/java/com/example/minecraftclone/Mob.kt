package com.example.minecraftclone

import kotlin.math.cos
import kotlin.math.sin

// Animals walk on the surface and turn now and then.
enum class MobKind(val color: Int, val height: Float, val width: Float) {
    PIG(0xFFE7A2A8.toInt(), 0.55f, 0.8f),
    SHEEP(0xFFF2F2F2.toInt(), 0.75f, 0.9f),
    COW(0xFF8B5A2B.toInt(), 0.85f, 1f)
}

class Mob(var x: Float, var z: Float, val kind: MobKind) {
    var y = 0f
    var yaw = 0f
    private var wait = 0f
    private var moving = false
    private val speed = 1.3f
    private val rnd = java.util.Random()

    fun spawnAt(px: Float, pz: Float, groundY: Float) {
        x = px
        z = pz
        y = groundY
        yaw = rnd.nextFloat() * 6.283f
        wait = rnd.nextFloat() * 3f
    }

    // Returns true when the mob moved.
    fun update(dt: Float): Boolean {
        wait -= dt
        if (wait <= 0f) {
            wait = 2f + rnd.nextFloat() * 4f
            moving = rnd.nextFloat() < 0.6f
            yaw = rnd.nextFloat() * 6.283f
        }
        if (!moving) return false
        x += sin(yaw.toDouble()).toFloat() * speed * dt
        z += cos(yaw.toDouble()).toFloat() * speed * dt
        return true
    }
}
