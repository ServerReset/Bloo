package com.bloo.bluelink.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope

/**
 * The full-screen map's touch handling: a drag pans with the finger and coasts on when flicked, a pinch zooms about the point between the
 * fingers, and a double tap zooms in on the tapped place. Any touch stops a coast or an animated zoom. Nothing is consumed until the
 * gesture is past the touch slop, so a tap still reaches the markers and the chrome above the map.
 */
internal fun Modifier.mapGestures(state: CarMapState, scope: CoroutineScope): Modifier = this
    .pointerInput(state) {
        detectTapGestures(onDoubleTap = { at -> state.zoomInAt(scope, at.x - size.width / 2f, at.y - size.height / 2f) })
    }
    .pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            state.stopMotion()
            val velocity = VelocityTracker()
            velocity.addPosition(down.uptimeMillis, down.position)
            var moving = false
            var pinched = false
            var travelled = Offset.Zero
            var zoomed = 1f
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.any { it.isConsumed }) break
                // One pass instead of filter: this runs for every pointer event.
                var pressedCount = 0
                var firstPressed: PointerInputChange? = null
                for (change in event.changes) {
                    if (!change.pressed) continue
                    pressedCount++
                    if (firstPressed == null) firstPressed = change
                }
                if (pressedCount == 0) break
                val pan = event.calculatePan()
                val zoom = event.calculateZoom()
                if (!moving) {
                    travelled += pan
                    zoomed *= zoom
                    val span = event.calculateCentroid(useCurrent = false)
                    moving = travelled.getDistance() > viewConfiguration.touchSlop ||
                        abs(1f - zoomed) * (if (span == Offset.Unspecified) 0f else span.getDistance()) > viewConfiguration.touchSlop
                }
                if (moving) {
                    val centroid = event.calculateCentroid(useCurrent = true)
                    if (pan != Offset.Zero) state.pan(pan.x / state.scale, pan.y / state.scale)
                    if (zoom != 1f && centroid != Offset.Unspecified) {
                        state.pinch(zoom, centroid.x - size.width / 2f, centroid.y - size.height / 2f)
                    }
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
                if (pressedCount > 1) pinched = true
                // One finger's track is the flick; a pinch that ends with one finger lifted would read as a throw.
                if (!pinched) firstPressed?.let { velocity.addPosition(it.uptimeMillis, it.position) }
            }
            if (moving && !pinched) state.fling(scope, velocity.calculateVelocity())
        }
    }
