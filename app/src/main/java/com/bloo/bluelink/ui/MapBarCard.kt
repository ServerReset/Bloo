package com.bloo.bluelink.ui

import com.bloo.uicommon.DsLabel

import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.GlassSurface

import com.bloo.uicommon.RollingNumber


import com.bloo.uicommon.mutedContentColor

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.layout.layout
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.core.Spring
import com.bloo.uicommon.lowPowerCalm
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bloo.uicommon.PrimaryTextStyle
import dev.chrisbanes.haze.HazeState
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapPage
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role

private val DetailsPanelCorner = com.bloo.uicommon.BlooSize.DetailsPanelCorner

/**
 * The bar's corner, between the pill it is as a handle or a line (radius half its height) and the rounded panel its details open into
 * ([DetailsPanelCorner]). [detailsT] is 0 for the pill and 1 for the panel; the value is animated by the caller.
 *
 * It is a [RoundedCornerShape] rather than a plain [Shape]: the glass only refracts a rounded corner, and any other shape falls back to
 * the flat frosted blur whatever the glass setting says.
 */
private class BlendCornerSize(private val detailsT: State<Float>) : CornerSize {
    override fun toPx(shapeSize: Size, density: Density): Float {
        val pill = shapeSize.height / 2f
        val panel = with(density) { DetailsPanelCorner.toPx() }
        return (pill + (panel - pill) * detailsT.value).coerceIn(0f, shapeSize.minDimension / 2f)
    }
}

/**
 * One car's bar: its glass, the header (photo and name, drag handle, charge and range) and the details below. [onDetailsOpenChange] is
 * null for a neighbour in the strip, which shows its line and does not open.
 */
