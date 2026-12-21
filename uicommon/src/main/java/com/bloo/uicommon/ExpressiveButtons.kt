package com.bloo.uicommon

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Material 3 Expressive press feedback: [SafeExpansiveButton] grows its own width; [ExpressiveButtonGroup]
 * redistributes widths within the group so its footprint never changes.
 */

/**
 * How far a pressed member's width is driven, as a fraction of its basis. A ceiling: at a seam it is
 * capped by the neighbour's slack ([RestingPressReserve]). Also drives the standalone press.
 */
const val ExpressivePressGrowth = 0.42f

/**
 * A group member's resting width is its content plus one reserve per neighbour it shares a seam
 * with.
 */

/** Damping for the press spring. High enough not to ring: see expressivePressFraction. */
private const val PressDamping = 0.88f

/**
 * 0 at rest, 1 fully pushed. Driven by the interaction stream, not a held boolean, so a quick tap
 * still runs the push to completion before the release runs it back.
 */
@Composable
fun expressivePressFraction(interactionSource: InteractionSource, enabled: Boolean): State<Float> {
    val anim = remember { Animatable(0f) }
    // Whether a press is currently held. Needed because a tap's onClick often disables the button
    // (e.g. Lock -> pending) while the same gesture's Release is still in flight.
    val isPressed = remember { mutableStateOf(false) }
    // True through the leg back to rest, so a self-disabling click cannot snap it.
    val isSettling = remember { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        // Barely bouncy and quick because this drives real width: overshoot re-measures the row and
        // wobbles the neighbours.
        val spec = spring<Float>(dampingRatio = PressDamping, stiffness = Spring.StiffnessMedium)
        // Held by press identity, so a cancelled gesture cannot leave the button stuck pressed.
        val held = mutableSetOf<PressInteraction.Press>()
        // The running animation leg; a new interaction cancels it and starts the next.
        var leg: Job? = null
        fun runTo(target: Float, finishPushFirst: Boolean) {
            leg?.cancel()
            leg = launch {
                // Covers the whole leg, including the finish-push animateTo.
                if (target == 0f) isSettling.value = true
                try {
                    // Finish the push first so a tap reads as a push.
                    if (finishPushFirst && anim.value < 1f) {
                        anim.animateTo(1f, spring(dampingRatio = PressDamping, stiffness = Spring.StiffnessHigh))
                    }
                    anim.animateTo(target, spec)
                } finally {
                    // Runs on finish AND cancellation, so a stale true never blocks the next leg.
                    if (target == 0f) isSettling.value = false
                }
            }
        }
        // Collect the raw flow, not a derived boolean: a fast tap's Press and Release can land between
        // recompositions. Legs run in child jobs so the collector never drops events.
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    held += interaction
                    isPressed.value = true
                    runTo(1f, finishPushFirst = false)
                }
                is PressInteraction.Release -> {
                    held -= interaction.press
                    if (held.isEmpty()) {
                        isPressed.value = false
                        runTo(0f, finishPushFirst = true)
                    }
                }
                is PressInteraction.Cancel -> {
                    held -= interaction.press
                    if (held.isEmpty()) {
                        isPressed.value = false
                        runTo(0f, finishPushFirst = true)
                    }
                }
                else -> {}
            }
        }
    }
    // Separate from the collector so a click-triggered disable cannot cancel it; snaps to rest only
    // when neither pressed nor settling.
    LaunchedEffect(enabled) {
        if (!enabled && !isPressed.value && !isSettling.value) anim.snapTo(0f)
    }
    return anim.asState()
}

/**
 * Press feedback for a standalone button: it is re-measured wider and springs back, pushing
 * neighbours along. The press fraction is read in the measure block, so a press invalidates layout
 * only, never composition.
 */
