package com.bloo.bluelink.perf

/**
 * The frame governor's step 2 decision (see [AdaptiveFrameRate]), with no Android in it so it can be tested: fed each frame's duration,
 * it says when to set the costliest drawing aside (most of the last [window] frames over one 60 Hz frame) and when to bring it back
 * (nothing over budget for [recoverMs]). A second step-aside is for the rest of the run, so the effects never flicker on and off.
 */
internal class FrameBudgetJudge(
    /** One frame at the rate to hold; set per screen at install (a 60 Hz panel holds 60, a faster one 90). */
    var budgetMs: Float = 1000f / 60f,
    private val window: Int = 48,
    private val overToTrip: Int = 24,
    /** Frames in the first moments after start are slow on every phone (first compositions, shader warm-up): not judged. */
    private val settleMs: Long = 5_000L,
    private val recoverMs: Long = 20_000L,
    /** Longer than this is a pause (the first frame after idling reports the whole pause), not an overrun. */
    private val pauseMs: Float = 700f,
) {
    private val recent = BooleanArray(window)
    private var cursor = 0
    private var overCount = 0
    private var startedAt = 0L
    private var lastOverAt = 0L

    /** Whether the costly drawing is set aside right now. */
    var struggling = false
        private set

    /** How many times it has been set aside this run. */
    var stepAsides = 0
        private set

    /** Whether a step-aside can still end: only the first can. */
    val canRecover: Boolean get() = struggling && stepAsides < 2

    /** (Re)starts the settle period, e.g. for a new activity. Keeps the verdict. */
    fun restart(now: Long) {
        startedAt = now
        recent.fill(false)
        cursor = 0
        overCount = 0
    }

    /** One frame of [frameMs] at [now]. Returns true when this frame tipped it into setting the drawing aside. */
    fun onFrame(frameMs: Float, now: Long): Boolean {
        if (now - startedAt < settleMs || frameMs > pauseMs) return false
        val over = frameMs > budgetMs * 1.05f
        if (recent[cursor]) overCount--
        recent[cursor] = over
        if (over) overCount++
        cursor = (cursor + 1) % window
        if (over) lastOverAt = now
        if (!struggling && overCount >= overToTrip) {
            struggling = true
            stepAsides++
            return true
        }
        return false
    }

    /** How many of the last [window] judged frames were over budget. */
    val overInWindow: Int get() = overCount

    /** Returns true when, at [now], the drawing should come back: the first step-aside, and nothing over budget for [recoverMs]. */
    fun checkRecover(now: Long): Boolean {
        if (!canRecover || now - lastOverAt < recoverMs) return false
        struggling = false
        recent.fill(false)
        overCount = 0
        return true
    }
}
