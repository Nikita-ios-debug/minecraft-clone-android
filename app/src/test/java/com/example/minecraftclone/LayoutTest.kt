package com.example.minecraftclone

import android.os.Looper
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.Button
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// Landscape screen: the controls must stay inside the screen on every size.
@RunWith(RobolectricTestRunner::class)
class LayoutTest {

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun buttons(view: View, out: MutableList<Button> = ArrayList()): MutableList<Button> {
        if (view is Button) out.add(view)
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) buttons(view.getChildAt(i), out)
        }
        return out
    }

    private fun check(qualifiers: String) {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
            .setup()
        val activity = controller.get()
        idle()
        val root = activity.window.decorView as ViewGroup
        val metrics = activity.resources.displayMetrics
        root.measure(
            MeasureSpec.makeMeasureSpec(metrics.widthPixels, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(metrics.heightPixels, MeasureSpec.EXACTLY))
        root.layout(0, 0, metrics.widthPixels, metrics.heightPixels)

        fun inside(button: Button): Boolean =
            button.left >= 0 && button.top >= 0 &&
                button.right <= metrics.widthPixels && button.bottom <= metrics.heightPixels

        for (b in buttons(root)) {
            if (b.text.isEmpty()) continue
            assertTrue("$qualifiers: ${b.text} outside of the screen", inside(b))
        }
        assertNotNull(activity.window.decorView)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w800dp-h360dp-land")
    fun smallLandscape() = check("w800dp-h360dp-land")

    @Test
    @Config(sdk = [34], qualifiers = "w960dp-h480dp-land")
    fun bigLandscape() = check("w960dp-h480dp-land")

    @Test
    @Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun tabletLandscape() = check("w1280dp-h800dp-land-xhdpi")
}
