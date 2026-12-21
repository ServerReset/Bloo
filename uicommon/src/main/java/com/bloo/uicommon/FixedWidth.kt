package com.bloo.uicommon

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp

/**
 * Measures the content at exactly [widthDp], read in the measure phase only: a supplier easing per frame (a column
 * width mid-animation) re-measures without recomposing, where `Modifier.width(...)` would read it during composition
 * and recompose the content every frame. The width is held to the incoming constraints when they bound it.
 */
fun Modifier.measuredWidth(widthDp: () -> Dp): Modifier = this.layout { measurable, constraints ->
    val raw = widthDp().roundToPx()
    val w = if (constraints.hasBoundedWidth) raw.coerceIn(constraints.minWidth, constraints.maxWidth) else raw
    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
    layout(w, placeable.height) { placeable.place(0, 0) }
}
