package com.bloo.uicommon

import androidx.compose.animation.core.Animatable
import androidx.core.graphics.withSkew
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.isUnspecified
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import kotlinx.coroutines.launch

/**
 * The app's standard text entrance: a block is revealed line by line, top to bottom. It is a draw-phase
 * clip over laid-out text (no recomposition, nothing once settled), which also clips each line's halo.
 * Off under reduce-motion, when running lean, and for text too long to animate cheaply.
 */

/** Whether the text entrance may play right now: off under reduce-motion or power saving. */
@Composable
private fun textRevealAllowed(): Boolean =
    !LocalReduceMotion.current && !LocalPowerLean.current

/** How long a number-only change keeps its digits as rolling inline content: a little over the roll itself. */
private const val RollMs = 260L

/** A number rolls only when the text was last changed longer ago than this. */
private const val RollCalmMs = 400L

/** One line's own beat. Short -- the lines should trip out quickly, not crawl. */
private const val MsPerLine = 110

/** Bounds on a block's reveal, so a single line still eases and a long paragraph still finishes. */
private const val MinRevealMs = 160
private const val MaxRevealMs = 900

/**
 * The longest text the entrance will animate; past this it draws settled (e.g. the activity log, one
 * string of up to 500 lines).
 */
private const val MaxRevealChars = 320

/**
 * A drop-in replacement for Material3's `Text` (String overload) that writes itself out line by line.
 * When [text] changes the new value simply appears (no re-reveal), so streaming text doesn't flash.
 */
/** Serif text from this size up is an important heading, and is drawn a little wider and slanted. Smaller serif text is left alone. */
private const val ClassicHeadingMinSp = 26f

/**
 * The classic heading's distortion: a touch wider and slanted right. Changes the drawing, not the layout size.
 */
private fun Modifier.classicHeadingDistortion(): Modifier = this
    .graphicsLayer {
        scaleX = MotionRevealStretch
        scaleY = 1f
    }
    .drawWithContent {
        // withSkew saves and restores the canvas around the block.
        drawContext.canvas.nativeCanvas.withSkew(-0.06f, 0f) { drawContent() }
    }