@Composable
fun SafeExpansiveButton(
    interactionSource: InteractionSource,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** See [ExpressiveGroupData.weight]. Ignored outside a group. */
    groupWeight: Float = 0f,
    /**
     * For a labelled button on a row of its own: rests at its natural width on the row's start edge
     * (left in LTR, right in RTL) and, pressed, widens to fill the row.
     */
    fillOnPress: Boolean = false,
    content: @Composable () -> Unit,
) {
    val rawPress by expressivePressFraction(interactionSource, enabled)
    val press = { rawPress }
    // Inside an [ExpressiveButtonGroup] the group takes the extra width off the neighbours.
    if (LocalExpressiveGroup.current) {
        Box(modifier.then(ExpressiveGroupData(press, groupWeight)), propagateMinConstraints = true) {
            // FALSE inside makes joining idempotent; LocalExpressiveGrowth TRUE because the width is
            // still driven (by the group), so MorphButton's animateContentSize must step aside.
            CompositionLocalProvider(LocalExpressiveGroup provides false, LocalExpressiveGrowth provides true) {
                ExpressiveContent(enabled, content)
            }
        }
        return
    }
    // Standalone, it grows for real (a scale would distort the label and move nothing).
    val naturals = remember { NaturalWidths() }
    Layout(
        content = {
            CompositionLocalProvider(LocalExpressiveGrowth provides true) {
                ExpressiveContent(enabled, content)
            }
        },
        modifier = modifier,
        measurePolicy = { measurables, constraints ->
            if (measurables.isEmpty()) return@Layout layout(0, 0) {}
            // Read at layout time so a press invalidates layout only.
            val p = press()
            val cached = naturals.widths?.firstOrNull() ?: 0
            // One measure per child per pass (measuring twice throws), so the resting width is cached.
            // minWidth is zeroed so a forced-width parent still records the natural size.
            val naturalConstraints = constraints.copy(minWidth = 0)
            val placeables = if (p <= MotionLiveEpsilon || cached <= 0) {
                measurables.map { it.measure(naturalConstraints) }
                    .also { naturals.widths = intArrayOf(it.maxOf { pl -> pl.width }) }
            } else {
                val room = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
                // Filling needs a bounded edge (else the small push). A lone button's fill is capped.
                val cap = minOf(maxOf(cached, MaxSingleButtonWidth.roundToPx()), (cached * 1.25f).roundToInt())
                val grown = if (fillOnPress && constraints.hasBoundedWidth) {
                    (cached + ((room - cached) * p.coerceIn(0f, 1f)).roundToInt()).coerceAtMost(cap)
                } else {
                    (cached * (1f + ExpressivePressGrowth * p)).roundToInt()
                }
                val target = grown.coerceAtMost(room).coerceAtLeast(0)
                measurables.map { it.measure(constraints.copy(minWidth = target, maxWidth = target)) }
            }
            // Stacked at the origin: some call sites emit more than one root into this slot, and
            // measuring only the first would make the rest vanish.
            val w = placeables.maxOf { it.width }.coerceIn(constraints.minWidth, constraints.maxWidth)
            val h = placeables.maxOf { it.height }.coerceIn(constraints.minHeight, constraints.maxHeight)
            // placeRelative: alone on a row the button rests on the start edge.
            layout(w, h) { placeables.forEach { it.placeRelative(0, 0) } }
        },
    )
}

/**
 * True inside an [ExpressiveButtonGroup]: [SafeExpansiveButton] hands its press fraction to the
 * group.
 */
val LocalExpressiveGroup = staticCompositionLocalOf { false }

/**
 * True for content [SafeExpansiveButton] is already resizing on press (in a group or standalone).
 * [MorphButton] then skips its own `animateContentSize`, since two springs on one width wobble.
 */
val LocalExpressiveGrowth = staticCompositionLocalOf { false }

/**
 * Renders [content]; when disabled, wraps it in a Box that merges semantics and reports disabled so
 * a screen reader announces the control once.
 */
@Composable
private fun ExpressiveContent(enabled: Boolean, content: @Composable () -> Unit) {
    // The same Box whether enabled or not, so toggling enabled doesn't re-create the subtree and snap
    // running animations. propagateMinConstraints keeps the measure identical to the bare content.
    Box(
        if (enabled) Modifier else Modifier.semantics(mergeDescendants = true) { disabled() },
        propagateMinConstraints = true,
    ) { content() }
}
