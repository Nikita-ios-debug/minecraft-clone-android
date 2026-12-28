package com.example.minecraftclone

import android.app.AlertDialog
import android.os.Looper
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// Starts the menu and every dialog on a JVM, so a crash shows here first.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SmokeTest {

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun menuStarts() {
        val activity = Robolectric.buildActivity(MainMenuActivity::class.java).setup().get()
        idle()
        assertNotNull(activity.window.decorView)
    }

    @Test
    fun settingsDialogShows() {
        val activity = Robolectric.buildActivity(MainMenuActivity::class.java).setup().get()
        SettingsDialog.show(activity)
        idle()
        assertNotNull(activity.window.decorView)
    }

    @Test
    fun helpDialogShows() {
        val activity = Robolectric.buildActivity(MainMenuActivity::class.java).setup().get()
        HelpDialog.show(activity)
        idle()
        assertNotNull(activity.window.decorView)
    }

    @Test
    fun dialogThemeInflates() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val dialog = context.dialogBuilder()
            .setTitle("Тест")
            .setMessage("Текст")
            .setPositiveButton("Ок", null)
            .create()
        dialog.show()
        idle()
        assertNotNull(dialog.window)
        dialog.dismiss()
    }

    @Test
    fun gameScreenBuilds() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        assertNotNull(activity.window.decorView)
    }

    @Test
    fun pauseOverlayBuilds() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val overlay = PauseOverlay(context)
        overlay.setInfo("Мир · день 1")
        overlay.showPause()
        assertNotNull(overlay)
    }
}
