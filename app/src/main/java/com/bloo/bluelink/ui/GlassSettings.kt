package com.bloo.bluelink.ui

import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.GlassStops
import com.bloo.uicommon.nearestGlassStop

import com.bloo.uicommon.BodySmallText

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.bloo.bluelink.data.SettingsStore
import com.bloo.uicommon.BlooSlider
import kotlin.math.roundToInt

/** How clear the liquid glass is, frosted to nearly clear; one slider shared by the Display card and Settings search. */
@Composable
internal fun GlassClaritySlider(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    // The last stop, Ultra, turns every glass effect past maximum everywhere; the rest set floating-glass transparency.
    BlooSlider(
        label = "Glass",
        value = (if (appearance.ultraGlass) GlassStops.lastIndex else nearestGlassStop(appearance.glassClarity)).toFloat(),
        valueRange = 0f..GlassStops.lastIndex.toFloat(),
        steps = GlassStops.size - 2,
        readout = { GlassStops[it.roundToInt().coerceIn(0, GlassStops.lastIndex)].name },
        snap = { it.roundToInt().coerceIn(0, GlassStops.lastIndex).toFloat() },
        onValueSettled = {
            val picked = GlassStops[it.roundToInt()]
            vm.setGlassClaritySoon(picked.transparency)
            vm.setUltraGlass(picked.ultra)
        },
    )
    DsCaption("Ultra puts glass on every card. Heavy on older phones.")
}


/** The stop closest to a stored [transparency] (older versions stored free values). */

