package com.bloo.bluelink.ui

import androidx.core.content.edit
import com.bloo.uicommon.FullScreenDialog
import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsButtonTone
import com.bloo.uicommon.DsNote



import com.bloo.uicommon.SheetLoad
import com.bloo.uicommon.SheetLoading
import com.bloo.uicommon.SheetNote
import com.bloo.uicommon.SheetList
import com.bloo.uicommon.SheetRow




import com.bloo.uicommon.PanelTone
import com.bloo.uicommon.tonePanel


import com.bloo.uicommon.BodySmallText

import com.bloo.bluelink.data.brand
import android.content.Context
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.bloo.bluelink.data.ChargeOffer
import com.bloo.bluelink.data.ChargeStatus
import com.bloo.bluelink.data.ChargingStation
import com.bloo.bluelink.data.GeoLocation
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.formatKmDistance
import com.bloo.bluelink.data.formatKwh
import com.bloo.bluelink.data.formatMoney
import com.bloo.bluelink.data.privatePrefs
import com.bloo.bluelink.suspendRunCatching
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.TitleSubtitle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Public chargers within 25 km of the car's last position. */
private const val NEARBY_RADIUS_KM = 25

/** How often a charge in progress is read, while the list is open. */
private const val STATUS_EVERY_MS = 30_000L

/** The longest wait between status checks after repeated failures. */
private const val STATUS_MAX_WAIT_MS = 300_000L

/** A paid charge started from the app, kept so it can still be stopped after the list closes. */
internal data class ActiveCharge(val paymentId: String, val poiId: String, val stationName: String)

/** Where the active charge of each car is kept on this phone (per VIN). */
private class ActiveChargeStore(context: Context) {
    private val prefs = context.privatePrefs("active_charge")

    fun load(vin: String): ActiveCharge? {
        val pay = prefs.getString("pay:$vin", null) ?: return null
        return ActiveCharge(pay, prefs.getString("poi:$vin", "").orEmpty(), prefs.getString("name:$vin", "").orEmpty())
    }

    fun save(vin: String, c: ActiveCharge) {
        prefs.edit {
            putString("pay:$vin", c.paymentId)
            putString("poi:$vin", c.poiId)
            putString("name:$vin", c.stationName)
        }
    }

    fun clear(vin: String) {
        prefs.edit { remove("pay:$vin"); remove("poi:$vin"); remove("name:$vin") }
    }
}

@Composable
internal fun ChargersNearbyDialog(vm: AppViewModel, v: Vehicle, at: GeoLocation, onDismiss: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val store = remember(context) { ActiveChargeStore(context) }
    var stations by remember(v.vin) { mutableStateOf<List<ChargingStation>?>(null) }
    var error by remember(v.vin) { mutableStateOf<String?>(null) }
    var active by remember(v.vin) { mutableStateOf(store.load(v.vin)) }
    var picked by remember(v.vin) { mutableStateOf<ChargingStation?>(null) }
    LaunchedEffect(v.vin) {
        suspendRunCatching { vm.canadaRepo(v.brand).chargingStations(v, at.latitude, at.longitude, NEARBY_RADIUS_KM) }
            .onSuccess { stations = it }
            .onFailure { error = it.message ?: strings.chargersFetchFailed }
    }
    FullScreenDialog(title = strings.chargersNearby, onDismiss = onDismiss) {
        DsNote(strings.chargersNearbyNoteTpl.replace("%1\$s", NEARBY_RADIUS_KM.toString()))
        // The map is Google Maps, centred on the car, searching for EV charging: the same hand-off the trip planner uses.
        DsButton(
            label = strings.showOnMap,
            onClick = { openUrl(context, "https://www.google.com/maps/search/EV+charging+stations/@${at.latitude},${at.longitude},13z") },
            modifier = Modifier.fillMaxWidth(),
            icon = AppIcons.ArrowForward,
        )
        active?.let { charge ->
            ActiveChargePanel(vm, v, charge) {
                store.clear(v.vin)
                active = null
            }
        }
        SheetLoad(stations, error, empty = strings.chargersEmptyTpl.replace("%1\$s", NEARBY_RADIUS_KM.toString())) { list ->
            SheetList {
                list.forEach { s ->
                    // Only a station with a charger to start, and no charge already running, can be picked.
                    val pickable = s.chargerIds.isNotEmpty() && active == null
                    ChargerRow(s, onClick = if (pickable) ({ picked = s }) else null)
                }
            }
        }
    }
    picked?.let { station ->
        ConfirmChargeDialog(vm, v, station, onDismiss = { picked = null }) { charge ->
            store.save(v.vin, charge)
            active = charge
            picked = null
        }
    }
}

