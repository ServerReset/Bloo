package com.bloo.uicommon

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.fadeIn
import androidx.compose.ui.graphics.TransformOrigin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import androidx.compose.ui.unit.IntSize
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** What each motion role feels like, and what it becomes when the device or the person wants less of it. */
class BlooMotionTest {
    private val full = BlooMotion.Full
    private val plain = BlooMotion.of(reduceMotion = false, springs = false)
    private val still = BlooMotion.of(reduceMotion = true, springs = true)

    private fun moves(m: BlooMotion): List<FiniteAnimationSpec<Float>> = listOf(m.arrive(), m.leave(), m.morph(), m.settle(), m.emphasise())

    private fun check(spec: FiniteAnimationSpec<Float>, damping: Float, stiffness: Float) {
        assertIs<SpringSpec<Float>>(spec)
        assertEquals(damping, spec.dampingRatio)
        assertEquals(stiffness, spec.stiffness)
    }

    @Test fun eachRoleHasItsOwnSpring() {
        check(full.arrive(), 0.6f, Spring.StiffnessLow)
        check(full.leave(), 1f, Spring.StiffnessMedium)
        check(full.morph(), 0.82f, Spring.StiffnessLow)
        check(full.settle(), 0.75f, Spring.StiffnessMediumLow)
        check(full.follow(), 1f, Spring.StiffnessMediumLow)
        check(full.emphasise(), 0.6f, Spring.StiffnessMediumLow)
        check(full.settle(MotionPace.Fast), 0.75f, Spring.StiffnessMedium)
    }

    @Test fun lowPowerKeepsTheChangeAndDropsTheSpring() {
        (moves(plain) + plain.follow()).forEach { assertEquals(MotionFast, assertIs<TweenSpec<Float>>(it).durationMillis) }
        // A card's rows keep up with the card, so it never stands open and empty.
        val rows = assertIs<TweenSpec<Float>>(plain.reveal(opening = true))
        assertEquals(MotionFast to 0, rows.durationMillis to rows.delay)
    }

    @Test fun reducedMotionOnlyEasesColourAndOpacity() {
        moves(still).forEach { assertIs<SnapSpec<Float>>(it) }
        listOf<FiniteAnimationSpec<Float>>(still.follow(), still.appear(), still.vanish()).forEach { assertIs<TweenSpec<Float>>(it) }
        assertIs<SnapSpec<Float>>(still.reveal(opening = true))
        assertEquals(0L, still.staggerDelay(5))
        assertEquals<EnterTransition>(fadeIn(still.appear()), still.growIn(TransformOrigin(1f, 1f), slideFrom = 0.25f))
        assertNotEquals<EnterTransition>(fadeIn(plain.appear()), plain.growIn(TransformOrigin(1f, 1f), slideFrom = 0.25f))
    }

    @Test fun aSwapInPlaceResizesInTheFormInForce() {
        fun resize(m: BlooMotion) = expandContentTransform(m).sizeTransform!!.createAnimationSpec(IntSize(1, 1), IntSize(9, 9))
        assertIs<SpringSpec<IntSize>>(resize(full))
        assertIs<TweenSpec<IntSize>>(resize(plain))
        assertIs<SnapSpec<IntSize>>(resize(still))
    }

    @Test fun askingForLessMotionOutranksSavingPower() {
        assertSame(BlooMotion.of(reduceMotion = true, springs = false), still)
        assertSame(BlooMotion.of(reduceMotion = false, springs = true), full)
    }

    @Test fun leavingIsQuickerThanArrivingAndAStaggerStopsGrowing() {
        val appear = assertIs<TweenSpec<Float>>(full.appear<Float>())
        val vanish = assertIs<TweenSpec<Float>>(full.vanish<Float>())
        assertTrue(vanish.durationMillis < appear.durationMillis)
        assertEquals(vanish.durationMillis, assertIs<TweenSpec<Float>>(full.appear<Float>(afterVanish = true)).delay)
        assertEquals(60L, full.staggerDelay(0))
        assertEquals(130L, full.staggerDelay(1))
        assertEquals(full.staggerDelay(6), full.staggerDelay(40))
    }
}
