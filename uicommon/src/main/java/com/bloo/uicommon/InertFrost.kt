package com.bloo.uicommon

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Real backdrop blur: API 31+ (a real RenderEffect; no-op below) and the power policy allows it. Glass keeps its blur while things move.
 */
@Composable
fun canBlurBackdrops(): Boolean = blurCapable()

/**
 * Whether this device can blur glass at all: API 31+ and the power policy allows it. Glass keeps its blur while things move.
 */
@Composable
fun blurCapable(): Boolean =
    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
        LocalPowerPolicy.current.blurBackdrops && !PerfOverrides.noBlur && !reduceTransparencyNow

/** Switches for measuring what parts of drawing cost: set by the debug fixtures receiver, and by the Debug card's effects benchmark. */
object PerfOverrides {
    /**
     * Draws every glass surface with its flat fill instead of a blur. OFF: the owner wants the
     * real liquid glass -- blur with actual refraction -- never a flat stand-in, so the switch
     * stays only to measure what the blur costs.
     */
    var noBlur by androidx.compose.runtime.mutableStateOf(false)

    /** Skips every drop shadow, to measure what the shadows cost. */
    var noShadows by androidx.compose.runtime.mutableStateOf(false)


    /** Drops the blurred halo behind secondary text, to measure what the halos cost. */
    var noTextHalo by androidx.compose.runtime.mutableStateOf(false)

    /** Drops the soft blur on rows sliding under the page's top and bottom edges (the fade and bend stay). */
    var noEdgeBlur by androidx.compose.runtime.mutableStateOf(false)

    /** Draws floating glass (chips, search pill, bars) with its flat fill instead of a blur; cards and rows are untouched. */
    var noChromeBlur by androidx.compose.runtime.mutableStateOf(false)

    /** Drops the glass rims, their top lip and the tilt shimmer on pebble edges. */
    var noRims by androidx.compose.runtime.mutableStateOf(false)

    /** Test switch: the per-item reveal cascade, off (it gives every element its own layer). */
    var noCascade by androidx.compose.runtime.mutableStateOf(false)

    /** Test switch: the per-card offscreen layer, off (plain drawing instead). */
    var noCardLayers by androidx.compose.runtime.mutableStateOf(false)

    /** Test switch: the card's clip stays at the target corner while its corner spring runs. */
    var staticCardClip by androidx.compose.runtime.mutableStateOf(false)

    /** The search pill and its panel draw their flat fill instead of refracting the page behind them. */
    var noSearchBlur by androidx.compose.runtime.mutableStateOf(false)

    /** The status-bar strip draws its tint without the blur behind it. */
    var noStatusBlur by androidx.compose.runtime.mutableStateOf(false)

    /**
     * Light mode: the app's own call, from the power policy (Battery Saver, a hot phone, or a mid-range phone). The costliest extras
     * go off together: shadows, rim lines, text halos, the aurora's scroll lean, and the gradient on a card's fill.
     */
    var light by androidx.compose.runtime.mutableStateOf(false)
    val shadowsOff: Boolean get() = noShadows || light
    val rimsOff: Boolean get() = noRims || light
    val textHaloOff: Boolean get() = noTextHalo || light

    /** The page-turn pull-back (see pageTurn); off from the shell to compare. */
    var pageTurnFx by androidx.compose.runtime.mutableStateOf(true)

    /** How many pebbles a car page composes the moment it arrives (the rest fill in after the swipe); compared from the shell.
     * One: only the top pebble is instant, which halves the settle-frame spike a fuller first screenful costs. */
    var eagerPebbles by androidx.compose.runtime.mutableIntStateOf(1)

    /** How many neighbour pages the garage pager keeps composed beside the current one: 1, so a swipe lands on an already-built page (its pebbles fill in behind the swipe, at rest, one per frame) instead of composing as it arrives. */
    var pagerBeyond by androidx.compose.runtime.mutableIntStateOf(1)

    /** Draws every pebble card into its own kept layer (see [CardLayers]); off by default, switched on from the shell to compare. */
    var cardLayers by androidx.compose.runtime.mutableStateOf(false)

    /** Test switch: one extra full-screen blur node over the garage, to measure what one more pass costs. */
    var extraFullBlur by androidx.compose.runtime.mutableStateOf(false)

    /**
     * Every switch back to what the app ships. The debug hooks reset through this, so a reset can
     * never restore a stale tuning value (it used to put back pagerBeyond 0 / eager 3, which the
     * A/B had already moved away from).
     */
    fun reset() {
        noBlur = false; noShadows = false; noTextHalo = false; noEdgeBlur = false; noChromeBlur = false
        noRims = false; noCascade = false; noCardLayers = false; staticCardClip = false
        noSearchBlur = false; noStatusBlur = false; light = false
        pageTurnFx = true
        eagerPebbles = 1
        pagerBeyond = 1
        cardLayers = false
        extraFullBlur = false
    }
}

/**
 * The app's one inert (disabled) treatment: soften and fade, leaving the shape alone, so "disabled"
 * looks identical everywhere.
 */
@Composable
fun Modifier.inertButtonFrost(inert: Boolean): Modifier {
    // The theme's expressive effects motion, not a fixed duration: the one disabled treatment moves
    // like the rest of the app.
    val amount = animateFloatAsState(
        if (inert) 1f else 0f,
        androidx.compose.material3.MaterialTheme.motionScheme.defaultEffectsSpec<Float>(),
        label = "inertFrost",
    )
    // Without a real blur (older API, battery saver) the fade carries the effect.
    val canBlur = blurCapable()
    // Driven from the layer block, so the transition re-composites rather than rebuilding the chain.
    return this.graphicsLayer {
        val a = amount.value
        if (a > MotionLiveEpsilon) {
            val r = BlooGlass.InertBlur.toPx() * a
            renderEffect = if (canBlur) softBlur(r) else null
            alpha = 1f - (if (canBlur) MotionInertDimBlur else MotionInertDimFlat) * a
            // An inert control stays faded for as long as it is inert: modulated per draw, not an offscreen copy every frame (a blur, where
            // there is one, still makes its layer).
            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
        } else {
            renderEffect = null
            alpha = 1f
        }
    }
}

/** The small blur an inert control wears: enough to read as "off", not enough to be unreadable. */

/** A uniform blur of [radiusPx] that fades to nothing at the layer's edge, shared by every focus/frost effect. */
fun softBlur(radiusPx: Float): androidx.compose.ui.graphics.RenderEffect =
    androidx.compose.ui.graphics.BlurEffect(radiusPx, radiusPx, androidx.compose.ui.graphics.TileMode.Decal)
