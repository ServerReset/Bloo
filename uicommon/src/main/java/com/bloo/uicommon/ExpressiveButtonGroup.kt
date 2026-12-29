package com.bloo.uicommon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Extra room a collapsed line must find before its labels come back: hysteresis so a row at the
 * threshold doesn't flicker between words and glyphs.
 */

/**
 * A row of buttons where the pressed one takes extra width ([ExpressivePressGrowth]) and its neighbours
 * give up exactly that much ([RestingPressReserve]), so the group's width never changes.
 */
@Composable
fun ExpressiveButtonGroup(
    modifier: Modifier = Modifier,
    spacing: Dp = BlooSize.MicroGap3,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    /**
     * Give every member an equal share of the row instead of its natural width. Lives here because
     * `Modifier.weight` cannot reach this layout: weight is RowScope parent data.
     */
    equalWidths: Boolean = false,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    /** Gap between wrapped lines. The group wraps like a FlowRow and redistributes per line. */
    lineSpacing: Dp = spacing,
    /**
     * Whether this group may break onto more than one line. False for anything that reads as one
     * object (connected segments, split pill); those compact to glyphs instead of wrapping.
     */
    wrap: Boolean = true,
    /**
     * Whether a member alone on its line may expand to fill it while pressed. False for a connected
     * cluster, where a single icon button must never balloon.
     */
    growWhenAlone: Boolean = true,
    /**
     * When a line cannot hold every label, all its buttons drop to symbols together, for a toolbar
     * that should read as one set (a mix of words and bare symbols looks unfinished).
     */
    collapseTogether: Boolean = false,
    /** Symbol-only members still take their share of the row: a bar that spans the screen, whatever its labels do. */
    stretchSymbols: Boolean = false,
    content: @Composable ExpressiveButtonGroupScope.() -> Unit,
) {
    // Natural (unpressed) child widths from the last resting pass. Deliberately not snapshot state:
    // writing state during measure invalidates the running pass.
    val naturals = remember { NaturalWidths() }
    // Invalidate the natural-width cache only when the content re-composes: intrinsic widths run a
    // real text layout per label, too costly for every measure.
    SideEffect {
        naturals.content = null
        naturals.compact = null
    }
    Layout(
        content = {
            CompositionLocalProvider(LocalExpressiveGroup provides true) {
                ExpressiveButtonGroupScope.content()
            }
        },
        modifier = modifier,
        measurePolicy = { measurables, constraints ->
            val n = measurables.size
            if (n == 0) return@Layout layout(0, 0) {}
            val gapPx = spacing.roundToPx()
            val lineGapPx = lineSpacing.roundToPx()
            val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            // A lone button's press-to-fill is capped here, not stretched across a whole row.
            val maxSinglePx = MaxSingleButtonWidth.roundToPx()
            // See CollapseReturnMargin. Read once per pass; the sticky state is updated at the end.
            val collapseReturnMarginPx = BlooSize.CollapseReturnMargin.roundToPx()

            // Press fractions are read at layout time so a press invalidates layout only. Only children
            // carrying ExpressiveGroupData are members; others keep their natural width.
            // Reused across frames (this runs on every frame of a press animation); fully overwritten each pass.
            val member = naturals.member?.takeIf { it.size == n } ?: BooleanArray(n).also { naturals.member = it }
            val press = naturals.press?.takeIf { it.size == n } ?: FloatArray(n).also { naturals.press = it }
            // Which members absorb the line's leftover space (parent data, free per frame).
            val weight = naturals.weight?.takeIf { it.size == n } ?: FloatArray(n).also { naturals.weight = it }
            for (i in 0 until n) {
                val data = measurables[i].parentData as? ExpressiveGroupData
                member[i] = data != null
                press[i] = data?.pressFraction?.invoke() ?: 0f
                weight[i] = data?.weight ?: 0f
            }
            // Natural widths come from maxIntrinsicWidth, not a trial measure: a child may be measured
            // only once per pass, and it must then be placed at a different width.
            val h = if (constraints.hasBoundedHeight) constraints.maxHeight else 0
            // Re-read whenever at rest, cached only while a press animates: labels can change and
            // stale widths would mis-size neighbours.
            val resting = press.all { it == 0f }
            if (resting || naturals.content == null || naturals.content!!.size != n) {
                val fresh = IntArray(n) { measurables[it].maxIntrinsicWidth(h).coerceAtLeast(0) }
                if (naturals.content?.contentEquals(fresh) != true) {
                    naturals.content = fresh
                    // Invalidated, not recomputed here.
                    naturals.compact = null
                    naturals.lines = null
                }
            }
            // What each child's content asked for: the only intrinsic width paid for by default.
            val full = naturals.content!!
            // Proportional members take spare room in proportion to their natural width. A lone
            // member rests at its natural width (see SafeExpansiveButton's fillOnPress).
            val memberCount = member.count { it }
            for (i in 0 until n) {
                if (weight[i] < 0f) weight[i] = if (memberCount > 1) full[i].toFloat().coerceAtLeast(1f) else 0f
            }
            // Symbol-only widths, read lazily (minIntrinsicWidth walks the subtree): once per resting
            // generation, and only when some line cannot hold its labels.
            var compact: IntArray? = naturals.compact
            fun compactWidths(): IntArray = compact ?: IntArray(n) { i ->
                if (member[i]) measurables[i].minIntrinsicWidth(h).coerceIn(0, full[i]) else full[i]
            }.also { compact = it; naturals.compact = it }

            val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
            // Stretch only when GIVEN a width (min == max). A loose bounded width beside a weighted label
            // is a maximum; stretching to it starves the label.
            val handedItsWidth = constraints.hasBoundedWidth && constraints.minWidth == constraints.maxWidth
            // A wrapping row keeps its labels and breaks onto balanced lines; only wrap = false (reads as
            // one object) stays on a single line.
            // Cached: this measure policy runs on every frame of a press animation, and balancedLineBreaks
            // runs a greedy pass plus a binary search over the button widths each time.
            val lines: List<IntArray> = when {
                !wrap || maxW == Int.MAX_VALUE -> listOf(IntArray(n) { it })
                naturals.lines != null && naturals.linesFor == maxW -> naturals.lines!!
                else -> balancedLineBreaks(full, gapPx, maxW).also {
                    naturals.lines = it
                    naturals.linesFor = maxW
                }
            }
            val multiLine = lines.size > 1

            val out = arrayOfNulls<Placeable>(n)
            val lineWidth = IntArray(lines.size)
            val lineHeight = IntArray(lines.size)

            for ((li, idx) in lines.withIndex()) {
                val gapsHere = gapPx * (idx.size - 1)
                // Non-members keep their natural size and are measured first; the rest is the budget.
                var nonMemberWidth = 0
                for (i in idx) if (!member[i]) {
                    val p = measurables[i].measure(childConstraints)
                    out[i] = p
                    nonMemberWidth += p.width
                }
                val memberIdx = idx.filter { member[it] }
                // A lone button on a line of a wrapped row fills that line; a row of just one button sits
                // at its own width (filling only while pressed).
                if (memberIdx.size == 1) weight[memberIdx[0]] = if (multiLine && handedItsWidth) 1f else 0f
                if (memberIdx.isEmpty()) {
                    lineWidth[li] = nonMemberWidth + gapsHere
                    lineHeight[li] = idx.maxOf { out[it]?.height ?: 0 }
                    continue
                }

                val room = if (constraints.hasBoundedWidth) {
                    (constraints.maxWidth - gapsHere - nonMemberWidth).coerceAtLeast(0)
                } else {
                    val r = seamPressReserve(memberIdx, full)
                    memberIdx.sumOf { full[it] + r[it] }
                }

                // FIT RULE: when a line's labels don't fit, the buttons that save the most by dropping to
                // their symbol drop first, one at a time, until it fits. Decided on a resting pass and reused
                // mid-press; a line that dropped some needs a margin before labels return.
                val prior = naturals.decided[li]
                // A button stretched across a line of its own keeps its label, which wraps inside it (MorphButtonLabel).
                val ownLine = multiLine && handedItsWidth && memberIdx.size == 1
                val collapsed: BooleanArray = when {
                    !constraints.hasBoundedWidth || ownLine -> BooleanArray(n)
                    !resting && prior != null && prior.size == n -> prior
                    else -> {
                        val margin = if (prior != null && prior.size == n && prior.any { it }) collapseReturnMarginPx else 0
                        chooseSymbolOnly(memberIdx, full, ::compactWidths, room, margin).also { chosen ->
                            if (collapseTogether && memberIdx.any { chosen[it] }) for (i in memberIdx) chosen[i] = true
                        }
                    }
                }
                if (constraints.hasBoundedWidth) naturals.decided[li] = collapsed
                val anyCollapsed = memberIdx.any { collapsed[it] }
                val basis = if (ownLine && full[memberIdx[0]] > room) {
                    IntArray(n) { if (it == memberIdx[0]) room else full[it] }
                } else if (anyCollapsed) {
                    val c = compactWidths()
                    IntArray(n) { if (collapsed[it]) c[it] else full[it] }
                } else {
                    full
                }
                // A symbol-only button never stretches, so an icon button is never a wide empty pill.
                for (i in memberIdx) if (collapsed[i] && !stretchSymbols) weight[i] = 0f
                // Resting width for the winning basis (named apart from the later `reserve` local).
                val memberReserve = seamPressReserve(memberIdx, basis)
                // Reused across lines and frames: the measure policy runs on every press frame.
                val natLine = naturals.natLine?.takeIf { it.size == n } ?: IntArray(n).also { naturals.natLine = it }
                for (i in 0 until n) natLine[i] = if (member[i]) basis[i] + memberReserve[i] else full[i]
                val naturalTotal = memberIdx.sumOf { natLine[it] }

                // Equal shares need two or more members; symbol-only members keep their compact width.
                // Reused too: every read and write below is for a member index.
                val base = naturals.base?.takeIf { it.size == n } ?: DoubleArray(n).also { naturals.base = it }
                val total: Int
                if (equalWidths && constraints.hasBoundedWidth && memberIdx.size > 1) {
                    // Every index set here is a scratch array, reused across lines and frames: the
                    // measure policy runs on every press frame, and this block used to build three
                    // lists (plus a filtered copy and a Set per sharing round) each time.
                    val isIcon = naturals.isIcon?.takeIf { it.size == n } ?: BooleanArray(n).also { naturals.isIcon = it }
                    var iconTotal = 0
                    for (i in memberIdx) {
                        isIcon[i] = collapsed[i]
                        if (collapsed[i]) { base[i] = natLine[i].toDouble(); iconTotal += natLine[i] }
                    }
                    // Equal shares, but never below what a label needs: wider labels keep their width and the
                    // rest share what is left, repeated, so the line never exceeds the room.
                    val shared = naturals.sharedIdx?.takeIf { it.size == n } ?: IntArray(n).also { naturals.sharedIdx = it }
                    var sharedCount = 0
                    for (i in memberIdx) if (!isIcon[i]) shared[sharedCount++] = i
                    val hadLabels = sharedCount > 0
                    var remaining = (room - iconTotal).toDouble()
                    while (sharedCount > 0) {
                        val each = remaining / sharedCount
                        var kept = 0
                        for (k in 0 until sharedCount) {
                            val i = shared[k]
                            if (basis[i] > each) { base[i] = basis[i].toDouble(); remaining -= basis[i] } else shared[kept++] = i
                        }
                        if (kept == sharedCount) break
                        sharedCount = kept
                    }
                    if (sharedCount > 0) {
                        val each = remaining / sharedCount
                        for (k in 0 until sharedCount) base[shared[k]] = each
                    }
                    total = if (!hadLabels) iconTotal else maxOf(room, memberIdx.sumOf { base[it] }.roundToInt())
                } else {
                    // Weighted members stretch to fill the leftover, so a split pill spans its row.
                    val wSum = memberIdx.sumOf { weight[it].toDouble() }
                    for (i in memberIdx) base[i] = natLine[i].toDouble()
                    val spareRaw = room - naturalTotal
                    val spare = if (!handedItsWidth && spareRaw > 0) 0 else spareRaw
                    total = when {
                        // Room to spare: weighted members stretch.
                        spare > 0 && wSum > 0.0 -> {
                            for (i in memberIdx) {
                                if (weight[i] > 0f) base[i] += spare * (weight[i] / wSum)
                            }
                            naturalTotal + spare
                        }
                        // Not enough room even at rest: give up the RESERVE proportionally, never the basis.
                        spare < 0 -> {
                            val reserve = memberIdx.sumOf { (natLine[it] - basis[it]).toDouble() }
                            if (reserve > 0.0) {
                                val trim = minOf(-spare.toDouble(), reserve)
                                for (i in memberIdx) {
                                    base[i] = natLine[i] - trim * (natLine[i] - basis[i]) / reserve
                                }
                                (naturalTotal - trim).roundToInt()
                            } else {
                                naturalTotal
                            }
                        }
                        else -> naturalTotal
                    }
                }

                // Zero-sum press redistribution with floor and budget guarantees (see ExpressiveButtonGroupMath).
                val exact = redistributeForPress(memberIdx, base, basis, press)
                clampLineToBudget(memberIdx, exact, basis, total)

                // A lone button has no neighbour to take width from, so it expands toward the line's
                // budget while pressed instead.
                if (memberIdx.size == 1 && growWhenAlone) {
                    val i = memberIdx[0]
                    if (press[i] > 0f) {
                        // At most 1.25x its resting width (a wider lone button reads as a slab), and never
                        // below its resting width.
                        val fill = minOf(room.toDouble(), maxSinglePx.toDouble(), basis[i] * 1.25)
                            .coerceAtLeast(maxOf(basis[i].toDouble(), base[i]))
                        exact[i] = base[i] + (fill - base[i]) * press[i]
                    }
                }

                val target = largestRemainderWidths(memberIdx, exact, total)
                for (i in memberIdx) {
                    val w = target[i].coerceIn(0, maxW)
                    out[i] = measurables[i].measure(childConstraints.copy(minWidth = w, maxWidth = w))
                }
                lineWidth[li] = idx.sumOf { out[it]!!.width } + gapsHere
                lineHeight[li] = idx.maxOf { out[it]!!.height }
            }

            // Fill the given width only when min == max (e.g. direct fillMaxWidth()).
            val width = if (constraints.hasBoundedWidth && constraints.minWidth == constraints.maxWidth) {
                constraints.maxWidth
            } else {
                (lineWidth.maxOrNull() ?: 0).coerceIn(constraints.minWidth, constraints.maxWidth)
            }
            val height = (lineHeight.sum() + lineGapPx * (lines.size - 1).coerceAtLeast(0))
                .coerceIn(constraints.minHeight, constraints.maxHeight)
            layout(width, height) {
                var y = 0
                for ((li, idx) in lines.withIndex()) {
                    // Aligned as if LTR: placeRelative already mirrors for RTL.
                    var x = horizontalAlignment.align(lineWidth[li], width, androidx.compose.ui.unit.LayoutDirection.Ltr)
                    for (i in idx) {
                        val p = out[i]!!
                        p.placeRelative(x, y + verticalAlignment.align(p.height, lineHeight[li]))
                        x += p.width + gapPx
                    }
                    y += lineHeight[li] + lineGapPx
                }
            }
        },
    )
}
