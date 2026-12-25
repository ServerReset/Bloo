package com.bloo.bluelink.wear

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The face's pull to refresh. A swipe up the pager took in full once read as a pull down (it subtracted what the pager consumed from
 * what was left over), which stretched the face and left the pager stuck part-way between pages.
 */
class WearPullRefreshTest {
    private fun pull() = WearPullRefresh(CoroutineScope(Dispatchers.Unconfined), thresholdPx = 100f, canPull = { true }, onRefresh = {})

    @Test fun aSwipeUpThePagerTookIsNotAPull() {
        val p = pull()
        val left = p.connection.onPostScroll(consumed = Offset(0f, -80f), available = Offset.Zero, source = NestedScrollSource.UserInput)
        assertEquals(Offset.Zero, left)
        assertEquals(0f, p.pulledPx)
    }

    @Test fun aDownwardDragNothingElseTookIsAPull() {
        val p = pull()
        p.connection.onPostScroll(consumed = Offset.Zero, available = Offset(0f, 30f), source = NestedScrollSource.UserInput)
        assertEquals(30f, p.pulledPx)
    }

    @Test fun thePullArmsOnceAsItPassesTheRefreshPoint() {
        var armed = 0
        val p = WearPullRefresh(CoroutineScope(Dispatchers.Unconfined), thresholdPx = 100f, canPull = { true }, onArmed = { armed++ }, onRefresh = {})
        repeat(5) { p.connection.onPostScroll(Offset.Zero, Offset(0f, 30f), NestedScrollSource.UserInput) }
        assertEquals(1, armed)
    }
}
