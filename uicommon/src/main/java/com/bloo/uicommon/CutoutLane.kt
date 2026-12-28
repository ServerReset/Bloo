package com.bloo.uicommon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntRect
import androidx.core.view.ViewCompat

/**
 * Where a row of bottom controls goes on a screen with a camera set into it: [left] and [right] bound the stretch it may use
 * (absolute, from the window's left edge) and [bottom] is how far it stands off the bottom edge.
 */
data class BottomLane(val left: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
}

/**
 * The lane for a row [rowHeight] tall that needs [minWidth], in a [width] x [height] window with a [navBottom] bar and camera
 * [cutouts] (all in pixels). A camera that only takes a corner leaves the row at its usual height, beside it, in the widest free
 * stretch; only when no stretch is wide enough does the row move up above the camera.
 */
fun bottomLane(width: Int, height: Int, navBottom: Int, rowHeight: Int, minWidth: Int, cutouts: List<IntRect>): BottomLane {
    val top = height - navBottom - rowHeight
    // Only cameras low enough to meet the row: the top ones are the top chrome's business.
    val inTheWay = cutouts.filter { it.bottom > top && it.top < height - navBottom && it.top > height / 2 && it.width > 0 }
    if (inTheWay.isEmpty()) return BottomLane(0, width, navBottom)
    var best = 0 to 0
    var from = 0
    for (c in inTheWay.sortedBy { it.left }) {
        if (c.left - from > best.second - best.first) best = from to c.left
        from = maxOf(from, c.right)
    }
    if (width - from > best.second - best.first) best = from to width
    return if (best.second - best.first >= minWidth) {
        BottomLane(best.first, best.second, navBottom)
    } else {
        BottomLane(0, width, maxOf(navBottom, height - inTheWay.minOf { it.top }))
    }
}

/** The camera rectangles to use instead of the window's own: set by renders and tests, which have no real camera. */
val LocalScreenCutouts = compositionLocalOf<List<IntRect>?> { null }

/** The window's camera cutouts in pixels, one rectangle each. Recomposes when the cutout insets change (a fold, a rotation). */
@Composable
fun screenCutouts(): List<IntRect> {
    LocalScreenCutouts.current?.let { return it }
    val view = LocalView.current
    val density = LocalDensity.current
    val insets = safeBottomInsets
    val key = insets.getBottom(density) to insets.getTop(density)
    return remember(view, key) {
        ViewCompat.getRootWindowInsets(view)?.displayCutout?.boundingRects
            ?.map { IntRect(it.left, it.top, it.right, it.bottom) }.orEmpty()
    }
}
