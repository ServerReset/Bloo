package com.bloo.uicommon

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Text changes like the reels of a slot machine. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SlotRollTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun `a reading that fell rolls down, anything else up`() {
        assertEquals(-1f, slotWay("72%", "71%"))
        assertEquals(1f, slotWay("9 mi", "12 mi"))
        assertEquals(-1f, slotWay("1,200 mi", "990 mi"))
        assertEquals(1f, slotWay("Locked", "Unlocked"))
        assertEquals(1f, slotWay("Off", "72°"))
    }

    @Test fun `short text rolls by letter, longer by word, a paragraph by line`() {
        assertEquals(6, slotPieces("Locked") { 0 }.size)
        assertEquals(listOf(0..0, 2..2), slotPieces("a b") { 0 })
        assertEquals(7, slotPieces("one two three four five six of them".substring(0, 30)) { 0 }.size)
        assertEquals(2, slotPieces("x".repeat(60) + " " + "y".repeat(60)) { if (it < 61) 0 else 1 }.size)
        // Letters that join are never cut apart.
        assertEquals(1, slotPieces("مقفل") { 0 }.size)
    }

    @Test fun `what did not change is kept, wherever it moved to`() {
        fun kept(a: String, b: String) = keptPieces(a.map { "$it" }, b.map { "$it" }) { _, _ -> false }.toList()
        assertEquals(listOf(-1, 1, 2), kept("80%", "90%"))
        assertEquals(listOf(-1, -1, -1, 1, 2, 3, 4, 5), kept("Locked", "Unlocked"))
        assertEquals(listOf(-1, -1), kept("9%", "ab"))
    }

    private fun pixels() = rule.onRoot().captureToImage().asAndroidBitmap().let { b -> IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) } }

    @Test fun `a change passes through the roll and settles on the new text`() {
        val text = mutableStateOf("Locked 72%")
        rule.setContent {
            MaterialTheme {
                Column(Modifier.background(Color.White).padding(20.dp)) { Box { RevealText(text.value, color = Color.Black) } }
            }
        }
        rule.waitForIdle()
        val before = pixels()
        // Well after the last change, so it is not taken for a ticker.
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(1))
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { text.value = "Parked 68%" }
        rule.waitForIdle()
        repeat(9) { rule.mainClock.advanceTimeByFrame() }
        val middle = pixels()
        System.getenv("SLOT_OUT")?.let { out ->
            java.io.File(out).outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        rule.mainClock.advanceTimeBy(2_000)
        rule.waitForIdle()
        val after = pixels()
        assertFalse(middle.contentEquals(before), "it has left the old text")
        assertFalse(middle.contentEquals(after), "and is not at the new one yet")
        rule.onNodeWithText("Parked 68%").assertExists()
        assertTrue(after.any { it != android.graphics.Color.WHITE })
    }

    @Test fun anOdometerPassesEveryDigitOnTheWay() {
        // Up from 7 to 9 passes 8; down from 2 to 0 passes 1; the wheel wraps past 9 and below 0.
        assertEquals(listOf('7', '8', '9'), wheelDigits('7', '9', 1f))
        assertEquals(listOf('2', '1', '0'), wheelDigits('2', '0', -1f))
        assertEquals(listOf('9', '0', '1'), wheelDigits('9', '1', 1f))
        assertEquals(listOf('0', '9', '8'), wheelDigits('0', '8', -1f))
        assertEquals(listOf('4'), wheelDigits('4', '4', 1f))
    }
}

