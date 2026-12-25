package com.bloo.uicommon

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

@Composable
private fun UpdateAvailableDot(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(BlooSize.UpdateBadge)
            .background(Color(com.bloo.bluelink.data.BlooColors.warn), CircleShape)
            // A hairline ring in the card's tone, so the dot's edge stands apart from whatever is behind the card's corner.
            .border(BlooSize.RingStroke, MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
    )
}

/**
 * Wraps [content] in a [Box] and overlays [UpdateAvailableDot] on its top-end corner, scaling
 * in/out as [visible] flips. [animateSize] animates the content's height; it goes on the content, not the box, because
 * animateContentSize clips to its bounds and the dot sits just outside the card's corner.
 */
@Composable
fun UpdateBadgedCard(
    visible: Boolean,
    modifier: Modifier = Modifier,
    animateSize: androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.unit.IntSize>? = null,
    content: @Composable () -> Unit,
) {
    Box(modifier) {
        if (animateSize != null) Box(Modifier.animateContentSize(animateSize)) { content() } else content()
        androidx.compose.animation.AnimatedVisibility(
            visible = visible,
            enter = androidx.compose.animation.scaleIn(
                BlooMotion.current.arrive(),
            ) + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.scaleOut() + androidx.compose.animation.fadeOut(),
            // On the card's rounded corner, not the corner of its bounding box: a pill's box corner is empty space, and the dot
            // floated beside the card there. 6 dp in sits on a collapsed pebble's curve and just inside an open one's.
            modifier = Modifier.align(Alignment.TopEnd).offset(x = -BlooSize.MicroGap6, y = BlooSize.MicroGap6),
        ) {
            UpdateAvailableDot()
        }
    }
}

@Composable
fun LastUpdatedLabel(fetchedAt: Long?, updatedTpl: String, modifier: Modifier = Modifier, hazeState: HazeState? = null) {
    val rel = rememberRelativeTime(fetchedAt) ?: return
    MetaChip(updatedTpl.replace("%1\$s", rel), modifier, icon = Icons.Filled.Refresh, hazeState = hazeState)
}

