package com.bloo.uicommon

import androidx.compose.runtime.compositionLocalOf
import com.bloo.bluelink.data.DeviceState
import com.bloo.bluelink.data.PowerPolicy
import androidx.compose.runtime.State
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.first

/**
 * The two device-condition locals the shared components read. Declared here because [RevealText] reads
 * both and the watch uses it too; the app still provides them at its root.
 */

/** True when the user has disabled animations in Accessibility settings. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/**
 * The device-resource policy (battery saver, thermal throttling), collected ONCE at the app root:
 * every "lean" decision reads it, never the system directly. Per-call-site collection meant hundreds of
 * collectors created mid-swipe.
 */
val LocalPowerPolicy = compositionLocalOf {
    PowerPolicy.of(DeviceState())
}

/**
 * [PowerPolicy.lean] alone, provided beside [LocalPowerPolicy]: code that only asks "running lean?" (every text's entrance, plain
 * motion) reads this, so a policy change that leaves lean alone (the frame governor's blur step) recomposes none of it.
 */
val LocalPowerLean = compositionLocalOf { false }

/**
 * Whether animations are off in Accessibility settings, cached for the process: it is a synchronous
 * binder IPC on the first-frame path, and remember{} would still pay it per theme instance.
 */
private var reduceMotionCache: Boolean? = null

fun reduceMotionCached(context: android.content.Context): Boolean =
    reduceMotionCache ?: runCatching {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false).also { reduceMotionCache = it }

/** The pager's idle state, where a screen wants to pause work during a swipe. */
val LocalPagerIdle = staticCompositionLocalOf<State<Boolean>?> { null }

/**
 * Waits until this pager-idle state reads true, so work pauses while a swipe is settling. A null state
 * (no pager above) and an already-true state return at once: one idiom for every caller, so none of them
 * starts observing a state that is already idle.
 */
suspend fun State<Boolean>?.awaitIdle() {
    if (this == null || value) return
    snapshotFlow { value }.first { it }
}
