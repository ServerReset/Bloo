package com.bloo.bluelink.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/**
 * How a foldable is being held, from the system's own fold report: [flip] for a horizontal hinge (a clamshell), and [tabletop] while it
 * is half open, with the hinge's top and bottom in window pixels.
 */
data class FoldState(val flip: Boolean = false, val tabletop: Boolean = false, val hingeTop: Int = 0, val hingeBottom: Int = 0)

/** Set by renders and tests, which have no hinge; null reads the device's. */
val LocalFoldOverride = compositionLocalOf<FoldState?> { null }

/** The window's fold, following it as the phone is opened and closed. Nothing (all false) on a phone without one. */
@Composable
internal fun rememberFoldState(): FoldState {
    LocalFoldOverride.current?.let { return it }
    val context = LocalContext.current
    val activity = remember(context) { generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull() }
        ?: return FoldState()
    val state by produceState(FoldState(), activity) {
        runCatching {
            WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { info ->
                val fold = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
                value = fold?.let {
                    val across = it.orientation == FoldingFeature.Orientation.HORIZONTAL
                    FoldState(
                        flip = across,
                        tabletop = across && it.state == FoldingFeature.State.HALF_OPENED,
                        hingeTop = it.bounds.top,
                        hingeBottom = it.bounds.bottom,
                    )
                } ?: FoldState()
            }
        }
    }
    return state
}

/** The tallest a car's photo may be drawn: less on a clamshell, and on a cover screen, where height is what there is least of. */
internal fun heroPhotoCap(flip: Boolean, windowWidthDp: Float, windowHeightDp: Float, usual: Float): Float = when {
    windowHeightDp < CoverHeightDp -> minOf(usual, windowHeightDp * 0.3f)
    flip && windowWidthDp < 600f -> minOf(usual, windowHeightDp * 0.17f)
    else -> usual
}

/** Below this height a window is a cover screen or a split sliver. */
internal const val CoverHeightDp = 480f
