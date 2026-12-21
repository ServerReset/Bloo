package com.bloo.uicommon

import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Bloo's hand-drawn slider (track, thumb, ticks, gestures). Colour, haptic and motion context
 * come in as parameters so the module stays theme-neutral.
 *
 * @param reduceMotion When true the settle spring is replaced by a snap so the
 *   thumb jumps to its step immediately instead of bouncing into place.
 * @param onStepTick Called every time the dragged value crosses a step boundary.
 * @param onSettle Called once when the drag is released and the thumb settles.
 */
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
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // The long-lived gesture block must call the CURRENT callbacks: a stale onValueSettled once silently
    // undid a change made since.
    val currentOnValueChange by androidx.compose.runtime.rememberUpdatedState(onValueChange)
    val currentOnStepTick by androidx.compose.runtime.rememberUpdatedState(onStepTick)
    val currentOnSettle by androidx.compose.runtime.rememberUpdatedState(onSettle)
    val currentReduceMotion by androidx.compose.runtime.rememberUpdatedState(reduceMotion)
    // Measured via onSizeChanged; needed to turn a touch x into a fraction of the track.
    var widthPx by remember { mutableFloatStateOf(0f) }

    // The thumb's rendered position: snapTo during a drag, a settle spring after release. Read only in
    // the Canvas so frames don't recompose.
    val anim = remember { Animatable(value) }
    var dragging by remember { mutableStateOf(false) }
    var prevStep by remember { mutableFloatStateOf(snapToStep(value, valueRange, steps)) }
    // Set synchronously inside settleTo, before any suspension: settleTo's onValueChange re-triggers the
    // value effect below, which could otherwise snapTo the target before the bounce starts. isRunning
    // flips too late to guard that window.
    var settling by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    // An outside value change (a preset) bounces the thumb there with the release spring instead of jumping.
    LaunchedEffect(value) {
        if (!dragging && !settling && anim.value != value) {
            if (currentReduceMotion) anim.snapTo(value)
            else anim.animateTo(value, animationSpec = spring(dampingRatio = SettleDamping, stiffness = Spring.StiffnessLow))
        }
    }

    // 0 at rest, 1 while held: the thumb narrows, glows, and nearby dots swell.
    val press by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = spring(dampingRatio = BounceDamping, stiffness = Spring.StiffnessMedium),
        label = "sliderPress",
    )
    val trackThickness = BlooSize.SliderTrackThickness
    val thumbW = BlooSize.SliderThumbWidth
    val thumbH = BlooSize.SliderThumbHeight
    val gap = BlooSize.MicroGap6
    val dotR = BlooSize.SliderDotRadius
    val edgePad = BlooSize.SliderEdgePad
    val edgePadPx = with(density) { edgePad.toPx() }

    // Touch x (px) to a value on [valueRange], excluding edgePad insets. Not step-snapped.
    fun rawForX(x: Float): Float {
        val travel = (widthPx - 2 * edgePadPx).coerceAtLeast(1f)
        val frac = (x - edgePadPx) / travel
        return valueRange.start + frac * (valueRange.endInclusive - valueRange.start)
    }
    // Per-move drag handler: anim may overshoot by EdgeOverscrollFraction for an elastic edge while the
    // reported value stays clamped; fires onStepTick on each step boundary.
    fun trackTo(x: Float) {
        val raw = rawForX(x)
        val span = (valueRange.endInclusive - valueRange.start)
        // Past either end the handle rubber-bands (see [rubberBand]) and the track stretches with it.
        val over = span * EdgeOverscrollFraction
        val visual = when {
            raw < valueRange.start -> valueRange.start - rubberBand(valueRange.start - raw, over)
            raw > valueRange.endInclusive -> valueRange.endInclusive + rubberBand(raw - valueRange.endInclusive, over)
            else -> raw
        }
        scope.launch { anim.snapTo(visual) }
        val clamped = raw.coerceIn(valueRange.start, valueRange.endInclusive)
        val s = snapToStep(clamped, valueRange, steps)
        if (steps > 0 && s != prevStep) {
            currentOnStepTick()
            prevStep = s
        }
        // Free-flow during drag; the snapped step is applied on settle.
        currentOnValueChange(clamped)
    }
    // Commits the step-snapped [target], then springs (or snaps under reduceMotion) the thumb there.
    // Cancels any settle in flight so two springs never write `anim` at once.
    fun settleTo(target: Float) {
        prevStep = target
        settling = true
        // onValueChange before onSettle: callers read the last value inside onSettle, and a plain tap never called onValueChange.
        currentOnValueChange(target)
        currentOnSettle()
        settleJob?.cancel()
        settleJob = scope.launch {
            // finally so `settling` resets when a new drag cancels this settle (CancellationException).
            try {
                if (currentReduceMotion) {
                    anim.snapTo(target)
                } else {
                    anim.animateTo(target, animationSpec = spring(dampingRatio = SettleDamping, stiffness = Spring.StiffnessLow))
                }
            } finally {
                settling = false
            }
        }
    }

    // Keyboard: focusable with a ring; arrows move a step, Home/End go to the ends, PageUp/Down a tenth.
    val focusSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val focused by focusSource.collectIsFocusedAsState()
    fun nudge(by: Int) {
        val oneStep = (valueRange.endInclusive - valueRange.start) / (steps + 1)
        val moved = (value + oneStep * by).coerceIn(valueRange.start, valueRange.endInclusive)
        settleTo(snapToStep(moved, valueRange, steps))
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(thumbH)
            .then(if (focused) Modifier.border(BlooSize.RingStroke, accent, RoundedCornerShape(thumbH / 2)) else Modifier)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .focusable(enabled, focusSource)
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionRight, Key.DirectionUp -> nudge(1)
                    Key.DirectionLeft, Key.DirectionDown -> nudge(-1)
                    Key.PageUp -> nudge(((steps + 1) / 10).coerceAtLeast(1))
                    Key.PageDown -> nudge(-((steps + 1) / 10).coerceAtLeast(1))
                    Key.MoveHome -> settleTo(snapToStep(valueRange.start, valueRange, steps))
                    Key.MoveEnd -> settleTo(snapToStep(valueRange.endInclusive, valueRange, steps))
                    else -> return@onKeyEvent false
                }
                true
            }
            // The thumb's travel blurs in proportion to its speed.
            .onSizeChanged { widthPx = it.width.toFloat() }
            // Tap-vs-drag like MorphSegmented: it becomes a drag only once horizontal movement passes
            // touch slop and dominates vertical movement.
            .pointerInput(valueRange, steps, enabled) {
                // Inert while disabled: a control the car will not accept takes no gesture at all.
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    awaitTapOrHorizontalDrag(
                        down = down,
                        slop = viewConfiguration.touchSlop,
                        // A tap settles at the step the press began on.
                        onTap = { settleTo(snapToStep(rawForX(it.position.x), valueRange, steps)) },
                        onDragStart = { dragging = true; trackTo(it.position.x) },
                        onDrag = { trackTo(it.position.x) },
                        // Drag ended: settle at the step the final anim.value quantizes to.
                        onDragEnd = { dragging = false; settleTo(snapToStep(anim.value, valueRange, steps)) },
                    )
                }
            }
            // The logical value, not anim.value: reading the Animatable here recomposed every frame,
            // and the stepped value is what assistive tech should announce.
            .progressSemantics(value, valueRange, steps)
            // progressSemantics is read-only; setProgress lets screen-reader users change the value
            // (touch exploration intercepts the drag).
            .semantics {
                if (enabled) setProgress { target ->
                    settleTo(snapToStep(target, valueRange, steps))
                    true
                }
            },
    ) {
        // Hand-drawn each frame from `frac` (anim.value read in draw scope, so dragging repaints
        // without recomposing): tracks, optional step dots, and the thumb.
        Canvas(Modifier.fillMaxWidth().height(thumbH)) {
            // Thumb position as a 0..1 fraction of valueRange.
            val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
            val frac = (anim.value - valueRange.start) / span
            val halfThumb = thumbW.toPx() / 2f
            val gapPx = gap.toPx()
            val padPx = edgePad.toPx()
            // Usable travel for the thumb centre.
            val travel = (size.width - 2 * padPx).coerceAtLeast(0f)
            // Thumb centre x.
            val thumbX = padPx + travel * frac
            val cy = size.height / 2f
            val th = trackThickness.toPx()
            val top = cy - th / 2f
            val radius = CornerRadius(th / 2f)
            // Inactive track, drawn only if there's room past the thumb.
            // The solid track always, with [inactiveBrush] laid over it (a tint alone would leave the track see-through).
            drawRoundRect(inactiveColor, topLeft = Offset(0f, top), size = Size(size.width, th), cornerRadius = radius)
            if (inactiveBrush != null) {
                drawRoundRect(inactiveBrush, topLeft = Offset(0f, top), size = Size(size.width, th), cornerRadius = radius)
            }
            // The filled stretch: from the track's start, or from [fillFrom] to the thumb on a two-sided scale.
            val originX = fillFrom?.let { padPx + travel * ((it - valueRange.start) / span).coerceIn(0f, 1f) } ?: 0f
            val fillLeft = minOf(originX, thumbX)
            val fillRight = maxOf(originX, thumbX)
            if (fillRight - fillLeft > MotionHalfPixel) {
                clipRect(left = fillLeft, top = 0f, right = fillRight, bottom = size.height) {
                    drawRoundRect(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            if (thumbX >= originX) listOf(accent.copy(alpha = BlooGlass.SliderFillTail), accent) else listOf(accent, accent.copy(alpha = BlooGlass.SliderFillTail)),
                            startX = fillLeft,
                            endX = fillRight.coerceAtLeast(fillLeft + 1f),
                        ),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, th),
                        cornerRadius = radius,
                    )
                }
            }
            if (steps > 0) {
                val n = steps + 2
                val rPx = dotR.toPx()
                // A crowded slider draws every k-th dot so the track never turns into a dotted line.
                val every = ((n * (dotR.toPx() * 5f)) / size.width.coerceAtLeast(1f)).toInt().coerceAtLeast(1)
                for (i in 0 until n) {
                    if (i % every != 0 && i != n - 1) continue
                    val tf = i.toFloat() / (n - 1)
                    val x = padPx + travel * tf
                    if (abs(x - thumbX) < halfThumb + BlooSize.MicroGap4.toPx()) continue
                    // Near the held thumb the dots swell.
                    val near = (1f - abs(x - thumbX) / (padPx * 4f)).coerceIn(0f, 1f)
                    val onFill = x >= fillLeft && x <= fillRight
                    drawCircle(if (onFill) dotOnActive else dotOnInactive, rPx * (1f + 0.7f * near * press), Offset(x, cy))
                }
            }
            // A glow under the thumb while held, then the thumb, narrowing as it is pressed.
            if (press > MotionVisibleEpsilon) {
                drawCircle(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(accent.copy(alpha = BlooGlass.SliderGlow * press), Color.Transparent),
                        center = Offset(thumbX, cy),
                        radius = BlooSize.SliderGlowRadius.toPx(),
                    ),
                    radius = BlooSize.SliderGlowRadius.toPx(),
                    center = Offset(thumbX, cy),
                )
            }
            val twPx = thumbW.toPx() * (1f - 0.25f * press)
            drawRoundRect(
                accent,
                topLeft = Offset(thumbX - twPx / 2f, -BlooSize.MicroGap.toPx() * press),
                size = Size(twPx, size.height + BlooSize.MicroGap4.toPx() * press),
                cornerRadius = CornerRadius(twPx / 2f),
            )
        }
    }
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
