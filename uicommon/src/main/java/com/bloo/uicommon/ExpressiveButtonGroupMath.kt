package com.bloo.uicommon

import kotlin.math.roundToInt

// --- The pure width math behind ExpressiveButtonGroup's measure pass ---

/**
 * Per-seam reserve: each member's half of a seam is sized off its own content, and a member's total
 * is the sum of its halves across the seams it borders.
 */
fun seamPressReserve(memberIdx: List<Int>, basis: IntArray): IntArray {
    val out = IntArray(basis.size)
    for (k in 0 until memberIdx.size - 1) {
        val a = memberIdx[k]; val b = memberIdx[k + 1]
        out[a] += ((RestingPressReserve * basis[a]) / 2f).roundToInt()
        out[b] += ((RestingPressReserve * basis[b]) / 2f).roundToInt()
    }
    return out
}

/**
 * Width a button keeps at rest beyond its content, as room for a neighbour's press: the whole budget
 * a press can squash into. Visible as empty space in an unstretched row, but never affects wrapping or
 * label-dropping, which use content widths ([chooseSymbolOnly]).
 */
const val RestingPressReserve = 0.18f

/**
 * Each member's exact width once pressed. Every seam delta is zero-sum, so a line's total holds and a
 * squeezed member's far edge stays put; gains are capped by the neighbour's slack, and content never
 * shrinks below its need.
 */
fun redistributeForPress(memberIdx: List<Int>, base: DoubleArray, basis: IntArray, press: FloatArray): DoubleArray {
    val exact = DoubleArray(basis.size)
    for (i in memberIdx) exact[i] = base[i]
    for (k in 0 until memberIdx.size - 1) {
        val a = memberIdx[k]; val b = memberIdx[k + 1]
        val bHalf = (ExpressivePressGrowth * basis[b]) / 2.0
        val aHalf = (ExpressivePressGrowth * basis[a]) / 2.0
        val seamCapacity = minOf(aHalf, bHalf)
        val bSlack = (base[b] - basis[b]).coerceAtLeast(0.0)
        val aSlack = (base[a] - basis[a]).coerceAtLeast(0.0)
        val delta = press[a] * minOf(seamCapacity, bSlack) - press[b] * minOf(seamCapacity, aSlack)
        exact[a] += delta
        exact[b] -= delta
    }
    for (i in memberIdx) exact[i] = exact[i].coerceAtLeast(basis[i].toDouble())
    return exact
}

/**
 * Final guarantee: a line's placed width never exceeds [total], so the last member can't be pushed
 * off-screen. Excess is clawed back from members with slack first, then proportionally.
 */
fun clampLineToBudget(memberIdx: List<Int>, exact: DoubleArray, basis: IntArray, total: Int) {
    val exactSum = memberIdx.sumOf { exact[it] }
    if (exactSum > total && total > 0) {
        var excess = exactSum - total
        val slack = memberIdx.map { (exact[it] - basis[it]).coerceAtLeast(0.0) }
        val slackTotal = slack.sum()
        if (slackTotal > 0.0) {
            val take = minOf(excess, slackTotal)
            memberIdx.forEachIndexed { k, i -> exact[i] -= take * slack[k] / slackTotal }
            excess -= take
        }
        if (excess > 0.0) {
            val sum = memberIdx.sumOf { exact[it] }
            if (sum > 0.0) {
                val scale = (sum - excess) / sum
                for (i in memberIdx) exact[i] *= scale
            }
        }
    }
}

/**
 * Largest-remainder rounding so integer widths sum to [total] exactly (no pixel breathing). Loop is
 * explicitly bounded since it runs inside a measure pass.
 */
fun largestRemainderWidths(memberIdx: List<Int>, exact: DoubleArray, total: Int): IntArray {
    val target = IntArray(exact.size)
    // Epsilon: a width a hair under a whole pixel (float trim/scale) must not floor a pixel short of a
    // label's need, which drops the label.
    for (i in memberIdx) target[i] = (exact[i] + 1e-6).toInt()
    var remainder = total - memberIdx.sumOf { target[it] }
    if (remainder > 0) {
        val order = memberIdx.sortedByDescending { exact[it] - exact[it].toInt() }
        var k = 0
        while (remainder > 0 && k < order.size) {
            target[order[k]]++; remainder--; k++
        }
    }
    return target
}

/**
 * Which members show only their symbol on a line [room] wide: none if every label fits (plus [margin]
 * if some had dropped), else the biggest savers drop one at a time until it fits.
 */
fun chooseSymbolOnly(
    memberIdx: List<Int>,
    full: IntArray,
    compact: () -> IntArray,
    room: Int,
    margin: Int = 0,
): BooleanArray {
    val drop = BooleanArray(full.size)
    var need = memberIdx.sumOf { full[it] } + margin
    if (need <= room) return drop
    val c = compact()
    for (i in memberIdx.sortedByDescending { full[it] - c[it] }) {
        if (need <= room) break
        if (c[i] < full[i]) {
            drop[i] = true
            need -= full[i] - c[i]
        }
    }
    return drop
}
