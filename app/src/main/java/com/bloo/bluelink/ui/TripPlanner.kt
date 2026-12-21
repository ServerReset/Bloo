package com.bloo.bluelink.ui

import com.bloo.uicommon.FullScreenDialog
import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsNote


import com.bloo.uicommon.SheetLoading
import com.bloo.uicommon.SheetList
import com.bloo.uicommon.SheetRow


import com.bloo.uicommon.BlooTextField

import com.bloo.bluelink.data.brand
import android.location.Address
import android.location.Geocoder
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import com.bloo.bluelink.data.GeoLocation
import com.bloo.bluelink.data.TripPlan
import com.bloo.bluelink.data.TripRoute
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.fmtMinutes
import com.bloo.bluelink.data.formatKmDistance
import com.bloo.bluelink.suspendRunCatching
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.MorphTextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** The charge the car should have on reaching a charger, and on reaching the destination, both in percent. */
private const val CHARGER_ARRIVAL_PERCENT = 20
private const val DESTINATION_ARRIVAL_PERCENT = 10

/** A place the search found, by its name and position. */
private data class Place(val name: String, val lat: Double, val lon: Double)

/**
 * Plans a trip from the car's last position to a place the person names: the search finds the place on the phone, the planner finds the
 * charging stops on Bluelink, and Google Maps does the navigation when the person asks for it. Read-only; nothing is started.
 */
@Composable
internal fun TripPlannerDialog(vm: AppViewModel, v: Vehicle, at: GeoLocation, onDismiss: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember(v.vin) { mutableStateOf("") }
    var places by remember(v.vin) { mutableStateOf<List<Place>>(emptyList()) }
    var searching by remember(v.vin) { mutableStateOf(false) }
    var chosen by remember(v.vin) { mutableStateOf<Place?>(null) }
    var plan by remember(v.vin) { mutableStateOf<TripPlan?>(null) }
    var planning by remember(v.vin) { mutableStateOf(false) }
    var note by remember(v.vin) { mutableStateOf<String?>(null) }

    fun search() {
        val q = query.trim()
        if (q.isEmpty()) return
        searching = true
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                suspendRunCatching { findPlaces(context, q) }.getOrElse { emptyList() }
            }
            places = found
            if (found.isEmpty()) note = strings.noPlaceFoundTpl.replace("%1\$s", q)
            searching = false
        }
    }

    fun planTo(p: Place) {
        chosen = p
        plan = null
        note = null
        planning = true
        scope.launch {
            suspendRunCatching {
                vm.canadaRepo(v.brand).tripPlan(v, at.latitude, at.longitude, p.lat, p.lon, CHARGER_ARRIVAL_PERCENT, DESTINATION_ARRIVAL_PERCENT)
            }
                .onSuccess { result ->
                    plan = result
                    if (result.status != 0 || result.routes.isEmpty()) note = strings.noRouteToTpl.replace("%1\$s", p.name)
                }
                .onFailure { note = it.message ?: strings.tripPlanFailed }
            planning = false
        }
    }

    FullScreenDialog(title = strings.planTrip, onDismiss = onDismiss, closeLabel = strings.close) {
        DsNote(strings.tripPlannerIntro)
        BlooTextField(
            value = query,
            onValueChange = { query = it },
            label = { DsText(strings.destinationLabel) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search() }),
            modifier = Modifier.fillMaxWidth(),
        )
        MorphTextButton(
            text = if (searching) strings.searchingLabel else strings.searchWord,
            onClick = { search() },
            modifier = Modifier.fillMaxWidth().padding(vertical = GapRow),
            enabled = !searching && query.isNotBlank(),
            pending = searching,
            icon = AppIcons.Search,
            emphasis = ButtonEmphasis.Confirm,
        )
        note?.let { DsNote(it) }
        SheetList {
            places.forEach { p -> SheetRow(p.name, emptyList(), onClick = if (planning) null else ({ planTo(p) })) }
            if (planning) SheetLoading()
            val result = plan
            val dest = chosen
            if (result != null && dest != null) {
                result.routes.forEach { RouteCard(it) }
                MorphTextButton(
                    text = strings.navigateGoogleMaps,
                    onClick = { openDirections(context, dest) },
                    modifier = Modifier.fillMaxWidth(),
                    icon = AppIcons.ArrowForward,
                    emphasis = ButtonEmphasis.Confirm,
                )
            }
        }
    }
}

/** One route: its distance, time and stops, then each charging stop with how long it charges there. */
@Composable
private fun RouteCard(r: TripRoute) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val metric = LocalAppearance.current.metricDistance
    SheetRow(
        title = "${formatKmDistance(r.distanceM / 1000.0, metric, decimals = 0)} · ${fmtMinutes(r.minutes)} · " +
            (if (r.stops.size == 1) strings.chargingStopsOneTpl else strings.chargingStopsManyTpl).replace("%1\$s", r.stops.size.toString()),
        lines = buildList {
            if (!r.reachable) add(strings.routeUnreachableNote)
            r.arriveSoc?.let { add(strings.arriveWithTpl.replace("%1\$s", it.toString())) }
            r.stops.forEach { s ->
                val detail = listOfNotNull(
                    s.network,
                    s.arriveSoc?.let { strings.arriveSocTpl.replace("%1\$s", it.toString()) },
                    s.targetSoc?.let { strings.leaveSocTpl.replace("%1\$s", it.toString()) },
                    s.chargeMinutes?.let { strings.aboutMinutesTpl.replace("%1\$s", com.bloo.bluelink.data.fmtMinutes(it)) },
                    s.powerKw?.let { "$it kW" },
                ).joinToString(" · ")
                add(if (detail.isBlank()) s.name else "${s.name}: $detail")
            }
        },
    )
}

/** Places matching [query], from the phone's own geocoder. The sync form is the only one on
 * every supported API level (the listener form needs API 33); callers run it off the main thread. */
@Suppress("DEPRECATION")
private fun findPlaces(context: android.content.Context, query: String): List<Place> {
    val geocoder = Geocoder(context, Locale.getDefault())
    val found: List<Address> = geocoder.getFromLocationName(query, 6).orEmpty()
    return found.map { a -> Place(listOfNotNull(a.featureName, a.locality, a.adminArea).joinToString(", ").ifBlank { query }, a.latitude, a.longitude) }
}

private fun openDirections(context: android.content.Context, p: Place) {
    openUrl(context, "https://www.google.com/maps/dir/?api=1&travelmode=driving&destination=${p.lat},${p.lon}")
}
