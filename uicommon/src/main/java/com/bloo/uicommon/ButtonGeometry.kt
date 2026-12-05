package com.bloo.uicommon

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Shared button geometry (corner percentages, split-pill seams, connected-group silhouettes), so every
 * control builds from identical shapes.
 */


/** The shared inner (seam) corner: a soft nub at rest that opens toward the morphed radius as
 *  the segment is pressed. Stated in Dp, so it is the same physical corner at any row height. */
fun seamCorner(morph: Float): CornerSize {
    val idle = SeamCornerIdle
    val morphed = SeamCornerMorphed
    return CornerSize(idle + (morphed - idle) * morph)
}
