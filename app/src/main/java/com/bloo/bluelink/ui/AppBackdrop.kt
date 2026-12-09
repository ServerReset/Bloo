package com.bloo.bluelink.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

/**
 * The app backdrop: a surface gradient with two soft theme glows, so glass has something to blur. It is the Haze source for every glass
 * surface, a sibling under everything (a card cannot blur its own parent).
 */
@Composable
internal fun AppBackdrop(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    /** A second state this backdrop also feeds, so edge glass and the status bar frost the backdrop where no card is. */
    alsoInto: HazeState? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .hazeSource(hazeState)
            .then(if (alsoInto != null) Modifier.hazeSource(alsoInto, zIndex = -2f) else Modifier)
            // Its own render node: the backdrop never changes, so its drawing is recorded once and replayed, not recorded again with
            // whatever its parent re-records on every scroll and swipe frame.
            .graphicsLayer { }
            // The three brushes are built once per size and colour set, not on every draw.
            .drawWithCache {
                val base = Brush.verticalGradient(listOf(scheme.surfaceContainerHigh, scheme.surface, scheme.surfaceContainerLow))
                val glowPrimary = Brush.radialGradient(
                    listOf(scheme.primary.copy(alpha = com.bloo.uicommon.BlooGlass.BackdropGlowPrimary), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.15f, size.height * 0.2f),
                    radius = size.width * 0.9f,
                )
                val glowTertiary = Brush.radialGradient(
                    listOf(scheme.tertiary.copy(alpha = com.bloo.uicommon.BlooGlass.BackdropGlowTertiary), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.9f, size.height * 0.75f),
                    radius = size.width * 0.9f,
                )
                onDrawBehind {
                    drawRect(base)
                    drawRect(glowPrimary)
                    drawRect(glowTertiary)
                }
            },
    )
}
