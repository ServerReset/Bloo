package com.bloo.bluelink.testing

import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.ui.AppViewModel
import com.bloo.bluelink.ui.BlooApp
import com.bloo.bluelink.ui.BlooTheme
import com.bloo.bluelink.ui.DebugSampleGarage
import com.bloo.bluelink.ui.Shortcut
import com.bloo.bluelink.ui.strings.StringsEn
import com.bloo.bluelink.ui.ThemeMode
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the WHOLE app (the real [BlooApp] over the sample garage) at any window size, for judging a layout by eye with no device:
 *
 * ```
 * RENDER="320x640 280x653@1.3 1280x800/full 360x360/settings 411x891/rtl" \
 *   ./gradlew :app:testSideloadDebugUnitTest --tests "*AppRenderTest*" --rerun
 * ```
 *
 * Each case is `WxH` in dp, then optional `@fontScale` and any of `/settings` (the Settings page), `/full` (the first car opened to
 * two columns; needs a window with several car columns), `/at1` (with /full: the car in the second column, not the first), `/frames` (with /full: every ~50 ms of the opening and closing motion),
 * `/rtl` (mirrored), `/light`, `/one` (a single car), `/search` (the search layer open),
 * `/ime` (with /search: a keyboard-sized inset, 45 % of the height up to 180 dp),
 * a language (`/es`, `/fr`, `/pt`, `/hi`, `/zh`, `/ar`). PNGs land in RENDER_OUT (default /tmp/app_render). Skipped when RENDER is unset.
 * Blur and refraction are not drawn here, only the tints: judge layout, not glass.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppRenderTest(private val case: String) {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val flags = case.substringAfter('/', "").split('/').filter { it.isNotEmpty() }.toSet()
    private val outDir = File(System.getenv("RENDER_OUT") ?: "/tmp/app_render")

    private fun shoot(suffix: String = "") {
        outDir.mkdirs()
        val name = case.replace('/', '_').replace('@', '_') + suffix
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        File(outDir, "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun render() {
        assumeTrue(case != NONE)
        val size = case.substringBefore('/').substringBefore('@')
        val fontScale = case.substringBefore('/').substringAfter('@', "1").toFloat()
        val (w, h) = size.split('x').map { it.toInt() }
        val night = if ("light" in flags) "notnight" else "night"
        val lang = flags.firstOrNull { it in LANGUAGES }?.let { "$it-" }.orEmpty()
        RuntimeEnvironment.setQualifiers("${lang}w${w}dp-h${h}dp-$night-mdpi")
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        DebugSampleGarage.set(app, garage = true, lock = false, full = "one" !in flags)
        lateinit var vm: AppViewModel
        rule.mainClock.autoAdvance = false
        // A flip phone cover screen's camera: a corner on the right (/flip), one on the left (/flipl), or a full band (/band).
        val camera = when {
            "flip" in flags -> androidx.compose.ui.unit.IntRect(w * 52 / 100, h * 78 / 100, w, h)
            "flipl" in flags -> androidx.compose.ui.unit.IntRect(0, h * 78 / 100, w * 48 / 100, h)
            "band" in flags -> androidx.compose.ui.unit.IntRect(w / 20, h * 78 / 100, w * 19 / 20, h)
            else -> null
        }
        rule.runOnUiThread { vm = AppViewModel(app) }
        if ("onboard" in flags) {
            rule.setContent {
                BlooTheme(themeMode = if ("light" in flags) ThemeMode.LIGHT else ThemeMode.DARK) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                        com.bloo.bluelink.ui.OnboardingScreen(vm)
                    }
                }
            }
            settle(2_000)
            shoot()
            return
        }
        rule.setContent {
            BlooTheme(themeMode = if ("light" in flags) ThemeMode.LIGHT else ThemeMode.DARK) {
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, fontScale),
                    LocalLayoutDirection provides if ("rtl" in flags) LayoutDirection.Rtl else LayoutDirection.Ltr,
                    com.bloo.uicommon.LocalScreenCutouts provides listOfNotNull(camera),
                ) {
                    BlooApp(vm)
                    // The camera painted black over the picture, so anything it covers shows as hidden.
                    camera?.let { c ->
                        androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize()) {
                            drawRect(
                                androidx.compose.ui.graphics.Color.Black,
                                androidx.compose.ui.geometry.Offset(c.left.toFloat(), c.top.toFloat()),
                                androidx.compose.ui.geometry.Size(c.width.toFloat(), c.height.toFloat()),
                            )
                        }
                    }
                }
            }
        }
        settle(3_000)
        if ("settings" in flags) {
            rule.runOnUiThread { vm.shortcutEvents.tryEmit(Shortcut.Settings) }
            settle(2_500)
        }
        if ("search" in flags) {
            rule.runOnUiThread { vm.shortcutEvents.tryEmit(Shortcut.Search) }
            settle(1_500)
        }
        if ("ime" in flags) {
            val keyboard = androidx.core.view.WindowInsetsCompat.Builder()
                .setInsets(androidx.core.view.WindowInsetsCompat.Type.ime(), androidx.core.graphics.Insets.of(0, 0, 0, minOf(180, h * 45 / 100)))
                .build()
            rule.runOnUiThread { androidx.core.view.ViewCompat.dispatchApplyWindowInsets(rule.activity.window.decorView, keyboard) }
            settle(1_500)
        }
        if (camera != null) {
            val cutout = androidx.core.view.WindowInsetsCompat.Builder()
                .setInsets(androidx.core.view.WindowInsetsCompat.Type.displayCutout(), androidx.core.graphics.Insets.of(0, 0, 0, camera.height))
                .build()
            rule.runOnUiThread { androidx.core.view.ViewCompat.dispatchApplyWindowInsets(rule.activity.window.decorView, cutout) }
            settle(1_500)
        }
        if ("full" in flags) {
            toggleFull("_open")
            shoot("_opened")
            toggleFull("_close")
        }
        shoot()
    }

    private fun toggleFull(name: String) {
        // The button of the car in the asked column (the only one there is, once a car is open).
        val slot = flags.firstNotNullOfOrNull { it.removePrefix("at").toIntOrNull() } ?: 0
        rule.runOnUiThread {
            val buttons = rule.onAllNodes(hasContentDescription(StringsEn.fullScreenDesc) or hasContentDescription(StringsEn.exitFullScreenDesc))
                .fetchSemanticsNodes().filter { it.boundsInRoot.width > 0f }.sortedBy { it.boundsInRoot.left }
            buttons[slot.coerceAtMost(buttons.lastIndex)].config[SemanticsActions.OnClick].action!!.invoke()
        }
        if ("frames" in flags) {
            repeat(FRAMES) { i ->
                advance(FRAME_STEP_MS)
                shoot("$name%02d".format(i))
            }
        }
        settle(2_500)
    }

    /** Runs the clock and the main looper together: the app's own coroutines (loading, delays) live on the looper. */
    private fun advance(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS)
    }

    private fun settle(ms: Long) {
        var left = ms
        while (left > 0) {
            advance(100)
            Thread.sleep(5)
            left -= 100
        }
    }

    companion object {
        private const val NONE = "none"
        private val LANGUAGES = setOf("es", "fr", "pt", "hi", "zh", "ar")
        private const val FRAMES = 14
        private const val FRAME_STEP_MS = 48L

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases(): List<Array<Any>> =
            (System.getenv("RENDER")?.split(' ', ',')?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() } ?: listOf(NONE))
                .map { arrayOf(it) }
    }
}
