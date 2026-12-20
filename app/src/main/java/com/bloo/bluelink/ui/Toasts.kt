package com.bloo.bluelink.ui

import com.bloo.uicommon.ToastSlot

import com.bloo.uicommon.ExpandedIdleMs

import com.bloo.uicommon.Toast
import com.bloo.uicommon.ToastState

import com.bloo.uicommon.ToastKind

import com.bloo.uicommon.LocalSearchAnchor

import com.bloo.uicommon.toastClearance

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.layout.layout
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.lowPowerFloating
import dev.chrisbanes.haze.HazeState
import com.bloo.uicommon.MotionShort
import com.bloo.uicommon.GapRow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner


/** Minimum gap between one toast's expiry and the next, so they leave one after another. */

/** How far past its expiry a toast may linger before it is treated as stale (its clock never ran). */
/** How long a fanned-out pile stays open untouched before it folds back. */


/** How much longer than its own duration a repeating toast may live before it is dismissed regardless. */

/** The screen-edge inset the search element and the toast stack share. */

/** The narrowest a toast beside the search may get before it lifts above instead. */
private val MinBesideWidth = 220.dp

/** The widest a toast gets, however wide the display (a comfortable reading width). */

/** The toast card's root, so a test can pin its height to the search element's. */

/** How long a message stays: longer text and errors linger longer, up to a cap. */
/** One message on screen. Flipping [leaving] plays its exit; it is dropped from the stack once that finishes. */

/** The app's one toast stack, for any composable that needs to tell the user something. */
internal val LocalToasts = androidx.compose.runtime.staticCompositionLocalOf<ToastState?> { null }

/**
 * The stack of live toasts, oldest at the top and newest at the bottom. Each toast expires on its own clock,
 * but never before the one above it, so they always go oldest to newest however long each message is.
 *
 * A repeated message is just another toast: identical ones stack like any others, in the folded pile.
 */

/**
 * The toast stack, drawn above the screen and above the keyboard, newest at the bottom, going around
 * the search element.
 *
 * The stack is a single one-toast-tall [Box]: every toast is laid out at the same place and moved
 * purely by an animated `graphicsLayer` translation, so a toast entering, leaving or the stack
 * reflowing around it never re-lays-out (and so never re-rasterises the glass of) its neighbours.
 *
 * Every toast gets its own full slot (oldest on top, newest at the bottom); nothing is tucked behind
 * the newest or clipped. The placement around the search is itself animated, so dragging the search
 * from the centre to a side SLIDES the stack from "above it" to "beside it" instead of snapping.
 */
