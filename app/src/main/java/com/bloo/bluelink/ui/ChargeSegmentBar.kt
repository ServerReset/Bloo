package com.bloo.bluelink.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Canvas
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bloo.uicommon.lowPowerSoft
import com.bloo.uicommon.lowPowerCalm
import com.bloo.uicommon.rememberChargeFillColors
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import com.bloo.uicommon.LocalPowerPolicy
import com.bloo.uicommon.lowPowerAwareSpring
import androidx.lifecycle.Lifecycle
import com.bloo.uicommon.ChargeRampEasing
import androidx.lifecycle.compose.LocalLifecycleOwner

/** The hero's segmented charge bar and its layout math, split from the numeric readouts that call it. */

/**
 * The hero's charge bar: three rounded segments (fill to charge, track to limit, dim past it), or two when the charge
 * is already at or past its limit.
 */
@Composable
internal fun ChargeSegmentBar(
    /** The fill, 0..1, read when the bar is drawn (so an animated value redraws the bar and recomposes nothing). */
    frac: () -> Float,
    limitPct: Int?,
    stuckAtLimit: Boolean,
    charging: Boolean,
    modifier: Modifier = Modifier,
    /** Plugged in (charging or not): the already-full part gets a slight sheen while it is. */
    plugged: Boolean = charging,
    /** True while the hero is collapsed: the trailing track is drawn darker so the fill reads on the compact bar. */
    collapsed: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val limit = limitPct?.takeIf { it in 1..99 }
    // The track must read against what is actually behind it: collapsed, the plain card surface (its content tone);
    // expanded, the photo's opposite-tone scrim (the on-photo colour).
    val trackColor = if (collapsed) scheme.onSurface.copy(alpha = com.bloo.uicommon.BlooChargeBar.TrackOnCard) else heroReadoutOnPhoto().copy(alpha = com.bloo.uicommon.BlooChargeBar.TrackOnPhoto)
    // The past-the-limit zone flips between collapsed and expanded, on top of the theme's inversion. Expanded, overlays take
    // the readout text's tone.
    val readoutDark = LocalHeroTone.current.bottom?.darkText ?: appIsDarkTheme()
    val darkCardBehind = if (collapsed) appIsDarkTheme() else !readoutDark
    val heavyScrim = darkCardBehind
    val farBackdropColor = if (heavyScrim) Color.White.copy(alpha = com.bloo.uicommon.BlooChargeBar.PastLimitOnDark) else Color.Black.copy(alpha = com.bloo.uicommon.BlooChargeBar.PastLimitOnLight)
    val trackDimColor = if (heavyScrim) Color.White.copy(alpha = com.bloo.uicommon.BlooChargeBar.DimOnDark) else Color.Black.copy(alpha = com.bloo.uicommon.BlooChargeBar.DimOnLight)
    // Springing both gradient stops so the colour transitions rather than popping.
    val fill = rememberChargeFillColors(stuckAtLimit, lowPowerSoft(Spring.StiffnessLow))
    val limitAnim = remember { Animatable(0f) }
    var limitSeen by remember { mutableStateOf(false) }
    // Read at composable scope: lowPowerAwareSpring is @Composable and cannot be called from the suspend lambda.
    val limitSpring = lowPowerCalm<Float>(Spring.StiffnessMediumLow)
    LaunchedEffect(limit) {
        val target = (limit ?: return@LaunchedEffect) / 100f
        if (limitSeen) {
            limitAnim.animateTo(target, limitSpring)
        } else {
            limitSeen = true
            limitAnim.snapTo(target)
        }
    }
    // The shimmer's travelling position, built only while plugged in so an idle car pays for no InfiniteTransition. It
    // steps slower than the display (see rememberSlowShimmer) to cut redraws on a long charge.
    val shimmer: State<Float>? = if (plugged && LocalPowerPolicy.current.ambientMotion) {
        rememberSlowShimmer(periodMs = 1400L)
    } else {
        null
    }
    // One Canvas pass: no per-frame cost beyond the fill's own animation.
    Canvas(modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.ChargeBar)) {
        val h = size.height
        val radius = CornerRadius(h / 2f)
        // The segment math lives in chargeBarLayout, a plain function, so it is unit-testable.
        val layout = chargeBarLayout(
            totalWidth = size.width,
            barHeight = h,
            filledFrac = frac(),
            limitFrac = limit?.let { limitAnim.value },
            stuckAtLimit = stuckAtLimit,
            gap = com.bloo.uicommon.BlooSize.ChargeSegmentGap.toPx(),
        )
        if (layout.fillWidth > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(fill.fillDark, fill.fillLight),
                    startX = 0f,
                    endX = layout.fillWidth,
                ),
                size = Size(layout.fillWidth, h),
                cornerRadius = radius,
            )
            // The shimmer band: a second rounded rect the fill's size with a travelling soft white peak; no clip needed.
            if (shimmer != null) {
                val bandWidth = layout.fillWidth * 0.35f
                // -0.6..1.6 so the band is clear of the fill at each wrap. Read in DrawScope, so a step invalidates draw only.
                val bandCenter = layout.fillWidth * (-0.6f + shimmer.value * 2.2f)
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = ShimmerColors,
                        start = Offset(bandCenter - bandWidth, 0f),
                        end = Offset(bandCenter + bandWidth, 0f),
                    ),
                    size = Size(layout.fillWidth, h),
                    cornerRadius = radius,
                )
            }
        }
        if (layout.hasSingleTrack) {
            // No limit, or at/past it: one remaining segment, ordinary track with no limit, darker backdrop and dim tint when stuck.
            if (layout.singleTrackWidth > 0f) {
                val at = Offset(layout.singleTrackStart, 0f)
                val sz = Size(layout.singleTrackWidth, h)
                if (layout.singleTrackDim) {
                    drawRoundRect(color = farBackdropColor, topLeft = at, size = sz, cornerRadius = radius)
                    drawRoundRect(color = trackDimColor, topLeft = at, size = sz, cornerRadius = radius)
                } else {
                    drawRoundRect(color = trackColor, topLeft = at, size = sz, cornerRadius = radius)
                }
            }
        } else {
            // Two remaining segments: current -> limit (still filling) and limit -> 100% (won't fill past it).
            if (layout.midWidth > 0f) {
                drawRoundRect(
                    color = trackColor, topLeft = Offset(layout.midStart, 0f),
                    size = Size(layout.midWidth, h), cornerRadius = radius,
                )
            }
            if (layout.farWidth > 0f) {
                val at = Offset(layout.farStart, 0f)
                val sz = Size(layout.farWidth, h)
                drawRoundRect(color = farBackdropColor, topLeft = at, size = sz, cornerRadius = radius)
                drawRoundRect(color = trackDimColor, topLeft = at, size = sz, cornerRadius = radius)
            }
        }
    }
}

