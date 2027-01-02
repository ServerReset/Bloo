package com.bloo.uicommon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Picking a card up: the stack closes over it while it is away, it pins when put down on the car's column, comes back into the stack
 * where it is put down, and a press that goes nowhere changes nothing. The pinned column is on the left, the stack on the right.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h800dp-mdpi")
class CardCarryTest {
    @get:Rule val rule = createComposeRule()

    private val order = mutableStateListOf("a", "b", "c", "d")
    private val pinned = mutableStateOf<String?>(null)
    private lateinit var carry: CardCarry

    private fun page() {
        rule.setContent {
            MaterialTheme {
                carry = rememberCardCarry()
                carry.onPin = { pinned.value = it }
                carry.onUnpin = { pinned.value = null }
                CardCarryHost(carry, Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxSize()) {
                        Column(Modifier.width(200.dp).height(800.dp).onGloballyPositioned { carry.pinnedColumn = it }) {
                            val held = carry.key
                            if (held != null && carry.overPinned) {
                                var zone: androidx.compose.ui.layout.LayoutCoordinates? = null
                                carry.pinnedZone = { zone?.windowRect() }
                                CarryDropZone(Modifier.width(200.dp).height(60.dp).onGloballyPositioned { zone = it })
                            }
                            pinned.value?.let { p ->
                                val away = held == p
                                Box(
                                    Modifier.carryCard(carry, p, pinned = true).carryHandle(carry, p, fromPinned = true)
                                        .width(200.dp).height(if (away) 0.dp else 60.dp).testTag("pinned-$p"),
                                )
                            }
                        }
                        ReorderableRows(
                            items = order.toList(),
                            keyOf = { it },
                            onReorder = { new -> order.clear(); order.addAll(new) },
                            modifier = Modifier.width(200.dp),
                            spacing = 10.dp,
                            carry = carry,
                        ) { item, handle, _ ->
                            if (item != pinned.value) {
                                Box(Modifier.carryCard(carry, item, pinned = false).then(handle).width(200.dp).height(60.dp).testTag(item))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun top(tag: String) = rule.onNodeWithTag(tag).getBoundsInRoot().top.value

    /** Long-press [tag] and carry it by [by] from its centre, optionally letting go. */
    private fun lift(tag: String, by: Offset, release: Boolean = true, check: () -> Unit = {}) {
        rule.onNodeWithTag(tag).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            // A couple of steps, as a finger would: the first crosses the slop.
            moveTo(center + by / 2f)
            moveTo(center + by)
        }
        rule.waitForIdle()
        check()
        if (release) {
            rule.onNodeWithTag(tag).performTouchInput { up() }
            rule.waitForIdle()
        }
    }

    @Test fun carryingACardToTheCarColumnPinsItAndTheStackClosesUp() {
        page()
        val cBefore = top("c")
        lift("b", Offset(-200f, 0f)) {
            // While it is over the car's column the stack has closed over where it was.
            assertTrue(top("c") < cBefore - 40f, "c did not move up: ${top("c")} from $cBefore")
            assertEquals("b", carry.key)
            assertTrue(carry.overPinned)
        }
        assertEquals("b", pinned.value)
        assertEquals(listOf("a", "b", "c", "d"), order.toList(), "pinning does not reorder the stack")
    }

    @Test fun carryingThePinnedCardIntoTheStackUnpinsItWhereItIsPutDown() {
        pinned.value = "d"
        page()
        // The stack shows a, b, c (d is pinned). Put d down between a and b: over b's top half.
        val bTop = top("b")
        val dTop = top("pinned-d")
        lift("pinned-d", Offset(200f, bTop + 10f - (dTop + 30f))) {
            assertEquals(false, carry.overPinned)
            // The stack has opened a place under the finger: b has moved down for it.
            assertTrue(top("b") > bTop + 40f, "no gap opened: ${top("b")} from $bTop")
        }
        assertEquals(null, pinned.value)
        assertEquals(listOf("a", "d", "b", "c"), order.toList())
    }

    @Test fun carryingWithinTheStackReorders() {
        page()
        val cTop = top("c")
        lift("a", Offset(0f, cTop + 40f - (top("a") + 30f)))
        assertEquals(null, pinned.value)
        assertEquals(listOf("b", "c", "a", "d"), order.toList())
    }

    @Test fun aPressThatGoesNowhereChangesNothing() {
        page()
        lift("b", Offset(0f, 2f))
        assertEquals(null, pinned.value)
        assertEquals(listOf("a", "b", "c", "d"), order.toList())
        assertEquals(null, carry.key)
    }
}
