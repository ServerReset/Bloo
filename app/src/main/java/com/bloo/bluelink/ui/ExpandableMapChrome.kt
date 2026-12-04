package com.bloo.bluelink.ui

import kotlin.math.abs
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.GeoLocation
import com.bloo.bluelink.data.percentFor
import com.bloo.bluelink.data.rangeMiFor
import com.bloo.bluelink.data.formatDistance
import com.bloo.uicommon.bounceSpring
import com.bloo.uicommon.ExpressiveButtonGroup
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.MorphActionButton
import com.bloo.uicommon.Haptics
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineScope
import com.bloo.bluelink.data.Vehicle

/** The "Me" button: centres on the phone; with no fix yet it asks for location and centres on the first fix. */
@Composable
internal fun rememberShowMyLocation(
    location: GeoLocation,
    deviceLocation: GeoLocation?,
    mapState: CarMapState,
    request: DeviceLocationRequest?,
): () -> Unit {
    var pending by remember { mutableStateOf(false) }
    LaunchedEffect(pending, deviceLocation) {
        val d = deviceLocation
        if (pending && d != null) {
            mapState.showDevice(location.latitude, location.longitude, d.latitude, d.longitude)
            pending = false
        }
    }
    return {
        val d = deviceLocation
        if (d != null) {
            mapState.showDevice(location.latitude, location.longitude, d.latitude, d.longitude)
        } else {
            pending = true
            request?.ask?.invoke()
        }
    }
}

/** The buttons under a map: one [MorphActionButton] per [MapFeature] in the standard [ExpressiveButtonGroup] row. */
@Composable
/** [inset]: its own side margin, for the open map; off inside a card, whose content already has one, so the row lines up with the rest. */
internal fun MapFeatureRow(features: List<MapFeature>, modifier: Modifier = Modifier, inset: Boolean = true) {
    Box(modifier.padding(horizontal = if (inset) GapGroup else 0.dp, vertical = GapRow)) {
        // Never wraps onto a second line: when the labels do not all fit, every button drops to its icon, so the row stays one set.
        ExpressiveButtonGroup(modifier = Modifier.fillMaxWidth(), spacing = GapRow, wrap = false, collapseTogether = true) {
            features.forEach { feature ->
                MorphActionButton(
                    label = feature.label, icon = feature.icon, onClick = feature.onClick, enabled = feature.enabled,
                )
            }
        }
    }
}

/** The top bar's corner when its details are open: a rounded panel, so the details' text is not cut by a pill's curve. */
/** How far the whole map sheet has been pulled up, in px (see [pullToRefreshOrDismiss]). */
internal class MapPullState {
    val up = Animatable(0f)
}

/**
 * The map bar's drag: down dismisses past 96dp (springing back before); up lifts the sheet toward the top, ticking
 * harder near it ([gapPx] is the room above). Let go near the top and [refresh] fires.
 */
internal fun Modifier.pullToRefreshOrDismiss(
    dragPx: Animatable<Float, AnimationVector1D>,
    pull: MapPullState,
    gapPx: Float,
    scope: CoroutineScope,
    density: Density,
    spring: AnimationSpec<Float>,
    haptics: Haptics?,
    close: () -> Unit,
    refresh: () -> Unit,
): Modifier = this.pointerInput(gapPx) {
    val overPx = with(density) { 28.dp.toPx() }
    val notchPx = (gapPx / 14f).coerceAtLeast(1f)
    val slopPx = 10.dp.toPx()
    var raw = 0f
    var lastNotch = 0

    // Offsets kept here, not read back from the Animatables: the gesture cannot suspend, and the next event must know them.
    var shownDrag = 0f
    var shownPull = 0f

    fun onDrag(amount: Float) {
        if (raw > 0f || (amount < 0f && shownDrag <= 0f)) {
            raw = (raw - amount).coerceAtLeast(0f)
            // 1:1 up to the top of the screen, then a short rubber band past it.
            val over = (raw - gapPx).coerceAtLeast(0f)
            val travel = minOf(raw, gapPx) + overPx * over / (over + overPx)
            shownPull = travel
            scope.launch { pull.up.snapTo(travel) }
            val notch = (raw / notchPx).toInt()
            if (notch > lastNotch) haptics?.ramp(raw / gapPx)
            lastNotch = notch
        } else {
            shownDrag = (shownDrag + amount).coerceAtLeast(0f)
            scope.launch { dragPx.snapTo(shownDrag) }
        }
    }

    fun onEnd() {
        if (raw > 0f) {
            if (raw >= gapPx * 0.8f) {
                haptics?.diceRoll()
                refresh()
            }
            raw = 0f
            lastNotch = 0
            scope.launch { pull.up.animateTo(0f, bounceSpring(stiffness = Spring.StiffnessLow)) }
        } else {
            val thresholdPx = with(density) { 96.dp.toPx() }
            if (shownDrag > thresholdPx) close() else scope.launch { dragPx.animateTo(0f, spring) }
        }
    }

    // Read in the Initial pass so the map's pan and the sheet do not take the drag first. A tap claims nothing; a drag
    // claims only once clearly vertical, leaving sideways drags to the swipe.
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var totalX = 0f
        var totalY = 0f
        var claimed = false
        var lastPosition = down.position
        shownDrag = dragPx.value
        shownPull = pull.up.value
        var lastCarry = 0f
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                if (claimed) onEnd()
                break
            }
            // The bar moves with the sheet, so add back the last offset to get the finger's movement alone.
            val local = change.position - lastPosition
            lastPosition = change.position
            val delta = local + Offset(0f, lastCarry)
            totalX += delta.x
            totalY += delta.y
            val beforeDrag = shownDrag
            val beforePull = shownPull
            if (!claimed) {
                if (abs(totalY) > slopPx && abs(totalY) > abs(totalX)) {
                    claimed = true
                    change.consume()
                    onDrag(totalY)
                } else if (abs(totalX) > slopPx) {
                    return@awaitEachGesture
                }
            } else {
                change.consume()
                onDrag(delta.y)
            }
            lastCarry = (shownDrag - beforeDrag) - (shownPull - beforePull)
        }
    }
}

/**
 * The car's charge and range for the map bar, each a line or null; the hero readout's text without theme colours, so
 * the host derives bars outside composition and recomposes only on real text changes.
 */
internal fun mapChargeStats(state: UiState, v: Vehicle, metric: Boolean): Pair<String?, String?> {
    val status = state.statusFor(v)
    val hasBattery = state.hasBattery(v)
    val pctText = status?.percentFor(hasBattery)?.let { "$it%" } ?: "--"
    val rangeText = status?.rangeMiFor(hasBattery)?.let { formatDistance(it, metric) }
    return pctText.takeIf { it.isNotBlank() } to rangeText?.takeIf { it.isNotBlank() }
}
