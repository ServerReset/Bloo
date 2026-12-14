package com.bloo.uicommon

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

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
        LocalPowerPolicy.current.blurBackdrops && !PerfOverrides.noBlur

/** Switches for measuring what parts of drawing cost: set by the debug fixtures receiver, and by the Debug card's effects benchmark. */
object PerfOverrides {
    /**
     * Draws every glass surface with its flat fill instead of a blur. ON by default as of
     * 13 December 2026 (the owner approved the flat look): the blur was measured at ~31% of an
     * expand's GPU with no visible change over already-smooth backdrops. The Debug card's switch
     * still turns the blur back on for an A/B.
     */
    var noBlur by androidx.compose.runtime.mutableStateOf(true)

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

    /** Glass skips drawing its blur (its tint stays) while the car pager is moving: a trial, off unless the Debug card turns it on. */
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

    /** How many pebbles a car page composes the moment it arrives (the rest fill in after the swipe); compared from the shell. */
    var eagerPebbles by androidx.compose.runtime.mutableIntStateOf(3)

    /** How many neighbour pages the garage pager keeps composed beside the current one (0 = none: a swipe composes the page as it arrives). */
    var pagerBeyond by androidx.compose.runtime.mutableIntStateOf(0)

    /** Draws every pebble card into its own kept layer (see [CardLayers]); off by default, switched on from the shell to compare. */
    var cardLayers by androidx.compose.runtime.mutableStateOf(false)


    /**
     * The glass blur follows the garage pager: it fades out in a moment when a swipe begins, is not drawn while the pager moves, and fades
     * back in when it stops (the tint stays, so the glass keeps its look; the search pill always keeps its blur). A swipe brings a second
     * screen of glass into view and a blur under a moving layer smears anyway: measured on the owner's Pixel, switching the blur off for a
     * swipe took its missed-deadline rate from 24% to 15.6%. On by default; the Debug card's switch draws the blur always.
     */
    var pauseBlurOnSwipe by androidx.compose.runtime.mutableStateOf(true)

    /** Test switch: one extra full-screen blur node over the garage, to measure what one more pass costs. */
    var extraFullBlur by androidx.compose.runtime.mutableStateOf(false)
}

/**
 * The app's one inert (disabled) treatment: soften and fade, leaving the shape alone, so "disabled"
 * looks identical everywhere.
 */
@Composable
fun Modifier.inertButtonFrost(inert: Boolean): Modifier {
    val amount = animateFloatAsState(if (inert) 1f else 0f, tween(MotionLong), label = "inertFrost")
    // Without a real blur (older API, battery saver) the fade carries the effect. The garage-moving pause
    // is read in the layer so a swipe only drops the blur, without recomposing or changing brightness.
    val canBlur = blurCapable()
    // Driven from the layer block, so the transition re-composites rather than rebuilding the chain.
    return this.graphicsLayer {
        val a = amount.value
        if (a > 0.001f) {
            val r = InertBlurRadius.toPx() * a
            renderEffect = if (canBlur) softBlur(r) else null
            alpha = 1f - (if (canBlur) 0.08f else 0.4f) * a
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
private val InertBlurRadius = BlooGlass.InertBlur

/** A uniform blur of [radiusPx] that fades to nothing at the layer's edge, shared by every focus/frost effect. */
fun softBlur(radiusPx: Float): androidx.compose.ui.graphics.RenderEffect =
    androidx.compose.ui.graphics.BlurEffect(radiusPx, radiusPx, androidx.compose.ui.graphics.TileMode.Decal)
