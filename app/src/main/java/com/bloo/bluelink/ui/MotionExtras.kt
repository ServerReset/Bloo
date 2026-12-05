package com.bloo.bluelink.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.MotionLong

/** One place, so every surface that uses them moves the same way. */

/** Names of the things that have already played their entrance this session. */
private val enteredThisSession = mutableSetOf<String>()

/**
 * Fades and lifts a surface in the first time it appears (once per [key] per session), so cards
 * arrive instead of being there. Read in the draw phase, so it costs no recomposition, and a card
 * scrolled away and back does not replay it.
 */
@Composable
internal fun Modifier.entrance(key: String): Modifier {
    val play = remember(key) { enteredThisSession.add(key) }
    val progress = remember(key) { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(key) {
        if (play) progress.animateTo(1f, tween(MotionLong))
    }
    return this
        .graphicsLayer {
            val p = progress.value
            alpha = p
            translationY = (1f - p) * 14.dp.toPx()
        }
}

/**
 * The app's page-turn: a page shrinks, drops and dims as it leaves the centre of a pager. [offset] is the
 * page's FRACTIONAL distance from its own slot (-0.5..0.5), read in draw only, so every page (grid neighbours
 * included) is flat at rest. [strength] scales the effect.
 */
internal fun Modifier.pageTurn(offset: () -> Float, strength: Float = 1f): Modifier = graphicsLayer {
    val o = offset().coerceIn(-0.5f, 0.5f)
    val away = (kotlin.math.abs(o) * 2f).coerceIn(0f, 1f)
    // Layer properties are set only while turned, so a page at rest draws flat with no offscreen buffer.
    if (away > 0f) {
        // Never an offscreen page buffer while it turns: scaled and tilted, drawn straight to the frame.
        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
        // No fade: every column shares the offset, so a fade would dim the whole screen mid-swipe.
        // No 3D tilt: a perspective rotation re-walks the page subtree each frame and knocks shadows off their fast path.
        // No scale either: a page whose scale changes every frame has every glyph and every blurred layer on it re-rasterised at the
        // new size on every frame of the swipe, instead of reused. The drop alone reads as the page giving way.
        translationY = away * 12.dp.toPx() * strength
    }
}

/**
 * A pager page's distance from its own resting slot, as a fraction of a page (-0.5..0.5). [raw] is
 * `currentPage - page + offsetFraction`; taking the fractional part is what makes a page flat at rest
 * (see [pageTurn]).
 */
internal fun pageOffsetFraction(currentPage: Int, page: Int, pageOffsetFraction: Float): Float {
    val raw = (currentPage - page) + pageOffsetFraction
    return raw - kotlin.math.round(raw)
}
