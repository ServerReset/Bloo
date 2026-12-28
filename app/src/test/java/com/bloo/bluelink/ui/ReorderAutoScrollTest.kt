package com.bloo.bluelink.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.ReorderableRows
import kotlin.test.Test
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class ReorderAutoScrollTest {
    @get:Rule val rule = createComposeRule()

    @Test fun carryingARowToTheBottomEdgeScrollsTheListAndTakesTheRowAlong() {
        lateinit var scroll: ScrollState
        var order = (0..30).toList()
        rule.setContent {
            scroll = rememberScrollState()
            Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                ReorderableRows(items = order, keyOf = { it }, onReorder = { order = it }, autoScroll = scroll) { item, handle, _ ->
                    Box(Modifier.fillMaxWidth().height(60.dp).testTag("row$item").then(handle))
                }
            }
        }
        val bottom = rule.onRoot().fetchSemanticsNode().size.height.toFloat()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("row0").performTouchInput {
            down(center)
            advanceEventTime(1_000)
            moveTo(Offset(center.x, bottom - 4f))
        }
        rule.mainClock.advanceTimeBy(1_500)
        rule.runOnIdle { assertTrue(scroll.value > 200, "scrolled ${scroll.value}px") }
        rule.onNodeWithTag("row0").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.runOnIdle { assertTrue(order.indexOf(0) > 8, "row 0 landed at ${order.indexOf(0)}") }
    }
}
