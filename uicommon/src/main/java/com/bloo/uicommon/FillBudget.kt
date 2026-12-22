package com.bloo.uicommon

/**
 * A per-frame budget shared by every composed car page's pebble fill. The pager keeps neighbour
 * pages alive (see [PerfOverrides.pagerBeyond]), so without a shared budget each page composes a
 * pebble in the same frame, and the frame cost grows with how many pages are composed. This caps
 * the total work per frame no matter how many pages there are; pages wait their turn on the frame
 * clock instead.
 *
 * Not thread-safe on purpose: every caller is the app's main thread (Compose frame clock), and a
 * lock would cost more than the budget saves.
 */
class FillBudget(private val perFrame: Int = 2) {
    private var frameNanos = Long.MIN_VALUE
    private var used = 0

    /** True when [frame] still has room; consumes one slot when it does. */
    fun claim(frame: Long): Boolean {
        if (frame != frameNanos) {
            frameNanos = frame
            used = 0
        }
        if (used >= perFrame) return false
        used++
        return true
    }
}

/** The one budget the app's composed pages share. */
val sharedFillBudget = FillBudget()
