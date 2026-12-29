package com.bloo.bluelink.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.bloo.uicommon.BlooMotion

/*
 * How the app's floating bottom chrome moves. The search element and Settings' Simple/Advanced tab are both placed through this, so
 * they grow, shrink and travel on the same spring: size and position together, which is what makes one open and land as one thing.
 */

/** A floating element's size and place, each easing to what was last asked. Read them in layout or draw, never in composition. */
internal class ChromeBox(val x: State<Dp>, val y: State<Dp>, val width: State<Dp>, val height: State<Dp>)

/** [x] and [y] are whatever edge or corner the caller anchors by. [following] a finger, the place snaps to it: a spring would trail. */
@Composable
internal fun rememberChromeBox(x: Dp, y: Dp, width: Dp, height: Dp, following: Boolean = false): ChromeBox {
    val arrive = BlooMotion.current.arrive<Dp>()
    val place = if (following) snap() else arrive
    return ChromeBox(
        x = animateDpAsState(x, place, label = "chromeX"),
        y = animateDpAsState(y, place, label = "chromeY"),
        width = animateDpAsState(width, arrive, label = "chromeW"),
        height = animateDpAsState(height, arrive, label = "chromeH"),
    )
}

/**
 * Places an element anchored by its corner: [box]'s x is its left edge (or, with [fromRight], its right edge) measured from the
 * left of the window, and y is its bottom edge. It is measured at the box's size, so it grows out of that corner and shrinks into it.
 */
internal fun Modifier.chromeCorner(box: ChromeBox, fromRight: Boolean, mirrored: Boolean, screenWidth: Dp): Modifier =
    offset {
        val w = box.width.value.roundToPx()
        val left = box.x.value.roundToPx() - if (fromRight) w else 0
        // offset() and TopStart both flip in a mirrored layout: there, give the distance from the right edge.
        IntOffset(if (mirrored) screenWidth.roundToPx() - left - w else left, box.y.value.roundToPx() - box.height.value.roundToPx())
    }.layout { measurable, _ ->
        val w = box.width.value.roundToPx().coerceAtLeast(0)
        val h = box.height.value.roundToPx().coerceAtLeast(0)
        val placeable = measurable.measure(Constraints.fixed(w, h))
        layout(w, h) { placeable.place(0, 0) }
    }
