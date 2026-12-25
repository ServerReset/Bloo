package com.bloo.uicommon

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

/**
 * Lays content out at [ratio] to its width, but no taller than [maxHeightPx], so the content
 * stays a band on any width. Never shorter than [minHeightPx], what has to fit on it: a narrow window or
 * large text would otherwise squeeze a band too thin for its own words. A plain [layout] modifier, not a
 * SubcomposeLayout, so it is cheap.
 */
fun Modifier.cappedAspect(ratio: Float, maxHeightPx: Float, minHeightPx: Float = 0f): Modifier = layout { measurable, constraints ->
    val w = constraints.maxWidth.coerceAtLeast(0)
    val h = maxOf((w / ratio).coerceAtMost(maxHeightPx), minHeightPx).toInt().coerceAtLeast(0)
    val p = measurable.measure(Constraints.fixed(w, h))
    layout(w, h) { p.place(0, 0) }
}
