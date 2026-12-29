package com.bloo.bluelink.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.bloo.bluelink.testing.GoldenImages
import com.bloo.bluelink.ui.strings.LocalBlooStrings
import com.bloo.bluelink.ui.strings.StringsEn
import com.bloo.uicommon.ToastKind
import com.bloo.uicommon.ToastState
import dev.chrisbanes.haze.HazeState
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the floating toast for its kinds and as a stack, over the app's background colour, and
 * compares each with a committed golden: the pill, its icon badge, its actions and the folded
 * toast behind the newest are all layout that can regress silently.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ToastRenderTest {
    @get:Rule
    val rule = createComposeRule()

    private fun render(name: String, dark: Boolean = true, messages: List<Pair<String, ToastKind>>) {
        rule.setContent {
            MaterialTheme(
                colorScheme = blooColorScheme(
                    context = androidx.compose.ui.platform.LocalContext.current,
                    dark = dark,
                    dynamicColor = false,
                    colorPalette = ColorPalette.BLUE,
                    customPalette = null,
                    vibrancy = 1f,
                ),
            ) {
                CompositionLocalProvider(LocalBlooStrings provides StringsEn) {
                    val state = remember { ToastState() }
                    LaunchedEffect(Unit) { messages.forEach { (message, kind) -> state.show(message, kind) } }
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        ToastHost(state = state, hazeState = remember { HazeState() }, onCopy = {})
                    }
                }
            }
        }
        // The pill enters on an animation; settle it before the shot.
        rule.mainClock.advanceTimeBy(600)
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        GoldenImages.check(name, bitmap, File("src/test/resources/toast-golden"))
    }

    /** A whole app composed by an earlier test leaves its light mode (no rims, no shadows) on for the process. */
    @org.junit.Before fun fullEffects() { com.bloo.uicommon.PerfOverrides.light = false }

    @Test
    fun rendersTheKinds() {
        render("toast_info", messages = listOf("Logs copied" to ToastKind.INFO))
    }

    @Test
    fun rendersTheError() {
        render("toast_error", messages = listOf("Could not reach the car" to ToastKind.ERROR))
    }

    @Test
    fun rendersTheSuccessInLight() {
        render("toast_success_light", dark = false, messages = listOf("Charging started" to ToastKind.SUCCESS))
    }

    @Test
    fun rendersAStack() {
        render(
            "toast_stack",
            messages = listOf("Could not reach the car" to ToastKind.ERROR, "Logs copied" to ToastKind.INFO),
        )
    }
}
