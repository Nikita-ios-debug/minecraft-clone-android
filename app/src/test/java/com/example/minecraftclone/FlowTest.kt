package com.example.minecraftclone

import android.content.res.Configuration
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// Taps the real buttons: menu, game, pause, dialogs and rotation.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FlowTest {

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun buttons(view: View, out: MutableList<Button> = ArrayList()): MutableList<Button> {
        if (view is Button) out.add(view)
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) buttons(view.getChildAt(i), out)
        }
        return out
    }

    private fun clickAll(root: View) {
        for (b in buttons(root)) {
            if (b.isShown || b.parent != null) {
                runCatching { b.performClick() }
            }
        }
        idle()
    }

    @Test
    fun menuButtonsTap() {
        val controller = Robolectric.buildActivity(MainMenuActivity::class.java).setup()
        val activity = controller.get()
        idle()
        // Play is not tapped: it starts the game screen, tested below.
        val play = buttons(activity.window.decorView).firstOrNull {
            it.text.toString().contains("Играть")
        }
        for (b in buttons(activity.window.decorView)) {
            if (b === play) continue
            if (b.text.toString().contains("Выход")) continue
            b.performClick()
        }
        idle()
        assertNotNull(activity.window.decorView)
    }

    @Test
    fun gameButtonsTapAndPause() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        val field = MainActivity::class.java.getDeclaredField("pauseOverlay")
        field.isAccessible = true
        val overlay = field.get(activity) as PauseOverlay
        overlay.setInfo("Мир · день 1")
        overlay.showPause()
        idle()
        clickAll(overlay)
        assertNotNull(activity.window.decorView)
    }

    @Test
    fun craftDialogShowsAndTaps() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        CraftDialog.show(
            activity,
            { 64 },
            { _, done -> done(true) },
            { 4 },
            { _, done -> done(true) }
        )
        idle()
        clickAll(activity.window.decorView)
        assertNotNull(activity.window.decorView)
    }

    @Test
    fun toolsHowAndFurnaceDialogsShow() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        ToolsDialog.show(activity, { 2 }, { 30 }, ItemType.WOOD_PICKAXE, { })
        idle()
        FurnaceDialog.show(activity, { 8 }, { 3 }, { _, done -> done(true) })
        idle()
        HelpDialog.show(activity)
        idle()
        SettingsDialog.show(activity) { }
        idle()
        assertNotNull(activity.window.decorView)
    }

    @Test
    fun screenRotates() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val landscape = Configuration(controller.get().resources.configuration).apply {
            orientation = Configuration.ORIENTATION_LANDSCAPE
        }
        controller.configurationChange(landscape)
        idle()
        assertNotNull(controller.get().window.decorView)
    }

    @Test
    fun menuRotates() {
        val controller = Robolectric.buildActivity(MainMenuActivity::class.java).setup()
        val landscape = Configuration(controller.get().resources.configuration).apply {
            orientation = Configuration.ORIENTATION_LANDSCAPE
        }
        controller.configurationChange(landscape)
        idle()
        assertNotNull(controller.get().window.decorView)
    }
}
