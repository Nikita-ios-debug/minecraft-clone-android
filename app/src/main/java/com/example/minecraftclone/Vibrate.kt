package com.example.minecraftclone

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator

// A short knock when a block falls, so the hand feels the work.
object Vibrate {
    @Volatile
    var enabled = true

    private var vibrator: Vibrator? = null

    fun init(context: Context) {
        if (vibrator != null) return
        vibrator = try {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } catch (_: Exception) {
            null
        }
    }

    fun breakTick(context: Context) {
        if (!enabled) return
        init(context)
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(25, 70))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(25)
            }
        } catch (_: Exception) {
        }
    }
}
