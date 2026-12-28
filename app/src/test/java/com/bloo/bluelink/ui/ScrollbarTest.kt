package com.bloo.bluelink.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.blooScrollbar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class ScrollbarTest {
    @get:Rule val rule = createComposeRule()

    /** Takes the thumb at the top right and pulls it half way down the window. */
    private fun dragThumb() {
        rule.mainClock.advanceTimeBy(400) // shown on arrival
        rule.onNodeWithTag("page").performTouchInput {
            down(Offset(width - 4f, 10f))
            moveBy(Offset(0f, height / 2f))
            up()
        }
    }

    @Test fun draggingTheThumbScrollsAPageFurtherThanTheFingerMoved() {
        lateinit var scroll: ScrollState
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                scroll = rememberScrollState()
                Column(Modifier.fillMaxSize().testTag("page").blooScrollbar(scroll).verticalScroll(scroll)) {
                    repeat(60) { Box(Modifier.fillMaxWidth().height(80.dp)) }
                }
            }
        }
        dragThumb()
        rule.runOnIdle { assertTrue(scroll.value > 1500, "half the track is half the page: ${scroll.value}") }
    }

    @Test fun itDragsALazyListToo() {
        lateinit var list: LazyListState
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                list = rememberLazyListState()
                LazyColumn(Modifier.fillMaxSize().testTag("page").blooScrollbar(list), state = list) {
                    items(60) { Box(Modifier.fillMaxWidth().height(80.dp)) }
                }
            }
        }
        dragThumb()
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { assertTrue(list.firstVisibleItemIndex > 20, "row ${list.firstVisibleItemIndex}") }
    }

    @Test fun aDragAwayFromTheEdgeIsLeftToThePage() {
        lateinit var scroll: ScrollState
        rule.setContent {
            MaterialTheme {
                scroll = rememberScrollState()
                Column(Modifier.fillMaxSize().testTag("page").blooScrollbar(scroll).verticalScroll(scroll)) {
                    repeat(60) { Box(Modifier.fillMaxWidth().height(80.dp)) }
                }
            }
        }
        rule.onNodeWithTag("page").performTouchInput {
            down(Offset(width / 2f, 10f))
            moveBy(Offset(0f, height / 2f))
            up()
        }
        rule.runOnIdle { assertEquals(0, scroll.value, "a pull down at the top moves nothing") }
    }
}
