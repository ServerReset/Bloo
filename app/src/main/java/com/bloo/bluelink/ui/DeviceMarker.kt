package com.bloo.bluelink.ui

import com.bloo.uicommon.EdgeWindow
import com.bloo.uicommon.rememberEdgeWindow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.GeoLocation

/**
 * The phone's position as a dot, morphing into an edge pin past the map's window like a car icon (see [EdgeWindow]).
 * Drawn outside the scaled layer, so it keeps one size at any zoom.
 */
@Composable
internal fun BoxScope.DeviceMarker(
    dev: GeoLocation,
    zoom: Int,
    xTileF: Double,
    yTileF: Double,
    tilePx: Float,
    state: CarMapState,
    panWeight: () -> Float,
    color: Color,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // The map's size, read in the layout and draw phases only, so a resize never recomposes the dot.
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val edge = rememberEdgeWindow()
    val place = tilePlace(dev.latitude, dev.longitude, zoom, xTileF, yTileF, tilePx)
    Box(Modifier.matchParentSize().onSizeChanged { viewport = it })
    Box(
        Modifier.align(Alignment.Center)
            // One graphicsLayer instead of offset + graphicsLayer: the screen offset and the edge pin
            // were computed twice per frame, and translation is draw-phase (no layout pass).
            // Centre-aligned already: the translation is the centre's place from the map's centre.
            .graphicsLayer {
                val at = mapScreenOffset(place.x, place.y, state.panX, state.panY, panWeight(), state.scale)
                val pin = edge.pin(at.x, at.y, viewport)
                translationX = pin.x
                translationY = pin.y
                scaleX = pin.scale
                scaleY = pin.scale
            }
            .size(com.bloo.uicommon.BlooSize.DeviceMarkerSize)
            .semantics { contentDescription = strings.yourLocation },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(com.bloo.uicommon.BlooSize.DeviceMarkerSize).background(color.copy(alpha = com.bloo.uicommon.BlooAlpha.MarkerHalo), CircleShape))
        Box(
            Modifier.size(com.bloo.uicommon.BlooSize.MapMarkerDot).background(Color.White, CircleShape).padding(com.bloo.uicommon.BlooSize.MicroGap3).background(color, CircleShape),
        )
    }
}

