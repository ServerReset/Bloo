package com.bloo.uicommon

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/*
 * How text changes, everywhere in the app: like the reels of a slot machine. Each character that differs rolls away and the new one
 * rolls in behind it, one reel after the next, each inside its own window; characters that stay do not roll, and glide across if the
 * ones before them changed width. A number that went down
 * rolls down, everything else rolls up. It is drawn over text already laid out, so wrapping, size and what a screen reader hears are
 * the text's own, and a text that is not changing pays nothing.
 */

/** One text's reels. [modifier] goes on the text and [onLayout] on its layout callback. */
@Stable
class SlotRoll internal constructor(private val scope: CoroutineScope) {
    internal var allowed = false
    internal var ink = Color.Unspecified
    /** Measures the digits of an odometer wheel, once, per style. Set by [rememberSlotRoll]. */
    internal var measurer: TextMeasurer? = null
    private val digitLayouts = HashMap<Pair<Char, androidx.compose.ui.text.TextStyle>, TextLayoutResult>()

    private var shown: TextLayoutResult? = null
    private var from: TextLayoutResult? = null
    private var reels: Reels? = null
    private var changedAt = 0L
    private var spin: Job? = null

    /** 1 at rest; read only while drawing. */
    private var progress by mutableFloatStateOf(1f)

    val onLayout: (TextLayoutResult) -> Unit = { now ->
        val before = shown
        shown = now
        val was = before?.layoutInput?.text?.text
        val isNow = now.layoutInput.text.text
        if (was != null && was != isNow) {
            val at = android.os.SystemClock.uptimeMillis()
            // Text changing faster than it could roll (a slider's readout, a ticker) simply shows the latest.
            val calm = at - changedAt > SlotCalmMs
            changedAt = at
            val next = if (allowed && calm) reelsBetween(before, now) else null
            spin?.cancel()
            reels = next
            from = before.takeIf { next != null }
            if (next == null) {
                progress = 1f
            } else {
                progress = 0f
                spin = scope.launch {
                    animate(0f, 1f, animationSpec = tween(next.lengthMs, easing = LinearEasing)) { value, _ -> progress = value }
                    from = null
                    reels = null
                }
            }
        } else if (reels != null && from != null) {
            // The same text laid out again part way (its row changed width): the windows move with it.
            reels = reelsBetween(from!!, now)
        }
    }

    val modifier: Modifier = Modifier.drawWithContent {
        val p = progress
        val set = reels
        val old = from
        if (p >= 1f || set == null || old == null) drawContent() else roll(p, set, old)
    }

    private fun ContentDrawScope.roll(p: Float, set: Reels, old: TextLayoutResult) {
        // The rolling text is drawn into a layer of its own and faded at its top and bottom edges, so a reel that overshoots or rolls past
        // its window melts into the air instead of being cut by a hard edge.
        val canvas = drawContext.canvas
        canvas.saveLayer(Rect(0f, 0f, size.width, size.height), Paint())
        set.still.forEach { r -> window(r) { this@roll.drawContent() } }
        val clock = p * set.lengthMs
        val glide = SlotEasing.transform((clock / SlotTurnMs).coerceIn(0f, 1f))
        set.sliding.forEach { (box, shift) ->
            translate(left = shift * (1f - glide)) { this@roll.window(box) { this@roll.drawContent() } }
        }
        val color = ink.takeIf { it.isSpecified } ?: old.layoutInput.style.color
        set.wheels.forEach { w ->
            val t = SlotEasing.transform(((clock - w.turn * SlotStaggerMs) / SlotTurnMs).coerceIn(0f, 1f))
            window(w.box) { drawWheel(w, t, old, color) }
        }
        set.leaving.forEach { reel ->
            val t = reel.at(clock)
            if (t < 1f) window(reel.box) { translate(top = -set.way * t * reel.box.height) { drawText(old, color = color) } }
        }
        set.arriving.forEach { reel ->
            val t = reel.at(clock)
            if (t > 0f) window(reel.box) { translate(top = set.way * (1f - t) * reel.box.height) { this@roll.drawContent() } }
        }
        drawRect(brush = SlotEdgeFade, blendMode = BlendMode.DstIn)
        canvas.restore()
    }

    /** One odometer wheel: its digits stacked in the window, moved so the digit it replaces rolls out and the one it becomes rolls in. */
    private fun ContentDrawScope.drawWheel(w: Wheel, t: Float, old: TextLayoutResult, color: Color) {
        val m = measurer ?: return
        val digits = wheelDigits(w.from, w.to, w.way)
        val n = digits.size
        val h = w.box.height
        val style = old.layoutInput.style
        digits.forEachIndexed { k, d ->
            val layout = digitLayout(m, d, style)
            val x = w.box.left + (w.box.width - layout.size.width) / 2f
            val y = w.box.top + w.way * (k - t * (n - 1)) * h
            drawText(layout, color = color, topLeft = Offset(x, y))
        }
    }

