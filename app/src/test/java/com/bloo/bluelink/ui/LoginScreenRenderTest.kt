package com.bloo.bluelink.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.bloo.bluelink.testing.GoldenImages
import com.bloo.bluelink.ui.strings.LocalBlooStrings
import com.bloo.bluelink.ui.strings.StringsEn
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the login screen - the first surface anyone sees - for its common states and compares each
 * with a committed golden, so a visual regression fails a test instead of shipping. The Compose
 * test rule gives the composition a real frame clock (the screen animates), which a bare
 * ComposeView under Robolectric does not have.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LoginScreenRenderTest {
    @get:Rule
    val rule = createComposeRule()

    private fun render(name: String, dark: Boolean = true, loading: Boolean = false, updateAvailable: Boolean = false) {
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
                    // The app-wide backdrop is behind the screen; without it the window default (light)
                    // shows through dark-mode content. The glass draws its tint over it, which is all
                    // a golden can judge.
                    androidx.compose.foundation.layout.Box(
                        androidx.compose.ui.Modifier.fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                    ) {
                    val haze = androidx.compose.runtime.remember { dev.chrisbanes.haze.HazeState() }
                    LoginScreen(
                        loading = loading,
                        hazeState = haze,
                        onLogin = { _, _, _, _ -> },
                        onCheckForUpdates = {},
                        updateAvailableUrl = if (updateAvailable) "https://example.invalid/bloo" else null,
                    )
                    }
                }
            }
        }
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        GoldenImages.check(name, bitmap, File("src/test/resources/login-golden"))
    }

    /** A whole app composed by an earlier test leaves its light mode (no rims, no shadows) on for the process. */
    @org.junit.Before fun fullEffects() { com.bloo.uicommon.PerfOverrides.light = false }

    @Test
    fun rendersDark() = render("login_dark")

    @Test
    fun rendersLight() = render("login_light", dark = false)

    @Test
    fun rendersLoading() = render("login_loading", loading = true)

    @Test
    fun rendersTheWideWindow() {
        // Two columns from 600 dp: a tablet, a foldable open, a desktop window.
        org.robolectric.RuntimeEnvironment.setQualifiers("w800dp-h600dp-night-mdpi")
        try {
            render("login_wide")
        } finally {
            org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h891dp-night-mdpi")
        }
    }

    @Test
    fun rendersTheShortWindow() {
        // A phone on its side: the form scrolls instead of being cut off.
        org.robolectric.RuntimeEnvironment.setQualifiers("w891dp-h411dp-night-mdpi")
        try {
            render("login_short")
        } finally {
            org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h891dp-night-mdpi")
        }
    }

}
