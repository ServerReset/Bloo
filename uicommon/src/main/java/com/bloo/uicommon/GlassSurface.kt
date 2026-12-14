package com.bloo.uicommon





import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import dev.chrisbanes.haze.HazeState

/** Counts blur draws while a capture runs (the debug hook's glassCount); zero cost when off. */
object GlassDrawCount {
    @Volatile var counting = false
    val draws = java.util.concurrent.atomic.AtomicLong()

    fun reset() { draws.set(0); counting = true }
    fun stop(): Long { counting = false; return draws.get() }
}

/**
 * The app's one floating-glass surface: a Haze blur of [hazeState] (API 31+, battery saver off) under a neutral
 * [tint], inside the shared shadow/rim edge. [modifier] works as on a plain `Box`.
 */
@Composable
fun GlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    tint: Color = glassTint(hazeState != null && blurCapable()),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    interactionSource: MutableInteractionSource? = null,
    contentAlignment: Alignment = Alignment.Center,
    /** An optional outline drawn on top of the glass rim (the search pill's glow). */
    border: androidx.compose.foundation.BorderStroke? = null,
    /** See [glassEdge]; false for a glass panel nested inside an already-elevated card. */
    shadow: Boolean = true,
    /** Liquid refraction for floating elements; nested panels and large cards want the flat blur. */
    liquid: Boolean = !LocalPowerLean.current,
    /**
     * A plain small-radius blur instead of refraction, for the many small surfaces (status chips): the bend is invisible
     * at that size but costs extra passes on the most numerous glass nodes.
     */
    cheap: Boolean = LocalPowerLean.current,
    /** Bare glass (see [appGlassEffect]): the caller passes a transparent [tint] too. */
    clear: Boolean = false,
    /**
     * Whether the blur fades out while the garage pager moves and back in when it stops. True for the many surfaces that sit on a page and
     * move with it. False for chrome that stays put above the pages (the Simple/Advanced tab): it has nothing to smear under it, and
     * fading it made the glass flicker every time a swipe ended.
     */
    followsGarage: Boolean = true,
    content: @Composable () -> Unit = {},
) {
    // blurCapable, not canBlurBackdrops: the swipe pause is honoured in draw, so a swipe neither recomposes nor rebuilds the blur.
    val canBlur = hazeState != null && blurCapable() && !com.bloo.uicommon.PerfOverrides.noChromeBlur
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    // Whether any of the surface is on screen, from its window position, so every layout is judged alike. Off-window
    // surfaces draw no blur; it changes only at the edge, with a margin, so moves do not recompose.
    val windowSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val marginPx = with(density) { 32.dp.toPx() }
    val windowW = windowSize.width.toFloat()
    val windowH = windowSize.height.toFloat()
    var inView by remember { mutableStateOf(true) }
    Box(
        modifier = modifier
            .cullOffscreenDraw()
            .glassEdge(shape, shadow = shadow)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .onGloballyPositioned { c ->
                // Plain comparisons, not Rect objects: this runs on every layout pass of every glass surface during a swipe.
                val p = c.positionInWindow()
                val now = p.x < windowW + marginPx && p.x + c.size.width > -marginPx &&
                    p.y < windowH + marginPx && p.y + c.size.height > -marginPx
                if (now != inView) inView = now
            }
            .then(
                if (onClick != null) {
                    Modifier.clip(shape).clickable(
                            interactionSource = interaction,
                            indication = ripple(),
                            onClickLabel = contentDescription,
                            // A button, and named: an icon-only glass button otherwise had no accessible name.
                            role = androidx.compose.ui.semantics.Role.Button,
                            onClick = onClick,
                        )
                        .then(
                            if (contentDescription != null) {
                                val name: String = contentDescription
                                Modifier.semantics { this.contentDescription = name }
                            } else {
                                Modifier
                            },
                        )
                } else {
                    Modifier
                },
            ),
        contentAlignment = contentAlignment,
    ) {
        // Kept attached while the garage moves and only not drawn (a draw-phase read), so it returns on settle without a rebuild.
        if (canBlur && inView) {
            val pagerIdle = if (followsGarage) LocalPagerIdle.current else null
            // The blur follows the garage. Full at rest; it fades out in a moment when a swipe begins and is not drawn while the garage
            // moves (a blur under a moving layer smears anyway, and recomputing every glass surface's blur on each frame of a swipe was the
            // main cost of one); it fades back in when the garage stops. A surface that arrives mid-swipe (the next car's page) starts with no
            // blur and gets it at the stop. The tint is drawn throughout, so the glass keeps its look. Read in the layer and draw phases, so
            // a swipe recomposes nothing. The Debug card's switch turns the following off (blur always drawn).
            val follow = com.bloo.uicommon.PerfOverrides.pauseBlurOnSwipe
            val startsAtRest = remember { androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation { pagerIdle == null || pagerIdle.value } }
            val blurFade = remember { androidx.compose.animation.core.Animatable(if (startsAtRest) 1f else 0f) }
            if (pagerIdle != null) {
                LaunchedEffect(follow) {
                    androidx.compose.runtime.snapshotFlow { pagerIdle.value }.collect { idle ->
                        val target = if (idle || !follow) 1f else 0f
                        blurFade.animateTo(target, androidx.compose.animation.core.tween(if (target == 1f) 160 else 70))
                    }
                }
            }
            Box(
                Modifier.matchParentSize().clip(shape)
                    .graphicsLayer { alpha = blurFade.value }
                    // Not drawn at all once faded out: skipping the draw skips the blur's work, with nothing torn down or rebuilt.
                    .drawWithContent {
                        if (blurFade.value > 0f) {
                            if (GlassDrawCount.counting) GlassDrawCount.draws.incrementAndGet()
                            drawContent()
                        }
                    }
                    // Floating glass refracts what is behind it; a nested panel or card keeps the flat blur.
                    .then(
                        when {
                            liquid -> Modifier.appGlassEffect(hazeState, shape, clear, ultraGlass = LocalGlassSettings.current.ultraGlass, glassClarity = LocalGlassSettings.current.clarity)
                            cheap -> Modifier.appHazeEffect(hazeState, cheap = true)
                            else -> Modifier.appHazeEffect(hazeState)
                        },
                    ),
            )
        }
        // The tint and sheen, on top of the blur, as one fill (see veilWithSheen).
        val tintAndSheen = remember(tint) { veilWithSheen(tint) }
        Box(Modifier.matchParentSize().clip(shape).background(tintAndSheen))
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