@Composable
internal fun ToastHost(state: ToastState, hazeState: HazeState, onCopy: (String) -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val anchor = LocalSearchAnchor.current

    // One clock for the whole stack: it stops while the search results cover it, while the app is
    // not on screen, and while a finger holds any toast.
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var held by remember { mutableIntStateOf(0) }
    val visible = state.items
    // More than one live toast collapses into a pile behind the newest; it fans out on a tap or an upward
    // swipe, and folds back on a swipe down, a second tap, or after a few idle seconds.
    val liveCount = visible.count { !it.leaving }
    val canExpand = liveCount > 1
    val expandedNow = state.expanded && canExpand
    LaunchedEffect(canExpand) { if (!canExpand) state.fan(false) }
    LaunchedEffect(expandedNow, liveCount) {
        if (expandedNow) {
            kotlinx.coroutines.delay(ExpandedIdleMs)
            state.fan(false)
        }
    }
    // The pile's openness, read per frame by each slot's layer.
    val expandFrac = animateFloatAsState(
        if (expandedNow) 1f else 0f,
        spring(dampingRatio = com.bloo.uicommon.SettleDamping, stiffness = Spring.StiffnessMediumLow),
        label = "toastExpand",
    )
    // Fanned out, the clocks stand still so the toasts can be read.
    val shouldPause = anchor.searchOpen || !resumed || held > 0 || expandedNow
    LaunchedEffect(shouldPause) { state.pauseClocks(shouldPause) }
    // Leaving the host (a screen swap) must not leave the clocks stopped for good.
    DisposableEffect(state) { onDispose { state.pauseClocks(false) } }

    // The newest toast is the one that shares the search element's own row; the older ones stack
    // above it.
    val newest = visible.lastOrNull { !it.leaving }
    val newestId = newest?.id

    // The search element's RESTING rect, read only while a toast is up.
    val searchRect = if (newestId == null) null else anchor.rect
    val window = LocalWindowInfo.current.containerSize
    val imeBottomPx = WindowInsets.ime.getBottom(density).toFloat()
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val edgePx = with(density) { SearchEdge.toPx() }
    val gapPx = with(density) { GapRow.toPx() }
    val minWidthPx = with(density) { MinBesideWidth.toPx() }

    val clearance = toastClearance(
        searchRect = searchRect,
        windowWidthPx = window.width.toFloat(),
        windowHeightPx = window.height.toFloat(),
        imeBottomPx = imeBottomPx,
        navBottomPx = navBottomPx,
        baseEdgePx = edgePx,
        gapPx = gapPx,
        // A docked search slots the toast beside it as long as the fixed beside-minimum fits; a
        // longer message wraps to its second line rather than lifting the whole stack above the
        // search (above is reserved for a centred search, or a window too narrow for even that).
        minToastWidthPx = minWidthPx,
    )

    // Animate the placement, so moving the search between the centre and a side SLIDES the stack
    // rather than snapping it.
    val placeSpec = lowPowerFloating<Float>()
    val startInset by animateFloatAsState(clearance.startInsetPx, placeSpec, label = "toastStartInset")
    val endInset by animateFloatAsState(clearance.endInsetPx, placeSpec, label = "toastEndInset")
    val lift by animateFloatAsState(clearance.bottomLiftPx, placeSpec, label = "toastLift")

    // Every toast gets its own full slot; oldest above, newest at the bottom, nothing tucked.
    val step = with(density) { (ChromeBarHeight + GapRow).toPx() }

    // While the search results are up the toasts fade out and step aside (kept alive, just not placed
    // or hit-tested), so they never sit over the panel; they return when it closes.
    val showState = animateFloatAsState(if (anchor.searchOpen) 0f else 1f, tween(MotionShort), label = "toastShow")
    // The fade is read in the layer; composition sees only "parked or not", so the host does not recompose on
    // every frame of the search panel opening and closing.
    val parked by remember { derivedStateOf { anchor.searchOpen && showState.value < 0.01f } }
    Box(
        modifier
            .graphicsLayer { alpha = showState.value }
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                layout(p.width, p.height) { if (!parked) p.place(0, 0) }
            }
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(start = SearchEdge, end = SearchEdge, bottom = SearchEdge),
    ) {
        visible.forEachIndexed { i, toast ->
            key(toast.id) {
                // Slot 0 is the NEWEST (in the search's own row); older toasts count up from it, so the list (oldest first)
                // runs the other way. Only LIVE toasts count: the moment one starts to leave, the ones around it close
                // the gap while it plays its exit, instead of waiting for it to finish. The leaving one itself keeps the
                // slot it had, so it leaves from where it was.
                val liveIndex = (i + 1 until visible.size).count { !visible[it].leaving }
                var restingIndex by remember { androidx.compose.runtime.mutableIntStateOf(liveIndex) }
                if (!toast.leaving) restingIndex = liveIndex
                val index = restingIndex
                ToastSlot(
                    toast = toast,
                    index = index,
                    stepPx = step,
                    liftPx = lift,
                    // Only the newest toast shares the search element's row, so only it is inset to
                    // slot beside a corner-docked search; the ones above keep their full width.
                    // The pile behind it shares that inset while folded and widens to full as it fans out.
                    startInsetPx = if (index == 0) startInset else startInset * (1f - expandFrac.value),
                    endInsetPx = if (index == 0) endInset else endInset * (1f - expandFrac.value),
                    expandFrac = { expandFrac.value },
                    stackSize = liveCount,
                    bottomInsetPx = maxOf(imeBottomPx, navBottomPx) + edgePx,
                    onToggleStack = { state.toggleStack() },
                    onSetExpanded = { state.fan(it) },
                    hazeState = hazeState,
                    onCopy = onCopy,
                    paused = state.paused,
                    onHold = { down -> held = (held + if (down) 1 else -1).coerceAtLeast(0) },
                    onGone = { state.items.remove(toast) },
                    copyLabel = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.copyMessageWord,
                    copiedLabel = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.copiedWord,
                    dismissLabel = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.dismissWord,
                )
            }
        }
    }
}
