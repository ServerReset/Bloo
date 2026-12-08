package com.bloo.bluelink.wear

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur

/*
 * The watch's backdrop blur. The pages behind a floating element are the Haze source ([WearCarPage] marks them), and the floating elements
 * (the name, the toast, the pull disc) blur what is under them. Haze falls back to a flat look below Android 12, where it cannot blur.
 */

/** How soft the watch's floating glass is: a small kernel, since the round display is small. */
private val WearBlurRadius = com.bloo.uicommon.BlooGlass.WatchBlur

/** Blurs whatever [backdrop] has drawn under this element. */
internal fun Modifier.wearBlur(backdrop: HazeState): Modifier = this.hazeBlur(
    input = HazeInput.Sources(backdrop),
    style = HazeBlurStyle { blurRadius(WearBlurRadius) },
    // The lowest sample resolution: a watch's GPU is small, and this band is re-blurred every frame a page swipes under it. A soft
    // blur on a thin band looks the same sampled at a quarter of the pixels, as the phone's cards already are.
    performanceMode = HazePerformanceMode.Performance,
)

/**
 * The car's name over every page of the car on screen: a blurred band along the bottom of the ring, with the name curved on it. One element,
 * floating above the pages, so it reads the same wherever the wearer is. [unit] is the face unit the page already measured, so the name
 * costs no layout pass of its own. The blur covers only the band (the bottom half of the display), not the whole screen.
 */
@Composable
internal fun BoxScope.WearNameOverlay(name: String, color: Color, backdrop: HazeState, unit: Float) {
    CompositionLocalProvider(LocalFaceUnit provides unit) {
        Box(
            Modifier
                // The band starts at the ring's centre line and runs to its bottom edge: half the display, not all of it.
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.5f)
                .clip(bottomBandShape(unit))
                .wearBlur(backdrop)
                // Below Android 12 the blur falls back to a flat look, so the band is darker there to keep the name legible.
                .background(MaterialTheme.colorScheme.background.copy(alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.5f else 0.7f)),
        )
        CurvedName(name, color, Modifier.fillMaxSize())
    }
}

/**
 * The bottom half of the ring between the display's edge and the name's inner edge, in face units: the band the name is curved on. The
 * name sits on its baseline 2.5 units in from the edge and rises inward about 14 units, so the band covers that. The shape is drawn in a
 * box whose top edge is the ring's centre line, so its origin is the top-middle of that box.
 */
private fun bottomBandShape(unit: Float): GenericShape = GenericShape { size, _ ->
    val cx = size.width / 2f
    val r = size.width / 2f
    val outer = r - 1f * unit
    val inner = r - 14f * unit
    moveTo(cx + outer, 0f)
    arcTo(Rect(cx - outer, -outer, cx + outer, outer), 0f, 180f, false)
    lineTo(cx - inner, 0f)
    arcTo(Rect(cx - inner, -inner, cx + inner, inner), 180f, -180f, false)
    close()
}
