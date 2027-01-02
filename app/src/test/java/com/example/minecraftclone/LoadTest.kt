package com.example.minecraftclone

import android.os.Looper
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// The world must be ready before the first frame can show it.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LoadTest {

    @Test
    fun worldBecomesReady() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        val field = MainActivity::class.java.getDeclaredField("engine")
        field.isAccessible = true
        val engine = field.get(activity) as GameEngine
        val deadline = System.currentTimeMillis() + 15_000
        while (!engine.isReady && System.currentTimeMillis() < deadline) Thread.sleep(50)
        assertTrue("The world is not ready", engine.isReady)
        assertTrue("The spawn chunk is empty", engine.world.loadedChunkCount() > 0)
    }
}
