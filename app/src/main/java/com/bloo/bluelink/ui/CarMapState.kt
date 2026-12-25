package com.bloo.bluelink.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import com.bloo.bluelink.data.GeoLocation
import com.bloo.bluelink.data.MapTiles
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Live view state for one [CarMap]: zoom level, pixel pan from the car-centred origin, and pinch scale. */
internal class CarMapState {
    private companion object {
        /** Slower than this, a released drag just stops (px/s). */
        const val MinFlingVelocity = 120f
        const val DoubleTapZoomMs = 260
    }

    var zoom by mutableIntStateOf(CarMapDefaultZoom)
        private set
    var panX by mutableFloatStateOf(0f)
        private set
    var panY by mutableFloatStateOf(0f)
        private set

    // Pinch scale, 1x at [zoom]'s tile resolution, applied as a graphicsLayer scale; only crossing an octave swaps tiles.
    var scale by mutableFloatStateOf(1f)
        private set

    /**
     * True once the user has panned or pinched; [fitBothLocations] only runs before that, never yanking the view from a
     * hand. [recenter] clears it.
     */
    private var userAdjusted = false

    /**
     * Puts the map at exactly this pan (in [pan]'s pixels). The full-screen map uses it to open with the car where it was
     * in the pebble, and to hand the pan back when it closes.
     */
    fun panTo(x: Float, y: Float) {
        userAdjusted = true
        panX = x
        panY = y
    }

    /** A continuous drag in screen pixels: the map slides with the finger. */
    fun pan(dx: Float, dy: Float) {
        // A pinch frame reports a pure (0,0) pan; skip the writes rather than invalidating every layout reading them.
        if (dx == 0f && dy == 0f) return
        userAdjusted = true
        panX += dx
        panY += dy
    }

    /**
     * One pinch frame: [ratio] times the size about the point between the fingers ([aboutX]/[aboutY] px from the map's
     * middle), so the place under them stays put. A point w tile px from the anchor draws at (w + pan) * scale, so holding
     * it at c means pan' = pan + c/scale' - c/scale. Crossing an octave moves tile level, doubling or halving the pan.
     */
    fun pinch(ratio: Float, aboutX: Float = 0f, aboutY: Float = 0f) {
        // A drag reports ratio 1f: nothing to fold in.
        if (ratio == 1f || ratio <= 0f || ratio.isNaN()) return
        userAdjusted = true
        val before = scale
        // At the outermost levels the scale stops at its end of the octave: the tile grid is sized for scales 0.5..2.
        val after = (scale * ratio).let {
            when {
                zoom >= CarMapMaxZoom -> it.coerceAtMost(2f)
                zoom <= CarMapMinZoom -> it.coerceAtLeast(0.5f)
                else -> it
            }
        }
        panX += aboutX / after - aboutX / before
        panY += aboutY / after - aboutY / before
        scale = after
        while (scale >= 2f && zoom < CarMapMaxZoom) {
            zoom++; panX *= 2f; panY *= 2f; scale /= 2f
        }
        while (scale <= 0.5f && zoom > CarMapMinZoom) {
            zoom--; panX /= 2f; panY /= 2f; scale *= 2f
        }
        scale = scale.coerceIn(0.5f, 2f)
    }

    /** The coast after a flick, or a double tap's zoom: stopped by the next touch. */
    private var motion: Job? = null

    fun stopMotion() {
        motion?.cancel()
        motion = null
    }

    /** Coasts on from a flick released at [velocity] px/s, slowing as a thrown page does. */
    fun fling(scope: CoroutineScope, velocity: Velocity) {
        stopMotion()
        if (abs(velocity.x) < MinFlingVelocity && abs(velocity.y) < MinFlingVelocity) return
        motion = scope.launch {
            var last = Offset.Zero
            Animatable(Offset.Zero, Offset.VectorConverter).animateDecay(Offset(velocity.x, velocity.y), exponentialDecay(frictionMultiplier = 1.6f)) {
                val d = value - last
                last = value
                pan(d.x / scale, d.y / scale)
            }
        }
    }

