package com.bloo.uicommon

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import kotlin.test.Test
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A section's panel holds more than facts: whatever is put in it must draw, not crash the page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SectionPanelContentTest {
    @get:Rule val rule = createComposeRule()

    @Test fun aPanelTakesTilesGridsAndLayoutsThatCannotBeAskedTheirSize() {
        rule.setContent {
            MaterialTheme {
                PebbleSection("From the car", Icons.Filled.Info) {
                    StatusRow("Engine", "Off")
                    StatTiles(listOf(StatTile("Front left", "35 psi"), StatTile("Front right", "36 psi")))
                    BoxWithConstraints { Text("measured inside") }
                    Text("A note below")
                }
            }
        }
        listOf("Off", "35 psi", "36 psi", "measured inside", "A note below").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
    }
}
