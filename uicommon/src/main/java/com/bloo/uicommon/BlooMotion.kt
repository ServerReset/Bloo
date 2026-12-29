package com.bloo.uicommon

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.animation.core.spring as coreSpring

/** How much moving the device and the person allow. */
enum class MotionForm {
    /** Springs, overshoot and staggers. */
    Full,

    /** Battery saver or a hot phone: the same changes on one short tween, with no spring to keep solving. */
    Plain,

    /** Less motion asked for: nothing travels, grows or bounces. Things are simply there, and only colour and opacity ease. */
    Still,
}

/** How fast a role moves. A role has its own pace; ask for another only when the thing is much larger or smaller than usual. */
enum class MotionPace(internal val stiffness: Float) {
    Slow(Spring.StiffnessLow),
    Normal(Spring.StiffnessMediumLow),
    Fast(Spring.StiffnessMedium),
}

/**
 * The app's one motion language: a caller names what is happening and gets the movement for it, already right for the [form] in force.
 *
 *   arrive      something takes its place: a pop-up, a toast, the search pill opening. It overshoots a little.
 *   leave       it goes, quickly and without a bounce.
 *   morph       one surface changes shape where it is: a button's corners, an unfolding card.
 *   settle      a value lands after a touch: a slider's thumb, a segment's highlight, a swiped toast let go.
 *   follow      something keeps up with a change elsewhere: a colour, a glow, the room a neighbour needs. It never overshoots.
 *   emphasise   a small bounce that answers a press.
 *
 * [appear] and [vanish] are the timed fades that go with arriving and leaving; [growIn] and [shrinkOut] are the origin rule (things grow
 * from where they came from and go back there); [staggerDelay] and [reveal] are the stagger rule.
 *
 * Composables use [current]. [Full] is for the few places that have no composition to ask.
 */
@Immutable
class BlooMotion internal constructor(val form: MotionForm) {

    val still: Boolean get() = form == MotionForm.Still

    fun <T> arrive(pace: MotionPace = MotionPace.Slow, threshold: T? = null) = move(BounceDamping, pace.stiffness, threshold)

    fun <T> leave(pace: MotionPace = MotionPace.Fast, threshold: T? = null) = move(Spring.DampingRatioNoBouncy, pace.stiffness, threshold)

    fun <T> morph(pace: MotionPace = MotionPace.Slow, threshold: T? = null) = move(SoftDamping, pace.stiffness, threshold)

    fun <T> settle(pace: MotionPace = MotionPace.Normal, threshold: T? = null) = move(SettleDamping, pace.stiffness, threshold)

    fun <T> emphasise(pace: MotionPace = MotionPace.Normal, threshold: T? = null) = move(BounceDamping, pace.stiffness, threshold)

    fun <T> follow(pace: MotionPace = MotionPace.Normal, threshold: T? = null) = track(pace.stiffness, threshold)

    /** [follow] for the size of a block that opens, closes or swaps what it holds: with less motion asked for, it is simply the new size. */
    fun makeRoom(): FiniteAnimationSpec<IntSize> =
        move(Spring.DampingRatioNoBouncy, MotionPace.Normal.stiffness, IntSize.VisibilityThreshold)

    /** Something crossing the whole screen: a map or a page opening over everything, the bottom bar leaving with its screen. */
    fun <T> cross(): FiniteAnimationSpec<T> =
        if (form == MotionForm.Full) tween(MotionScreenSwitch, easing = CrossEasing) else tween(MotionPlain, easing = LinearEasing)

    /** A fade in, or a short slide beside one. [afterVanish] waits for the thing it replaces to have gone. */
    fun <T> appear(afterVanish: Boolean = false): FiniteAnimationSpec<T> = tween(MotionShort, delayMillis = if (afterVanish) MotionFast else 0)

    /** A fade out: shorter than [appear], because nobody waits for something they dismissed. */
    fun <T> vanish(): FiniteAnimationSpec<T> = tween(MotionFast)

    /**
     * Arrives by growing out of [origin], the corner or point it belongs to, travelling in from [slideFrom] of its width (negative: from
     * the left). [shrinkOut] with the same values takes it back the same way.
     */
    fun growIn(origin: TransformOrigin, slideFrom: Float = 0f): EnterTransition {
        val fade = fadeIn(appear())
        if (still) return fade
        return fade + scaleIn(arrive(), MotionPopScale, origin) +
            slideInHorizontally(arrive(threshold = IntOffset.VisibilityThreshold)) { (it * slideFrom).toInt() }
    }

