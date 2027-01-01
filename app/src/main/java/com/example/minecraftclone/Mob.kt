package com.example.minecraftclone

import kotlin.math.cos
import kotlin.math.sin

// Animals walk on the surface and turn now and then. Zombies hunt the player.
enum class MobKind(
    val color: Int,
    val height: Float,
    val width: Float,
    val speed: Float,
    val hostile: Boolean = false
) {
    PIG(0xFFE7A2A8.toInt(), 0.55f, 0.8f, 1.2f),
    SHEEP(0xFFF2F2F2.toInt(), 0.75f, 0.9f, 1.3f),
    COW(0xFF8B5A2B.toInt(), 0.85f, 1f, 1.3f),
    CHICKEN(0xFFF5F0DC.toInt(), 0.4f, 0.5f, 1.7f),
    HORSE(0xFF6B4A2B.toInt(), 1.0f, 1.1f, 2.1f),
    WOLF(0xFFBFC3C9.toInt(), 0.6f, 0.7f, 2.0f),
    RABBIT(0xFFD8CBD0.toInt(), 0.3f, 0.4f, 2.4f),
    ZOMBIE(0xFF5C7A4A.toInt(), 0.95f, 0.7f, 2.2f, hostile = true)
}

class Mob(var x: Float, var z: Float, val kind: MobKind, val baby: Boolean = false) {
    // A baby is a smaller copy of the same animal.
    val scale: Float get() = if (baby) 0.55f else 1f
    var y = 0f
    var yaw = 0f
    // Walk cycle for the head bob.
    var phase = 0f
        private set
    private var wait = 0f
    private var moving = false
    // Seconds until this mob can hit the player again.
    var attackCooldown = 0f
    private val rnd = java.util.Random()

    fun spawnAt(px: Float, pz: Float, groundY: Float) {
        x = px
        z = pz
        y = groundY
        yaw = rnd.nextFloat() * 6.283f
        wait = rnd.nextFloat() * 3f
    }

    // Called when the way ahead is water: pick a new direction and wait a bit.
    fun turnAround() {
        yaw = rnd.nextFloat() * 6.283f
        wait = 1f + rnd.nextFloat() * 2f
        moving = false
    }

    // Run away from the player for a short time.
    fun fleeFrom(px: Float, pz: Float) {
        yaw = Math.atan2((x - px).toDouble(), (z - pz).toDouble()).toFloat()
        moving = true
        wait = 1.5f
    }

    // One step in the current direction, without the waiting of a calm animal.
    fun step(dt: Float) {
        x += sin(yaw.toDouble()).toFloat() * kind.speed * dt
        z += cos(yaw.toDouble()).toFloat() * kind.speed * dt
        phase += dt * kind.speed * 4f
    }

    // Turn to the player and walk at it.
    fun chase(px: Float, pz: Float, dt: Float) {
        yaw = Math.atan2((px - x).toDouble(), (pz - z).toDouble()).toFloat()
        step(dt)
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
        x += sin(yaw.toDouble()).toFloat() * kind.speed * dt
        z += cos(yaw.toDouble()).toFloat() * kind.speed * dt
        phase += dt * kind.speed * 4f
        return true
    }
}

// A broken block that lies in the world until the player picks it up.
class ItemDrop(val type: BlockType, val x: Float, startY: Float, val restY: Float, val z: Float) {
    var y = startY
        private set
    var age = 0f
        private set
    // Spin around the vertical axis, in degrees.
    var spin = 0f
        private set
    // The item hops up a little and falls to the ground below.
    private var vy = 1.6f

    fun update(dt: Float) {
        age += dt
        spin = (spin + dt * 120f) % 360f
        if (vy != 0f || y > restY) {
            vy -= 22f * dt
            y += vy * dt
            if (y <= restY) {
                y = restY
                vy = 0f
            }
        }
    }

    // Height of the item on the ground, with a slow bob.
    val renderY: Float get() = y + if (vy == 0f) sin(age * 3f) * 0.04f else 0f
}
