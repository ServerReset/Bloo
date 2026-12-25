package com.bloo.bluelink.ui

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole




import com.bloo.uicommon.rememberEdgeWindow

import com.bloo.uicommon.PillMaxPhotos

import com.bloo.uicommon.CarMarker
import com.bloo.uicommon.spreadApart
import com.bloo.uicommon.pillLeaders

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.bloo.bluelink.data.StartupLabels
import com.bloo.bluelink.data.StartupTrace
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.GeoLocation
import com.bloo.bluelink.data.MapTiles
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import com.bloo.bluelink.perf.TrackRecompositions
import com.bloo.uicommon.LocalPowerPolicy
import com.bloo.uicommon.GapRow
import androidx.compose.ui.semantics.Role

/** How many frames the first map in a process waits before it composes, so it lands after the cards and photos the garage draws first. */
private const val MapStartFrames = 6

/** Open once any map has started: later maps (a second car's, the expanded one) compose at once. */
private object MapStartGate {
    @Volatile var open = false
}

/**
 * The car map ([CarMapBody]), started a few frames after the first screen so its first composition and tile burst
 * do not collide with the hero photos on a cold start. The box is there at once, so nothing moves when it arrives.
 */
@Composable
internal fun CarMap(
    /** The map's anchor: it is centred on this place, and every other car is drawn from it. */
    location: GeoLocation,
    modifier: Modifier = Modifier,
    state: CarMapState = rememberCarMapState(),
    deviceLocation: GeoLocation? = null,
    interactive: Boolean = true,
    tileArea: IntSize = IntSize.Zero,
    warmTileArea: Boolean = true,
    panWeight: () -> Float = { 1f },
    /** Every car on the map, each drawn as its own icon at its place. */
    cars: List<CarPin> = emptyList(),
    /** The car the map is anchored on, whose icon is tinted as the map's own. */
    anchorVin: String? = null,
    /** The car the top bar is showing: its icon is outlined, so the one the bar describes is easy to find. */
    selectedVin: String? = null,
    /** An icon was tapped: called with that car's VIN. */
    onCarTap: (String) -> Unit = {},
) {
    // An opened map (one that takes touch) starts at once: it was asked for, and waiting left the open sheet empty for its first frames.
    var started by remember { mutableStateOf(MapStartGate.open || interactive) }
    if (!started) {
        LaunchedEffect(Unit) {
            repeat(MapStartFrames) { withFrameNanos { } }
            MapStartGate.open = true
            started = true
        }
        Box(modifier)
        return
    }

    TrackRecompositions("CarMap")
    val weight by rememberUpdatedState(panWeight)
    // Cold-start diagnostic; see HeroVisual's matching mark.
    StartupTrace.once("carmap-composing", StartupLabels.CAR_MAP_COMPOSING_FIRST)

    // The car's pin uses the dynamic/custom-palette primary so it matches the car's screen.
    val pinColor = MaterialTheme.colorScheme.primary
    // The device marker uses the secondary role to stay distinct from the car pin.
    val deviceLocationColor = MaterialTheme.colorScheme.secondary
    // Dark from the app's own ThemeMode override (as pebbleCardEdge/glassTint), so the map filter matches the app.
    val isDarkMode = appIsDarkTheme()

    // Tiles carry the map theme; background stays minimal.
    val mapBackground = if (isDarkMode) {
        MaterialTheme.colorScheme.surface.copy(alpha = com.bloo.uicommon.BlooAlpha.MapBacking)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    // Client-side dark filter over OSM tiles: invert + hue-rotate(180deg) (inversion alone flips hues to complements).
    val darkMapFilter = remember(isDarkMode) {
        if (!isDarkMode) return@remember null
        val invert = android.graphics.ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        // The W3C hue-rotate(180deg) matrix, postConcat'd after invert to match CSS `invert(1) hue-rotate(180deg)` order.
        val hueRotate180 = android.graphics.ColorMatrix(
            floatArrayOf(
                -0.574f, 1.430f, 0.144f, 0f, 0f,
                0.426f, 0.430f, 0.144f, 0f, 0f,
                0.426f, 1.430f, -0.856f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        invert.postConcat(hueRotate180)
        ColorFilter.colorMatrix(ColorMatrix(invert.array))
    }

    // onSizeChanged, not BoxWithConstraints (a SubcomposeLayout, costly while `location` updates). Zero draws no tiles.
    val boxSize = remember { mutableStateOf(IntSize.Zero) }
    val motionScope = rememberCoroutineScope()
    Box(
        modifier
            .background(mapBackground)
            .clipToBounds()
            .onSizeChanged { boxSize.value = it }
            .then(if (interactive) Modifier.mapGestures(state, motionScope) else Modifier),
    ) {
        val tilePx = MapTiles.TILE_PX.toFloat()
        val zoom = state.zoom
        val xTileF = MapTiles.tileX(location.longitude, zoom)
        val yTileF = MapTiles.tileY(location.latitude, zoom)
        val wPx = maxOf(boxSize.value.width, tileArea.width).toFloat()
        val hPx = maxOf(boxSize.value.height, tileArea.height).toFloat()

        // Zooms out (never in) to bring the device into view the first time both fixes are known
        // and the map is at rest; see CarMapState.fitBothLocations.
        LaunchedEffect(location.latitude, location.longitude, deviceLocation?.latitude, deviceLocation?.longitude, wPx, hPx) {
            val dev = deviceLocation
            if (dev != null) {
                state.fitBothLocations(location.latitude, location.longitude, dev.latitude, dev.longitude, wPx, hPx)
            }
        }

        // Tiles in one canvas (see MapTileCanvas), read in the draw phase so pans, pinches and tile arrivals never recompose.
        val loc by rememberUpdatedState(location)
        MapTileCanvas(
            view = {
                val z = state.zoom
                val w = weight().coerceIn(0f, 1f)
                MapCamera(z, MapTiles.tileX(loc.longitude, z), MapTiles.tileY(loc.latitude, z), state.panX * w, state.panY * w, state.scale)
            },
            colorFilter = darkMapFilter,
            prefetch = interactive && LocalPowerPolicy.current.prefetchMapTiles,
            modifier = Modifier.fillMaxSize(),
            // A card's map opens out to full screen: have that screen's tiles ready (unless saving power).
            growTo = tileArea.takeIf { warmTileArea && it != IntSize.Zero && LocalPowerPolicy.current.prefetchMapTiles },
        )
        // The phone's position: a marker in view, or clamped to the edge pointing toward it. Outside the scaled layer so it
        // stays a constant size when pinching.
        val dev = deviceLocation
        if (dev != null) {
            DeviceMarker(
                dev = dev,
                zoom = zoom,
                xTileF = xTileF,
                yTileF = yTileF,
                tilePx = tilePx,
                state = state,
                panWeight = { weight().coerceIn(0f, 1f) },
                color = deviceLocationColor,
            )
        }
        CarIconLayer(
            state = state,
            cars = cars,
            anchorVin = anchorVin,
            selectedVin = selectedVin,
            zoom = zoom,
            xTileF = xTileF,
            yTileF = yTileF,
            tilePx = tilePx,
            panWeight = { weight().coerceIn(0f, 1f) },
            tint = pinColor,
            onCarTap = onCarTap,
        )
        // Expand/Open-in-Maps render as a MapFeatureRow in the caller, not over the map.
    }
}

/** A car's icon on the map: the size of its photo tile. */

/** How much smaller a car's picture gets once it is pinned at the edge (a fraction of its size). */
private const val PinShrink = 0.1f

/** How transparent a pinned car's picture gets (a fraction). */
private const val PinFade = 0.2f

/**
 * Every car as its own icon at its place. A car past the edge morphs into an edge pin; pins that land together share
 * one pill of photos (up to [PillMaxPhotos], then a count). Tapping selects that car (or the pill's first).
 */
@Composable
internal fun BoxScope.CarIconLayer(
    state: CarMapState,
    cars: List<CarPin>,
    anchorVin: String?,
    selectedVin: String?,
    zoom: Int,
    xTileF: Double,
    yTileF: Double,
    tilePx: Float,
    panWeight: () -> Float,
    tint: Color,
    onCarTap: (String) -> Unit,
) {
    // The map's own size, read in the layout and draw phases only, so a resize or a move never recomposes the markers.
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val edge = rememberEdgeWindow()
    val radiusPx = with(LocalDensity.current) { com.bloo.uicommon.BlooSize.MapPillGroupRadius.toPx() }
    val edgeMarginPx = with(LocalDensity.current) { com.bloo.uicommon.BlooSize.MapEdgeMargin.toPx() }
    // Every car's marker this frame, read in layout and draw so a pan moves the set together. Overlapping cars sit side by
    // side, one icon's width and a small gap apart.
    //
    // One derived value, not a function: the offset and graphicsLayer lambdas below used to call markers() again for
    // EVERY car, so a frame with k cars ran spreadApart() (itself O(k^2)) k+2 times. derivedStateOf caches the list and
    // invalidates it only when a state it read actually changed.
    val spacingPx = with(LocalDensity.current) { com.bloo.uicommon.BlooSize.CarIconWidth.toPx() + com.bloo.uicommon.BlooSize.MicroGap8.toPx() }
    val rowHeightPx = with(LocalDensity.current) { com.bloo.uicommon.BlooSize.CarIconHeight.toPx() }
    val markerState = remember(cars, spacingPx, rowHeightPx, edge, zoom, xTileF, yTileF, tilePx, state) {
        derivedStateOf {
            spreadApart(
                cars.map { car ->
                    val place = tilePlace(car.location.latitude, car.location.longitude, zoom, xTileF, yTileF, tilePx)
                    val at = mapScreenOffset(place.x, place.y, state.panX, state.panY, panWeight(), state.scale)
                    val pin = edge.pin(at.x, at.y, viewport)
                    CarMarker(car.vin, pin.x, pin.y, pin.scale, abs(pin.x - at.x) > 0.5f || abs(pin.y - at.y) > 0.5f)
                },
                spacingPx,
                rowHeightPx,
            )
        }
    }
    // Which car leads each pill: a derived value that invalidates only when the grouping changes, not every pan frame.
    val leaders by remember(markerState, radiusPx) {
        derivedStateOf { pillLeaders(markerState.value, radiusPx) }
    }
    // How many cars each leader leads, counted once per grouping instead of leaders.count { ... } per car per frame.
    val leaderCounts by remember(leaders) {
        derivedStateOf {
            val counts = IntArray(leaders.size)
            for (leader in leaders) if (leader in counts.indices) counts[leader]++
            counts
        }
    }
    Box(Modifier.matchParentSize().onSizeChanged { viewport = it })
    for ((index, car) in cars.withIndex()) {
        key(car.vin) {
            // 0 on screen, 1 at the edge. A spring, so the car bounces crossing the edge and shrinks and fades a little when pinned.
            val pinT = remember(car.vin) { Animatable(0f) }
            val offEdge by remember(car.vin, index) { derivedStateOf { markerState.value[index].offEdge } }
            LaunchedEffect(offEdge) {
                pinT.animateTo(if (offEdge) 1f else 0f, spring(dampingRatio = com.bloo.uicommon.WobbleDamping, stiffness = Spring.StiffnessMediumLow))
            }
            val isFollower = { leaders[index] != index }
            val isPillLeader = { leaders[index] == index && leaderCounts[index] > 1 }
            val tileModifier = Modifier.align(Alignment.Center)
                .offset {
                    // The icon's visible half-size, at its scale, keeps it whole inside the map, whatever the window says.
                    val m = markerState.value[index]
                    val hw = com.bloo.uicommon.BlooSize.CarIconWidth.toPx() / 2f * m.scale
                    val hh = com.bloo.uicommon.BlooSize.CarIconHeight.toPx() / 2f * m.scale
                    val limX = kotlin.math.max(0f, viewport.width / 2f - hw - edgeMarginPx)
                    val limY = kotlin.math.max(0f, viewport.height / 2f - hh - edgeMarginPx)
                    val cx = m.x.coerceIn(-limX, limX)
                    val cy = m.y.coerceIn(-limY, limY)
                    // The tile is centre-aligned already, so its centre is the map's centre plus this offset: no half-size subtraction.
                    IntOffset(cx.roundToInt(), cy.roundToInt())
                }
                .graphicsLayer {
                    // A follower in a pill is hidden: its photo is in the leader's pill instead.
                    val hidden = isFollower()
                    val t = pinT.value
                    val s = if (hidden) 0f else (1f - PinShrink * t).coerceAtLeast(0f)
                    scaleX = s
                    scaleY = s
                    alpha = if (hidden) 0f else (1f - PinFade * t).coerceIn(0f, 1f)
                }
            if (isPillLeader()) {
                CarPillCluster(
                    photos = (cars.indices).filter { leaders[it] == index }.map { cars[it].photo },
                    tint = tint,
                    onClick = { onCarTap(car.vin) },
                    anchor = { markerState.value[index].let { Offset(it.x, it.y) } },
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                CarPhotoTile(
                    photo = car.photo,
                    tint = if (car.vin == anchorVin) tint else tint.copy(alpha = com.bloo.uicommon.BlooAlpha.NotFocused),
                    contentDescription = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.tapToSelectCarTpl.replace("%1\$s", car.name),
                    onClick = { onCarTap(car.vin) },
                    size = DpSize(com.bloo.uicommon.BlooSize.CarIconWidth, com.bloo.uicommon.BlooSize.CarIconHeight),
                    selected = car.vin == selectedVin,
                    glyphSize = com.bloo.uicommon.IconSize.Row,
                    modifier = tileModifier,
                )
            }
        }
    }
}

/**
 * Overlapping photos of the cars sharing one edge spot, centred on its anchor so it reads as one marker; up to
 * [PillMaxPhotos], then a count.
 */
@Composable
private fun CarPillCluster(
    photos: List<String?>,
    tint: Color,
    onClick: () -> Unit,
    /** Where the pill's centre sits on the map, in pixels from the map's centre, read in layout. */
    anchor: () -> Offset,
    modifier: Modifier = Modifier,
) {
    val shown = photos.take(PillMaxPhotos)
    val extra = photos.size - shown.size
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.layout { measurable, constraints ->
            val p = measurable.measure(Constraints())
            val at = anchor()
            // The anchor is from the map's centre, and this box is the whole map: place the pill's centre at centre plus anchor.
            layout(constraints.maxWidth, constraints.maxHeight) {
                p.place(
                    (constraints.maxWidth / 2f + at.x - p.width / 2f).roundToInt(),
                    (constraints.maxHeight / 2f + at.y - p.height / 2f).roundToInt(),
                )
            }
        },
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(percent = com.bloo.uicommon.PillCornerPercent.toInt()))
                .background(scheme.surfaceContainerHigh)
                .clickable(role = Role.Button, onClickLabel = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.showTheseCarsLabel, onClick = onClick)
                .padding(horizontal = com.bloo.uicommon.GapHairline, vertical = com.bloo.uicommon.BlooSize.MicroGap3),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp), verticalAlignment = Alignment.CenterVertically) {
                for (photo in shown) {
                    CarPhotoTile(photo = photo, tint = tint, contentDescription = null, onClick = null, size = com.bloo.uicommon.BlooSize.MapPillPhotoSize, glyphSize = com.bloo.uicommon.IconSize.Chip)
                }
                if (extra > 0) {
                    DsText("+$extra", role = DsTextRole.ChipLabel, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = GapRow))
                }
            }
        }
    }
}
