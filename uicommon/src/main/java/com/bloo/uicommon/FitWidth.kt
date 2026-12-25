package com.bloo.uicommon

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * Lays content out across the width it is given and, only when it needs more than that, draws it smaller as a whole until it fits.
 * For short figures that must be read in full on any window and at any text size, where cutting one off or wrapping it would lose it.
 */
fun Modifier.shrinkToWidth(): Modifier = layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth) {
        val p = measurable.measure(constraints)
        return@layout layout(p.width, p.height) { p.placeRelative(0, 0) }
    }
    val room = constraints.maxWidth
    val p = measurable.measure(Constraints(minWidth = constraints.minWidth, maxWidth = Constraints.Infinity, maxHeight = constraints.maxHeight))
    if (p.width <= room) return@layout layout(p.width, p.height) { p.placeRelative(0, 0) }
    val scale = room / p.width.toFloat()
    layout(room, (p.height * scale).roundToInt()) {
        p.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}
