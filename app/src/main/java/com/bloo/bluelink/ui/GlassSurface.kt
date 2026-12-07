package com.bloo.bluelink.ui

import androidx.compose.ui.draw.drawWithContent
import com.bloo.uicommon.LocalPowerLean
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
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
import com.bloo.uicommon.blurCapable
import com.bloo.uicommon.canBlurBackdrops
import com.bloo.uicommon.glassTint
import com.bloo.uicommon.content

/**
 * The app's one floating-glass surface: a Haze blur of [hazeState] (API 31+, battery saver off) under a neutral
 * [tint], inside the shared shadow/rim edge. [modifier] works as on a plain `Box`.
 */
@Composable
internal fun GlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    tint: Color = glassTint(hazeState != null && blurCapable()),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    interactionSource: MutableInteractionSource? = null,
    contentAlignment: Alignment = Alignment.Center,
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
            .glassEdge(shape, shadow = shadow)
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
            val pagerIdle = LocalPagerIdle.current
            // A glass surface that arrives while the garage is moving (the next car's page) starts its blur once the garage stops, and
            // fades it in: preparing the blur effects of a whole page's glass was a large part of the frame a swipe lands on. A surface
            // that is already there when the garage moves keeps its blur throughout, so the page you are on never loses it.
            val arrivedAtRest = remember { androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation { pagerIdle == null || pagerIdle.value } }
            val blurFade = remember { androidx.compose.animation.core.Animatable(if (arrivedAtRest) 1f else 0f) }
            if (!arrivedAtRest) {
                LaunchedEffect(Unit) {
                    androidx.compose.runtime.snapshotFlow { pagerIdle!!.value }.first { it }
                    blurFade.animateTo(1f, androidx.compose.animation.core.tween(160))
                }
            }
            Box(
                Modifier.matchParentSize().clip(shape)
                    // A layer only while it fades in; a surface at rest has no extra node.
                    .then(if (blurFade.value < 1f) Modifier.graphicsLayer { alpha = blurFade.value } else Modifier)
                    // The trial swipe pause (Debug card): skipping the draw skips the blur's work, with nothing torn down or rebuilt.
                    // The pager is read only while the trial is on, so a swipe invalidates nothing otherwise.
                    .drawWithContent {
                        if (!com.bloo.uicommon.PerfOverrides.pauseBlurOnSwipe || pagerIdle?.value != false) drawContent()
                    }
                    // Floating glass refracts what is behind it; a nested panel or card keeps the flat blur.
                    .then(
                        when {
                            liquid -> Modifier.appGlassEffect(hazeState, shape, clear)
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

