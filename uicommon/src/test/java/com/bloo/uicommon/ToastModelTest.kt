package com.bloo.uicommon

import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

/** Repeated messages re-arm instead of stacking; different ones still stack. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ToastModelTest {
    @Test
    fun aRepeatedMessageRearmsInsteadOfStacking() {
        val state = ToastState()
        state.show("Saved", ToastKind.SUCCESS)
        val before = state.items.single().expireAt
        ShadowSystemClock.advanceBy(Duration.ofMillis(500))
        state.show("Saved", ToastKind.SUCCESS)
        assertEquals(1, state.items.size)
        assertTrue(state.items.single().expireAt > before, "re-armed")
    }

    @Test
    fun differentMessagesStillStack() {
        val state = ToastState()
        state.show("Saved", ToastKind.SUCCESS)
        state.show("Failed", ToastKind.ERROR)
        assertEquals(2, state.items.size)
    }

    @Test
    fun theSameTextOfAnotherKindIsItsOwnToast() {
        val state = ToastState()
        state.show("Done", ToastKind.INFO)
        state.show("Done", ToastKind.ERROR)
        assertEquals(2, state.items.size)
    }
}