    private fun digitLayout(m: TextMeasurer, d: Char, style: androidx.compose.ui.text.TextStyle): TextLayoutResult =
        digitLayouts.getOrPut(d to style) { m.measure(AnnotatedString(d.toString()), style = style, maxLines = 1, softWrap = false) }

    private inline fun ContentDrawScope.window(r: Rect, crossinline draw: ContentDrawScope.() -> Unit) {
        val scope = this
        // Taller than the line, so the overshoot of a reel is seen rather than cut; the edge fade is what keeps the lines apart.
        val grow = r.height * 0.5f
        clipRect(r.left, r.top - grow, r.right, r.bottom + grow) { scope.draw() }
    }
}

/** One window: where it is, and which place in the run it takes. */
internal class Reel(val box: Rect, val turn: Int) {
    fun at(clock: Float): Float = SlotEasing.transform(((clock - turn * SlotStaggerMs) / SlotTurnMs).coerceIn(0f, 1f))
}

/** A digit that changes, drawn as an odometer wheel: the digits it passes on the way from [from] to [to], in direction [way]. */
internal class Wheel(val box: Rect, val from: Char, val to: Char, val turn: Int, val way: Float)

/** [sliding] pairs where a kept piece ends with how far off it starts. */
internal class Reels(
    val still: List<Rect>,
    val sliding: List<Pair<Rect, Float>>,
    val leaving: List<Reel>,
    val arriving: List<Reel>,
    val way: Float,
    val wheels: List<Wheel> = emptyList(),
) {
    val lengthMs: Int = (SlotTurnMs + SlotStaggerMs * maxOf(leaving.maxOfOrNull { it.turn } ?: 0, arriving.maxOfOrNull { it.turn } ?: 0, wheels.maxOfOrNull { it.turn } ?: 0)).toInt()
}

/**
 * The digits an odometer passes from [from] to [to] going [way] (1 up, -1 down), wrapping 9 and 0: a 7 to a 9 passes 8. Pure, so it is
 * unit-tested.
 */
internal fun wheelDigits(from: Char, to: Char, way: Float): List<Char> {
    val step = if (way < 0f) -1 else 1
    val target = to - '0'
    var d = from - '0'
    val out = arrayListOf(from)
    while (d != target) {
        d = ((d + step) % 10 + 10) % 10
        out += '0' + d
    }
    return out
}

/** 1 to roll up, -1 to roll down: a reading that fell rolls down. Pure, so it is unit-tested. */
internal fun slotWay(before: String, after: String): Float {
    fun number(s: String) = SlotNumber.find(s.replace(",", ""))?.value?.toDoubleOrNull()
    val a = number(before) ?: return 1f
    val b = number(after) ?: return 1f
    return if (b < a) -1f else 1f
}

private val SlotNumber = Regex("-?[0-9]+(\\.[0-9]+)?")

/**
 * What of [text] rolls as one piece, as ranges: characters in a short text, whole words in a longer one (and in scripts whose letters
 * join), whole lines in a paragraph. Spaces roll with nothing. Pure, so it is unit-tested.
 */
internal fun slotPieces(text: String, lineOf: (Int) -> Int): List<IntRange> {
    val byLine = text.length > SlotWordChars
    val byWord = !byLine && (text.length > SlotLetterChars || text.any { it.code in 0x0590..0x10FF })
    val out = ArrayList<IntRange>()
    var start = -1
    for (i in 0..text.length) {
        val blank = i == text.length || text[i] == '\n' || (!byLine && text[i].isWhitespace())
        val breaks = blank || (start >= 0 && lineOf(i) != lineOf(start)) ||
            (start >= 0 && !byLine && !byWord && !Character.isLowSurrogate(text[i]) && Character.getType(text[i]) != Character.NON_SPACING_MARK.toInt())
        if (start >= 0 && breaks) { out += start until i; start = -1 }
        if (!blank && start < 0) start = i
    }
    return out
}

/**
 * For each of the [now] pieces, which of [was] it still is, or -1: first one in the same [place], then in step from the start, then in
 * step from the end ("Locked" to "Unlocked" keeps "ocked"). Pure, so it is unit-tested.
 */
internal fun keptPieces(was: List<String>, now: List<String>, place: (was: Int, now: Int) -> Boolean): IntArray {
    val out = IntArray(now.size) { -1 }
    val taken = BooleanArray(was.size)
    fun keep(a: Int, b: Int) { out[b] = a; taken[a] = true }
    now.indices.forEach { b -> was.indices.firstOrNull { a -> !taken[a] && was[a] == now[b] && place(a, b) }?.let { keep(it, b) } }
    for (b in 0 until minOf(was.size, now.size)) if (out[b] < 0 && !taken[b] && was[b] == now[b]) keep(b, b)
    for (k in 1..minOf(was.size, now.size)) {
        val a = was.size - k
        val b = now.size - k
        if (out[b] < 0 && !taken[a] && was[a] == now[b]) keep(a, b)
    }
    return out
}