@Composable
private fun ChargerRow(s: ChargingStation, onClick: (() -> Unit)?) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val metric = LocalAppearance.current.metricDistance
    val free = if (s.available != null && s.total != null) strings.freeCountTpl.replace("%1\$s", s.available.toString()).replace("%2\$s", s.total.toString()) else null
    SheetRow(
        title = s.name,
        lines = listOf(
            listOfNotNull(s.distanceKm?.let { formatKmDistance(it, metric) }, s.network, s.maxKw?.let { strings.upToKwTpl.replace("%1\$s", it.toInt().toString()) }, free)
                .joinToString(" · "),
            s.address,
        ),
        onClick = onClick,
    )
}

/** Shows the price at [station]'s first charger and starts only on Start; [onStarted] gets the started charge. */
@Composable
private fun ConfirmChargeDialog(
    vm: AppViewModel,
    v: Vehicle,
    station: ChargingStation,
    onDismiss: () -> Unit,
    onStarted: (ActiveCharge) -> Unit,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    var offer by remember(station.id) { mutableStateOf<ChargeOffer?>(null) }
    var error by remember(station.id) { mutableStateOf<String?>(null) }
    var starting by remember(station.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(station.id) {
        suspendRunCatching { vm.canadaRepo(v.brand).chargeOffer(v, station.id, station.chargerIds.first()) }
            .onSuccess { offer = it }
            .onFailure { error = it.message ?: strings.chargePriceFailed }
    }
    GlassAlertDialog(
        onDismissRequest = { if (!starting) onDismiss() },
        icon = AppIcons.Bolt,
        title = strings.startPaidChargeTitle,
        text = {
            DsText(station.name, role = DsTextRole.CardTitle, weight = FontWeight.Bold)
            val o = offer
            val failure = error
            when {
                failure != null -> DsNote(failure, isError = true)
                o == null -> SheetLoading()
                else -> {
                    o.productName?.let { DsCaption(it) }
                    o.priceLines.forEach { DsText(it) }
                    o.cardLabel?.let { DsCaption(strings.chargedToTpl.replace("%1\$s", it)) }
                    DsCaption(strings.spendsMoneyCaption)
                }
            }
        },
        buttons = {
            val ready = offer
            DsButton(
                label = if (starting) strings.startingLabel else strings.start,
                onClick = {
                    val o = ready ?: return@DsButton
                    starting = true
                    scope.launch {
                        suspendRunCatching { vm.canadaRepo(v.brand).startCharge(v, o.paymentId, station.id, o.cardId) }
                            .onSuccess { reason ->
                                if (reason == null) onStarted(ActiveCharge(o.paymentId, station.id, station.name)) else error = reason
                            }
                            .onFailure { error = it.message ?: strings.chargeDidntStart }
                        starting = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = ready != null && error == null && !starting,
                pending = starting,
                tone = DsButtonTone.Confirm,
            )
            DsButton(strings.cancel, onDismiss, modifier = Modifier.fillMaxWidth(), enabled = !starting)
        },
    )
}

/** The charge in progress: its numbers, refreshed every [STATUS_EVERY_MS], and a Stop button that ends it. */
@Composable
private fun ActiveChargePanel(vm: AppViewModel, v: Vehicle, charge: ActiveCharge, onStopped: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    var status by remember(charge.paymentId) { mutableStateOf<ChargeStatus?>(null) }
    var note by remember(charge.paymentId) { mutableStateOf<String?>(null) }
    var stopping by remember(charge.paymentId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Only while on screen: a backgrounded app keeps its composition, and the poll would keep asking the network. Each failure in a row
    // doubles the wait (to at most STATUS_MAX_WAIT_MS), and a success goes back to the normal pace.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(charge.paymentId, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            var wait = STATUS_EVERY_MS
            while (true) {
                suspendRunCatching { vm.canadaRepo(v.brand).chargeStatus(v, charge.paymentId) }
                    .onSuccess { status = it; wait = STATUS_EVERY_MS }
                    .onFailure { note = it.message; wait = (wait * 2).coerceAtMost(STATUS_MAX_WAIT_MS) }
                delay(wait)
            }
        }
    }
    Column(
        Modifier.fillMaxWidth().tonePanel(PanelTone.Accent),
        verticalArrangement = Arrangement.spacedBy(GapRow),
    ) {
        val s = status
        val line = listOfNotNull(
            s?.kwh?.let(::formatKwh),
            s?.powerKw?.let { "%.1f kW".format(it) },
            s?.let { st -> st.cost?.let { formatMoney(it, st.currency) } },
        ).joinToString(" · ")
        TitleSubtitle(strings.chargingAtTpl.replace("%1\$s", charge.stationName), listOfNotNull(line.ifBlank { strings.waitingFirstReading }, note).joinToString("\n"))
        DsButton(
            label = if (stopping) strings.stoppingLabel else strings.stopChargeButton,
            onClick = {
                stopping = true
                scope.launch {
                    suspendRunCatching { vm.canadaRepo(v.brand).stopCharge(v, charge.paymentId, charge.poiId) }
                        .onSuccess { reason -> if (reason == null) onStopped() else note = reason }
                        .onFailure { note = it.message ?: strings.chargeDidntStop }
                    stopping = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !stopping,
            pending = stopping,
            tone = DsButtonTone.Deny,
        )
    }
}
