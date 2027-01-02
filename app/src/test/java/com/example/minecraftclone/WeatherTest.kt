package com.example.minecraftclone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherTest {

    @Test
    fun rainStartsThenStops() {
        val weather = Weather(seed = 1L)
        // Four minutes of game time in small steps.
        var rainedAt = -1f
        var stoppedAt = -1f
        var time = 0f
        while (time < 600f) {
            weather.update(1f / 30f)
            time += 1f / 30f
            if (rainedAt < 0f && weather.isRaining) rainedAt = time
            else if (rainedAt > 0f && stoppedAt < 0f && !weather.isRaining) stoppedAt = time
        }
        assertTrue("rain must start", rainedAt > 0f)
        assertTrue("rain must stop", stoppedAt > rainedAt)
        assertTrue("rain lasts a minute or more", stoppedAt - rainedAt > 60f)
        assertEquals(0f, Weather(seed = 7L).strength, 0.001f)
    }
}
