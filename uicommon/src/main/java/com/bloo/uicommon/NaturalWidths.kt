package com.bloo.uicommon

import androidx.compose.runtime.Stable
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.unit.Density

/**
 * Cache of resting child widths for one [ExpressiveButtonGroup]; a plain object, not snapshot
 * state.
 */
class NaturalWidths {
    /**
     * Per-line choice of symbol-only members, made on a resting pass and reused through every press so
     * a press can never add or drop a label.
     */
    val decided = HashMap<Int, BooleanArray>()

    /**
     * The standalone button's cached resting width ([SafeExpansiveButton]'s non-group path only; the
     * group uses intrinsics).
     */
    var widths: IntArray? = null

    /** What each child's content asked for -- the floor a donor stops at. */
    var content: IntArray? = null

    /** The icon-only width each member falls back to when the line cannot fit the labels. */
    var compact: IntArray? = null

    /** Balanced line breaks for [linesFor] width: the measure policy re-runs every press frame. */
    var lines: List<IntArray>? = null
    var linesFor: Int = Int.MIN_VALUE

    // Scratch for the measure policy, reused across press-animation frames (single-threaded measure).
    var member: BooleanArray? = null
    var press: FloatArray? = null
    var weight: FloatArray? = null
    var natLine: IntArray? = null

    /** Which members are symbol-only, and the label indices still sharing, for the equal-width pass. */
    var isIcon: BooleanArray? = null
    var sharedIdx: IntArray? = null
    var base: DoubleArray? = null
}

/**
 * Carries a child's live press fraction to the group's measure policy; a lambda so the group reads
 * it during layout without the child recomposing.
 */
data class ExpressiveGroupData(
    val pressFraction: () -> Float,
    /**
     * Share of the row's leftover space this member takes, 0 to opt out. Replaces Modifier.weight,
     * which is RowScope parent data and cannot reach a child of this group.
     */
    val weight: Float,
) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = this@ExpressiveGroupData
}

/**
 * [ExpressiveGroupData.weight] meaning "take spare room in proportion to my label width": the default
 * for labelled buttons; icon-only buttons keep 0.
 */
const val GroupWeightProportional = -1f

/** Receiver for [ExpressiveButtonGroup]'s children. */
@Stable
object ExpressiveButtonGroupScope {
}

/**
 * Splits buttons of the given [widths] into lines for a group [maxWidth] wide, [gap] apart. Greedy
 * like a FlowRow first, then balanced: same line count, break points moved so lines are as even as
 * possible.
 */
fun balancedLineBreaks(widths: IntArray, gap: Int, maxWidth: Int): List<IntArray> {
    fun breakInto(cap: Int): List<IntArray> {
        val result = ArrayList<IntArray>()
        var cur = ArrayList<Int>()
        var used = 0
        for (i in widths.indices) {
            val add = widths[i] + if (cur.isEmpty()) 0 else gap
            if (cur.isNotEmpty() && used + add > cap) {
                result.add(cur.toIntArray()); cur = ArrayList(); used = 0
            }
            cur.add(i)
            used += if (cur.size == 1) widths[i] else add
        }
        if (cur.isNotEmpty()) result.add(cur.toIntArray())
        return result
    }
    val greedy = breakInto(maxWidth)
    if (greedy.size <= 1 || maxWidth == Int.MAX_VALUE) return greedy
    var lo = minOf(widths.max(), maxWidth)
    var hi = maxWidth
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (breakInto(mid).size <= greedy.size) hi = mid else lo = mid + 1
    }
    return breakInto(lo)
}
