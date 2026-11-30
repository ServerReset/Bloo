package com.bloo.bluelink.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.ExpressiveButtonGroup
import com.bloo.uicommon.MorphedCornerPercent
import com.bloo.uicommon.PillCornerPercent
import com.bloo.uicommon.seamCorner
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.MorphButton
import com.bloo.uicommon.content

/** One button of a [ButtonCluster]; shape, seams and sizing are the cluster's job. */
internal class ClusterButton(
    val onClick: () -> Unit,
    val modifier: Modifier = Modifier,
    val enabled: Boolean = true,
    val active: Boolean = false,
    val containerColor: Color? = null,
    val contentColor: Color? = null,
    val activeContainerColor: Color? = null,
    val activeContentColor: Color? = null,
    val disabledContentColor: Color? = null,
    /** Null = the standard cluster padding. */
    val contentPadding: PaddingValues? = null,
    /** Share of the row's leftover width this button takes; 0 keeps its natural width. */
    val weight: Float = 0f,
    val onClickHaptic: (() -> Unit)? = null,
    /** Hold-to-act action (the chevron's spin easter egg). Null = plain click-only. */
    val onLongClick: (() -> Unit)? = null,
    /** Pass one to observe presses from outside; otherwise the cluster makes its own. */
    val interactionSource: MutableInteractionSource? = null,
    val content: @Composable RowScope.() -> Unit,
)

/**
 * The app's one framework for a row of connected buttons (pebble header action + chevron, preset and charge pills, lock
 * group). One button is fully round; two or more share a silhouette with round ends, small soft seams [SplitSeam]
 * apart, and a press gives way to neighbours without resizing the cluster.
 */
@Composable
internal fun ButtonCluster(
    buttons: List<ClusterButton>,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
) {
    if (buttons.isEmpty()) return
    val density = LocalDensity.current
    // Every button is at least as wide as the row is tall, so a collapsed pill is a true circle; a wider label grows it.
    var rowHeight by remember { mutableStateOf(0.dp) }
    val scheme = MaterialTheme.colorScheme
    // 10.dp horizontal: at the bigger type scale 14 ate the header title beside it.
    val standardPadding = PaddingValues(horizontal = 10.dp, vertical = GapRow)
    ExpressiveButtonGroup(
        modifier = modifier
            .height(IntrinsicSize.Min)
            .onSizeChanged { rowHeight = with(density) { it.height.toDp() } },
        spacing = SplitSeam,
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = horizontalAlignment,
        // One connected control must never break onto two lines: when room runs out it compacts to symbols.
        wrap = false,
        // A cluster of one (the header chevron) grows on press like any button; a real cluster must not balloon.
        growWhenAlone = buttons.size == 1,
    ) {
        buttons.forEachIndexed { i, b ->
            key(i) {
                MorphButton(
                    onClick = b.onClick,
                    enabled = b.enabled,
                    active = b.active,
                    containerColor = b.containerColor ?: scheme.secondaryContainer,
                    contentColor = b.contentColor ?: scheme.onSecondaryContainer,
                    activeContainerColor = b.activeContainerColor ?: scheme.primary,
                    activeContentColor = b.activeContentColor ?: scheme.onPrimary,
                    disabledContentColor = b.disabledContentColor,
                    contentPadding = b.contentPadding ?: standardPadding,
                    interactionSource = b.interactionSource ?: remember { MutableInteractionSource() },
                    onClickHaptic = b.onClickHaptic,
                    onLongClick = b.onLongClick,
                    // A lone button is round at rest and squares off when open or pressed; a real cluster's connected corners react to
                    // press alone so neighbours agree. Remembered by position, so a fresh lambda does not stop members skipping.
                    shapeForCorner = run {
                        val size = buttons.size
                        remember(size, i) {
                            if (size == 1) null else { morph: Float, cornerPercent: Int -> connectedShape(i == 0, i == size - 1, cornerPercent, morph, morph) }
                        }
                    },
                    pillCornerPercent = PillCornerPercent,
                    morphedCornerPercent = MorphedCornerPercent,
                    minHeight = 0.dp,
                    groupWeight = b.weight,
                    modifier = Modifier.fillMaxHeight()
                        // Never narrower than the row is tall: a collapsed button is a circle.
                        .widthIn(min = rowHeight)
                        .then(b.modifier),
                    content = b.content,
                )
            }
        }
    }
}

/** The silhouette of a connected button: round at the ends of its line, a seam corner wherever it meets a neighbour. */
internal fun connectedShape(first: Boolean, last: Boolean, outerPercent: Int, startSeamMorph: Float, endSeamMorph: Float): RoundedCornerShape {
    val outer = CornerSize(percent = outerPercent)
    val start = if (first) outer else seamCorner(startSeamMorph)
    val end = if (last) outer else seamCorner(endSeamMorph)
    return RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)
}
