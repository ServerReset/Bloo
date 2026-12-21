package com.bloo.uicommon

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Expressive shapes: generous rounded corners, with a cut-corner accent on the smallest slot to
// create the intentional "visual tension" of mixed geometry. The steps are the app's own corner
// scale (BlooShape/BlooSize), so Material components and Bloo components speak one shape language.
// Shared so the phone and the watch set the SAME expressive scale on their Material themes.
//
// All EIGHT slots are filled: Material 1.5 has the expressive scale's in-between steps
// (largeIncreased, extraLargeIncreased, extraExtraLarge), and a slot left unset falls back to
// Material's stock radius, which is not expressive. The app's scale grows 24 -> 26 -> 28 -> 32 -> 36.
val ExpressiveShapes = Shapes(
    extraSmall = CutCornerShape(BlooSize.MaterialExtraSmallCut),
    small = RoundedCornerShape(BlooSize.CornerSmall),
    medium = RoundedCornerShape(BlooSize.CornerStandard),
    large = RoundedCornerShape(BlooShape.CardCorner),
    largeIncreased = RoundedCornerShape(BlooShape.CardCorner + 2.dp),
    extraLarge = RoundedCornerShape(BlooSize.CornerDialog),
    extraLargeIncreased = RoundedCornerShape(BlooSize.CornerDialog + 4.dp),
    extraExtraLarge = RoundedCornerShape(BlooSize.CornerDialog + 8.dp),
)

/** Below the expressive scale's smallest slot: inline tap targets, swatches. */
val TinyShape = RoundedCornerShape(BlooSize.CornerTiny)
