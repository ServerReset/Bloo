package com.bloo.uicommon

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

/**
 * Lays content out at [ratio] to its width, but no taller than [maxHeightPx], so the content
 * stays a band on any width. A plain [layout] modifier, not a SubcomposeLayout, so it is cheap.
 */
fun Modifier.cappedAspect(ratio: Float, maxHeightPx: Float): Modifier = layout { measurable, constraints ->
    val w = constraints.maxWidth.coerceAtLeast(0)
    val h = (w / ratio).toInt().coerceIn(0, maxHeightPx.toInt().coerceAtLeast(0))
    val p = measurable.measure(Constraints.fixed(w, h))
    layout(w, h) { p.place(0, 0) }
}
