package com.bloo.bluelink.ui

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import com.bloo.uicommon.RevealText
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
 * The car map ([CarMapBody]), started a few frames after the first screen rather than in it. The map's first composition and its burst
 * of tile requests landed in the same frames as the hero photos on a cold start (a 400 ms frame in a measured log); the box is there at
 * once, so nothing moves when the map arrives.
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
    var started by remember { mutableStateOf(MapStartGate.open) }
    if (!started) {
        LaunchedEffect(Unit) {
            repeat(MapStartFrames) { withFrameNanos { } }
            MapStartGate.open = true
            started = true
        }
        Box(modifier)
        return
    }
    CarMapBody(location, modifier, state, deviceLocation, interactive, tileArea, panWeight, cars, anchorVin, selectedVin, onCarTap)
}

/**
 * A small slippy map centred on the car, assembled from key-free OpenStreetMap raw tiles. We
 * compute the tiles needed to fill the box with the car at the centre, draw each at its pixel
 * offset, then drop a pin. This avoids the flaky static-map render services that painted blank.
 */
@Composable
private fun CarMapBody(
    location: GeoLocation,
    modifier: Modifier = Modifier,
    state: CarMapState = rememberCarMapState(),
    /** The DEVICE's own last-known position; null (never fetched, or no permission) omits the dot. */
    deviceLocation: GeoLocation? = null,
    /** False freezes the map: no pan and no zoom. */
    interactive: Boolean = true,
    /** The area, in px, to keep tiles loaded for while the map is resized (zero means the box's own size). */
    tileArea: IntSize = IntSize.Zero,
    /** How much of [state]'s pan shows right now (0 to 1); read in the draw phase, so ramping it recomposes nothing. */
    panWeight: () -> Float = { 1f },
    cars: List<CarPin> = emptyList(),
    anchorVin: String? = null,
    selectedVin: String? = null,
    onCarTap: (String) -> Unit = {},
) {
    TrackRecompositions("CarMapBody")
    val context = LocalContext.current
    val weight by rememberUpdatedState(panWeight)
    // Cold-start diagnostic; see HeroVisual's matching mark.
    StartupTrace.once("carmap-composing", StartupLabels.CAR_MAP_COMPOSING_FIRST)

    // The car's pin uses the dynamic/custom-palette primary so it matches the car's screen.
    val pinColor = MaterialTheme.colorScheme.primary
    // The device marker uses the secondary role to stay distinct from the car pin.
    val deviceLocationColor = MaterialTheme.colorScheme.secondary
    // Same fix as pebbleCardEdge/glassTint (GlassChrome.kt): resolve dark from the app's own
    // ThemeMode override, not a raw isSystemInDarkTheme() read -- otherwise a user who forced
    // Light/Dark against a differently-set system theme got a map whose colour filter didn't match
    // the rest of the app.
    val isDarkMode = appIsDarkTheme()

    // Tiles carry the map theme; background stays minimal.
    val mapBackground = if (isDarkMode) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.3f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    // Client-side dark filter over the same OSM tiles: invert() + hue-rotate(180deg) turns a light
    // raster into a passable dark one (inversion alone flips hues to their RGB complement).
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
        // The W3C hue-rotate(180deg) filter matrix, applied to the ALREADY-inverted colour rather
        // than the original -- postConcat runs `invert` first, then this, exactly matching the CSS
        // `filter: invert(1) hue-rotate(180deg)` order the whole trick is borrowed from.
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

    // Measured with onSizeChanged, not BoxWithConstraints (a SubcomposeLayout defers composition,
    // costly while `location` updates continuously). Zero for the first frame just draws no tiles.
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

        // The tiles, in one canvas (see MapTileCanvas): read in the draw phase, so a pan, a pinch or a tile arriving redraws without
        // recomposing anything. Every value is read live from [state], so the anchor's place is recomputed at the state's own zoom.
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
        )
        // The phone's own position, drawn whenever a fix exists: a marker on the map when it is in
        // view, or one clamped to the box edge pointing toward it when it is farther than the map
        // shows. OUTSIDE the scaled layer, so it stays a constant size (a marker should not grow when
        // you pinch). Its screen offset is its tile delta from the car plus the pan, all times scale.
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
private val CarIconWidth = 72.dp
private val CarIconHeight = 48.dp

/** How much smaller a car's picture gets once it is pinned at the edge (a fraction of its size). */
private const val PinShrink = 0.1f

/** How transparent a pinned car's picture gets (a fraction). */
private const val PinFade = 0.2f