@Composable
fun RevealText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
    /** Set by the classic-heading wrapper below, so the text is drawn once, inside it. Callers leave it alone. */
    skipClassic: Boolean = false,
) {
    // Classic serif headings are drawn once more inside a distorting box; the layout keeps the text's own size.
    val headingSize = if (fontSize.isSpecified) fontSize else style.fontSize
    val headingFamily = fontFamily ?: style.fontFamily
    if (!skipClassic && headingFamily == FontFamily.Serif && headingSize.isSpecified && headingSize.value >= ClassicHeadingMinSp) {
        Box(modifier.classicHeadingDistortion()) {
            RevealText(
                text = text,
                color = color,
                fontSize = fontSize,
                fontStyle = fontStyle,
                fontWeight = fontWeight,
                fontFamily = fontFamily,
                letterSpacing = letterSpacing,
                textDecoration = textDecoration,
                textAlign = textAlign,
                lineHeight = lineHeight,
                overflow = overflow,
                softWrap = softWrap,
                maxLines = maxLines,
                minLines = minLines,
                onTextLayout = onTextLayout,
                style = style,
                skipClassic = true,
            )
        }
        return
    }
    // Draw settled, with no reveal machinery at all, when the entrance is off or the text is too long.
    if (!textRevealAllowed() || text.length > MaxRevealChars) {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            fontSize = fontSize,
            fontStyle = fontStyle,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            letterSpacing = letterSpacing,
            textDecoration = textDecoration,
            textAlign = textAlign,
            lineHeight = lineHeight,
            overflow = overflow,
            softWrap = softWrap,
            maxLines = maxLines,
            minLines = minLines,
            onTextLayout = onTextLayout,
            style = style,
        )
        return
    }
    // The layout and progress are read only in the draw phase and the reveal is started from the layout
    // callback: reading the layout in composition made every text compose twice.
    val progress = remember { Animatable(0f) }
    val layoutState = remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val scope = rememberCoroutineScope()
    // A text CHANGE fades the new value in (not on first composition, which the reveal owns, nor during
    // a reveal). When only a number changed, just the changed digits roll, drawn as inline content the
    // number's exact size so wrapping doesn't move; [rollFrom] is the previous text while that plays.
    val changeFade = remember { Animatable(1f) }
    // The theme's expressive effects motion, for the plain fade of a changed text.
    val changeEffects = androidx.compose.material3.MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    var seenOnce by remember { mutableStateOf(false) }
    // The previous text, held outside the snapshot so a number-only change can roll on the very frame
    // the text changes. (Written after composition, so `remember(text)` still reads the previous text.)
    val lastText = remember { arrayOf(text) }
    // Only a change after a pause rolls: text changing faster than the roll (a ticker) simply appears.
    val lastChangeMs = remember { longArrayOf(0L) }
    val rollStart = remember(text) {
        val now = android.os.SystemClock.uptimeMillis()
        val calm = now - lastChangeMs[0] > RollCalmMs
        lastChangeMs[0] = now
        lastText[0].takeIf { calm && onlyNumbersChanged(it, text) }
    }
    var rollDone by remember(text) { mutableStateOf(false) }
    androidx.compose.runtime.SideEffect { lastText[0] = text }
    val rollFrom = rollStart?.takeUnless { rollDone }
    LaunchedEffect(text) {
        if (!seenOnce) {
            seenOnce = true
            return@LaunchedEffect
        }
        if (rollStart != null) {
            // A fade begun by an earlier change and cut off by this one must not stay half-transparent.
            changeFade.snapTo(1f)
            kotlinx.coroutines.delay(RollMs)
            rollDone = true
        } else {
            changeFade.snapTo(0f)
            changeFade.animateTo(1f, changeEffects)
        }
    }
    // Only a text whose number is rolling keeps a measurer (each holds its own layout cache).
    val textMeasurer = if (rollStart != null) rememberTextMeasurer() else null
    val density = androidx.compose.ui.platform.LocalDensity.current
    val rolled = if (textMeasurer == null) null else rollFrom?.let { from ->
        val resolved = style.merge(
            TextStyle(
                color = color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight,
                fontFamily = fontFamily, letterSpacing = letterSpacing,
            ),
        ).let { if (it.color.isUnspecified) it.copy(color = LocalContentColor.current) else it }
        rolledNumbers(text, from, resolved, textMeasurer, density)
    }
    // On the layer, so a fade frame is a re-composite, not a recomposition, across every text at once.
    val motion = Modifier.graphicsLayer { alpha = changeFade.value }
    val settled by remember { derivedStateOf { progress.value >= 1f } }
    // A single line is drawn whole from the first frame, so its reveal animation is invisible work:
    // this marks it done without launching one coroutine per label (most text in the app is one line).
    var revealDone by remember { mutableStateOf(false) }
    // One Path reused for the whole reveal, rather than a native allocation per text per frame.
    val revealPath = remember { Path() }
    // A rare caller-supplied onTextLayout still runs; the reveal's own capture is chained on top.
    val callerOnTextLayout by rememberUpdatedState(onTextLayout)
    val textModifier = (if (settled || revealDone) {
        // Done: the plain modifier, so nothing of the reveal is a node any more.
        modifier
    } else {
        modifier.drawWithContent {
            val lr = layoutState.value
            val p = progress.value
            if (lr == null || p >= 1f || lr.lineCount <= 1) {
                drawContent()
                return@drawWithContent
            }
            // One full-width band per revealed line; later lines (and their shadows) are not drawn.
            revealPath.reset()
            val n = lr.lineCount
            var i = 0
            while (i < n && p * n > i) {
                revealPath.addRect(Rect(0f, lr.getLineTop(i), size.width, lr.getLineBottom(i)))
                i++
            }
            clipPath(revealPath) { this@drawWithContent.drawContent() }
        }
    }).then(motion)
    val onLayout: (TextLayoutResult) -> Unit = { result ->
        // The layout is kept only while the reveal still needs it, avoiding a state write per layout after.
        if (progress.value < 1f) layoutState.value = result
        // Start the reveal here, in layout, where the line count becomes known.
        if (progress.value == 0f && result.lineCount > 0) {
            if (result.lineCount == 1) {
                // One line: the clip has a single band, which is already fully shown at p > 0.
                revealDone = true
                layoutState.value = null
            } else {
                scope.launch {
                    progress.animateTo(
                        1f,
                        tween(
                            durationMillis = (result.lineCount * MsPerLine).coerceIn(MinRevealMs, MaxRevealMs),
                            easing = LinearEasing,
                        ),
                    )
                }
            }
        }
        callerOnTextLayout?.invoke(result)
    }
    if (rolled == null) {
        // Plain text takes the far cheaper String path; only a rolling number needs inline content.
        Text(
            text = text,
            modifier = textModifier,
            color = color,
            fontSize = fontSize,
            fontStyle = fontStyle,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            letterSpacing = letterSpacing,
            textDecoration = textDecoration,
            textAlign = textAlign,
            lineHeight = lineHeight,
            overflow = overflow,
            softWrap = softWrap,
            maxLines = maxLines,
            minLines = minLines,
            onTextLayout = onLayout,
            style = style,
        )
    } else {
        Text(
            text = rolled.first,
            inlineContent = rolled.second,
            modifier = textModifier,
            color = color,
            fontSize = fontSize,
            fontStyle = fontStyle,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            letterSpacing = letterSpacing,
            textDecoration = textDecoration,
            textAlign = textAlign,
            lineHeight = lineHeight,
            overflow = overflow,
            softWrap = softWrap,
            maxLines = maxLines,
            minLines = minLines,
            onTextLayout = onLayout,
            style = style,
        )
    }
}