@Composable
internal fun MapBarCard(
    item: BarItem,
    mode: MapBarMode,
    lineProgress: () -> Float,
    mapHazeState: HazeState,
    onDetailsOpenChange: ((Boolean) -> Unit)?,
) {
    val selected = mode != MapBarMode.Handle
    val detailsOpen = mode == MapBarMode.Details
    // The same spring as the grow from the handle (see ExpandableMap), so the details, the corners and the grow land together.
    val spring = lowPowerCalm<Float>(Spring.StiffnessMediumLow)
    // Read as a State, never as a value in composition: the bar's shape and its reveal read it at draw and layout time only.
    val detailsTState = animateFloatAsState(targetValue = if (detailsOpen) 1f else 0f, animationSpec = spring, label = "mapBarDetails")
    // A real RoundedCornerShape, so the liquid glass applies (any other shape falls back to frosted blur). Its corner reads the animated
    // value only when the outline is drawn, so the details spring does not recompose the bar on every frame.
    val barShape = remember(detailsTState) { RoundedCornerShape(BlendCornerSize(detailsTState)) }
    val density = LocalDensity.current
    val handleHeightPx = with(density) { com.bloo.uicommon.BlooSize.MapHandleHeight.toPx() }
    val lineHeightPx = with(density) { com.bloo.uicommon.BlooSize.MapDragLineHeight.toPx() }
    val gutterPx = with(density) { GapPage.toPx() }
    val slidePx = with(density) { com.bloo.uicommon.BlooSize.MapSlideDistance.toPx() }
    GlassSurface(
        // The corners ease between the pill and the rounded details panel on the same spring.
        shape = barShape,
        // The bar is liquid glass: the refraction and specular sheen of the app's floating glass, drawn over the map behind it.
        liquid = true,
        modifier = Modifier.fillMaxWidth(),
        hazeState = mapHazeState,
        // No contentColor override: the map follows the app theme (dark filter only in dark mode), so a forced white glyph vanishes on a
        // light map. GlassSurface's onSurface default tracks the theme and custom palettes.
    ) {
        Column {
            // The header: the car at the start, the drag handle in the middle, its charge and range at the end. Its height and gutters
            // grow with the line, in layout, so the header never jumps between the handle and the line.
            Row(
                Modifier
                    .then(
                        if (selected && onDetailsOpenChange != null) {
                            Modifier.clickable(role = Role.Button, onClickLabel = if (detailsOpen) com.bloo.bluelink.ui.strings.LocalBlooStrings.current.mapHideCarDetails else com.bloo.bluelink.ui.strings.LocalBlooStrings.current.mapShowCarDetails) {
                                onDetailsOpenChange(!detailsOpen)
                            }
                        } else {
                            Modifier
                        },
                    )
                    .layout { measurable, constraints ->
                        val p = lineProgress().coerceIn(0f, 1f)
                        val minHeight = (handleHeightPx + (lineHeightPx - handleHeightPx) * p).roundToInt()
                        val gutter = (gutterPx * p).roundToInt()
                        val inner = measurable.measure(
                            constraints.copy(
                                minWidth = (constraints.minWidth - 2 * gutter).coerceAtLeast(0),
                                maxWidth = (constraints.maxWidth - 2 * gutter).coerceAtLeast(0),
                                minHeight = max(constraints.minHeight, minHeight),
                            ),
                        )
                        val width = inner.width + 2 * gutter
                        layout(width.coerceAtMost(constraints.maxWidth), inner.height) { inner.place(gutter, 0) }
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The car's side: it fades and slides in from the start as the bar grows, and is silent while nothing is selected.
                Box(Modifier.weight(1f).barSideReveal(lineProgress, slidePx, fromStart = true, selected = selected)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(GapGroup),
                    ) {
                        if (item.photo != null) {
                            AsyncImage(
                                model = rememberPhotoModel(item.photo),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(width = com.bloo.uicommon.BlooSize.MapThumbWidth, height = com.bloo.uicommon.BlooSize.MapThumbHeight).clip(RoundedCornerShape(com.bloo.uicommon.BlooShape.Thumbnail)),
                            )
                        } else {
                            com.bloo.uicommon.BlooIcon(AppIcons.DirectionsCar, size = com.bloo.uicommon.IconSize.Feature)
                        }
                        RollingNumber(
                            item.name,
                            style = PrimaryTextStyle(),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
                // The drag handle, centred: a short bar on the bar's own glass, with no glass of its own inside. Purely visual.
                Box(Modifier.size(width = com.bloo.uicommon.BlooSize.MapBadgeWidth, height = com.bloo.uicommon.BlooSize.MapBadgeHeight), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(width = com.bloo.uicommon.BlooSize.MapHandleBarWidth, height = com.bloo.uicommon.BlooSize.MapHandleBarHeight)
                            .background(LocalContentColor.current.copy(alpha = com.bloo.uicommon.BlooAlpha.Handle), RoundedCornerShape(com.bloo.uicommon.BlooShape.Handle)),
                    )
                }
                // The charge and the range at the end: they fade and slide in from the end, as the car's side does from the start.
                Box(Modifier.weight(1f).barSideReveal(lineProgress, slidePx, fromStart = false, selected = selected)) {
                    // The charge and the range on one line at the end, so the car's figures read as a pair.
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (item.charge != null) {
                            RollingNumber(item.charge, style = PrimaryTextStyle(), fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        if (item.charge != null && item.range != null) Spacer(Modifier.width(GapGroup))
                        if (item.range != null) {
                            RollingNumber(
                                item.range,
                                style = PrimaryTextStyle(),
                                fontWeight = FontWeight.Medium,
                                color = mutedContentColor(),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            // The details reveal from the header down, in layout: the panel is measured in full and shown as far as the spring has opened it,
            // so the bar's height follows the same motion as its corners, with no size animation of its own.
            Box(
                Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val full = measurable.measure(constraints.copy(minHeight = 0))
                        val shown = (full.height * detailsTState.value).roundToInt()
                        layout(full.width, shown) { full.place(0, 0) }
                    },
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = GapPage).padding(bottom = GapGroup),
                    verticalArrangement = Arrangement.spacedBy(GapRow),
                ) {
                    item.details.forEach { (label, value) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DsCaption(label, modifier = Modifier.weight(1f))
                            com.bloo.uicommon.DsLabel(value, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/**
 * One side of the open map bar's car line: clipped to its slot, it fades in and slides in from its own edge (the start, or the end) as the
 * bar grows ([progress] 0 to 1), and is hidden from accessibility while no car is selected.
 */
private fun Modifier.barSideReveal(progress: () -> Float, slidePx: Float, fromStart: Boolean, selected: Boolean): Modifier =
    clipToBounds()
        .graphicsLayer {
            val p = progress()
            alpha = p
            translationX = (if (fromStart) -1f else 1f) * (1f - p) * slidePx
        }
        .then(if (selected) Modifier else Modifier.clearAndSetSemantics {})
