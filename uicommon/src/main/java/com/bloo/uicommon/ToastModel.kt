package com.bloo.uicommon

import android.os.SystemClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

@Stable
class Toast(val id: Long, val message: String, val type: ToastKind, expireAt: Long, hardExpireAt: Long = expireAt + MaxLifetimeExtraMs) {
    var expireAt by mutableLongStateOf(expireAt)
    /** The latest it may stay however often a repeat re-arms it: a message that keeps repeating must still go. */
    var hardExpireAt by mutableLongStateOf(hardExpireAt)
    var leaving by mutableStateOf(false)
    /** True when it was swiped away: it has already flown off the screen, so it is dropped the moment it is marked leaving. */
    var flung by mutableStateOf(false)
}

@Stable
class ToastState {
    val items = mutableStateListOf<Toast>()
    private var nextId = 0L

    /**
     * While true no toast's clock runs: the search results are covering the stack, the app is in the
     * background, or a finger is holding a toast. Set by the host through [pauseClocks].
     */
    var paused by mutableStateOf(false)
        private set
    private var pausedAt = 0L

    /** True while the collapsed pile is fanned out into one card per toast. */
    var expanded by mutableStateOf(false)
        private set

    fun fan(open: Boolean) { expanded = open }
    fun toggleStack() { expanded = !expanded }

    /** The expiry a new toast gets: its own duration, but never before the last live one plus a stagger. */
    private fun nextExpiry(now: Long, durationMs: Long): Long {
        val lastLive = items.filter { !it.leaving }.maxOfOrNull { it.expireAt } ?: 0L
        return maxOf(now + durationMs, lastLive + ExpiryStaggerMs)
    }

    @Synchronized
    fun show(message: String, type: ToastKind) {
        // A blank message is a caller bug, not something to put a pill on screen for.
        if (message.isBlank()) return
        val now = SystemClock.elapsedRealtime()
        // Toasts that overstayed because no host was mounted to run their clocks (a show before the
        // UI exists, or a screen swap) are gone, not replayed as a burst later.
        items.removeAll { !paused && it.expireAt + StaleAfterMs < now }
        val duration = toastDurationMs(message, type)
        // The same message again re-arms the live one instead of stacking a twin: a retrying screen or a
        // held button must not bury the app in identical pills (the system Toast behaves the same way).
        val existing = items.lastOrNull { !it.leaving && it.message == message && it.type == type }
        if (existing != null) {
            existing.expireAt = maxOf(existing.expireAt, nextExpiry(now, duration) - (if (paused) now - pausedAt else 0L))
            existing.hardExpireAt = maxOf(existing.hardExpireAt, now + duration + MaxLifetimeExtraMs)
            return
        }
        // Created while the clocks are paused: resuming adds the whole pause to every live toast, so this one
        // starts the pause already owed, and nets out to its intended duration.
        val expire = nextExpiry(now, duration) - (if (paused) now - pausedAt else 0L)
        items += Toast(nextId++, message, type, expire, now + duration + MaxLifetimeExtraMs)
        trimToLimit()
    }

    /** Never more than [MaxToasts] live; the oldest are sent out, and any that have finished leaving are dropped. */
    private fun trimToLimit() {
        items.filter { !it.leaving }.dropLast(MaxToasts).forEach { it.leaving = true }
        // Leaving toasts are removed by their own exit animation. A backlog of them (a burst while the
        // stack is parked or unmounted) would never animate out, so cap that too.
        val leaving = items.filter { it.leaving }
        if (leaving.size > MaxToasts) items.removeAll(leaving.dropLast(MaxToasts).toSet())
    }

    @Synchronized
    fun dismiss(toast: Toast) {
        toast.leaving = true
    }

    /**
     * Stops or restarts every toast's clock. On resume each live toast gets back the time it spent
     * paused, so a message the user could not see is not spent while they were away from it.
     */
    @Synchronized
    fun pauseClocks(value: Boolean) {
        if (value == paused) return
        val now = SystemClock.elapsedRealtime()
        if (value) {
            pausedAt = now
        } else {
            val spent = now - pausedAt
            items.forEach { if (!it.leaving) { it.expireAt += spent; it.hardExpireAt += spent } }
        }
        paused = value
    }
}

const val MaxToasts = 4

const val ExpiryStaggerMs = 450L

const val ExpandedIdleMs = 7_000L

const val StaleAfterMs = 3_000L

const val MaxLifetimeExtraMs = 8_000L

fun toastDurationMs(message: String, type: ToastKind): Long =
    if (type == ToastKind.ERROR) (5_500L + message.length * 45L).coerceAtMost(10_000L)
    else (3_500L + message.length * 30L).coerceAtMost(6_500L)
