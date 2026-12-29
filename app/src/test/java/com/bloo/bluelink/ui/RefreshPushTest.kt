package com.bloo.bluelink.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.BlooSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class RefreshPushTest {
    @get:Rule val rule = createComposeRule()

    /** While a refresh runs, the page sits below the disc's band instead of under it. */
    @Test fun thePageMovesDownWhileRefreshing() {
        val refreshing = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                Refreshable(refreshing = refreshing.value, onRefresh = {}) { Box(Modifier.fillMaxSize().pullPage().testTag("page")) }
            }
        }
        val rest = rule.onNodeWithTag("page").getUnclippedBoundsInRoot().top
        assertEquals(0.dp, rest)
        refreshing.value = true
        rule.waitForIdle()
        val pushed = rule.onNodeWithTag("page").getUnclippedBoundsInRoot().top
        assertTrue(pushed >= BlooSize.IndicatorSize, "page top at $pushed")
        refreshing.value = false
        rule.waitForIdle()
        assertEquals(0.dp, rule.onNodeWithTag("page").getUnclippedBoundsInRoot().top)
    }

    /** Two cars side by side: the one refreshing makes room and has the disc over its own middle; the other does not stir. */
    @Test fun onlyTheRefreshingColumnMoves() {
        val indicator = com.bloo.uicommon.RefreshIndicatorState()
        val right = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                CompositionLocalProvider(com.bloo.uicommon.LocalRefreshIndicator provides indicator) {
                    androidx.compose.foundation.layout.Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) { Refreshable(false, onRefresh = {}) { Box(Modifier.fillMaxSize().pullPage().testTag("left")) } }
                        Box(Modifier.weight(1f)) { Refreshable(right.value, onRefresh = {}) { Box(Modifier.fillMaxSize().pullPage().testTag("right")) } }
                    }
                    com.bloo.uicommon.PullRefreshIndicatorHost(indicator, hazeState = null, modifier = Modifier.testTag("disc"))
                }
            }
        }
        rule.runOnUiThread {
            // A page kept ready but never placed, and one slid off the window: neither may show a disc, in the middle or anywhere.
            indicator.lane("unplaced").refreshing = true
            indicator.lane("offscreen").apply { centre = -300f; refreshing = true }
        }
        right.value = true
        rule.waitForIdle()
        assertEquals(0.dp, rule.onNodeWithTag("left").getUnclippedBoundsInRoot().top)
        val column = rule.onNodeWithTag("right").getUnclippedBoundsInRoot()
        assertTrue(column.top >= BlooSize.IndicatorSize, "the refreshing column at ${column.top}")
        val disc = rule.onNodeWithTag("disc").getUnclippedBoundsInRoot()
        assertEquals(((column.left + column.right) / 2).value, ((disc.left + disc.right) / 2).value, 1f, "the disc is over its own column")
    }

    /** The page always starts below the disc, stretched as it is by a hard pull. */
    @Test fun aHardPullKeepsThePageBelowTheStretchedDisc() {
        val size = BlooSize.IndicatorSize.value
        val rest = BlooSize.RestBelowStatusBar.value
        listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 4f).forEach { pull ->
            val at = com.bloo.uicommon.pullFingerPosition(pull)
            val stretched = size * (1f + com.bloo.uicommon.PullDiscStretch * com.bloo.uicommon.pullStretch(pull))
            val discBottom = -size + at * (size + rest) + stretched
            val pageTop = at * (rest + size + 12f) + com.bloo.uicommon.pullStretch(pull) * com.bloo.uicommon.PullDiscStretch * size
            assertTrue(pageTop >= discBottom, "pull $pull: page $pageTop, disc $discBottom")
        }
    }
}