private val DigitRuns = Regex("[0-9]+")

/** [text] with every digit run replaced by a placeholder: two texts with equal skeletons differ only in their numbers. */
private fun skeleton(text: String): String = text.replace(DigitRuns, "#")

/** Whether [after] differs from [before] in its numbers alone (same words, same layout of digit runs). */
internal fun onlyNumbersChanged(before: String, after: String): Boolean =
    before != after && after.any { it.isDigit() } && skeleton(before) == skeleton(after)

/**
 * [text] with each digit run that differs from [previous] swapped for inline content that rolls old to
 * new, sized to the new number so the line doesn't reflow. Returns the string and its inline content.
 */
private fun rolledNumbers(
    text: String,
    previous: String,
    style: TextStyle,
    measurer: TextMeasurer,
    density: androidx.compose.ui.unit.Density,
): Pair<AnnotatedString, Map<String, InlineTextContent>> {
    val old = DigitRuns.findAll(previous).map { it.value }.toList()
    val content = LinkedHashMap<String, InlineTextContent>()
    val out = androidx.compose.ui.text.buildAnnotatedString {
        var last = 0
        DigitRuns.findAll(text).forEachIndexed { i, m ->
            append(text.substring(last, m.range.first))
            last = m.range.last + 1
            val from = old.getOrNull(i)
            if (from == null || from == m.value) {
                append(m.value)
            } else {
                val id = "roll$i"
                val box = measurer.measure(m.value, style, maxLines = 1).size
                content[id] = InlineTextContent(
                    with(density) {
                        Placeholder((box.width + 1).toSp(), box.height.toSp(), PlaceholderVerticalAlign.TextCenter)
                    },
                ) { RollingRun(from, m.value, style) }
                appendInlineContent(id, m.value)
            }
        }
        append(text.substring(last))
    }
    return out to content
}

/** One rolling number inside a text: [from] becomes [to] with the app's digit roll, clipped to its own box. */
@Composable
private fun RollingRun(from: String, to: String, style: TextStyle) {
    var current by remember { mutableStateOf(from) }
    LaunchedEffect(to) { current = to }
    Box(Modifier.fillMaxSize().clipToBounds()) {
        AnimatedContent(
            targetState = current,
            transitionSpec = { digitRoll() },
            label = "textRoll",
        ) { digits -> BasicText(digits, style = style, maxLines = 1, softWrap = false) }
    }
}
