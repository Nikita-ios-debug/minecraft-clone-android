package com.example.minecraftclone

import kotlin.math.sin

class DayNightCycle {
    var timeOfDay = 0.25f
    // One full day and night in seconds. The settings change it.
    var dayLength = 240f
        private set

    fun setDayLength(seconds: Float) {
        dayLength = seconds.coerceIn(60f, 1800f)
    }

    fun update(dt: Float) {
        timeOfDay += dt / dayLength
        if (timeOfDay > 1f) timeOfDay -= 1f
        if (timeOfDay < 0f) timeOfDay += 1f
    }

    fun sunAngle(): Float = timeOfDay * 2f * Math.PI.toFloat() - Math.PI.toFloat() / 2f

    fun dayFactor(): Float {
        val a = sunAngle()
        return (sin(a) * 1.5f + 0.5f).coerceIn(0f, 1f)
    }

    fun isNight(): Boolean = dayFactor() < 0.25f

    fun sunColor(): FloatArray {
        val f = dayFactor()
        return floatArrayOf(0.6f + 0.4f * f, 0.7f + 0.3f * f, 1.0f)
    }

    fun sunDirection(): FloatArray = floatArrayOf(sin(sunAngle()), 0.8f, 0.3f)

    // Clock for the HUD and the pause screen: 00:00 .. 23:59.
    fun clockText(): String {
        val total = (timeOfDay * 24 * 60).toInt()
        val hour = (total / 60) % 24
        val minute = total % 60
        return "%02d:%02d".format(hour, minute)
    }

    // How many full days the player has lived through. Not saved, it is a hint only.
    var dayNumber = 1
        private set

    fun advanceDay() {
        dayNumber++
    }

    // The day counter comes back with the save file.
    fun restoreDay(value: Int) {
        dayNumber = maxOf(1, value)
    }
}
