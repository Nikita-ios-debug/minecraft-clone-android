package com.example.minecraftclone

import java.util.Random

// Rain comes for a minute or two, then stops for a while. Only the clock runs
// here: no part of the weather goes into the save file, so old worlds load.
class Weather(seed: Long = System.nanoTime()) {
    private val rnd = Random(seed)
    // Seconds until the weather changes.
    private var timer = 25f + rnd.nextFloat() * 45f
    private var raining = false

    // 0 = dry, 1 = heavy rain. It fades in and out, so the sky never jumps.
    var strength = 0f
        private set

    val isRaining: Boolean get() = strength > 0.02f

    fun update(dt: Float) {
        timer -= dt
        val target = if (raining) 1f else 0f
        val step = dt / 5f
        strength = if (strength < target) minOf(target, strength + step)
        else maxOf(target, strength - step)
        if (timer <= 0f) {
            raining = !raining
            // Rain lasts 1 to 3 minutes, dry weather 1.5 to 3.5 minutes.
            timer = if (raining) 60f + rnd.nextFloat() * 120f else 90f + rnd.nextFloat() * 120f
        }
    }
}
