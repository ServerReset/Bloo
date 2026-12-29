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
    // No backdrop (XR spatial panel): take the solid no-blur tint, or the glass would be a faint blur tint over nothing.
    tint: Color = glassTint(hazeState != null && blurCapable() && !LocalGlassNoBackdrop.current),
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
    /** A thick pane with words on it (see [appGlassEffect]): a dialog. */
    pane: Boolean = false,
    content: @Composable () -> Unit = {},
) {
    // blurCapable, not canBlurBackdrops: the blur is drawn whenever the device can, moving or not.
    val canBlur = hazeState != null && blurCapable() && !com.bloo.uicommon.PerfOverrides.noChromeBlur && !LocalGlassNoBackdrop.current
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    // Whether any of the surface is on screen, from its window position, so every layout is judged alike. Off-window
    // surfaces draw no blur; it changes only at the edge, with a margin, so moves do not recompose.
    val windowSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val marginPx = with(density) { BlooSize.MicroGap32.toPx() }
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
                val now = isNearWindow(p.x, p.y, c.size.width.toFloat(), c.size.height.toFloat(), windowW, windowH, marginPx)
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
        // The blur is always drawn: there is no pause while the garage moves.
        if (canBlur && inView) {
            Box(
                Modifier.matchParentSize().clip(shape)
                    .drawWithContent {
                        if (GlassDrawCount.counting) GlassDrawCount.draws.incrementAndGet()
                        drawContent()
                    }
                    // Floating glass refracts what is behind it; a nested panel or card keeps the flat blur.
                    .then(
                        when {
                            liquid -> Modifier.appGlassEffect(hazeState, shape, clear, ultraGlass = LocalGlassSettings.current.ultraGlass, glassClarity = LocalGlassSettings.current.clarity, pane = pane)
                            cheap -> Modifier.appHazeEffect(hazeState, cheap = true)
                            else -> Modifier.appHazeEffect(hazeState)
                        },
                    ),
            )
        }
        // The tint and sheen, on top of the blur, as one fill (see veilWithSheen). With no backdrop
        // at all (XR), a thin blur tint has nothing to read against, so it gets a real fill.
        val fill = if (LocalGlassNoBackdrop.current) {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = com.bloo.uicommon.BlooGlass.NoBackdropFill)
        } else {
            tint
        }
        val tintAndSheen = remember(fill) { veilWithSheen(fill) }
        // One shaped fill, not a clip and then a fill: the same rounded edge, one draw call less per glass surface.
        Box(Modifier.matchParentSize().background(tintAndSheen, shape))
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

