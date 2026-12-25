package com.bloo.uicommon

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import dev.chrisbanes.haze.HazeState
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every dialog's actions are on screen or a scroll away, in the smallest and largest windows, at double text size. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class DialogLayoutTest(private val width: Int, private val height: Int, private val fontScale: Float) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}x{1}@{2}")
        fun windows() = listOf(240 to 320, 344 to 320, 640 to 320, 300 to 300, 320 to 640, 1280 to 800)
            .flatMap { (w, h) -> listOf(arrayOf<Any>(w, h, 1f), arrayOf<Any>(w, h, 2f)) }
    }

    @get:Rule(order = 0)
    val window = object : org.junit.rules.ExternalResource() {
        override fun before() = RuntimeEnvironment.setQualifiers("w${width}dp-h${height}dp-mdpi")
    }

    @get:Rule(order = 1) val compose = createAndroidComposeRule<ComponentActivity>()

    private val full = mutableStateOf(false)

    private fun show() {
        val host = DialogHost(HazeState())
        compose.setContent {
            MaterialTheme {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale), LocalDialogHost provides host) {
                    if (full.value) {
                        FullScreenDialog(title = "Charging history", onDismiss = {}, closeLabel = "Close") {
                            SheetList { repeat(20) { Text("Session $it") } }
                        }
                    } else {
                        GlassAlertDialog(
                            onDismissRequest = {},
                            title = "Enter the code",
                            text = { repeat(8) { Text("A line of explanation number $it.") } },
                            buttons = { ConfirmCancelButtons("Verify", {}, {}, cancel = "Cancel") },
                        )
                    }
                    DialogLayer(host)
                }
            }
        }
    }

    private fun save(name: String) {
        val dir = System.getenv("RENDER_OUT") ?: return
        File(dir).mkdirs()
        File(dir, "$name-${width}x$height@$fontScale.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun actionsAreReachable() {
        show()
        compose.waitForIdle()
        save("alert")
        for (label in listOf("Verify", "Cancel")) {
            val node = compose.onNodeWithText(label)
            // Pinned at ordinary sizes; a scroll away where the window cannot hold both them and the body.
            if (fontScale == 1f || height >= 640) node.assertIsDisplayed() else node.performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("A line of explanation number 7.").performScrollTo().assertIsDisplayed()
    }

    @Test fun aFullScreenSheetKeepsCloseAndScrolls() {
        full.value = true
        show()
        compose.waitForIdle()
        save("full")
        compose.onNodeWithText("Charging history").assertIsDisplayed()
        // The list scrolls first, then the sheet itself: swiping reaches the last row either way.
        repeat(12) { compose.onRoot().performTouchInput { swipeUp(startY = height * 0.9f, endY = height * 0.4f) } }
        compose.onNodeWithText("Session 19").assertIsDisplayed()
    }
}
