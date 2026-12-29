package com.bloo.uicommon

import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt

/**
 * The app's slider: Material 3 Expressive's thick track and handle, with the app's step haptics. Colour, haptic and motion context
 * come in as parameters so the module stays theme-neutral.
 *
 * @param reduceMotion Unused by Material's slider, which follows the system setting itself; kept for callers.
 * @param onStepTick Called every time the dragged value crosses a step boundary.
 * @param onSettle Called once when the drag is released.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AnimatedSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    modifier: Modifier = Modifier,
    // The app's standard slider look; the watch passes its own theme's.
    accent: Color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
    inactiveColor: Color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest,
    dotOnActive: Color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary.copy(alpha = BlooAlpha.TickOnFill),
    dotOnInactive: Color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = BlooAlpha.TickOnTrack),
    reduceMotion: Boolean = LocalReduceMotion.current,
    /**
     * Where the filled part starts, as a value: null fills from the start of the track (the usual slider); a value inside the range
     * fills between it and the thumb, for a two-sided scale (seat cool ... off ... heat), so the middle reads as nothing at all.
     */
    fillFrom: Float? = null,
    /** Laid over the unfilled track ([inactiveColor] stays under it), e.g. faint cool and heat tints at its two ends. */
    inactiveBrush: androidx.compose.ui.graphics.Brush? = null,
    onStepTick: () -> Unit = {},
    onSettle: () -> Unit = {},
    /**
     * False makes the slider inert: no drag, tap or screen-reader set. Colour is the caller's, so a
     * disabled slider can pass its own muted accent.
     */
    enabled: Boolean = true,
) {
    // Follows the finger; an outside change (a preset, a button) replaces it.
    val state = remember(steps, valueRange) { androidx.compose.material3.SliderState(value, steps, valueRange) }
    androidx.compose.runtime.LaunchedEffect(state, value) { state.value = value }
    var step by remember { mutableFloatStateOf(snapToStep(value, valueRange, steps)) }
    val colors = androidx.compose.material3.SliderDefaults.colors(
        thumbColor = accent,
        activeTrackColor = accent,
        inactiveTrackColor = if (inactiveBrush != null) Color.Transparent else inactiveColor,
        activeTickColor = dotOnActive,
        inactiveTickColor = dotOnInactive,
    )
    androidx.compose.material3.Slider(
        state = state,
        onValueChange = {
            state.value = it
            val crossed = snapToStep(it, valueRange, steps)
            if (crossed != step) {
                step = crossed
                onStepTick()
            }
            onValueChange(it)
        },
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onSettle,
        colors = colors,
        track = { drawn ->
            Box(contentAlignment = Alignment.Center) {
                // A two-sided scale's tint lies under the track, whose unfilled part is then clear.
                if (inactiveBrush != null) {
                    Box(Modifier.matchParentSize().clip(CircleShape).background(inactiveColor).background(inactiveBrush))
                }
                if (fillFrom != null) {
                    // Filled from the middle out, so the middle reads as nothing at all.
                    androidx.compose.material3.SliderDefaults.CenteredTrack(sliderState = drawn, colors = colors, enabled = enabled)
                } else {
                    androidx.compose.material3.SliderDefaults.Track(sliderState = drawn, colors = colors, enabled = enabled)
                }
            }
        },
    )
}

/**
 * Quantizes [v] to the nearest of `steps + 1` equal increments across [range] (0 steps = plain clamp).
 */
fun snapToStep(v: Float, range: ClosedFloatingPointRange<Float>, steps: Int): Float {
    if (steps <= 0) return v.coerceIn(range.start, range.endInclusive)
    val inc = (range.endInclusive - range.start) / (steps + 1)
    // A zero-span range has one position (dividing by a zero increment gives NaN, and NaN.roundToInt() throws).
    if (inc <= 0f) return range.start
    val snapped = range.start + (v - range.start).div(inc).roundToInt() * inc
    return snapped.coerceIn(range.start, range.endInclusive)
}
