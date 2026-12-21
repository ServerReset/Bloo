package com.bloo.bluelink.ui

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole



import com.bloo.uicommon.MutedContentAlpha

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.bloo.uicommon.ButtonIconSize
import com.bloo.uicommon.ButtonIconGap

/** The hero's readout as one set of components morphing on [t] (0 collapsed, 1 expanded): type sizes, alpha and gaps lerp. */
@Composable
internal fun HeroMorphReadout(
    data: ChargeReadout,
    t: Float,
    modifier: Modifier = Modifier,
    /** Start inset for the numbers row only, so it can sit after the name while the bar spans the card. */
    numbersStart: Dp = com.bloo.uicommon.BlooSize.Zero,
    /** Reports where the numbers row landed, for the travelling overlay (see [HeroCollapsedNumbers.onPositioned]). */
    onNumbersPositioned: (LayoutCoordinates) -> Unit = {},
    /** True once the overlay draws the real numbers; this row keeps measuring as an anchor but stops painting. */
    numbersHoisted: Boolean = false,
    /** The status line's own fade on its delayed clock (see the caller's `statusAlpha`). */
    statusAlpha: Float = t,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val type = MaterialTheme.typography
    // Type steps are lerped, not graphicsLayer-scaled, so the Column's measured height grows and pushes the state line down.
    Column(
        // No alpha ramp: one bar and one pair of numbers that move and reshape, never two copies crossfading.
        modifier,
        verticalArrangement = Arrangement.spacedBy(lerp(com.bloo.uicommon.BlooSize.MicroGap, com.bloo.uicommon.BlooSize.MicroGap6, t)),
    ) {
        // Fades in on the back half only: the collapsed numbers are drawn on the name's line by the header (HeroCollapsedNumbers),
        // so this copy must wait or the morph reads as a double image.
        Row(
            Modifier.padding(start = numbersStart)
                // fillMaxWidth so the anchor reports the readout's real span (range at the right edge).
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = if (numbersHoisted) 0f
                    else ((t - 0.35f) / 0.65f).coerceIn(0f, 1f)
                }
                .onGloballyPositioned(onNumbersPositioned)
                .then(if (numbersHoisted) Modifier.clearAndSetSemantics {} else Modifier),
            verticalAlignment = Alignment.Bottom,
        ) {
            // The shared numbers definition ([HeroNumbers]); only measured here, the overlay draws the visible copy.
            HeroNumbers(data, t, fillWidth = true, statusAlpha = statusAlpha)
        }
        // A plug-in hybrid's tank: expanded only, fading in over the back half; the pump icon marks it.
        data.fuelPct?.takeIf { statusAlpha > com.bloo.uicommon.MotionVisibleEpsilon }?.let { fuelPct ->
            // LocalContentColor, not onSurfaceVariant: always over the photo and scrim, where a surface role goes near-black.
            val fuelColor = LocalContentColor.current
                .copy(alpha = statusAlpha * MutedContentAlpha)
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.bloo.uicommon.BlooIcon(Icons.Filled.LocalGasStation, size = ButtonIconSize, tint = fuelColor)
                Spacer(Modifier.width(ButtonIconGap))
                DsText("${strings.pebbleFuel} $fuelPct%", role = DsTextRole.Detail, color = fuelColor, maxLines = 1)
            }
        }
        val chargeFill = animatedChargeFrac(data.frac)
        ChargeSegmentBar(
            frac = { chargeFill.value },
            limitPct = data.limitPct,
            stuckAtLimit = data.stuckAtLimit,
            charging = data.charging,
            plugged = data.plugged,
            // Darken the remaining track while collapsed so the fill reads against it.
            collapsed = t < com.bloo.uicommon.MotionMidpoint,
        )
    }
}