private fun reelsBetween(before: TextLayoutResult, after: TextLayoutResult): Reels {
    val old = before.layoutInput.text.text
    val new = after.layoutInput.text.text
    fun pieces(layout: TextLayoutResult, text: String) = slotPieces(text) { layout.getLineForOffset(it) }.mapNotNull { r ->
        val line = layout.getLineForOffset(r.first)
        // Past the last line shown there is nothing to roll.
        if (r.last >= layout.getLineEnd(layout.lineCount - 1)) return@mapNotNull null
        val a = layout.getBoundingBox(r.first)
        val b = layout.getBoundingBox(r.last)
        text.substring(r.first, r.last + 1) to
            Rect(minOf(a.left, b.left), layout.getLineTop(line), maxOf(a.right, b.right), layout.getLineBottom(line))
    }
    val was = pieces(before, old)
    val now = pieces(after, new)
    val pairs = keptPieces(was.map { it.first }, now.map { it.first }) { a, b -> was[a].second.near(now[b].second) }
    val still = ArrayList<Rect>()
    val sliding = ArrayList<Pair<Rect, Float>>()
    val rolling = ArrayList<Rect>()
    val kept = BooleanArray(was.size)
    val rollingNow = ArrayList<Pair<Rect, String>>()
    now.forEachIndexed { i, (text, box) ->
        val from = pairs[i].takeIf { it >= 0 }?.let { was[it].second }
        when {
            from == null -> rollingNow += box to text
            from.near(box) -> still += box
            // Moved to another line: that is a change, not a glide.
            kotlin.math.abs(from.top - box.top) > 1f -> { rollingNow += box to text; return@forEachIndexed }
            else -> sliding += box to from.left - box.left
        }
        if (from != null) kept[pairs[i]] = true
    }
    fun turn(i: Int) = i.coerceAtMost(SlotMaxTurns)
    val way = slotWay(old, new)
    // A digit that changes in place is one odometer wheel: the digit it replaces and the one it becomes, with the digits between.
    val leaving = was.filterIndexed { i, _ -> !kept[i] }
    val usedLeaving = BooleanArray(leaving.size)
    val wheels = ArrayList<Wheel>()
    val arriving = ArrayList<Reel>()
    rollingNow.forEachIndexed { i, (box, text) ->
        val to = text.singleOrNull()?.takeIf { it.isDigit() }
        val j = if (to == null) -1 else leaving.indices.firstOrNull { k ->
            !usedLeaving[k] && leaving[k].first.singleOrNull()?.isDigit() == true && kotlin.math.abs(leaving[k].second.left - box.left) <= 1f
        } ?: -1
        if (j >= 0 && to != null) {
            usedLeaving[j] = true
            wheels += Wheel(box, leaving[j].first.single(), to, turn(i), way)
        } else {
            arriving += Reel(box, turn(i))
        }
    }
    return Reels(
        still = still,
        sliding = sliding,
        leaving = leaving.filterIndexed { k, _ -> !usedLeaving[k] }.mapIndexed { i, it -> Reel(it.second, turn(i)) },
        arriving = arriving,
        way = way,
        wheels = wheels,
    )
}

/** In the same place, to within a pixel. */
private fun Rect.near(o: Rect) = kotlin.math.abs(left - o.left) <= 1f && kotlin.math.abs(top - o.top) <= 1f && kotlin.math.abs(right - o.right) <= 1f

/** This text's reels. Off (a change simply shows) with less motion asked for or when running lean. [color] is the text's own ink. */
@Composable
fun rememberSlotRoll(color: Color = Color.Unspecified): SlotRoll {
    val scope = rememberCoroutineScope()
    val roll = remember { SlotRoll(scope) }
    val allowed = !LocalReduceMotion.current && !LocalPowerLean.current
    val ink = if (color.isSpecified) color else LocalContentColor.current
    val textMeasurer = rememberTextMeasurer()
    SideEffect { roll.allowed = allowed; roll.ink = ink; roll.measurer = textMeasurer }
    return roll
}

/** A reel's own turn, and how long after its neighbour it starts; at most this many wait. */
private const val SlotTurnMs = 380f
private const val SlotStaggerMs = 28f
private const val SlotMaxTurns = 9
private const val SlotCalmMs = 260L

/** Off fast, then easing onto its place, as a reel does. */
// A little overshoot: the reel goes a touch past its place and settles back, rather than stopping dead.
private val SlotEasing = CubicBezierEasing(0.2f, 1.35f, 0.3f, 1f)

/** The rolling text melts at its top and bottom: clear at the very edge, solid through its middle. */
private val SlotEdgeFade = Brush.verticalGradient(
    0f to Color.Transparent,
    0.16f to Color.Black,
    0.84f to Color.Black,
    1f to Color.Transparent,
)

/** Up to this long a text rolls letter by letter; up to this long word by word; past it, line by line. */
private const val SlotLetterChars = 28
private const val SlotWordChars = 90
