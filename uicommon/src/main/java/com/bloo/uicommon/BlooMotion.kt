package com.bloo.uicommon

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable

/**
 * The standard damping for most transitions: slightly overdamped so motions settle without oscillation.
 */
const val SoftDamping = 0.82f

/**
 * The one bounce in the app (the search bar's): with [Spring.StiffnessLow] it stretches a little past
 * rest and settles slowly. Drags, fades and sizes use non-bouncy springs instead.
 */
const val BounceDamping = 0.6f

/** A value landing with a small overshoot: a slider thumb settling, a toast arriving, a segment sliding over. */
const val SettleDamping = 0.75f

/** A playful wobble: a dropped row landing, a stretched disc snapping back, a car marker crossing the map's edge. */
const val WobbleDamping = 0.4f

/**
 * The stiffness for things that pop up and float: pop-ups, toasts and the badge on a card. Fast enough to rise quickly, and with
 * [FloatingDamping] it carries a couple of small swings before it settles, roughly a second in all.
 */
const val FloatingStiffness = 200f

/**
 * The damping for pop-ups, toasts and badges. Keep it low: higher values lose the second swing and read as a snap.
 */
const val FloatingDamping = 0.6f

/**
 * The morph button's two corner states, as a percentage of the shorter side: a pill at rest, a
 * rounded rectangle while active or pressed.
 */
const val PillCornerPercent = 50f
const val MorphedCornerPercent = 28f

/**
 * The app's bounce as a spring: [BounceDamping] at [stiffness]. For coroutines and top-level values, where no composable can run.
 */
fun <T> bounceSpring(stiffness: Float = Spring.StiffnessLow): SpringSpec<T> = spring(dampingRatio = BounceDamping, stiffness = stiffness)

/** The same bounce, leaning to a plain tween under battery saver (see [lowPowerAwareSpring]). For composables. */
@Composable
fun <T> lowPowerBounce(stiffness: Float = Spring.StiffnessLow) = lowPowerAwareSpring<T>(dampingRatio = BounceDamping, stiffness = stiffness)

/**
 * A spring that settles without overshoot: the fades, sizes and drags that must not bounce. [stiffness] is one of Spring's own constants.
 * For coroutines and top-level values.
 */
fun <T> calmSpring(stiffness: Float): SpringSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffness)

/** The same calm spring, leaning to a plain tween under battery saver (see [lowPowerAwareSpring]). For composables. */
@Composable
fun <T> lowPowerCalm(stiffness: Float) = lowPowerAwareSpring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffness)

/**
 * A soft spring: [SoftDamping], slightly overdamped, so a value settles without ringing. For coroutines and top-level values.
 */
fun <T> softSpring(stiffness: Float): SpringSpec<T> = spring(dampingRatio = SoftDamping, stiffness = stiffness)

/** The same soft spring, leaning to a plain tween under battery saver (see [lowPowerAwareSpring]). For composables. */
@Composable
fun <T> lowPowerSoft(stiffness: Float) = lowPowerAwareSpring<T>(dampingRatio = SoftDamping, stiffness = stiffness)

/** A pop-up's spring: [FloatingDamping] at [FloatingStiffness]. For coroutines and top-level values. */
fun <T> floatingSpring(): SpringSpec<T> = spring(dampingRatio = FloatingDamping, stiffness = FloatingStiffness)

/** A pop-up's spring, leaning to a plain tween under battery saver. For composables. */
@Composable
fun <T> lowPowerFloating() = lowPowerAwareSpring<T>(dampingRatio = FloatingDamping, stiffness = FloatingStiffness)

/**
 * The ease for anything that charges (slow start, fast middle, slow finish), shared by phone and watch so
 * every part of a charge animation moves the same way.
 */
val ChargeRampEasing: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

// ---- Durations (ms) -----------------------------------------------------------------------------------------------------------
//
// Every tween length the apps use, so the same kind of transition takes the same time everywhere. Springs above set their own timing.

const val MotionInstant = 90   // a leaving element that should just be gone
const val MotionQuick = 120    // the briefest fade (map chrome, plain-motion stand-ins)
const val MotionFast = 140     // micro feedback, hints leaving
const val MotionValueOut = 150 // a changed value leaving
const val MotionPlain = 160    // what a spring becomes under reduced motion or power saving
const val MotionShort = 180    // fades and small slides
const val MotionValueIn = 200  // a changed value arriving
const val MotionIntro = 260    // a list row's first entrance
const val MotionMedium = 320   // panels, cards, colour sweeps
const val MotionLong = 400     // large or emphasised moves

// ---- Effects: each one-off animation's own timing, named here so every motion in the app is set in this file (ms) ----
const val MotionScreenSwitch = 480   // one whole screen giving way to another
const val MotionRevealIn = 360       // a card's content arriving as it opens, after MotionRevealDelay
const val MotionRevealDelay = 150
const val MotionRevealOut = 220      // and leaving as it closes
const val MotionAmbientFade = 500    // the ambient backdrop fading in or out
const val MotionOnboardIn = 650      // an onboarding page arriving, after MotionOnboardDelay
const val MotionOnboardDelay = 350
const val MotionLogoBreath = 2600    // one slow breath of the logo (each way)
const val MotionUnlockPulse = 1800   // one ring of the lock screen's unlock button
const val MotionBloom = 900          // the update hero's bloom
const val MotionGlowFade = 1100      // the aurora's touch glow fading after the finger lifts
const val MotionFireworks = 2600     // the celebration
const val MotionSpinStart = 850      // a refresh glyph's first turn, winding up
const val MotionSpin = 600           // each turn while it keeps going
const val MotionSpinSettle = 700     // the last turn, coming to rest
const val MotionWiggle = 620         // one wiggle of a waiting label
const val MotionWatchProgress = 520  // the watch's progress ring filling
const val MotionLockStagger = 110L   // the lock screen's parts arriving one after another

// ---- Pacing: how long one step of an animation waits for the next (ms) ----
const val MotionDeleteOut = 240L      // a deleted row's fold before it is removed
const val MotionLoadingBeat = 560L    // between the haptic sweeps while loading
const val MotionHeroBeat = 200L       // the update hero's pop before its text arrives
const val MotionStaggerFirst = 60L    // the first onboarding card's wait, then MotionStaggerStep more for each after it
const val MotionStaggerStep = 70L
const val MotionBurstHold = 220L      // the aurora's refresh burst at its height before it settles
const val MotionCopiedShown = 1400L   // a "copied" tick before it turns back into the copy glyph
const val MotionRefreshHold = 700L    // the pull-to-refresh disc held when a refresh never reports
const val MotionChoiceHold = 1200L    // a dragged segment's choice held while the new selection arrives
const val MotionUnlockBlur = 500L     // the app lock's blur clearing (450 ms) before the app takes touches

/**
 * How often the aurora's drift moves (ms): about nine steps a second, slow enough that its gentle motion reads as smooth. Each step
 * redraws the backdrop and every glass blur over it, so this is also how often the idle garage repaints.
 */
const val AuroraTickMs = 110L
const val AuroraPausedCheckMs = 120L  // how often a paused aurora (background, not resumed) looks again
const val AuroraGlowTickMs = 90L      // the touch glow following the finger
