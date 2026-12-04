package com.bloo.uicommon

import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.launch

/** One option in a [MorphSegmented] control. [icon] is optional. */
data class SegmentOption(val key: String, val label: String, val icon: ImageVector? = null)

/** Icon-less segments from (key to label) pairs: `segmentsOf("imperial" to "Imperial", "metric" to "Metric")`. */
fun segmentsOf(vararg choices: Pair<String, String>): List<SegmentOption> = choices.map { SegmentOption(it.first, it.second, null) }

/**
 * Bloo's full-width segmented selector: the chosen segment stretches and the rest squash, all on
 * one bouncy spring.
 */
@Composable
fun MorphSegmented(
    options: List<SegmentOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    containerColor: Color,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    selectedTextColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textStyle: TextStyle,
    onTick: () -> Unit,
    modifier: Modifier = Modifier,
    trackHeight: Dp = if (options.any { it.icon != null }) 48.dp else 44.dp,
    /** Hairline rim colour, or null for a borderless track. */
    borderColor: Color? = null,
) {
    val n = options.size
    val selectedIndex = options.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val currentSelectedKey by rememberUpdatedState(selectedKey)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnTick by rememberUpdatedState(onTick)
    val currentOptions by rememberUpdatedState(options)
    val trackShape = RoundedCornerShape(16.dp)
    val segmentShape = RoundedCornerShape(12.dp)
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // The segment the finger is over mid-drag, or the committed one; -1 when none should light up.
    var dragIndex by remember { mutableStateOf<Int?>(null) }
    // A drag's choice is held until the new selection arrives, so the control doesn't flick back.
    var pendingIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(pendingIndex, selectedIndex) {
        val pending = pendingIndex ?: return@LaunchedEffect
        if (pending == selectedIndex) pendingIndex = null else {
            kotlinx.coroutines.delay(1200)
            pendingIndex = null
        }
    }
    val visualIndex = dragIndex ?: pendingIndex ?: selectedIndex

    // ONE spring (the highlight's fractional position) drives everything; segment widths and the
    // highlight derive from it each frame, so they never animate separately.
    val ratio = stretchRatio(n)
    val pos = remember(n) { Animatable(selectedIndex.toFloat()) }
    val shown = remember(n) { Animatable(if (visualIndex >= 0) 1f else 0f) }
    LaunchedEffect(visualIndex, n) {
        if (visualIndex >= 0) {
            launch { shown.animateTo(1f, spring(stiffness = Spring.StiffnessMedium)) }
            pos.animateTo(visualIndex.toFloat(), spring(dampingRatio = BounceDamping, stiffness = Spring.StiffnessMediumLow))
        } else {
            shown.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
        }
    }
    // While a finger is down the highlight is the finger's: [dragFrac] is its fractional position
    // (NaN = no drag) and [lag] is how far it still trails the finger after the initial resistance.
    var dragFrac by remember { mutableFloatStateOf(Float.NaN) }
    val lag = remember { Animatable(0f) }
    // Equal widths while dragging, so the highlight is the same size under the finger all the way
    // along; the stretch springs back in on release.
    val stretch = remember { Animatable(1f) }
    // The elastic budget at either end, in option units: the same fraction the slider uses
    // ([EdgeOverscrollFraction]), so both controls stretch alike.
    val edgeOver = if (n > 1) (n - 1) * EdgeOverscrollFraction else 0f
    // Past either end the highlight rubber-bands under the finger; on release the settle spring
    // carries it back with a little overshoot.
    fun posNow(): Float {
        val raw = if (dragFrac.isNaN()) pos.value else (dragFrac - lag.value)
        return when {
            raw < 0f -> -rubberBand(-raw, edgeOver)
            raw > (n - 1).toFloat() -> (n - 1).toFloat() + rubberBand(raw - (n - 1).toFloat(), edgeOver)
            else -> raw
        }
    }
    fun weightsNow(): FloatArray = segmentWeights(n, posNow(), shown.value * stretch.value, ratio)

    val gap = 4.dp
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().clip(trackShape).background(containerColor)
            .then(if (borderColor != null) Modifier.border(BorderStroke(1.dp, borderColor), trackShape) else Modifier),
    ) {
        val gapPx = with(density) { gap.toPx() }
        // At a large display size, fall back to the options' icons when labels don't fit; a text-only
        // picker keeps its labels, ellipsized.
        val iconPx = with(density) { 16.dp.toPx() }
        val iconGapPx = with(density) { 6.dp.toPx() }
        val padPx = with(density) { 4.dp.toPx() }
        val usablePx = with(density) { maxWidth.toPx() } - 2 * padPx - gapPx * (n - 1)
        // Remembered: this body re-runs on every spring frame, and each measure is a real text layout per label.
        val needWithLabels = remember(options, textStyle, density) {
            var need = 0f
            options.forEach { opt ->
                if (opt.icon != null) need += iconPx + iconGapPx
                need += measurer.measure(AnnotatedString(opt.label), style = textStyle).size.width
            }
            need
        }
        val iconsOnly = options.all { it.icon != null } && needWithLabels > usablePx
        // The segment widths of the last layout, written by the track and read by touch handling.
        val widths = remember(n) { FloatArray(n) }
        fun indexAt(x: Float): Int {
            var left = 0f
            for (i in 0 until n) {
                if (x < left + widths[i] + gapPx / 2f) return i
                left += widths[i] + gapPx
            }
            return n - 1
        }

        SegmentTrack(
            n = n,
            weights = ::weightsNow,
            position = ::posNow,
            shown = { shown.value },
            gap = gap,
            height = trackHeight,
            widths = widths,
            // The chosen segment's fill is painted behind the labels at that segment's live size.
            indicatorColor = indicatorColor,
            segmentShape = segmentShape,
            modifier = Modifier.padding(4.dp)
                .pointerInput(n) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val slop = viewConfiguration.touchSlop
                        var claimedHere = false
                        var crossed = false
                        var startFrac = 0f
                        var last = -1
                        val stepPx = widths.sum() / n + gapPx
                        // The first few dp of a drag are held back (it resists), then it lets go and catches up to the finger.
                        val resistPx = 18.dp.toPx()
                        try {
                            awaitTapOrHorizontalDrag(
                                down = down,
                                slop = slop,
                                onTap = {
                                    val idx = indexAt(it.position.x)
                                    val key = currentOptions[idx].key
                                    if (key != currentSelectedKey) {
                                        currentOnTick()
                                        currentOnSelect(key)
                                    }
                                },
                                onDragStart = {
                                    claimedHere = true
                                    startFrac = pos.value
                                    dragFrac = startFrac
                                    scope.launch { lag.snapTo(0f); stretch.animateTo(0f, spring(stiffness = Spring.StiffnessHigh)) }
                                    currentOnTick()
                                },
                                onDrag = { change ->
                                    val dxPx = change.position.x - down.position.x
                                    val target = startFrac + dxPx / stepPx
                                    if (!crossed && abs(dxPx) < resistPx) {
                                        dragFrac = startFrac + dxPx * 0.3f / stepPx
                                    } else {
                                        if (!crossed) {
                                            crossed = true
                                            val heldAt = startFrac + (if (dxPx > 0) 1f else -1f) * resistPx * 0.3f / stepPx
                                            scope.launch { lag.snapTo(target - heldAt); lag.animateTo(0f, spring(SettleDamping, Spring.StiffnessMedium)) }
                                        }
                                        dragFrac = target
                                    }
                                    val idx = Math.round(posNow()).coerceIn(0, n - 1)
                                    dragIndex = idx
                                    if (idx != last) { last = idx; currentOnTick() }
                                },
                                onDragEnd = {
                                    val idx = Math.round(posNow()).coerceIn(0, n - 1)
                                    pendingIndex = idx
                                    val key = currentOptions[idx].key
                                    if (key != currentSelectedKey) currentOnSelect(key)
                                },
                            )
                        } finally {
                            val from = posNow()
                            val land = Math.round(from).coerceIn(0, n - 1)
                            dragIndex = null
                            if (claimedHere) {
                                // Hand the highlight back to its spring from where the finger left it.
                                scope.launch {
                                    pos.snapTo(from)
                                    dragFrac = Float.NaN
                                    lag.snapTo(0f)
                                    launch { stretch.animateTo(1f, spring(SettleDamping, Spring.StiffnessMediumLow)) }
                                    pos.animateTo(land.toFloat(), spring(dampingRatio = BounceDamping, stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        }
                    }
                },
        ) { i ->
            val opt = options[i]
            val isSelected = i == visualIndex
            val fg by animateColorAsState(
                if (isSelected) selectedTextColor else unselectedTextColor,
                spring(stiffness = Spring.StiffnessMediumLow),
                label = "segFg",
            )
            Box(
                modifier = Modifier.fillMaxSize().clip(segmentShape).pointerHoverIcon(PointerIcon.Hand)
                    .keyboardActivate(segmentShape, if (isSelected) selectedTextColor else unselectedTextColor) {
                        if (opt.key != currentSelectedKey) {
                            currentOnTick()
                            currentOnSelect(opt.key)
                        }
                    }
                    .semantics {
                        contentDescription = opt.label
                        role = Role.Tab
                        selected = isSelected
                        onClick(label = "Select ${opt.label}") {
                            if (opt.key != currentSelectedKey) {
                                currentOnTick()
                                currentOnSelect(opt.key)
                            }
                            true
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                // A margin each side that counts toward the width a squeezed segment keeps, so its label never touches the edge.
                Row(Modifier.padding(horizontal = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    opt.icon?.let { icon ->
                        Image(
                            painter = rememberVectorPainter(icon), contentDescription = null,
                            colorFilter = ColorFilter.tint(fg), modifier = Modifier.size(16.dp),
                        )
                        if (!iconsOnly) Spacer(Modifier.width(6.dp))
                    }
                    if (!iconsOnly) {
                        BasicText(
                            opt.label,
                            style = textStyle.copy(color = fg, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The track's layout: [n] children sharing the width by [weights], read only in measure and draw so
 * the spring re-lays-out the track every frame without recomposing it.
 */
@Composable
private fun SegmentTrack(
    n: Int,
    weights: () -> FloatArray,
    gap: Dp,
    height: Dp,
    widths: FloatArray,
    position: () -> Float,
    shown: () -> Float,
    indicatorColor: Color,
    segmentShape: RoundedCornerShape,
    modifier: Modifier,
    segment: @Composable (Int) -> Unit,
) {
    Layout(
        content = { for (i in 0 until n) Box(Modifier.layoutId(i)) { segment(i) } },
        modifier = modifier
            .height(height)
            .drawBehind {
                val vis = shown()
                if (vis <= 0.01f) return@drawBehind
                val g = gap.toPx()
                // Left and right edge of every segment, from the widths the last layout settled on.
                val lefts = FloatArray(n)
                val rights = FloatArray(n)
                var x = 0f
                for (i in 0 until n) {
                    lefts[i] = x
                    x += widths[i]
                    rights[i] = x
                    x += g
                }
                // The highlight: edges blended between the two segments it is travelling across.
                val p = position().coerceIn(0f, (n - 1).toFloat())
                val i = p.toInt().coerceAtMost(n - 1)
                val j = (i + 1).coerceAtMost(n - 1)
                val f = p - i
                val l = lefts[i] + (lefts[j] - lefts[i]) * f
                val r = rights[i] + (rights[j] - rights[i]) * f
                // Tinted glass, not a flat chip: theme colour at ~3/4 alpha, a top sheen and a bright rim.
                val topLeft = Offset(l, 0f)
                val sz = Size((r - l).coerceAtLeast(0f), size.height)
                val corner = CornerRadius(12.dp.toPx())
                drawRoundRect(indicatorColor.copy(alpha = indicatorColor.alpha * 0.78f * vis), topLeft, sz, corner)
                drawRoundRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.30f * vis),
                        0.55f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.10f * vis),
                        startY = 0f,
                        endY = size.height,
                    ),
                    topLeft, sz, corner,
                )
                drawRoundRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.55f * vis),
                        1f to Color.White.copy(alpha = 0.12f * vis),
                        startY = 0f,
                        endY = size.height,
                    ),
                    topLeft, sz, corner,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                )
            },
    ) { measurables, constraints ->
        val g = gap.roundToPx()
        val full = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
        val free = (full - g * (n - 1)).coerceAtLeast(0)
        val h = constraints.maxHeight.takeIf { it != Constraints.Infinity } ?: height.roundToPx()
        val naturals = FloatArray(n) { measurables[it].maxIntrinsicWidth(h).toFloat() }
        val fitted = fitSegmentWidths(free.toFloat(), weights(), naturals)
        for (i in 0 until n) widths[i] = fitted[i]
        var left = 0
        val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixed(fitted[i].toInt().coerceAtLeast(0), h)) }
        layout(full, h) {
            placeables.forEachIndexed { i, p ->
                p.placeRelative(left, 0)
                left += p.width + g
            }
        }
    }
}
