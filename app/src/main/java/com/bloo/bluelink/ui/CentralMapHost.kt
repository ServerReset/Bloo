package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalWindowInfo
import com.bloo.bluelink.data.CarCommandIds
import com.bloo.bluelink.data.AppLog
import dev.chrisbanes.haze.HazeState

/*
 * The one map's host, the only place it is drawn: closed, in the current car's Location card; open, full screen.
 * Everything else calls [CentralMap] to open or dismiss it.
 */

/**
 * The one map, drawn at screen level above the status bar's blur, in the rectangle [ExpandableMapLayer] gives: the
 * current car's card when closed, the sheet when open. The garage's current car is what the bar, pins, buttons and
 * close all follow.
 */
@Composable
internal fun CentralMapHost(state: State<UiState>, vm: AppViewModel, centralMap: CentralMap, frostHaze: HazeState) {
    // Every car with a location is an icon; the open car's place is the centre. Only value-compared derived slices of
    // the app state are read here: a whole-state read recomposed the map on every poll and tick.
    // From the location flow, not the aggregate: a car moving no longer re-reads all of UiState here.
    val locationsNow by vm.locations.collectAsStateWithLifecycle()
    val imageUrlsNow by vm.imageUrls.collectAsStateWithLifecycle()
    val pins by remember {
        derivedStateOf(structuralEqualityPolicy()) {
            val s = state.value
            s.vehicles.mapNotNull { v -> locationsNow[v.vin]?.let { CarPin(v.vin, it, v.name, imageUrlsNow[v.vin]) } }
        }
    }
    // Handed to the map only when the pins really change.
    LaunchedEffect(Unit) { snapshotFlow { pins }.collect { centralMap.cars = it } }
    val locations = locationsNow
    LaunchedEffect(centralMap.vin) { vm.setMapExpanded(centralMap.vin != null) }
    // A car switched to while open: its page scrolls behind the map so the close lands on the same spot.
    LaunchedEffect(centralMap.vin, centralMap.currentVin) {
        val switchedTo = centralMap.currentVin
        if (centralMap.vin != null && switchedTo != null) centralMap.alignCard(switchedTo)
    }
    if (com.bloo.bluelink.BuildConfig.DEBUG) {
        LaunchedEffect(Unit) { DebugSampleGarage.openMapRequests.collect { centralMap.homeVin?.let(centralMap::open) } }
        // The screenshot run's way to the Location card: reading the screen to find it is unreliable on the emulator.
        LaunchedEffect(Unit) {
            DebugSampleGarage.showMapRequests.collect { centralMap.homeVin?.let { centralMap.bringCardTo(it, centralMap.screen.height * 0.3f) } }
        }
    }
    // A car chosen on the map becomes the app's current car, so the garage travels to it behind the map.
    SideEffect {
        centralMap.onCarChosen = { vin ->
            state.value.vehicles.indexOfFirst { it.vin == vin }.takeIf { it >= 0 }?.let { vm.selectIndex(it) }
        }
    }
    val windowSize = LocalWindowInfo.current.containerSize
    SideEffect { centralMap.screen = Size(windowSize.width.toFloat(), windowSize.height.toFloat()) }
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    // Closed, the map rests in the current car's card, so a garage swipe brings it along.
    val currentIndex by vm.currentIndex.collectAsStateWithLifecycle()
    LaunchedEffect(currentIndex, vehicles) {
        val vin = vehicles.getOrNull(currentIndex)?.vin ?: return@LaunchedEffect
        centralMap.currentVin = vin
        if (centralMap.vin == null && centralMap.closingTo == null) centralMap.rest(vin)
    }
    val deviceLocation by vm.deviceLocation.collectAsStateWithLifecycle()
    val appearance = LocalAppearance.current
    // Open: anchored on the car it was opened for; closed: on its home car.
    val openVin = centralMap.vin
    val homeVin = centralMap.homeVin
    val hostVin = openVin ?: homeVin
    val hostVehicle = if (hostVin != null) vehicles.firstOrNull { it.vin == hostVin } else null
    val hostLocation = hostVin?.let { locations[it] }
    // A map with nothing to draw from logs why rather than staying silent.
    LaunchedEffect(hostVin, hostVehicle == null, hostLocation == null) {
        if (openVin != null && (hostVehicle == null || hostLocation == null)) {
            AppLog.log("Map: $openVin not drawn (car found: ${hostVehicle != null}, location: ${hostLocation != null})")
        }
    }
    if (hostVehicle == null || hostLocation == null) return
    // A middle-of-screen box when the source or target card is not on screen, so the map never flies off screen.
    val fallback = Rect(windowSize.width * 0.05f, windowSize.height * 0.35f, windowSize.width * 0.95f, windowSize.height * 0.6f)
    val closingTo = centralMap.closingTo
    val opening = openVin != null && closingTo == null
    val originBounds: () -> Rect = {
        when {
            // Opening grows from the tapped card; closing lands on the bar car's card, or the middle when that is off screen.
            opening -> centralMap.cardBounds(openVin) ?: fallback
            else -> {
                val screen = Rect(0f, 0f, windowSize.width.toFloat(), windowSize.height.toFloat())
                // The rect captured when the collapse began. A partly visible card is still the target (the visible band clips it),
                // so the map does not jump at the end; only a card nowhere on screen falls back to the middle.
                centralMap.closeRect?.takeIf { it.overlaps(screen) && it.width > 0f && it.height > 0f } ?: fallback
            }
        }
    }

    // The car the bar shows: the garage's current car (the anchor until the garage has reported one).
    val barVin = centralMap.currentVin?.takeIf { vin -> vehicles.any { it.vin == vin } } ?: hostVehicle.vin
    val barVehicle = vehicles.firstOrNull { it.vin == barVin } ?: hostVehicle
    val barLocation = locations[barVehicle.vin] ?: hostLocation
    val metric = appearance.metricDistance
    // Value-compared, so the bar rebuilds only when a car's name, photo, charge or range changes.
    val statusesNow by vm.statuses.collectAsStateWithLifecycle()
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val barItems by remember(metric, strings) {
        derivedStateOf(structuralEqualityPolicy()) {
            val s = state.value
            s.vehicles.map { v ->
                val (pct, range) = mapChargeStats(s, statusesNow[v.vin], v, metric)
                BarItem(
                    vin = v.vin,
                    name = v.name,
                    photo = imageUrlsNow[v.vin],
                    charge = pct,
                    range = range,
                    details = buildList {
                        v.modelYear?.let { add(strings.yearRow to it) }
                        v.trim?.let { add(strings.trimRow to it) }
                        add(strings.modelRow to v.model)
                        pct?.let { add(strings.pebbleCharge to it) }
                        range?.let { add(strings.statRange to it) }
                    },
                )
            }
        }
    }
    val pendingNow by vm.pending.collectAsStateWithLifecycle()
    val refreshing by remember(barVehicle.vin) {
        derivedStateOf { pendingNow.isPending(barVehicle.vin, CarCommandIds.LOCATE) }
    }
    val locateBarVehicle = rememberLocateAction(vm, barVehicle)
    ExpandableMapLayer(
        isExpanded = openVin != null,
        originBounds = originBounds,
        location = hostLocation,
        barItems = barItems,
        barIndex = vehicles.indexOfFirst { it.vin == barVehicle.vin }.coerceAtLeast(0),
        // A swipe on the bar is the same as a tap on that car's icon: the car changes, the garage travels to it, the map glides to it.
        onBarIndexChange = { i -> state.value.vehicles.getOrNull(i)?.vin?.let { centralMap.select(it) } },
        selectedName = barVehicle.name,
        selectedLocation = barLocation,
        selectedPan = { centralMap.panTo(barVehicle.vin) },
        onCenterCar = {
            if (barVehicle.vin == hostVehicle.vin) centralMap.mapState.recenter() else centralMap.glideTo(barVehicle.vin)
        },
        barSelected = centralMap.selectedVin != null,
        selectedIsExpanded = centralMap.selectedVin == null || centralMap.selectedVin == hostVehicle.vin,
        onDeselect = { centralMap.barShown = false },
        onDismissDrag = { centralMap.dismissFade = it },
        deviceLocation = deviceLocation,
        mapState = centralMap.mapState,
        map = { m, i -> centralMap.Content(m, i) },
        onPanWeight = { centralMap.hostPanWeight = it },
        onRefreshLocation = locateBarVehicle,
        deviceRequest = rememberDeviceLocationRequest(vm),
        // The real command-pending flag, not a guessed timer, so the refresh spin tracks the fetch this same button just started.
        refreshing = refreshing,
        frostHaze = frostHaze,
        chromeInsets = centralMap.chromeInsets,
        // Closing goes straight to the floating place: the bar's car has already been chosen.
        onOpen = { centralMap.open(hostVehicle.vin) },
        // Set before the collapse: the map lands on the bar's car, not the one it was opened for.
        beforeClose = {
            val target = centralMap.currentVin ?: centralMap.homeVin
            centralMap.closingTo = target
            // Captured now, so the collapse aims where the card is at start, not where it drifts.
            centralMap.closeRect = target?.let { centralMap.cardBounds(it) }
            AppLog.log("Map: closing onto ${centralMap.closingTo} at ${centralMap.closingTo?.let { centralMap.cardBounds(it) }} (bar shows ${centralMap.currentVin}, opened for ${centralMap.vin})")
        },
        onDismiss = {
            // The closed map rests in the card it closed onto: the garage's current car.
            (centralMap.closingTo ?: centralMap.currentVin)?.let { centralMap.rest(it) }
            centralMap.barShown = false
            centralMap.vin = null
            centralMap.closingTo = null
        },
    )
}

/** [index] wrapped into 0 until [size]: past either end, the list continues from the other end, as the car pager does. */
internal fun wrapIndex(index: Int, size: Int): Int = ((index % size) + size) % size
