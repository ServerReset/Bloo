package com.bloo.bluelink

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The crash screen opens on its own, shows the report, and gets the person back into the app. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CrashActivityTest {
    private fun views(root: View): List<View> =
        listOf(root) + if (root is ViewGroup) (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()

    @Test fun showsTheReportAndRestarts() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), CrashActivity::class.java)
            .putExtra(CrashActivity.EXTRA_STACK_TRACE, "java.lang.IllegalStateException: boom")
        val activity = Robolectric.buildActivity(CrashActivity::class.java, intent).setup().visible().get()
        val all = views(activity.window.decorView)
        assertTrue(all.any { it is TextView && "boom" in it.text })
        val buttons = all.filterIsInstance<Button>()
        assertEquals(3, buttons.size, "restart, update, copy, and nothing else")
        System.getenv("CRASH_OUT")?.let { out ->
            val page = activity.window.decorView
            val bitmap = android.graphics.Bitmap.createBitmap(page.width, page.height, android.graphics.Bitmap.Config.ARGB_8888)
            page.draw(android.graphics.Canvas(bitmap))
            java.io.File(out).outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        buttons.first().performClick()
        assertEquals(MainActivity::class.java.name, shadowOf(activity).nextStartedActivity.component?.className)
        assertTrue(activity.isFinishing)
    }
}
