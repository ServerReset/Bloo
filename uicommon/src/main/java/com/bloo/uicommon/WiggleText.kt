package com.bloo.uicommon

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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

/**
 * Renders [text], bouncing the digits in a travelling wave when the number is one of [WIGGLE_NUMBERS].
 * Callers must pass a fully-specified [style] (no [Color.Unspecified], fontWeight merged in).
 * [reduceMotion] has no default on purpose: see [AnimatedValue].
 */
@Composable
fun WiggleText(text: String, style: TextStyle, reduceMotion: Boolean, modifier: Modifier = Modifier, maxLines: Int = 1) {
    // Fires only when the whole trimmed text is a wiggle number plus at most one unit character, so
    // multi-number strings like "6-7" or "1670" never falsely trigger. Keep the list short and universal.
    val trimmed = text.trim()
    val wiggles = WIGGLE_NUMBERS.any { n ->
        trimmed == n || (trimmed.length == n.length + 1 && trimmed.startsWith(n) && trimmed.last() in UNIT_SUFFIXES)
    }
    if (!wiggles || reduceMotion) {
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
 * THE standard animation for any value that can change, rendered via [WiggleText].
 *
 * COMPACT (single line, short, has digits): digit runs roll vertically in the direction the number
 * moved while static runs crossfade ([RollingTokenRow]); rolling the whole string read as the readout
 * lifting off. EVERYTHING ELSE: a fade + slide of the whole string, which keeps wrapping working.
 *
 * [reduceMotion] has no default on purpose: a default let call sites ignore the system setting.
 */
@Composable
fun AnimatedValue(
    value: String,
    style: TextStyle,
    reduceMotion: Boolean,
    // Lets callers size this in a Row/Column (e.g. Modifier.weight); AnimatedContent is the top-level node.
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    val hasDigits = value.any { it.isDigit() }
    // Too long or wrapped for the token row but has digits: [RevealText] rolls just the changed digits inline
    // (keeping wrapping) and handles reduce-motion itself.
    if (!reduceMotion && hasDigits && (maxLines > 1 || value.length > RollTokenMaxChars || value.contains('\n'))) {
        RevealText(text = value, modifier = modifier, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
        return
    }
    if (reduceMotion || maxLines > 1 || value.length > RollTokenMaxChars || !hasDigits || value.contains('\n')) {
        // The theme's expressive effects motion, read here (transitionSpec is not composable).
        val effects = androidx.compose.material3.MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val slide = androidx.compose.material3.MaterialTheme.motionScheme.defaultEffectsSpec<androidx.compose.ui.unit.IntOffset>()
        AnimatedContent(
            targetState = value,
            modifier = modifier,
            transitionSpec = {
                if (reduceMotion) fadeIn(tween(MotionImmediate)) togetherWith fadeOut(tween(MotionImmediate))
                else (fadeIn(effects) + slideInVertically(slide) { -it / 3 }) togetherWith
                    (fadeOut(effects) + slideOutVertically(slide) { it / 3 })
            },
            label = "animVal",
        ) { v -> WiggleText(v, style = style, maxLines = maxLines, reduceMotion = reduceMotion) }
        return
    }
    RollingTokenRow(value, style, modifier)
}

/**
 * THE digit roll every changing number uses: old digits slide out and new ones slide in from the
 * direction the number moved, fading as they go.
 */
internal fun AnimatedContentTransitionScope<String>.digitRoll(): ContentTransform {
    val dir = if ((targetState.toLongOrNull() ?: 0L) >= (initialState.toLongOrNull() ?: 0L)) 1 else -1
    return (fadeIn(tween(RollFadeIn)) + slideInVertically(tween(RollFadeIn)) { dir * it / 2 }) togetherWith
        (fadeOut(tween(RollFadeOut)) + slideOutVertically(tween(RollFadeOut)) { -dir * it / 2 })
}

/** Longest value still eligible for the tokenized digit-roll path. */
private const val RollTokenMaxChars = 24

/** Roll timings, local to :uicommon (it cannot reach :app's tokens); keep in step with :app's digit roll. */
internal const val RollFadeIn = 180
internal const val RollFadeOut = 150

/**
 * One token of a to-be-rolled value: a digit run (rolls vertically,
 * directionally) or a static run (crossfades). See [RollingTokenRow].
 */
internal data class RollToken(val digits: Boolean, val text: String)

/** Splits [value] into digit runs and static runs, in order. */
internal fun rollingTokens(value: String): List<RollToken> {
    val tokens = ArrayList<RollToken>()
    val sb = StringBuilder()
    for (c in value) {
        if (sb.isNotEmpty() && c.isDigit() != sb[0].isDigit()) {
            tokens.add(RollToken(sb[0].isDigit(), sb.toString()))
            sb.clear()
        }
        sb.append(c)
    }
    if (sb.isNotEmpty()) tokens.add(RollToken(sb[0].isDigit(), sb.toString()))
    return tokens
}

/**
 * The tokenized roll: one [AnimatedContent] per token. Baseline alignment hides the seams and 0dp
 * spacing keeps the value letter-for-letter identical to a plain Text.
 */
@Composable
private fun RollingTokenRow(value: String, style: TextStyle, modifier: Modifier = Modifier) {
    // Direction comes from each AnimatedContent's own initialState/targetState, not a tracked
    // previous value, so it can never lag the actual change.
    // Only digit-bearing readings reach here, and a numeric reading is left-to-right even in an
    // RTL layout: an RTL Row reverses the tokens, so "72%" read "%72".
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        for (t in rollingTokens(value)) {
            AnimatedContent(
                targetState = t.text,
                transitionSpec = {
                    if (t.digits) {
                        digitRoll()
                    } else {
                        fadeIn(tween(RollFadeIn)) togetherWith fadeOut(tween(RollFadeOut))
                    }
                },
                label = if (t.digits) "rollDigit" else "rollStatic",
            ) { s -> WiggleText(s, style = style, maxLines = 1, reduceMotion = false) }
        }
    }
    }
}