/** How often the charging shimmer advances, in nanos: ~30fps, smooth enough to read as motion. See [rememberSlowShimmer]. */
private const val ShimmerStepNanos = 33_000_000L

/** Constant shimmer stops: the only thing that moves is where the band is, not what it is made of. */
private val ShimmerColors = listOf(Color.Transparent, Color.White.copy(alpha = com.bloo.uicommon.BlooChargeBar.Glint), Color.Transparent)

/**
 * A 0..1 sawtooth that publishes only every [ShimmerStepNanos], not every frame, so the bar redraws far less on a long
 * charge; on a wide, slow band the step is invisible.
 */
@Composable
private fun rememberSlowShimmer(periodMs: Long): State<Float> {
    val state = remember { mutableFloatStateOf(0f) }
    val periodNanos = periodMs * 1_000_000L
    // Only while on screen: a loop outliving it would wake the CPU for a shimmer nobody sees.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(periodNanos, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val start = System.nanoTime()
            while (true) {
                // A plain delay, not withFrameNanos, which kept the frame clock awake at the panel's full rate.
                kotlinx.coroutines.delay(ShimmerStepNanos / 1_000_000L)
                val now = System.nanoTime()
                // The sheen's sweep follows the same ramp as the fill: it slows at each end of the band's travel.
                state.floatValue = ChargeRampEasing.transform(((now - start) % periodNanos).toFloat() / periodNanos.toFloat())
            }
        }
    }
    return state
}

/**
 * Pure segment math for [ChargeSegmentBar], unit-testable without Compose (see ChargeSegmentBarTest). [gap] is the
 * break reserved on both sides of every internal boundary, so each piece is its own rounded segment.
 */
internal data class ChargeBarLayout(
    val fillWidth: Float,
    /** True for the one-segment remainder (no limit, or at/past it); then [midWidth]/[farWidth] are 0, and vice versa. */
    val hasSingleTrack: Boolean,
    val singleTrackStart: Float,
    val singleTrackWidth: Float,
    /** Dim track when stuck at the limit, ordinary with no limit; only meaningful when [hasSingleTrack]. */
    val singleTrackDim: Boolean,
    val midStart: Float,
    val midWidth: Float,
    val farStart: Float,
    val farWidth: Float,
)

internal fun chargeBarLayout(
    totalWidth: Float,
    barHeight: Float,
    filledFrac: Float,
    limitFrac: Float?,
    stuckAtLimit: Boolean,
    gap: Float,
): ChargeBarLayout {
    val clampedFrac = filledFrac.coerceIn(0f, 1f)
    // Floored at the bar's height for any charge, or the 50% corner radius makes 3% draw like 0%. The conceptual
    // boundary; the fill's own width is shrunk by half the gap below.
    val filledXRaw = if (clampedFrac <= 0f) 0f else minOf(totalWidth, maxOf(totalWidth * clampedFrac, barHeight))
    val halfGap = gap / 2f
    // Each bound is coerced against its neighbour (never below 0, never past the edge), so a transient animation frame can
    // only yield the gap or a zero-width segment, never negative or overflowing.
    val fillWidth = (filledXRaw - halfGap).coerceAtLeast(0f)

    if (limitFrac == null || stuckAtLimit) {
        val trackStart = minOf(totalWidth, filledXRaw + halfGap)
        val trackWidth = (totalWidth - trackStart).coerceAtLeast(0f)
        return ChargeBarLayout(
            fillWidth = fillWidth, hasSingleTrack = true, singleTrackStart = trackStart,
            singleTrackWidth = trackWidth, singleTrackDim = limitFrac != null,
            midStart = 0f, midWidth = 0f, farStart = 0f, farWidth = 0f,
        )
    }
    val limitXRaw = (totalWidth * limitFrac).coerceIn(filledXRaw, totalWidth)
    val midStart = minOf(totalWidth, filledXRaw + halfGap)
    val midEnd = (limitXRaw - halfGap).coerceIn(midStart, totalWidth)
    val midWidth = (midEnd - midStart).coerceAtLeast(0f)
    val farStart = (limitXRaw + halfGap).coerceIn(limitXRaw, totalWidth)
    val farWidth = (totalWidth - farStart).coerceAtLeast(0f)
    return ChargeBarLayout(
        fillWidth = fillWidth, hasSingleTrack = false,
        singleTrackStart = 0f, singleTrackWidth = 0f, singleTrackDim = false,
        midStart = midStart, midWidth = midWidth, farStart = farStart, farWidth = farWidth,
    )
}
