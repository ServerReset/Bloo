package com.bloo.bluelink.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

/**
 * The app backdrop: a surface gradient with two soft theme glows, so glass has something to blur even with the aurora
 * off. It is the Haze source for every glass surface, a sibling under everything (a card cannot blur its own parent).
 */
@Composable
internal fun AppBackdrop(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    /** A second state this backdrop also feeds, so edge glass and the status bar frost the backdrop where no card is. */
    alsoInto: HazeState? = null,
    /**
     * Something opaque is drawn over the whole backdrop (the garage's aurora, which starts with a solid surface fill). Then the
     * backdrop draws nothing and is not a blur source either: painted and covered, it cost three full-screen fills a frame, and as a
     * source every glass blur still recorded and composited its empty layers.
     */
    covered: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .then(if (covered) Modifier else Modifier.hazeSource(hazeState))
            .then(if (alsoInto != null && !covered) Modifier.hazeSource(alsoInto, zIndex = -2f) else Modifier)
            // Its own offscreen layer, so its pixels are kept and painted once: the backdrop never changes, yet without a layer the
            // GPU blended its gradient and both full-screen glows again on every frame of every scroll and swipe, under everything.
            // (The aurora is off by default, so this is what nearly everyone draws.)
            .graphicsLayer { compositingStrategy = if (com.bloo.uicommon.PerfOverrides.noBackdropLayer) androidx.compose.ui.graphics.CompositingStrategy.Auto else androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawBehind {
                if (covered) return@drawBehind
                drawRect(
                Brush.verticalGradient(
                    listOf(
                        scheme.surfaceContainerHigh,
                        scheme.surface,
                        scheme.surfaceContainerLow,
                    ),
                ),
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(scheme.primary.copy(alpha = com.bloo.uicommon.BlooGlass.BackdropGlowPrimary), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.15f, size.height * 0.2f),
                        radius = size.width * 0.9f,
                    ),
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(scheme.tertiary.copy(alpha = com.bloo.uicommon.BlooGlass.BackdropGlowTertiary), Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(size.width * 0.9f, size.height * 0.75f),
                        radius = size.width * 0.9f,
                    ),
                )
            },
    )
}
