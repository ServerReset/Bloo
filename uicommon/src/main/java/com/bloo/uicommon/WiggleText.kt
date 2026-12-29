package com.bloo.uicommon

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Numbers that trigger [WiggleText]'s travelling-wave bounce; kept deliberately short. */
private val WIGGLE_NUMBERS = listOf("67", "42")

/** Trailing unit characters [WiggleText] tolerates after a wiggle number ("67°", "67F"). */
private val UNIT_SUFFIXES = charArrayOf('F', 'C', '°')

private fun wiggles(text: String): Boolean {
    val trimmed = text.trim()
    return WIGGLE_NUMBERS.any { n ->
        trimmed == n || (trimmed.length == n.length + 1 && trimmed.startsWith(n) && trimmed.last() in UNIT_SUFFIXES)
    }
}

/**
 * Renders [text], bouncing the digits in a travelling wave when the number is one of [WIGGLE_NUMBERS].
 * Callers must pass a fully-specified [style] (no [Color.Unspecified], fontWeight merged in).
 * [reduceMotion] has no default on purpose: see [AnimatedValue].
 */
@Composable
fun WiggleText(text: String, style: TextStyle, reduceMotion: Boolean, modifier: Modifier = Modifier, maxLines: Int = 1) {
    // Fires only when the whole trimmed text is a wiggle number plus at most one unit character, so
    // multi-number strings like "6-7" or "1670" never falsely trigger. Keep the list short and universal.
    if (!wiggles(text) || reduceMotion) {
        // Ellipsis, not BasicText's default Clip, so long values trail off like every other Text.
        BasicText(text, modifier = modifier, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
        return
    }
    // Free-running 0 -> 2π phase (Restart, linear) driving the sine wave below.
    val transition = rememberInfiniteTransition(label = "wiggleFunNumber")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(MotionWiggle, easing = LinearEasing), RepeatMode.Restart),
        label = "wigglePhase",
    )
    // Peak bounce in px, proportional to the font size.
    val amplitude = with(LocalDensity.current) { (style.fontSize.value * 0.22f).dp.toPx() }
    Row(modifier) {
        // One BasicText per character so each can be offset independently; `i * 1.1f` phase-shifts
        // each character so the bounce ripples left-to-right.
        text.forEachIndexed { i, ch ->
            BasicText(
                ch.toString(),
                style = style,
                maxLines = 1,
                modifier = Modifier.graphicsLayer { translationY = sin(phase + i * 1.1f) * amplitude },
            )
        }
    }
}

/**
 * A value that changes: text like any other, so it rolls like any other (see [SlotRoll]), except for the numbers that wiggle.
 * [reduceMotion] has no default on purpose: a default let call sites ignore the system setting.
 */
@Composable
fun AnimatedValue(
    value: String,
    style: TextStyle,
    reduceMotion: Boolean,
    // Lets callers size this in a Row/Column (e.g. Modifier.weight).
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    if (!reduceMotion && wiggles(value)) WiggleText(value, style, reduceMotion, modifier, maxLines)
    else RevealText(text = value, modifier = modifier, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}
