package com.bloo.uicommon

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes

// Expressive shapes: generous rounded corners, with a cut-corner accent on the smallest slot to
// create the intentional "visual tension" of mixed geometry. The steps are the app's own corner
// scale (BlooShape/BlooSize), so Material components and Bloo components speak one shape language.
// Shared so the phone and the watch set the SAME expressive scale on their Material themes.
val ExpressiveShapes = Shapes(
    extraSmall = CutCornerShape(BlooSize.MaterialExtraSmallCut),
    small = RoundedCornerShape(BlooSize.CornerSmall),
    medium = RoundedCornerShape(BlooSize.CornerStandard),
    large = RoundedCornerShape(BlooShape.CardCorner),
    extraLarge = RoundedCornerShape(BlooSize.CornerDialog),
)
