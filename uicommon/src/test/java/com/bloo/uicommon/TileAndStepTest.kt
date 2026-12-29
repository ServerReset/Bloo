package com.bloo.uicommon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.compose.ui.unit.height
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A pressed tile takes room from its neighbours, and a page under tabs steps over to the next instead of blinking. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h800dp")
class TileAndStepTest {
    @get:Rule val rule = createComposeRule()

    private fun width(label: String) = rule.onNodeWithText(label).getUnclippedBoundsInRoot().width

    @Test fun aPressedTileStretchesAndItsNeighboursSquash() {
        rule.setContent {
            MaterialTheme { Box(Modifier.width(360.dp)) { DsTileGrid(listOf("One", "Two", "Six").map { DsTile(it, null) {} }) } }
        }
        val rest = width("Two")
        assertEquals(rest.value, width("One").value, 1f)
        rule.onNodeWithText("Two").performTouchInput { down(center) }
        rule.waitForIdle()
        assertTrue(width("Two") > rest + 8.dp, "pressed: ${width("Two")} from $rest")
        assertTrue(width("One") < rest && width("Six") < rest, "the neighbours give way")
        rule.onNodeWithText("Two").performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(rest.value, width("Two").value, 1f)
    }

    @Test fun aPageStepsOverAndItsHeightEases() {
        val page = mutableIntStateOf(0)
        rule.setContent {
            MaterialTheme {
                StepSwap(page.intValue, Modifier.testTag("swap")) { shown ->
                    Box(Modifier.fillMaxWidth().height(if (shown == 0) 100.dp else 300.dp).testTag("page$shown"))
                }
            }
        }
        fun height() = rule.onNodeWithTag("swap").getUnclippedBoundsInRoot().height
        assertEquals(100f, height().value, 1f)
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { page.intValue = 1 }
        rule.waitForIdle()
        repeat(5) { rule.mainClock.advanceTimeByFrame() }
        // Part way: both pages are there, the new one still off to the side, and the height is between the two.
        rule.onNodeWithTag("page0").assertExists()
        assertTrue(rule.onNodeWithTag("page1").getUnclippedBoundsInRoot().left > 0.dp, "the next page comes in from the side")
        assertTrue(height() < 299.dp, "the height eases: ${height()}")
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithTag("page0").assertDoesNotExist()
        assertEquals(300f, height().value, 1f)
    }
}