    /** Leaves by shrinking back into [origin]. See [growIn]. */
    fun shrinkOut(origin: TransformOrigin, slideTo: Float = 0f): ExitTransition {
        val fade = fadeOut(vanish())
        if (still) return fade
        return fade + scaleOut(leave(), MotionExitScale, origin) +
            slideOutHorizontally(leave(threshold = IntOffset.VisibilityThreshold)) { (it * slideTo).toInt() }
    }

    /** A block making room for itself, opening from the [from] edge as it fades in. */
    fun expandIn(from: Alignment.Vertical = Alignment.Top): EnterTransition {
        val fade = fadeIn(appear())
        return if (still) fade else fade + expandVertically(makeRoom(), expandFrom = from)
    }

    /** The block closing [towards] the edge it opened from. [fade] false suits content whose rows fade themselves. */
    fun expandOut(towards: Alignment.Vertical = Alignment.Top, fade: Boolean = true): ExitTransition {
        val out = if (fade) fadeOut(vanish()) else ExitTransition.None
        return if (still) out else out + shrinkVertically(makeRoom(), shrinkTowards = towards)
    }

    /**
     * How long the part at [index] of a group waits before it arrives (ms). The wait stops growing after [StaggerMaxSteps], so the end of
     * a long list is never kept waiting; with [MotionForm.Still] everything comes at once.
     */
    fun staggerDelay(index: Int): Long = if (still) 0L else StaggerFirst + index.coerceIn(0, StaggerMaxSteps) * StaggerStep

    /**
     * The clock a surface's own rows share (see [Cascade]). Opening, it starts once the surface has made some room; closing, it is shorter
     * and starts at once, so the rows are gone a beat before the surface is.
     */
    fun reveal(opening: Boolean): FiniteAnimationSpec<Float> = when {
        still -> snap()
        // As short as the surface's own change, or the surface would stand open and empty.
        form == MotionForm.Plain -> tween(MotionFast, easing = LinearEasing)
        opening -> tween(RevealInMs, RevealDelayMs, LinearEasing)
        else -> tween(RevealOutMs, easing = LinearEasing)
    }

    /** Anything that changes place, size or shape. The aliases in BlooValues.kt use it with a spring of their own. */
    internal fun <T> move(damping: Float, stiffness: Float, threshold: T? = null): FiniteAnimationSpec<T> =
        if (still) snap() else springOrPlain(damping, stiffness, threshold)

    /** Anything that only keeps up, colour and opacity included: it still eases, briefly, when nothing else moves. */
    internal fun <T> track(stiffness: Float, threshold: T? = null): FiniteAnimationSpec<T> =
        springOrPlain(Spring.DampingRatioNoBouncy, stiffness, threshold)

    private fun <T> springOrPlain(damping: Float, stiffness: Float, threshold: T?): FiniteAnimationSpec<T> =
        if (form == MotionForm.Full) coreSpring(damping, stiffness, threshold) else tween(MotionFast, easing = FastOutSlowInEasing)

    companion object {
        val Full = BlooMotion(MotionForm.Full)
        private val Plain = BlooMotion(MotionForm.Plain)
        private val Still = BlooMotion(MotionForm.Still)

        /** The language in the form that suits this device and person right now. Asking for less motion outranks saving power. */
        val current: BlooMotion
            @Composable @ReadOnlyComposable get() = of(LocalReduceMotion.current, LocalPowerPolicy.current.bouncySprings)

        internal fun of(reduceMotion: Boolean, springs: Boolean): BlooMotion = when {
            reduceMotion -> Still
            !springs -> Plain
            else -> Full
        }

        /** Quick away, slow to land. */
        private val CrossEasing = androidx.compose.animation.core.CubicBezierEasing(0.32f, 0f, 0.2f, 1f)

        private const val StaggerFirst = 60L
        private const val StaggerStep = 70L
        private const val StaggerMaxSteps = 6

        private const val RevealInMs = 360
        private const val RevealDelayMs = 150
        private const val RevealOutMs = 220
    }
}
