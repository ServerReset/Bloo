package com.bloo.uicommon

import androidx.compose.ui.graphics.isSpecified
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.drawscope.clipPath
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
 * When [text] changes, what differs rolls like a slot machine (see [SlotRoll]).
 */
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
) {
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
    // A text CHANGE rolls (see SlotRoll); the first showing is the reveal's.
    val slot = rememberSlotRoll(color.takeIf { it.isSpecified } ?: style.color)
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
    }).then(slot.modifier)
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
        slot.onLayout(result)
        callerOnTextLayout?.invoke(result)
    }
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
}
