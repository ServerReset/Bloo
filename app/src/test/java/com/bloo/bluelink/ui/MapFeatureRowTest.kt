package com.bloo.bluelink.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class MapFeatureRowTest {
    @get:Rule val rule = createComposeRule()

    @Test fun theButtonsReachBothEdges() {
        rule.setContent {
            MaterialTheme {
                MapFeatureRow(
                    com.bloo.bluelink.ui.strings.StringsEn.let { listOf(it.mapCarTab, it.mapMeTab, it.mapRefreshTab, it.mapShareTab, it.openInMaps) }.map { MapFeature(Icons.Filled.Star, it, onClick = {}) },
                    Modifier.fillMaxWidth(),
                )
            }
        }
        val buttons = rule.onAllNodes(hasClickAction())
        val first = buttons[0].getUnclippedBoundsInRoot()
        // Each button answers twice (its group slot and itself), so the last is found by count rather than by five.
        val last = buttons[buttons.fetchSemanticsNodes().lastIndex].getUnclippedBoundsInRoot()
        assertTrue(first.left <= 16.dp, "starts at ${first.left}")
        assertTrue(last.right >= 395.dp, "ends at ${last.right}")
    }
}
