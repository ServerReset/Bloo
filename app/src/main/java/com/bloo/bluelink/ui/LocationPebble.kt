package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText

import com.bloo.uicommon.ToastKind

import com.bloo.uicommon.PebbleHeaderAction

import com.bloo.uicommon.LocalPagerIdle
import com.bloo.uicommon.awaitIdle


import com.bloo.uicommon.StandardShape

import com.bloo.uicommon.PopVisible
import com.bloo.uicommon.ExpandVisibility

import com.bloo.bluelink.design.DsPebble

import com.bloo.uicommon.StatusRow

import com.bloo.uicommon.LocalForceExpanded

import com.bloo.uicommon.LocalPowerPolicy
import androidx.compose.foundation.gestures.scrollBy

/**
 * The Location pebble (map, address, distance to car, and the car's local weather where it is parked)
 * and its supporting pieces: CarMap, weatherIcon/weatherTint and the openUrl/openApp/dial launchers.
 */

import com.bloo.bluelink.data.hasLocationPermission
import com.bloo.bluelink.data.CarCommandIds
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.coordString
import com.bloo.bluelink.data.distanceMilesTo
import com.bloo.bluelink.data.formatDistance
import kotlinx.coroutines.launch
import com.bloo.uicommon.GapGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import com.bloo.bluelink.perf.TrackRecompositions
import androidx.compose.foundation.clickable

/**
 * Asks for the phone's position so the map can draw "you are here". [ask] always asks; [askOnce]
 * asks at most once per app run (for a map opening with no fix); [refresh] grabs a fresh fix if
 * permission is already granted. A grant starts the live subscription immediately.
 */
internal class DeviceLocationRequest(
    val ask: () -> Unit,
    val askOnce: () -> Unit,
    val refresh: () -> Unit,
)

private var askedForDeviceLocationThisRun = false

@Composable
internal fun rememberDeviceLocationRequest(vm: AppViewModel): DeviceLocationRequest {
    val context = LocalContext.current
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            vm.beginLiveDeviceLocation(restart = true)
            vm.refreshDeviceLocation()
        }
    }
    return remember(vm) {
        val ask = {
            if (context.hasLocationPermission()) {
                vm.ensureLiveDeviceLocation()
                vm.refreshDeviceLocation()
            } else {
                launcher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
        DeviceLocationRequest(
            ask = ask,
            askOnce = {
                if (!askedForDeviceLocationThisRun) {
                    askedForDeviceLocationThisRun = true
                    ask()
                }
            },
            refresh = { if (context.hasLocationPermission()) vm.refreshDeviceLocation() },
        )
    }
}

/**
 * A "Locate" action for [v] that requests ACCESS_FINE_LOCATION first if not granted (it backs the
 * map's device-location dot and is otherwise only requested from AutoLock settings).
 */
@Composable
internal fun rememberLocateAction(vm: AppViewModel, v: Vehicle): () -> Unit {
    val context = LocalContext.current
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val toasts = LocalToasts.current
    val fineLocationLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            // Fresh grant: restart the live subscription, which can't recover a job started
            // permission-less.
            vm.beginLiveDeviceLocation(restart = true)
            vm.locate(v)
        } else {
            // A permanent denial can only be undone from system app info, so the toast points there
            // instead of re-asking.
            toasts?.show(strings.locationOffToast, ToastKind.ERROR)
        }
    }
    return {
        val granted = context.hasLocationPermission()
        if (granted) vm.locate(v) else fineLocationLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
    }
}

