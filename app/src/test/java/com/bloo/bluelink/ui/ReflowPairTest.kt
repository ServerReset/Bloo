package com.bloo.bluelink.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The one and two column car page is one composition whose geometry follows one number (see [ReflowPair]). 1 dp is 1 px here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w900dp-h700dp-mdpi")
class ReflowPairTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val progress = mutableFloatStateOf(0f)
    private val seatHeight = mutableIntStateOf(0)
    private val scroll = ScrollState(0)
    private val leadScroll = ScrollState(0)
    private val composed = mutableMapOf<String, Int>()
    private var disposed = 0
    private val at = mutableMapOf<String, LayoutCoordinates>()

    @Composable
    private fun Probe(name: String, height: Int) {
        SideEffect { composed[name] = (composed[name] ?: 0) + 1 }
        DisposableEffect(Unit) { onDispose { disposed++ } }
        Box(Modifier.fillMaxWidth().height(height.dp).testTag(name).onGloballyPositioned { at[name] = it })
    }

    private var gapsDiffer = 0f

    private fun show(leadHeight: Int = 300, rtl: Boolean = false) {
        rule.setContent {
            gapsDiffer = (com.bloo.uicommon.GapSection - com.bloo.uicommon.GapRow).value
            CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                Box(Modifier.requiredSize(PageWidth.dp, PageHeight.dp).testTag("page")) {
                    ReflowPair(
                        progress = progress,
                        columnWidth = { (PageWidth / 2).dp },
                        scroll = scroll,
                        leadScroll = leadScroll,
                        leadScrolls = true,
                        topInset = 20.dp,
                        bottomInset = 0.dp,
                        leadOnTop = { false },
                        lead = { Probe("lead", leadHeight) },
                        seat = { Box(Modifier.height(seatHeight.intValue.dp)) },
                        trail = { Probe("trail", 3000) },
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    private fun place(name: String): Offset = rule.runOnIdle { at.getValue(name).positionInRoot() - pageOrigin() }

    private fun pageOrigin(): Offset = Offset.Zero.let { rule.onNodeWithTag("page").fetchSemanticsNode().positionInRoot }

    private fun go(to: Float) {
        rule.runOnIdle { progress.floatValue = to }
        rule.waitForIdle()
    }

    private fun scrollTo(px: Int) {
        rule.runOnIdle { scroll.dispatchRawDelta((px - scroll.value).toFloat()) }
        rule.waitForIdle()
    }

    @Test
    fun oneColumnStacksAndTwoStandSideBySide() {
        show()
        assertTrue(place("trail").y > place("lead").y + 300)
        assertEquals(place("lead").x, place("trail").x)
        go(1f)
        assertTrue(place("trail").x > place("lead").x + rule.runOnIdle { at.getValue("lead").size.width })
        assertTrue(place("trail").y < 100)
        val gutter = place("lead").x
        assertEquals(PageWidth - gutter, place("trail").x + rule.runOnIdle { at.getValue("trail").size.width }, 0.5f)
    }

    @Test
    fun theTrailScrollsBesideALeadThatStaysPut() {
        show()
        go(1f)
        val lead = place("lead")
        val trail = place("trail")
        scrollTo(400)
        assertEquals(lead, place("lead"))
        assertEquals(trail.y - 400, place("trail").y)
    }

    @Test
    fun aLeadTallerThanThePageScrollsOnItsOwnAndComesBackWhole() {
        show(leadHeight = 900)
        go(1f)
        val trail = place("trail")
        rule.onNodeWithTag("lead").performTouchInput { down(Offset(50f, 500f)); repeat(10) { moveBy(Offset(0f, -20f), 100) }; moveBy(Offset.Zero, 500); up() }
        rule.waitForIdle()
        assertTrue(leadScroll.value > 100)
        assertEquals(trail, place("trail"))
        var last = place("lead").y
        for (i in Steps - 1 downTo 0) {
            go(i / Steps.toFloat())
            val now = place("lead").y
            assertTrue("lead jumped ${now - last}", abs(now - last) < 60)
            last = now
        }
        assertEquals(20f, last)
    }

    @Test
    fun aDragOnTheLeadScrollsTheOneColumnPage() {
        show()
        rule.onNodeWithTag("lead").performTouchInput { down(Offset(50f, 250f)); repeat(10) { moveBy(Offset(0f, -20f)) }; up() }
        rule.waitForIdle()
        assertTrue(scroll.value > 100)
        assertEquals(20f - scroll.value, place("lead").y)
    }

    @Test
    fun thereAndBackKeepsTheCompositionAndMovesSmoothly() {
        for (start in listOf(0, 100, 1500)) {
            if (composed.isEmpty()) show()
            go(0f)
            scrollTo(start)
            val before = composed.toMap()
            val home = place("lead") to place("trail")
            // Out most of the way, back a little, out to the end, then home: turning round is part of the path.
            val path = (0..30) + (30 downTo 12) + (12..Steps) + (Steps downTo 0)
            var last = home.second
            val seen = mutableMapOf<Int, Offset>()
            for (step in path) {
                go(step / Steps.toFloat())
                val now = place("trail")
                assertTrue("trail jumped ${now - last} at $step from $start", (now - last).getDistance() < 60f)
                last = now
                seen[step]?.let { assertTrue("step $step differs: $it, $now", (it - now).getDistance() <= 1.5f) }
                seen[step] = now
            }
            assertEquals(home, place("lead") to place("trail"))
            assertEquals(start, rule.runOnIdle { scroll.value })
            assertEquals("recomposed during the motion", before, composed)
            assertEquals(0, disposed)
        }
    }

    @Test
    fun aPebbleBeingReadStaysWhereItIsVertically() {
        show()
        scrollTo(1500)
        val y = place("trail").y
        for (i in 1..Steps) {
            go(i / Steps.toFloat())
            assertEquals(y, place("trail").y, 1f)
        }
    }

    @Test
    fun theTopOfTwoColumnsOpensAtTheTopOfOne() {
        progress.floatValue = 1f
        show()
        for (i in Steps downTo 0) go(i / Steps.toFloat())
        assertEquals(0, rule.runOnIdle { scroll.value })
        assertEquals(20f, place("lead").y)
    }

    @Test
    fun anOpenSeatHoldsTheTrailOffOnlyInOneColumn() {
        show()
        val closed = place("trail").y
        seatHeight.intValue = 80
        rule.waitForIdle()
        // The seat brings its own top gap in place of the trail's, which then follows at the stack's row gap.
        assertEquals(closed + 80 - gapsDiffer, place("trail").y)
        go(1f)
        val beside = place("trail").y
        seatHeight.intValue = 0
        rule.waitForIdle()
        assertEquals(beside, place("trail").y)
    }

    @Test
    fun rightToLeftMirrorsTheColumns() {
        show(rtl = true)
        go(1f)
        assertTrue(place("trail").x < place("lead").x)
    }

    private companion object {
        const val PageWidth = 800
        const val PageHeight = 600
        const val Steps = 40
    }
}
