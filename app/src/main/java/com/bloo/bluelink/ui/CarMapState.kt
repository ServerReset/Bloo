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

/**
 * Live view state for one [CarMap]: zoom level, pixel pan offset from the car-centred origin, and
 * pinch scale.
 */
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

    // Pinch scale, 1x at [zoom]'s tile resolution. CarMap applies it as a graphicsLayer scale every
    // frame for continuous zoom; only crossing a whole octave (2x/0.5x) swaps tiles (see pinch()).
    var scale by mutableFloatStateOf(1f)
        private set

    /**
     * True once the user has actually panned or pinched this map -- an automatic "fit both the car
     * and the device in view" (see [fitBothLocations]) should only ever run BEFORE that, never
     * yanking the view out from under a hand that's already deliberately looked somewhere else.
     * [recenter] clears this, since that's an explicit "start over".
     */
    private var userAdjusted = false

    /**
     * Puts the map at exactly this pan (in the same pixels as [pan]): the car that far from the middle of the box. The full-screen map
     * uses it to open with the car where it was in the pebble, and to hand the pan back to nothing when it closes.
     */
    fun panTo(x: Float, y: Float) {
        userAdjusted = true
        panX = x
        panY = y
    }

    /**
     * A continuous drag in screen pixels: the map slides with the finger, so the offset accumulates
     * in the drag direction.
     */
    fun pan(dx: Float, dy: Float) {
        // A pinch frame reports a pure pan with (0,0); skip the writes entirely rather than
        // invalidating panX/panY (and every layout lambda reading them) for no movement.
        if (dx == 0f && dy == 0f) return
        userAdjusted = true
        panX += dx
        panY += dy
    }

    /**
     * One frame of a pinch: [ratio] times the size, about the point between the fingers, [aboutX]/[aboutY] screen px from the middle of the
     * map, so the place under the fingers stays under them (it used to zoom about the middle, sliding the place away). A point w tile px
     * from the anchor is drawn at (w + pan) * scale, so holding it still at c means pan' = pan + c/scale' - c/scale. Crossing a whole
     * octave moves to the next tile level, doubling or halving the pan with it, which draws exactly the same.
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

    /**
     * Back to the car, dead centre, default zoom -- the full-screen map's "Recentre" feature.
     * Clears [userAdjusted]: an explicit "start over" that also re-allows a fresh
     * [fitBothLocations] to run, the same as a map that had never been touched at all.
     */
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
        panX = (-MapTiles.tileDx(carLon, deviceLon, zoom) * MapTiles.TILE_PX).toFloat()
        panY = (-(MapTiles.tileY(deviceLat, zoom) - MapTiles.tileY(carLat, zoom)) * MapTiles.TILE_PX).toFloat()
    }

    /**
     * Zooms out (never in past [CarMapDefaultZoom]) so both the car (dead-centre) and the device
     * fit with a margin. Runs once, when both fixes are available and the map is still at rest (see
     * [userAdjusted]).
     */
    fun fitBothLocations(
        carLat: Double, carLon: Double,
        deviceLat: Double, deviceLon: Double,
        viewWidthPx: Float, viewHeightPx: Float,
    ) {
        if (userAdjusted || viewWidthPx <= 0f || viewHeightPx <= 0f) return
        var z = CarMapDefaultZoom
        while (z > CarMapMinZoom) {
            val dxPx = kotlin.math.abs(MapTiles.tileDx(carLon, deviceLon, z)) * MapTiles.TILE_PX
            val dyPx = kotlin.math.abs(MapTiles.tileY(deviceLat, z) - MapTiles.tileY(carLat, z)) * MapTiles.TILE_PX
            // The car sits dead-centre, so the device only has to fit within HALF the viewport on
            // whichever side it's offset toward -- hence *2, not the raw distance. 0.8x leaves some
            // breathing room rather than placing the device right at the very edge.
            if (dxPx * 2f <= viewWidthPx * 0.8f && dyPx * 2f <= viewHeightPx * 0.8f) break
            z--
        }
        zoom = z
        panX = 0f
        panY = 0f
        scale = 1f
    }
}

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
    /** How much of the map's pan shows right now, 0 to 1: the full-screen map ramps it with its opening, so the car glides between the pebble's centre and where it was panned to. */
    val panWeight: () -> Float = { 1f },
)
