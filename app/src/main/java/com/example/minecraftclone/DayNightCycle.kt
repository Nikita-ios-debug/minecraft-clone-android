package com.example.minecraftclone

import kotlin.math.sin

class DayNightCycle {
    var timeOfDay = 0.25f
    private val dayDuration = 240f

    fun update(dt: Float) {
        timeOfDay += dt / dayDuration
        if (timeOfDay > 1f) timeOfDay -= 1f
    }

    fun sunAngle(): Float = timeOfDay * 2f * Math.PI.toFloat() - Math.PI.toFloat() / 2f

    fun dayFactor(): Float {
        val a = sunAngle()
        return (sin(a) * 1.5f + 0.5f).coerceIn(0f, 1f)
    }

    fun sunColor(): FloatArray {
        val f = dayFactor()
        return floatArrayOf(0.6f + 0.4f * f, 0.7f + 0.3f * f, 1.0f)
    }

    fun sunDirection(): FloatArray = floatArrayOf(sin(sunAngle()), 0.8f, 0.3f)
}
