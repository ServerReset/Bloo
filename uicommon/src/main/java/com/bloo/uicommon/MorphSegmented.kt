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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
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
    textStyle: TextStyle,
    onTick: () -> Unit,
    modifier: Modifier = Modifier,
    /** The highlight's and each segment's corner shape (a full pill by default, so every picker highlights as a pill). */
    segmentShape: RoundedCornerShape = RoundedCornerShape(percent = PillCornerPercent.toInt()),
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    selectedTextColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trackHeight: Dp = if (options.any { it.icon != null }) BlooSize.TrackWithIcon else BlooSize.TrackPlain,
    /** Hairline rim colour, or null for a borderless track. */
    borderColor: Color? = null,
) {
    val n = options.size
    val selectedIndex = options.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val currentSelectedKey by rememberUpdatedState(selectedKey)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnTick by rememberUpdatedState(onTick)
    val currentOptions by rememberUpdatedState(options)
    // A full pill, like the segments inside it (and like the slider's track ends).
    val trackShape = RoundedCornerShape(percent = PillCornerPercent.toInt())
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // The segment the finger is over mid-drag, or the committed one; -1 when none should light up.
    var dragIndex by remember { mutableStateOf<Int?>(null) }
    // A drag's choice is held until the new selection arrives, so the control doesn't flick back.
    var pendingIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(pendingIndex, selectedIndex) {
        val pending = pendingIndex ?: return@LaunchedEffect
        if (pending == selectedIndex) pendingIndex = null else {
            kotlinx.coroutines.delay(MotionChoiceHold)
            pendingIndex = null
        }
    }
    val visualIndex = dragIndex ?: pendingIndex ?: selectedIndex
    val reduceMotion = LocalReduceMotion.current

    // ONE spring (the highlight's fractional position) drives everything; segment widths and the
    // highlight derive from it each frame, so they never animate separately.
    val ratio = stretchRatio(n)
    val pos = remember(n) { Animatable(selectedIndex.toFloat()) }
    val shown = remember(n) { Animatable(if (visualIndex >= 0) 1f else 0f) }
    LaunchedEffect(visualIndex, n) {
        if (visualIndex >= 0) {
            launch {
                if (reduceMotion) shown.snapTo(1f) else shown.animateTo(1f, spring(stiffness = Spring.StiffnessMedium))
            }
            // The slider's settle spring: damped, no bounce, so a tap or programmatic change lands cleanly.
            if (reduceMotion) pos.snapTo(visualIndex.toFloat())
            else pos.animateTo(visualIndex.toFloat(), spring(dampingRatio = SettleDamping, stiffness = Spring.StiffnessLow))
        } else {
            if (reduceMotion) shown.snapTo(0f) else shown.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
        }
    }
    // While a finger is down the highlight is the finger's: [dragFrac] is its fractional position
    // (NaN = no drag), following it directly like the slider's thumb does.
    var dragFrac by remember { mutableFloatStateOf(Float.NaN) }
    // Equal widths while dragging, so the highlight is the same size under the finger all the way
    // along; the stretch springs back in on release.
    val stretch = remember { Animatable(1f) }
    // The elastic budget at either end, in option units: the same fraction the slider uses
    // ([EdgeOverscrollFraction]), so both controls stretch alike.
    val edgeOver = if (n > 1) (n - 1) * EdgeOverscrollFraction else 0f
    // Past either end the highlight rubber-bands under the finger; on release the settle spring
    // carries it back with a little overshoot.
    fun posNow(): Float {
        val raw = if (dragFrac.isNaN()) pos.value else dragFrac
        return when {
            raw < 0f -> -rubberBand(-raw, edgeOver)
            raw > (n - 1).toFloat() -> (n - 1).toFloat() + rubberBand(raw - (n - 1).toFloat(), edgeOver)
            else -> raw
        }
    }
    fun weightsNow(): FloatArray = segmentWeights(n, posNow(), shown.value * stretch.value, ratio)

    val gap = BlooSize.MicroGap4
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().clip(trackShape).background(containerColor)
            .then(if (borderColor != null) Modifier.border(BorderStroke(BlooSize.HairlineStroke, borderColor), trackShape) else Modifier),
    ) {
        val gapPx = with(density) { gap.toPx() }
        // At a large display size, fall back to the options' icons when labels don't fit; a text-only
        // picker keeps its labels, ellipsized.
        val iconPx = with(density) { IconSize.Inline.toPx() }
        val iconGapPx = with(density) { BlooSize.MicroGap6.toPx() }
        val padPx = with(density) { BlooSize.MicroGap4.toPx() }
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
        // Text-only tracks in a very narrow window or at a large font: tighten the margins, then shrink the words to fit,
        // rather than cut them to "Sim...". The floor keeps them about their normal size at a 2x font.
        val wide = BlooSize.MicroGap10
        val roomPx = with(density) { (maxWidth - GapHairline * 2 - gap * (n - 1)).toPx() }
        fun wordsPx(fit: Float) = options.sumOf {
            val s = textStyle.copy(fontWeight = FontWeight.SemiBold)
            measurer.measure(AnnotatedString(it.label), style = if (fit < 1f) s.copy(fontSize = s.fontSize * fit, letterSpacing = 0.sp) else s).size.width
        }
        val squeezed = remember(options, textStyle, density, roomPx) {
            options.none { it.icon != null } && wordsPx(1f) + with(density) { (wide * 2 * n).toPx() } > roomPx
        }
        val margin = if (squeezed) BlooSize.MicroGap3 else wide
        // Measured again at each size tried: glyph widths round up, so they do not shrink exactly with the font.
        val textFit = remember(options, textStyle, density, roomPx, squeezed) {
            var fit = 1f
            if (squeezed) {
                val avail = roomPx - with(density) { (margin * 2 * n).toPx() }
                repeat(3) {
                    val w = wordsPx(fit)
                    if (w > avail) fit = (fit * avail / w * 0.98f).coerceAtLeast(MotionLabelMinScale)
                }
            }
            fit
        }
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
            modifier = Modifier.padding(GapHairline)
                .pointerInput(n) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val slop = viewConfiguration.touchSlop
                        var claimedHere = false
                        var startFrac = 0f
                        var last = -1
                        val stepPx = widths.sum() / n + gapPx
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
                                    scope.launch { stretch.animateTo(0f, spring(dampingRatio = BounceDamping, stiffness = Spring.StiffnessMedium)) }
                                    currentOnTick()
                                },
                                onDrag = { change ->
                                    val dxPx = change.position.x - down.position.x
                                    dragFrac = startFrac + dxPx / stepPx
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
                                // Hand the highlight back to its spring from where the finger left it, settling
                                // with the slider's release spring (or snapping under reduced motion).
                                scope.launch {
                                    pos.snapTo(from)
                                    dragFrac = Float.NaN
                                    launch { stretch.animateTo(1f, spring(SettleDamping, Spring.StiffnessMediumLow)) }
                                    if (reduceMotion) pos.snapTo(land.toFloat())
                                    else pos.animateTo(land.toFloat(), spring(dampingRatio = SettleDamping, stiffness = Spring.StiffnessLow))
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
                Row(Modifier.padding(horizontal = margin), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    opt.icon?.let { icon ->
                        Image(
                            painter = rememberVectorPainter(icon), contentDescription = null,
                            colorFilter = ColorFilter.tint(fg), modifier = Modifier.size(IconSize.Inline),
                        )
                        if (!iconsOnly) Spacer(Modifier.width(BlooSize.MicroGap6))
                    }
                    if (!iconsOnly) {
                        BasicText(
                            opt.label,
                            style = textStyle.copy(color = fg, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
                                .let { if (textFit < 1f) it.copy(fontSize = it.fontSize * textFit, letterSpacing = 0.sp) else it },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
