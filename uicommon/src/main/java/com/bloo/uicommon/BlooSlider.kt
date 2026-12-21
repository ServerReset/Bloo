package com.bloo.uicommon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * The app's one slider, used everywhere a value is picked: a track with a round −/+ at either end, and optionally a label and a readout
 * above it.
 *
 * [valueRange] is cut into [steps] + 1 parts, so [steps] is the number of stops strictly between the two ends. [value] is the stored
 * setting. The slider follows the finger on a local draft and starts over from [value] whenever it changes. [onValueChange] is called as
 * it moves (raw, unsnapped); [onValueSettled] once, snapped by [snap], when it lets go, or when a −/+ is pressed. [nextValue] is where a
 * −/+ press moves to, by default one part.
 */
@Composable
fun BlooSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    modifier: Modifier = Modifier,
    label: String? = null,
    readout: ((Float) -> String)? = null,
    snap: (Float) -> Float = { it },
    nextValue: (current: Float, direction: Int) -> Float = { current, direction ->
        current + direction * (valueRange.endInclusive - valueRange.start) / (steps + 1)
    },
    onValueChange: ((Float) -> Unit)? = null,
    onValueSettled: ((Float) -> Unit)? = null,
    enabled: Boolean = true,
    /** The fill and thumb colour; null is the theme's. */
    accent: androidx.compose.ui.graphics.Color? = null,
    /** See [AnimatedSlider]'s fillFrom: a value the fill grows from, for a two-sided scale. */
    fillFrom: Float? = null,
    /** See [AnimatedSlider]'s inactiveBrush. */
    trackBrush: androidx.compose.ui.graphics.Brush? = null,
    /** Localized −/+ spoken templates ("Lower %1$s" / "Raise %1$s") and the fallback noun word for an unlabelled slider. */
    lowerTpl: String,
    raiseTpl: String,
    valueWord: String,
) {
    val haptics = LocalHaptics.current
    val start = valueRange.start
    val end = valueRange.endInclusive
    var draft by remember(value) { mutableFloatStateOf(value) }
    val canDecrease = enabled && draft > start
    val canIncrease = enabled && draft < end

    fun settle(v: Float) {
        val settled = snap(v.coerceIn(start, end))
        draft = settled
        onValueSettled?.invoke(settled)
    }
    fun press(direction: Int) {
        haptics?.tick()
        val moved = snap(nextValue(draft, direction).coerceIn(start, end))
        draft = moved
        onValueChange?.invoke(moved)
        onValueSettled?.invoke(moved)
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(GapRow)) {
        if (label != null) StepRow(label, readout?.invoke(draft).orEmpty())
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            var minusRoll by remember { mutableIntStateOf(0) }
            MorphIconButton(
                onClick = { minusRoll++; press(-1) },
                description = lowerTpl.format(label ?: valueWord),
                enabled = canDecrease,
                filled = true,
            ) {
                RollingGlyph(Icons.Filled.Remove, trigger = minusRoll, direction = -1)
            }
            val track = Modifier.weight(1f).padding(horizontal = GapRow)
            AnimatedSlider(
                value = draft,
                onValueChange = { draft = it; onValueChange?.invoke(it) },
                valueRange = valueRange,
                steps = steps.coerceAtLeast(1),
                // Each notch's strength scales with where the value sits on the track: a light tick down low, a firm click up high.
                onStepTick = { haptics?.ramp(((draft - start) / ((end - start).takeIf { it > 0f } ?: 1f)).coerceIn(0f, 1f)) },
                onSettle = { haptics?.click(); settle(draft) },
                enabled = enabled,
                accent = accent ?: androidx.compose.material3.MaterialTheme.colorScheme.primary,
                fillFrom = fillFrom,
                inactiveBrush = trackBrush,
                // An inert slider wears the same standard disabled treatment as every button.
                modifier = if (enabled) track else track.inertButtonFrost(true),
            )
            var plusRoll by remember { mutableIntStateOf(0) }
            MorphIconButton(
                onClick = { plusRoll++; press(1) },
                description = raiseTpl.format(label ?: valueWord),
                enabled = canIncrease,
                filled = true,
            ) {
                RollingGlyph(Icons.Filled.Add, trigger = plusRoll, direction = 1)
            }
        }
    }
}
