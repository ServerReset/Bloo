package com.bloo.uicommon

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp

/** The app's shapes, one per corner in [BlooShape]. Nothing outside the design system makes its own. */
val CardShape = RoundedCornerShape(BlooShape.CardCorner)
val PanelShape = RoundedCornerShape(BlooShape.InnerCorner)
val SmallShape = RoundedCornerShape(BlooShape.SmallCorner)
val PillShape = CircleShape

/** The card's shape at a corner still on its way between two of the app's: a card opening, a pill unfolding into a panel. */
fun movingCorner(corner: Dp): RoundedCornerShape = RoundedCornerShape(corner)

/**
 * The same corners as Material's scale, for its own components on the phone and the watch. All eight slots are filled: one left unset
 * falls back to Material's stock radius.
 */
val ExpressiveShapes = Shapes(
    extraSmall = SmallShape,
    small = SmallShape,
    medium = PanelShape,
    large = CardShape,
    largeIncreased = CardShape,
    extraLarge = CardShape,
    extraLargeIncreased = CardShape,
    extraExtraLarge = CardShape,
)