/**
 * Every car on the map as its own icon (its photo, or the car glyph), at the place the car is. A car that goes past the edge of the map
 * morphs into a small pin on that edge, and cars whose pins land together share one pill of their photos (up to [PillMaxPhotos], then a
 * count). Tapping an icon or the pill selects that car, or the pill's first car.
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
    val radiusPx = with(LocalDensity.current) { PillGroupRadiusDp.toPx() }
    val edgeMarginPx = with(LocalDensity.current) { EdgeMarginDp.toPx() }
    // Every car's marker this frame. Read by each car's layout and draw, so a pan or a pinch moves the whole set together.
    // Cars that land on top of each other on screen sit side by side: one icon's width and a small gap apart.
    val spacingPx = with(LocalDensity.current) { CarIconWidth.toPx() + 8.dp.toPx() }
    val rowHeightPx = with(LocalDensity.current) { CarIconHeight.toPx() }
    fun markers(): List<CarMarker> = spreadApart(
        cars.map { car ->
            val place = tilePlace(car.location.latitude, car.location.longitude, zoom, xTileF, yTileF, tilePx)
            val at = mapScreenOffset(place.x, place.y, state.panX, state.panY, panWeight(), state.scale)
            val pin = edge.pin(at.x, at.y, viewport)
            CarMarker(car.vin, pin.x, pin.y, pin.scale, abs(pin.x - at.x) > 0.5f || abs(pin.y - at.y) > 0.5f, pin.alpha)
        },
        spacingPx,
        rowHeightPx,
    )
    // Which car leads each pill. It changes only when cars merge or split, not on every pan or pinch frame: a derived value that only
    // invalidates its readers when the grouping itself changes (a list, so equal groupings compare equal).
    // Keyed on what markers() captures that is not state (the zoom and the map centre's tile), so it is rebuilt when those change.
    val leaders by remember(cars, radiusPx, zoom, xTileF, yTileF, tilePx) {
        derivedStateOf { pillLeaders(markers(), radiusPx).toList() }
    }
    Box(Modifier.matchParentSize().onSizeChanged { viewport = it })
    for ((index, car) in cars.withIndex()) {
        key(car.vin) {
            // How far a car is into its edge pin: 0 on screen, 1 at the edge. A spring, so it overshoots and settles: the car bounces
            // as it crosses the edge in either direction, and its picture gets a little smaller and more transparent when it is pinned.
            val pinT = remember(car.vin) { Animatable(0f) }
            val offEdge by remember(car.vin, index) { derivedStateOf { markers()[index].offEdge } }
            LaunchedEffect(offEdge) {
                pinT.animateTo(if (offEdge) 1f else 0f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow))
            }
            val isFollower = { leaders[index] != index }
            val isPillLeader = { leaders[index] == index && leaders.count { it == index } > 1 }
            val tileModifier = Modifier.align(Alignment.Center)
                .offset {
                    // The icon's visible half-size, at its scale, keeps it whole inside the map, whatever the window says.
                    val m = markers()[index]
                    val hw = CarIconWidth.toPx() / 2f * m.scale
                    val hh = CarIconHeight.toPx() / 2f * m.scale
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
                    anchor = { markers()[index].let { Offset(it.x, it.y) } },
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                CarPhotoTile(
                    photo = car.photo,
                    tint = if (car.vin == anchorVin) tint else tint.copy(alpha = 0.7f),
                    contentDescription = "${car.name}. Tap to select it",
                    onClick = { onCarTap(car.vin) },
                    size = DpSize(CarIconWidth, CarIconHeight),
                    selected = car.vin == selectedVin,
                    glyphSize = 20.dp,
                    modifier = tileModifier,
                )
            }
        }
    }
}

/**
 * A pill of several cars' photos, overlapping, centred on [modifier]'s place: the cars that share one edge spot. Shows up to
 * [PillMaxPhotos] photos and a count for any more. Its centre is its anchor, so it reads as a single marker on the edge.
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
                .clip(RoundedCornerShape(50))
                .background(scheme.surfaceContainerHigh)
                .clickable(role = Role.Button, onClickLabel = "Show these cars", onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 3.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp), verticalAlignment = Alignment.CenterVertically) {
                for (photo in shown) {
                    CarPhotoTile(photo = photo, tint = tint, contentDescription = null, onClick = null, size = PillPhotoSize, glyphSize = 12.dp)
                }
                if (extra > 0) {
                    RevealText("+$extra", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = GapRow))
                }
            }
        }
    }
}
