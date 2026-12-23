package com.bloo.uicommon

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The one way a status line asks to be announced: politely, optionally as a single merged node. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccessibilitySuiteTest {
    @get:Rule val rule = createComposeRule()

    private val polite = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    @Test
    fun announcesPolitely() {
        rule.setContent { Box(Modifier.testTag("line").announcesChanges()) }
        rule.onNodeWithTag("line").assert(polite)
    }

    @Test
    fun mergeDescendantsFoldsTheLineIntoOneNode() {
        rule.setContent {
            Box(Modifier.testTag("card").announcesChanges(mergeDescendants = true)) { Text("Charging") }
        }
        rule.onNodeWithTag("card")
            .assert(polite)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Text, listOf(androidx.compose.ui.text.AnnotatedString("Charging"))))
    }
}
