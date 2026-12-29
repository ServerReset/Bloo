package com.bloo.bluelink.wear

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.MorphButtonLabel
import com.bloo.uicommon.MotionMedium
import com.bloo.uicommon.standardButtonIcon
import kotlin.math.roundToInt

/*
 * The four actions on the face as four rounded annular quarters following the display's edge, each name along the
 * outer edge and glyph in the middle. Outer edges never move: a press pushes the hub away instead. Sizes are in face
 * units (see [LocalFaceUnit]).
 *
 * The geometry lives in WearFaceGeometry.kt and the canvas painting in WearFacePainting.kt; this file is the
 * composable that arranges them.
 */

/** Where a quarter's glyph sits, in face units, inside the middle of the quarter. */
private const val GlyphSize = 34f

/**
 * One of the car's actions on the watch face: one quarter. The label is its spoken description; with no [icon]
 * the glyph comes from [standardButtonIcon].
 */
data class WearQuickAction(
    val label: String,
    /** Null asks the app's own vocabulary for the glyph this label uses (see [standardButtonIcon]). */
    val icon: ImageVector? = null,
    val active: Boolean = false,
    /** The command is in flight: the glyph becomes the app's shared spinner and taps are ignored. */
    val pending: Boolean = false,
    /** A short line under the name: what the car is doing for this quarter ("Locked", "1h 55m"); blank for none. */
    val detail: String = "",
    val onClick: () -> Unit,
)

/**
 * Up to four actions as quarters of the circle around the hub (top-left, top-right, bottom-left, bottom-right).
 * A pressed quarter grows and the others give way ([QuadrantPress]); a long press on the hub calls [onHold].
 */
@Composable
internal fun WearQuadrantGrid(
    actions: List<WearQuickAction?>,
    modifier: Modifier = Modifier,
    press: QuadrantPress? = null,
    onHold: (() -> Unit)? = null,
    /** Every icon sits in toward the hub: for the editor, whose full names ("Lock / unlock") reach over them otherwise. */
    iconsInward: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val unit = LocalFaceUnit.current
    val pxU = with(LocalDensity.current) { unit.dp.toPx() }
    val haptics = LocalHapticFeedback.current
    val latestActions by rememberUpdatedState(actions)
    val latestHold by rememberUpdatedState(onHold)
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val slots = (0 until 4).map { actions.getOrNull(it) }
    // Each quarter eases to its colour when its control changes; read in the draw phase so it doesn't recompose.
    val fills = (0 until 4).map { q ->
        val target = when {
            slots[q] == null -> scheme.surfaceContainer
            slots[q]!!.active -> scheme.primary
            else -> scheme.surfaceContainerHigh
        }
        animateColorAsState(target, tween(MotionMedium), label = "quarterFill")
    }
    val inks = (0 until 4).map { q -> if (slots[q]?.active == true) scheme.onPrimary else scheme.onSurface }
    val namePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD } }
    // Each quarter's name cross-fades when it changes, as the Compose text does.
    val nameFades = (0 until 4).map { q -> rememberCanvasTextFade(slots[q]?.label.orEmpty()) }
    val detailFades = (0 until 4).map { q -> rememberCanvasTextFade(slots[q]?.detail.orEmpty()) }
    // Draw-phase buffers: one Path for all four quarters, and one set of Paint/Path/RectF/PathMeasure
    // for the curved names. Allocating them per quarter per frame was pure garbage on a watch.
    val quarterPathBuffer = remember { Path() }
    val nameArc = remember { NameArcPainter() }
    Box(
        modifier
            .onSizeChanged { boxSize = it }
            .pointerInput(press, pxU) {
                detectTapGestures(
                    onPress = { at ->
                        val q = quarterAt(at, boxSize, pxU)
                        val action = if (q in 0..3) latestActions.getOrNull(q) else null
                        // The hub presses too (it springs under a finger); an empty or busy quarter does not.
                        val down = q == QuadrantPress.HUB || (action != null && !action.pending)
                        if (down) press?.press(q, true)
                        tryAwaitRelease()
                        press?.press(q, false)
                    },
                    onTap = { at ->
                        val q = quarterAt(at, boxSize, pxU)
                        val action = if (q in 0..3) latestActions.getOrNull(q) else null
                        if (action != null && !action.pending) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            action.onClick()
                        }
                    },
                    onLongPress = { at ->
                        if (quarterAt(at, boxSize, pxU) == QuadrantPress.HUB) {
                            latestHold?.let {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                it()
                            }
                        }
                    },
                )
            },
    ) {
        // The quarters and their names, drawn in the draw phase: a press reads the grow amount there, so it redraws without recomposing.
        Canvas(Modifier.fillMaxSize()) {
            val geometry = FaceGeometry(size.width, size.height, pxU, press)
            for (q in 0 until 4) {
                val path = quarterPath(geometry, q, quarterPathBuffer)
                val fill = if (geometry.pressed == q) lerp(fills[q].value, scheme.surfaceContainerHighest, com.bloo.uicommon.MotionPressBlend) else fills[q].value
                // The polygon's corners are rounded by a round-joined stroke of the same colour.
                drawPath(path, fill)
                drawPath(path, fill, style = Stroke(width = 2 * CornerRadius * pxU, join = StrokeJoin.Round))
                slots[q]?.label?.takeIf { it.isNotBlank() }?.let { name ->
                    nameFades[q].draw(name) { shown, a -> nameArc.draw(this, shown, geometry, q, inks[q], namePaint, a) }
                }
                slots[q]?.detail?.takeIf { it.isNotBlank() }?.let { line ->
                    detailFades[q].draw(line) { shown, a -> nameArc.drawDetail(this, shown, geometry, q, inks[q], namePaint, a) }
                }
            }
        }
        // The glyphs, each in the middle of its quarter, moving with the quarter as it is pressed.
        Layout(
            content = {
                for (q in 0 until 4) {
                    val action = slots[q]
                    if (action != null) QuarterGlyph(action, inks[q], unit) else Box {}
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val glyphs = measurables.map { it.measure(Constraints()) }
            layout(constraints.maxWidth, constraints.maxHeight) {
                // The press is read while placing, so a spring frame moves the glyphs without measuring them again.
                val geometry = FaceGeometry(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), pxU, press)
                glyphs.forEachIndexed { q, p ->
                    val at = geometry.glyphCentre(q, detailed = iconsInward || !slots[q]?.detail.isNullOrBlank())
                    p.place((at.x - p.width / 2f).roundToInt(), (at.y - p.height / 2f).roundToInt())
                }
            }
        }
    }
}

/** The glyph of one quarter, with the action's spoken name and tap. Its name is drawn on the edge by the grid, so this is glyph only. */
@Composable
private fun QuarterGlyph(action: WearQuickAction, ink: Color, unit: Float) {
    val glyph = action.icon ?: standardButtonIcon(action.label)
    Box(
        // The control's touch area is at least Material's 48 dp square, whatever the glyph's size (the press is read from the quarter).
        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).semantics {
            contentDescription = action.label
            onClick(action.label) {
                if (!action.pending) action.onClick()
                true
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            glyph?.let { MorphButtonLabel(icon = it, label = "", pending = action.pending, iconSize = GlyphSize.dp * unit) }
        }
    }
}