@Composable
internal fun LocationPebble(v: Vehicle, state: UiState, vm: AppViewModel, modifier: Modifier, deviceLocation: com.bloo.bluelink.data.GeoLocation? = null) {
    TrackRecompositions("LocationPebble")
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val appearance = LocalAppearance.current
    val fahrenheit = appearance.useFahrenheit
    val locationsNow by vm.locations.collectAsStateWithLifecycle()
    val location = locationsNow[v.vin]
    // ACCESS_FINE_LOCATION is otherwise only requested from AutoLock settings; this lets any user grant it.
    val locateWithPermission = rememberLocateAction(vm, v)
    val deviceRequest = rememberDeviceLocationRequest(vm)
    val placeZipsNow by vm.placeZips.collectAsStateWithLifecycle()
    val placeNamesNow by vm.placeNames.collectAsStateWithLifecycle()
    val weatherNow by vm.weatherSlices.collectAsStateWithLifecycle()
    // In a pinned/glance context this is the identity pill's headline; the compact street + ZIP form
    // has no space to wrap on.
    val place = if (LocalForceExpanded.current) {
        placeZipsNow[v.vin] ?: placeNamesNow[v.vin]
    } else {
        placeNamesNow[v.vin]
    }
    val pendingNow by vm.pending.collectAsStateWithLifecycle()
    val locating = pendingNow.isPending(v.vin, CarCommandIds.LOCATE)
    // Show the place name (or a hint) in the header so it's visible even collapsed.
    val summary = place ?: if (location != null) strings.located else strings.notLocatedYet
    DsPebble(
        v, "location", com.bloo.bluelink.ui.strings.LocalBlooStrings.current.pebbleLocation, Icons.Filled.LocationOn, state, onToggle = { vm.togglePebble(v, "location") }, modifier, summary = summary,
        headerAction = PebbleHeaderAction(
            label = strings.locate,
            icon = Icons.Filled.LocationOn,
            onClick = { locateWithPermission() },
            enabled = !locating,
            pending = locating,
            bounceIcon = true,
        ),
    ) {
        val glance = LocalForceExpanded.current
        ExpandVisibility(location == null, from = Alignment.Bottom) {
            DsText(strings.tapLocateTpl.replace("%1\$s", strings.locate))
        }
        // Mirror of the "not located yet" AnimatedVisibility above (same pebble, same boolean flip).
        ExpandVisibility(location != null, from = Alignment.Bottom) {
            val loc = location
            if (loc != null) {
                // Live device-location tracking runs app-wide (started in loadGarageInner), not per
                // pebble.
                Column(
                    verticalArrangement = Arrangement.spacedBy(GapGroup)
                ) {
                // The one map is drawn by the app's host (CentralMapHost), not here. This card only holds the map's place: the host draws the
                // map over it while it is closed, and grows it to the full screen when it is opened. Its rectangle is reported here.
                val host = LocalCentralMap.current
                // This card's own place for the map. The same car can be composed on two pages at once while the garage moves, so each
                // card reports into its own slot, and the map uses whichever is on screen.
                val cardSlot = remember(v.vin) { MapCardSlot(v.vin) }
                val pageScroll = LocalPageScroll.current
                if (host != null) {
                    DisposableEffect(host, cardSlot, pageScroll) {
                        cardSlot.scrollPage = pageScroll?.let { scroll ->
                            val byPx: suspend (Float) -> Unit = { by -> scroll.scrollBy(by) }
                            byPx
                        }
                        host.addCard(cardSlot)
                        onDispose { host.removeCard(cardSlot) }
                    }
                }
                val slot = Modifier.fillMaxWidth().height(if (glance) com.bloo.uicommon.BlooSize.LocationGlanceHeight else com.bloo.uicommon.BlooSize.LocationFullHeight)
                    .then(
                        if (host == null) Modifier else Modifier
                            .onGloballyPositioned {
                                // Written only when it changed: a card that stays put writes nothing, so the map is not refreshed on frames where nothing moved.
                                val r = Rect(it.positionOnScreen(), it.size.toSize())
                                if (cardSlot.bounds != r) cardSlot.bounds = r
                            },
                    )
                    .clip(StandardShape)
                    .semantics { contentDescription = strings.mapOfCarTpl.replace("%1\$s", v.name) }
                Box(slot) {
                    // Home car: the map covers this and a tap on its empty part opens the map; other cars get the same tap,
                    // with a label. Taps on the map's own car icons select that car instead of reaching the card.
                    val windowSize = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
                    Box(
                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable(role = Role.Button) { host?.open(v.vin) },
                    )
                    // Only a card on screen builds its map: the others are off to the side of the pager, and building them costs time.
                    // Read through derivedStateOf: the card recomposes only when it goes on or off screen, not on every move of its rectangle.
                    val screenNow = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
                    val onScreen by remember(cardSlot, screenNow) {
                        androidx.compose.runtime.derivedStateOf {
                            cardSlot.bounds?.overlaps(Rect(0f, 0f, screenNow.width.toFloat(), screenNow.height.toFloat())) == true
                        }
                    }
                    // Off screen, its tiles are fetched anyway (unless saving power), so scrolling to it shows a map, not its loading colour.
                    val mapContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
                    val prefetchTiles = LocalPowerPolicy.current.prefetchMapTiles
                    val zoomNow = host?.mapState?.zoom
                    DisposableEffect(cardSlot) { onDispose { MapTileCache.release(cardSlot) } }
                    LaunchedEffect(onScreen, loc.latitude, loc.longitude, zoomNow, prefetchTiles) {
                        val bounds = cardSlot.bounds
                        if (onScreen || !prefetchTiles || zoomNow == null || bounds == null) MapTileCache.release(cardSlot)
                        else MapTileCache.prefetch(cardSlot, mapContext, loc.latitude, loc.longitude, zoomNow,
                            androidx.compose.ui.unit.IntSize(bounds.width.toInt(), bounds.height.toInt()))
                    }
                    // The map is built once the garage has stopped moving, not inside the swipe that brings its card on screen: a system trace of
                    // a car-to-car swipe showed this card costing about 9.6 ms of the roughly 17 ms the arriving page took to compose, nearly all of
                    // it the map. The flat colour above stands in meanwhile, as it does for a card whose map is not built yet. A map already
                    // showing stays (the page you are on does not lose it when a swipe starts); it is dropped only when its card leaves the screen.
                    val cardPagerIdle = LocalPagerIdle.current
                    var mapReady by remember(cardSlot) {
                        mutableStateOf(androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation { cardPagerIdle == null || cardPagerIdle.value })
                    }
                    LaunchedEffect(onScreen) {
                        if (!onScreen) {
                            mapReady = false
                        } else if (!mapReady) {
                            cardPagerIdle.awaitIdle()
                            mapReady = true
                        }
                    }
                    // The card's own copy of the map, only while its card is on screen and the garage is at rest.
                    if (onScreen && mapReady) host?.CardContent(
                        Modifier.fillMaxSize(),
                        MapInputs(
                            loc, deviceLocation, interactive = false, tileArea = windowSize, panWeight = { 1f },
                            // A window's worth of tiles is several cards' worth: only the car the garage is on is the likely one to open.
                            warmTileArea = (host.currentVin ?: host.homeVin) == v.vin,
                        ),
                    )
                }
                MapFeatureRow(
                    features = listOfNotNull(
                        host?.let { h -> MapFeature(Icons.Filled.Fullscreen, strings.expand) { h.open(v.vin) } },
                        MapFeature(Icons.Filled.Map, strings.openInMaps) { openInExternalMaps(context, loc, v.name) },
                    ),
                    inset = false,
                )
                if (!glance && place == null) StatusRow(strings.pebbleLocation, loc.coordString())
                // Phone-to-car distance; absent (not zero) until a device fix exists.
                if (!glance) {
                    deviceLocation?.let { device ->
                        StatusRow(strings.rowDistance, formatDistance(device.distanceMilesTo(loc), appearance.metricDistance))
                    }
                }
                // Weather where the car is parked, fetched lazily once there is a fix and not
                // already loading.
                val carWeather = weatherNow.car[v.vin]
                val weatherLoading = pendingNow.isPending(v.vin, "carWeather")
                LaunchedEffect(loc.latitude, loc.longitude) {
                    if (carWeather == null && !weatherLoading) vm.loadCarWeather(v)
                }
                // The phone's own weather; nudged here in case a fix landed without triggering a
                // refresh.
                val phoneWeather = state.phoneWeather
                LaunchedEffect(deviceLocation?.latitude, deviceLocation?.longitude) {
                    if (deviceLocation != null && phoneWeather == null) vm.loadPhoneWeather()
                }
                // Own PopVisible: weather is a separate fetch and can arrive after this pebble is already open.
                PopVisible(visible = carWeather != null) {
                    val cw = carWeather
                    if (cw != null) {
                        if (glance) {
                            // The header already says where the car is; the caption is only for when it has no address to say.
                            WeatherStripe(cw, fahrenheit, if (place == null) strings.atTheCar else null)
                        } else {
                            WeatherLocations(
                                car = cw,
                                phone = phoneWeather,
                                place = place,
                                devicePlace = state.devicePlace,
                                milesApart = deviceLocation?.let { it.distanceMilesTo(loc) },
                                fahrenheit = fahrenheit,
                                metric = appearance.metricDistance,
                            )
                        }
                    }
                }
                if (!glance) {
                    // The weather place is edited where the weather is shown (the same controls
                    // as Settings -> Location), instead of only deep in Settings.
                    WeatherPlaceControls(appearance, vm)
                }
                // "Open in maps" + "Expand" render under the map, via the MapFeatureRow above.
                }
            }
        }
    }
}

// --- Weather inside the Location pebble -----------------------------------

