package com.example.minecraftclone

import android.app.Activity
import android.os.Build
import kotlin.math.abs

// Asks the screen for the refresh rate the player picked. The game draws
// without a frame cap, so the screen rate is the real limit.
// Holds a frame rate inside the game, so the rate does not depend on the
// screen mode. 0 fps means no limit.
class FrameLimiter {
    @Volatile
    private var budgetNanos = 0L
    private var lastNanos = 0L

    fun setFps(fps: Int) {
        budgetNanos = if (fps <= 0) 0L else 1_000_000_000L / fps
        lastNanos = 0L
    }

    // Wait for the rest of the frame time. The wait comes first, so a slow
    // frame is not made slower by an old debt.
    fun waitForFrame() {
        val budget = budgetNanos
        if (budget == 0L) return
        if (lastNanos != 0L) {
            // Sleep leaves the last 1.5 ms free: a sleep returns late by about
            // a millisecond, so the short rest of the wait spins quickly.
            val coarse = budget - (System.nanoTime() - lastNanos) - 1_500_000L
            if (coarse > 0L) {
                try {
                    Thread.sleep(coarse / 1_000_000L, (coarse % 1_000_000L).toInt())
                } catch (_: InterruptedException) {
                    // Closing the game: stop the wait at once.
                }
            }
            while (System.nanoTime() - lastNanos < budget) Thread.yield()
        }
        lastNanos = System.nanoTime()
    }
}

object FrameRate {
    fun apply(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        try {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            } ?: return
            val current = display.mode
            // Same picture size first: only the rate should change.
            val all = display.supportedModes.toList()
            val sameSize = all.filter {
                it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
            }
            val modes = if (sameSize.isEmpty()) all else sameSize
            val wanted = when (Settings.frameRate(activity)) {
                0 -> 60f
                1 -> 120f
                // No limit: the fastest mode this screen has.
                else -> 0f
            }
            val best = (if (wanted == 0f) modes.maxByOrNull { it.refreshRate }
            else modes.minByOrNull { abs(it.refreshRate - wanted) }) ?: return
            val attrs = activity.window.attributes
            if (best.modeId != attrs.preferredDisplayModeId) {
                attrs.preferredDisplayModeId = best.modeId
                activity.window.attributes = attrs
            }
        } catch (_: Exception) {
            // A phone that does not allow a mode change keeps its own rate.
        }
    }
}
