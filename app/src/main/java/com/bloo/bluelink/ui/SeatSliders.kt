package com.bloo.bluelink.ui

import com.bloo.uicommon.DsLabel

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole



import com.bloo.uicommon.PanelTone
import com.bloo.uicommon.panelColor

import com.bloo.uicommon.PanelShape


import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.bloo.bluelink.data.SeatLevel
import com.bloo.uicommon.BlooSlider
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import kotlin.math.roundToInt

/**
 * The seat levels on one scale a slider can hold: negative is cooling, zero is off, positive is heating. Heat and cool therefore share one
 * gesture -- drag left to cool, right to warm -- instead of a mode switch and a strength each.
 */
internal object SeatScale {
    /** The strongest step either way: Low, Med, High. */
    const val MAX = 3

    private val coolSteps = listOf(SeatLevel.LOW_COOL, SeatLevel.MED_COOL, SeatLevel.HIGH_COOL)
    private val heatSteps = listOf(SeatLevel.LOW_HEAT, SeatLevel.MED_HEAT, SeatLevel.HIGH_HEAT)

    /** The level a step of the scale stands for, within what the seat really has: steps outside the seat's range clamp to its strongest. */
    fun levelOf(step: Int, heatMax: Int = MAX, coolMax: Int = MAX): SeatLevel = when {
        step > 0 && heatMax > 0 -> heatSteps[(step - 1).coerceAtMost(heatMax - 1)]
        step < 0 && coolMax > 0 -> coolSteps[(-step - 1).coerceAtMost(coolMax - 1)]
        else -> SeatLevel.OFF
    }

    /** The step a level sits at on the scale. Anything that is not a heat or cool level is off. */
    fun stepOf(level: SeatLevel): Int = when {
        level in heatSteps -> heatSteps.indexOf(level) + 1
        level in coolSteps -> -(coolSteps.indexOf(level) + 1)
        else -> 0
    }
}

/**
 * One seat in the list. [heatSteps] and [coolSteps] are how many levels that seat's heat and cooling really have (0 = the seat
 * has neither): the front row steps three each way, a rear heated seat is a single on. A seat that can only heat (or only cool)
 * gets a slider that only goes one way.
 */
internal class SeatSlider(
    val label: String,
    val level: SeatLevel,
    val heatSteps: Int,
    val coolSteps: Int,
    val onChange: (SeatLevel) -> Unit,
)

/** A seat level as a person reads it: Off, On for a seat with one level, else its own name ("Low heat"). */
internal fun seatReadout(level: SeatLevel, heatSteps: Int, coolSteps: Int, strings: com.bloo.bluelink.ui.strings.BlooStrings): String = when {
    level == SeatLevel.OFF -> strings.off
    level.isHeat && heatSteps == 1 -> strings.on
    level.isCool && coolSteps == 1 -> strings.on
    else -> seatLevelText(level, strings)
}

/** A seat level's words in the active language (the data layer's SeatLevel.label stays canonical English). */
internal fun seatLevelText(level: SeatLevel, strings: com.bloo.bluelink.ui.strings.BlooStrings): String = when (level) {
    SeatLevel.HIGH_COOL -> strings.seatHighCool
    SeatLevel.MED_COOL -> strings.seatMedCool
    SeatLevel.LOW_COOL -> strings.seatLowCool
    SeatLevel.OFF -> strings.off
    SeatLevel.LOW_HEAT -> strings.seatLowHeat
    SeatLevel.MED_HEAT -> strings.seatMedHeat
    SeatLevel.HIGH_HEAT -> strings.seatHighHeat
}

/**
 * The car's seats, one full-width slider each, in the car's seat order. Each row carries its own name and level, so a seat is read and
 * set in one place rather than squeezed into a grid cell.
 */
@Composable
internal fun SeatSliders(seats: List<SeatSlider>) {
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        seats.forEach { seat -> SeatSliderRow(seat) }
    }
}

@Composable
private fun SeatSliderRow(seat: SeatSlider) {
    val low = -seat.coolSteps
    val high = seat.heatSteps
    val step = SeatScale.stepOf(seat.level).coerceIn(low, high)
    // The cool end eases in (or out) when cooling is added or removed, so the thumb glides from the left end to the middle (Off)
    // instead of jumping there; the stops are the final ones throughout.
    val shownLow by androidx.compose.animation.core.animateFloatAsState(low.toFloat(), androidx.compose.animation.core.tween(com.bloo.uicommon.MotionMedium), label = "seatLow")
    // A seat with one level is simply on: "Low heat" would claim a choice it does not have.
    val readout = seatReadout(seat.level, seat.heatSteps, seat.coolSteps, com.bloo.bluelink.ui.strings.LocalBlooStrings.current)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(panelColor(PanelTone.Neutral))
            .padding(GapGroup),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            com.bloo.uicommon.DsLabel(seat.label, maxLines = 1, modifier = Modifier.weight(1f))
            DsText(readout, role = DsTextRole.Secondary, weight = FontWeight.Bold, color = seatTint(seat.level), maxLines = 1)
        }
        Spacer(Modifier.height(GapHairline))
        BlooSlider(
            lowerTpl = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.lowerTpl,
            raiseTpl = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.raiseTpl,
            valueWord = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.valueWord,
            value = step.toFloat(),
            valueRange = minOf(shownLow, step.toFloat())..high.toFloat(),
            // One stop per whole step between the two ends, as the climate sliders do.
            steps = high - low - 1,
            readout = null,
            onValueChange = { seat.onChange(SeatScale.levelOf(it.roundToInt(), heatMax = seat.heatSteps, coolMax = seat.coolSteps)) },
            // Coloured by what the seat is doing, filled out from Off (#17): blue only while cooling, red only while heating, nothing
            // filled when off. A two-way seat's track shades faintly from cool to heat, so each end is plain at a glance.
            // Off: the plain text colour, so the thumb stands out on the track (the outline grey all but vanished on it).
            accent = if (seat.level == SeatLevel.OFF) MaterialTheme.colorScheme.onSurface else seatTint(seat.level),
            fillFrom = if (low < 0 && high > 0) 0f else null,
            // Tints over the solid track, clear in the middle: the gradient alone left the track see-through at its ends.
            trackBrush = if (low < 0 && high > 0) {
                val cool = seatTint(SeatLevel.HIGH_COOL)
                val heat = seatTint(SeatLevel.HIGH_HEAT)
                remember(cool, heat) {
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(
                            cool.copy(alpha = com.bloo.uicommon.BlooAlpha.TrackTint),
                            androidx.compose.ui.graphics.Color.Transparent,
                            heat.copy(alpha = com.bloo.uicommon.BlooAlpha.TrackTint),
                        ),
                    )
                }
            } else {
                null
            },
        )
        // Which end of the slider is which, under it: a one-way seat shows only its own end.
        com.bloo.uicommon.SliderEnds(
            start = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.sliderCool.takeIf { seat.coolSteps > 0 },
            end = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.sliderHeat.takeIf { seat.heatSteps > 0 },
            startColor = seatTint(SeatLevel.HIGH_COOL),
            endColor = seatTint(SeatLevel.HIGH_HEAT),
        )
    }
}
