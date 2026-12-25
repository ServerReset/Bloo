package com.bloo.bluelink.wear

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Pressing a quarter springs it in the draw and placement phases: nothing on the face is composed again while it does. */
@OptIn(InternalComposeTracingApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w227dp-h227dp-round")
class WearFaceRecompositionTest {
    @get:Rule val rule = createComposeRule()

    private val composed = ArrayList<String>()
    private var recording = false

    @Test
    fun `a quarter press recomposes nothing on the face`() {
        Composer.setTracer(object : CompositionTracer {
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                if (recording) composed += info
            }
            override fun traceEventEnd() = Unit
            override fun isTraceInProgress() = true
        })
        val actions = List(4) { WearQuickAction("Lock $it", null) {} }
        rule.setContent {
            WearCarFace(
                value = "72%", caption = "", progress = 0.72f, limitPct = 80, tint = Color.White,
                actions = actions, modifier = Modifier.size(227.dp).testTag("face"),
            )
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false

        recording = true
        rule.onNodeWithTag("face").performTouchInput { down(percentOffset(0.25f, 0.25f)) }
        repeat(20) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("face").performTouchInput { up() }
        repeat(20) { rule.mainClock.advanceTimeByFrame() }
        recording = false

        assertEquals(emptyList<String>(), composed.filter { "com.bloo." in it })
    }

    /** The tracer above sees this face's composables at all, so an empty list means something. */
    @Test
    fun `the tracer records the face composing`() {
        Composer.setTracer(object : CompositionTracer {
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) { composed += info }
            override fun traceEventEnd() = Unit
            override fun isTraceInProgress() = true
        })
        rule.setContent {
            WearCarFace(value = "72%", caption = "", progress = null, limitPct = null, tint = Color.White, actions = emptyList())
        }
        rule.waitForIdle()
        assertTrue(composed.any { "WearCarFace" in it })
    }
}
