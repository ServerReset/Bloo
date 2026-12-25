package com.bloo.bluelink.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings on the narrowest phone width, at large text: card titles and button labels are drawn whole. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w240dp-h2400dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsNarrowLayoutTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun titlesAndLabelsAreWholeAt240dp() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        DebugSampleGarage.set(app, garage = true, lock = false, full = true)
        lateinit var vm: AppViewModel
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { vm = AppViewModel(app) }
        rule.setContent {
            BlooTheme(themeMode = ThemeMode.DARK) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) { BlooApp(vm) }
            }
        }
        rule.mainClock.advanceTimeBy(3_000)
        rule.runOnUiThread { vm.shortcutEvents.tryEmit(Shortcut.Settings) }
        rule.mainClock.advanceTimeBy(2_500)

        for (text in listOf("Accounts", "Backup & sync", "Read the privacy policy")) {
            val layouts = mutableListOf<TextLayoutResult>()
            val nodes = rule.onAllNodes(hasText(text), useUnmergedTree = true)
            assertTrue("$text is on screen", nodes.fetchSemanticsNodes().isNotEmpty())
            nodes[0].fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            val layout = layouts.single()
            assertTrue("$text is cut", !layout.hasVisualOverflow && (0 until layout.lineCount).none(layout::isLineEllipsized))
            // Whole words: no line ends inside one.
            for (line in 0 until layout.lineCount - 1) {
                val end = layout.getLineEnd(line)
                assertTrue("$text breaks a word", text[end - 1].isWhitespace() || text[end].isWhitespace())
            }
            val width = nodes[0].fetchSemanticsNode().size.width
            assertTrue("$text has no room ($width px)", width >= layout.size.width && width > 40)
        }
    }
}
