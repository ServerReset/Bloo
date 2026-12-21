package com.bloo.uicommon

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * Dots for the items in a pager: one per item, the current one filled. A wrapping pager's own page count runs over a long virtual range,
 * so the real items are counted by the caller and passed in here. The current dot stretches into a pill and the dots spring between
 * pages, on the theme's expressive motion scheme.
 */
@Composable
fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val widthSpec = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.Dp>()
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<androidx.compose.ui.graphics.Color>()
    Row(
        modifier.fillMaxWidth().padding(bottom = com.bloo.uicommon.BlooSize.MicroGap6),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            val active = i == current
            val width by animateDpAsState(if (active) BlooSize.PageDotActiveW else BlooSize.MicroGap6, widthSpec, label = "dotWidth")
            val color by animateColorAsState(
                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = BlooAlpha.InactiveDot),
                colorSpec,
                label = "dotColor",
            )
            androidx.compose.foundation.layout.Box(
                Modifier.padding(horizontal = BlooSize.MicroGap3).height(BlooSize.PageDotHeight).width(width).clip(CircleShape).background(color),
            )
        }
    }
}