    /** Doubles the size about a screen point (a double tap), animated, px from the middle of the map. */
    fun zoomInAt(scope: CoroutineScope, aboutX: Float, aboutY: Float) {
        stopMotion()
        motion = scope.launch {
            var applied = 1f
            Animatable(1f).animateTo(2f, tween(DoubleTapZoomMs)) {
                pinch(value / applied, aboutX, aboutY)
                applied = value
            }
        }
    }

    /** Takes another map's zoom and pinch scale, so this view shows the same zoom. Its pan stays its own. */
    fun takeZoomOf(z: Int, sc: Float) {
        zoom = z
        scale = sc
    }

    /** Back to the car, dead centre, default zoom ("Recentre"). Clears [userAdjusted], re-allowing [fitBothLocations]. */
    fun recenter() {
        userAdjusted = false
        zoom = CarMapDefaultZoom
        panX = 0f
        panY = 0f
        scale = 1f
    }

    /** Pans (at the current zoom) so the device sits in the middle: the full-screen map's "Me" button. */
    fun showDevice(carLat: Double, carLon: Double, deviceLat: Double, deviceLon: Double) {
        userAdjusted = true
        scale = 1f
        val (x, y) = panBetween(GeoLocation(carLat, carLon), GeoLocation(deviceLat, deviceLon), zoom)
        panX = x
        panY = y
    }

    /**
     * Zooms out (never in past [CarMapDefaultZoom]) so the centred car and the device both fit with a margin. Runs once,
     * while the map is still at rest (see [userAdjusted]).
     */
    fun fitBothLocations(
        carLat: Double, carLon: Double,
        deviceLat: Double, deviceLon: Double,
        viewWidthPx: Float, viewHeightPx: Float,
    ) {
        if (userAdjusted || viewWidthPx <= 0f || viewHeightPx <= 0f) return
        // The car is centred, so the device need only fit in half the viewport (hence *2); 0.8x leaves a margin.
        fun fits(z: Int): Boolean {
            val dxPx = kotlin.math.abs(MapTiles.tileDx(carLon, deviceLon, z)) * MapTiles.TILE_PX
            val dyPx = kotlin.math.abs(MapTiles.tileY(deviceLat, z) - MapTiles.tileY(carLat, z)) * MapTiles.TILE_PX
            return dxPx * 2f <= viewWidthPx * 0.8f && dyPx * 2f <= viewHeightPx * 0.8f
        }
        val z = (CarMapDefaultZoom downTo FitMinZoom).firstOrNull(::fits)
        // A phone further off than that (another city, another country): the map stays on the car rather than zooming out to a
        // continent in which neither can be made out. The edge marker already points the way to the phone.
        if (z == null) return
        if (z != zoom) com.bloo.bluelink.data.AppLog.log("Map: zoomed to $z to show the phone too")
        zoom = z
        panX = 0f
        panY = 0f
        scale = 1f
    }
}

/** The widest a fit to show the phone goes: about 60 miles either side of the car on a phone screen. */
private const val FitMinZoom = 9

@Composable
internal fun rememberCarMapState(): CarMapState = remember { CarMapState() }

/** One car on the map: where it is, and its photo for its icon (its name for a11y). */
internal data class CarPin(val vin: String, val location: GeoLocation, val name: String, val photo: String?)

/** What the shared map is drawn from at the place it is hosted: where the car is, where the phone is, whether it takes touches, and the area to keep tiles for. */
internal data class MapInputs(
    val location: GeoLocation,
    val deviceLocation: GeoLocation?,
    val interactive: Boolean,
    val tileArea: IntSize = IntSize.Zero,
    /** Whether to fetch [tileArea]'s tiles ahead: the open map does, and of the cards only the current car's. */
    val warmTileArea: Boolean = true,
    /** How much of the map's pan shows right now, 0 to 1: the full-screen map ramps it with its opening, so the car glides between the pebble's centre and where it was panned to. */
    val panWeight: () -> Float = { 1f },
)
