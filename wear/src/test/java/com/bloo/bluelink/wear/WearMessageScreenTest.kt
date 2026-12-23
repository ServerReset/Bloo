package com.bloo.bluelink.wear

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertCountEquals
import com.bloo.bluelink.wear.WearMessageScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The watch's standard full screen: title, optional detail, optional extra - and nothing more. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w384dp-h384dp-mdpi")
class WearMessageScreenTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun showsTitleDetailAndExtra() {
        rule.setContent {
            WearMessageScreen(
                icon = Icons.Filled.Warning,
                title = "Waiting for your phone",
                detail = "Open Bloo on your phone.",
                extra = { Text("1234") },
            )
        }
        rule.onNodeWithText("Waiting for your phone").assertIsDisplayed()
        rule.onNodeWithText("Open Bloo on your phone.").assertIsDisplayed()
        rule.onNodeWithText("1234").assertIsDisplayed()
    }

    @Test
    fun aMissingDetailTakesNoRoom() {
        rule.setContent { WearMessageScreen(icon = Icons.Filled.Warning, title = "No cars yet") }
        rule.onNodeWithText("No cars yet").assertIsDisplayed()
        rule.onAllNodes(hasText("Open Bloo on your phone.")).assertCountEquals(0)
    }
}
