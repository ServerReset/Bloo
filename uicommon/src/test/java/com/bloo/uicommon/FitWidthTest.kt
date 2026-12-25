package com.bloo.uicommon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The car card's two layout rules: it is never too short for its text, and its figures are never cut off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w600dp-h800dp-mdpi")
class FitWidthTest {
    @get:Rule
    val rule = createComposeRule()

    private fun figures(room: Int) = rule.setContent {
        Box(Modifier.width(room.dp)) {
            Row(Modifier.fillMaxWidth().shrinkToWidth().testTag("row"), horizontalArrangement = Arrangement.SpaceBetween) {
                Spacer(Modifier.size(100.dp, 40.dp).testTag("left"))
                Spacer(Modifier.size(100.dp, 40.dp).testTag("right"))
            }
        }
    }

    @Test
    fun `with room the figures stand at the two edges at full size`() {
        figures(300)
        rule.onNodeWithTag("right").assertLeftPositionInRootIsEqualTo(200.dp).assertHeightIsEqualTo(40.dp)
    }

    @Test
    fun `without room both get smaller together and end inside`() {
        figures(150)
        val right = rule.onNodeWithTag("right").getBoundsInRoot()
        assertTrue(right.right <= 150.5.dp, "$right")
        assertEquals(75f, right.width.value, 1f)
        assertEquals(75f, rule.onNodeWithTag("left").getBoundsInRoot().width.value, 1f)
    }

    @Test
    fun `a band follows its ratio but stays tall enough for its text and below its cap`() {
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                for ((tag, w) in listOf("narrow" to 200, "phone" to 380, "wide" to 580)) {
                    Box(Modifier.width(w.dp)) { Spacer(Modifier.cappedAspect(16f / 9f, 300f, 160f).testTag(tag)) }
                }
            }
        }
        rule.onNodeWithTag("narrow").assertHeightIsEqualTo(160.dp)
        rule.onNodeWithTag("phone").assertHeightIsEqualTo(213.dp)
        rule.onNodeWithTag("wide").assertHeightIsEqualTo(300.dp)
    }
}
