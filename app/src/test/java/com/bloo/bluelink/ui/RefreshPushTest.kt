package com.bloo.bluelink.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
                val pull = remember { mutableFloatStateOf(0f) }
                CompositionLocalProvider(LocalPullFraction provides pull) {
                    Refreshable(refreshing = refreshing.value, onRefresh = {}) { Box(Modifier.fillMaxSize().testTag("page")) }
                }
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
}
