package com.bloo.bluelink.ui

/*
 * The map's layout arithmetic, kept apart from its drawing: where an off-edge car is pinned, the window the markers keep to, and how
 * cars that share a spot group into one pill. Pure functions and the window's own state, so the map file carries only what it draws.
 */

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlinx.coroutines.flow.first

/** The size of a car that has gone off the edge, as a share of its icon: it shrinks into a pin as it reaches the edge. */
internal const val EdgePinScale = 0.9f

/** Where a car's icon is kept clear of the map's edges, in dp: the top and bottom carry the bar and the buttons. */
internal val EdgeInsetSidesDp = 44.dp

/** The gap an off-edge marker keeps from the map's edge, past the bars where the map has them. */
internal val EdgeMarginDp = 8.dp

/**
 * Where a car shows, for its place [x], [y] from the map's centre in pixels, and a window of [halfW] by [halfTop]/[halfBottom] round that
 * centre. Inside the window it is its icon, at its place. Past it, it sits on the window's edge on the line from the centre to it, as a
 * pin at [EdgePinScale] (the icon's own spring animates the change, see CarIconLayer).
 */
internal data class EdgePin(val x: Float, val y: Float, val scale: Float)

internal fun edgePin(x: Float, y: Float, halfW: Float, halfTop: Float, halfBottom: Float): EdgePin {
    // Before the map has a size there is no window to keep a car in: it stays where it is.
    if (halfW <= 0f || halfTop <= 0f || halfBottom <= 0f) return EdgePin(x, y, 1f)
    // The window is not symmetric (the bottom carries the buttons): each vertical side has its own half-height.
    val halfH = if (y > 0f) halfBottom else halfTop
    // How far along its own direction the window's edge is: 1 or more means the car is inside.
    val t = min(if (x != 0f) halfW / abs(x) else Float.MAX_VALUE, if (y != 0f) halfH / abs(y) else Float.MAX_VALUE)
    if (t >= 1f) return EdgePin(x, y, 1f)
    return EdgePin((x * t).coerceIn(-halfW, halfW), (y * t).coerceIn(-halfTop, halfBottom), EdgePinScale)
}

/**
 * The window the map's off-edge markers stay inside, and how a marker past it morphs into its pin: the map less its insets, measured from the
 * map's centre (a marker at the centre is the anchor). Shared by every marker, so the car icons and the phone's dot follow one rule.
 */
internal class EdgeWindow(
    private val sides: Float,
    private val margin: Float,
    /** The map's measured chrome, read at each placement: the window follows the real top bar and bottom buttons. */
    private val chrome: MapChromeInsets?,
) {
    fun pin(x: Float, y: Float, viewport: IntSize): EdgePin {
        val top = margin + (chrome?.topPx() ?: 0f)
        val bottom = margin + (chrome?.bottomPx() ?: 0f)
        return edgePin(x, y, viewport.width / 2f - sides, viewport.height / 2f - top, viewport.height / 2f - bottom)
    }
}

@Composable
internal fun rememberEdgeWindow(): EdgeWindow {
    val density = LocalDensity.current
    val chrome = LocalMapChrome.current
    return remember(density, chrome) {
        with(density) {
            EdgeWindow(EdgeInsetSidesDp.toPx(), EdgeMarginDp.toPx(), chrome)
        }
    }
}

/** Off-edge markers this close on screen, in dp, share one pill: the first of them in list order leads it. */
internal val PillGroupRadiusDp = 28.dp

/** The most photos one pill shows; a larger group shows the first of them and a count of the rest. */
internal const val PillMaxPhotos = 10

/** A small photo in a pill. */
internal val PillPhotoSize = DpSize(34.dp, 24.dp)

/** One car's marker this frame: where its icon's centre sits, the pin scale, and whether it is past the edge (moved off its own place). */
internal class CarMarker(val vin: String, val x: Float, val y: Float, val scale: Float, val offEdge: Boolean)

/**
 * Pushes on-screen cars that overlap sideways, so they sit next to each other instead of on top of each other. Two cars count as overlapping
 * when they are closer than [spacing] across and within [rowHeight] down. Edge pins are left where the edge put them. A few passes settle a
 * cluster of three or more.
 */
internal fun spreadApart(markers: List<CarMarker>, spacing: Float, rowHeight: Float): List<CarMarker> {
    if (markers.size < 2) return markers
    // Most frames have no two cars close enough to overlap: find that out without allocating, and return the markers as they are.
    var anyOverlap = false
    loop@ for (i in markers.indices) for (j in i + 1 until markers.size) {
        if (markers[i].offEdge || markers[j].offEdge) continue
        if (abs(markers[i].y - markers[j].y) < rowHeight && abs(markers[i].x - markers[j].x) < spacing) {
            anyOverlap = true
            break@loop
        }
    }
    if (!anyOverlap) return markers
    val x = FloatArray(markers.size) { markers[it].x }
    val y = FloatArray(markers.size) { markers[it].y }
    repeat(4) {
        for (i in markers.indices) for (j in i + 1 until markers.size) {
            if (markers[i].offEdge || markers[j].offEdge) continue
            if (abs(y[i] - y[j]) >= rowHeight) continue
            val dx = x[j] - x[i]
            val gap = abs(dx)
            if (gap >= spacing) continue
            val push = (spacing - gap) / 2f
            val dir = if (dx >= 0f) 1f else -1f
            x[i] -= dir * push
            x[j] += dir * push
        }
    }
    return markers.mapIndexed { i, m -> CarMarker(m.vin, x[i], y[i], m.scale, m.offEdge) }
}

/**
 * The leader of each car's pill, by index: a car that is past the edge and lands within the radius of an earlier leader joins that
 * leader's pill; anything else leads (or stands) alone. Computed in list order, so every car agrees on the same groups.
 */
internal fun pillLeaders(markers: List<CarMarker>, radiusPx: Float): IntArray {
    val leader = IntArray(markers.size) { it }
    for (i in markers.indices) {
        val m = markers[i]
        if (!m.offEdge) continue
        for (j in 0 until i) {
            val other = markers[j]
            if (other.offEdge && leader[j] == j && hypot(m.x - other.x, m.y - other.y) < radiusPx) {
                leader[i] = j
                break
            }
        }
    }
    return leader
}
