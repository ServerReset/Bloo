package com.bloo.bluelink.ui

import com.bloo.uicommon.GapGroup
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import com.bloo.bluelink.data.batteryOf

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.PebbleSection
import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsActionList

import com.bloo.uicommon.PebbleStatusGate



import com.bloo.uicommon.PanelTone
import com.bloo.uicommon.Notice



import com.bloo.uicommon.StatusRow
import com.bloo.uicommon.StackedRow

import com.bloo.uicommon.LocalForceExpanded

import com.bloo.bluelink.design.DsPebble
import com.bloo.uicommon.ActionButtons

import com.bloo.uicommon.UiAction

/** Car-info pebble and owner links: InfoPebble, OwnerLinks. */

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.bloo.bluelink.data.Brand
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.plugKind
import com.bloo.bluelink.data.coordString
import com.bloo.bluelink.data.degLabel
import com.bloo.bluelink.data.fmtMinutes
import com.bloo.bluelink.data.formatDistance
import com.bloo.bluelink.data.isGen5W
import com.bloo.bluelink.data.isPluggedOrCharging
import com.bloo.bluelink.data.links
import com.bloo.bluelink.data.nextServiceMiles
import com.bloo.bluelink.data.openLabels
import com.bloo.bluelink.data.parseOdometerMiles
import com.bloo.bluelink.data.percentFor
import com.bloo.bluelink.data.rangeMiFor
import com.bloo.bluelink.data.serviceDue
import com.bloo.bluelink.data.targetForCurrentPlug
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.rememberRelativeTime
import com.bloo.bluelink.data.formatDistanceGrouped

// --- Car info (status + service + links combined) -------------------------

@Composable
internal fun InfoPebble(v: Vehicle, status: VehicleStatus?, state: UiState, vm: AppViewModel, modifier: Modifier) {
    val context = LocalContext.current
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val placeZipsNow by vm.placeZips.collectAsStateWithLifecycle()
    val placeNamesNow by vm.placeNames.collectAsStateWithLifecycle()
    val appearance = LocalAppearance.current
    val metric = appearance.metricDistance
    val locationsNow by vm.locations.collectAsStateWithLifecycle()
    val location = locationsNow[v.vin]
    val odoInt = parseOdometerMiles(v.odometer)
    val serviceNow by vm.serviceInfo.collectAsStateWithLifecycle()
    val powerNow by vm.powertrains.collectAsStateWithLifecycle()
    val plate = serviceNow.plates[v.vin]
    val lastSvc = serviceNow.lastService[v.vin]
    val interval = serviceNow.interval[v.vin]
    val nextDue = if (lastSvc != null && interval != null) nextServiceMiles(lastSvc, interval) else null
    val remaining = serviceDue(odoInt, lastSvc, interval)

    val ev = status?.evStatus
    val plugged = ev.isPluggedOrCharging

    val glance = LocalForceExpanded.current
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // A null summary is omitted, so the header shows no lock word until known rather than asserting a state.
    // Localized at this layer: the shared doorLockLabel helper also serves the widget/watch, which keep canonical English.
    val infoSummary = when (status?.doorLock) {
        true -> strings.locked
        false -> strings.unlocked
        null -> null
    }
    DsPebble(v, "info", com.bloo.bluelink.ui.strings.LocalBlooStrings.current.pebbleCarInfo, AppIcons.Info, state, onToggle = { vm.togglePebble(v, "info") }, modifier, summary = infoSummary) {
        PebbleStatusGate(status, refreshing, loadingText = strings.fetchingLiveStatus, emptyText = strings.noStatusYet) { status ->
            val hasBattery = batteryOf(v, powerNow)
            // What needs doing, first: anything open, or unlocked while parked. Only when there is something.
            val attention = buildList {
                status.doorOpen?.openLabels()?.takeIf { it.isNotEmpty() }?.let { add(strings.openTpl.replace("%1\$s", localizedOpenLabels(it, strings))) }
                status.windowOpen?.openLabels()?.takeIf { it.isNotEmpty() }?.let { add(strings.windowsOpenTpl.replace("%1\$s", localizedOpenLabels(it, strings))) }
                if (status.trunkOpen == true) add(strings.trunkOpen)
                if (status.hoodOpen == true) add(strings.hoodOpen)
                if (status.doorLock == false && status.engine != true) add(strings.unlockedWhileParked)
            }
            if (attention.isNotEmpty()) Notice(attention.joinToString(" · ").replaceFirstChar { it.uppercase() }, PanelTone.Alert, icon = AppIcons.Warning)
            // The figures that matter most, large: locks, charge or fuel, range, odometer.
            com.bloo.uicommon.StatTiles(
                listOfNotNull(
                    (when (status.doorLock) { true -> strings.locked; false -> strings.unlocked; null -> null })?.let { com.bloo.uicommon.StatTile(strings.statDoors, it, alert = status.doorLock == false) },
                    status.percentFor(hasBattery)?.let { com.bloo.uicommon.StatTile(if (hasBattery) strings.pebbleCharge else strings.pebbleFuel, "$it%", alert = it <= 15) },
                    status.rangeMiFor(hasBattery)?.let { com.bloo.uicommon.StatTile(strings.statRange, formatDistance(it, metric)) },
                    odoInt?.let { com.bloo.uicommon.StatTile(strings.statOdometer, formatDistanceGrouped(it, metric)) },
                ),
            )
            PebbleSection(strings.sectionStatus, AppIcons.Info) {
                // The lock state is the first tile above; the rest of the car's state is here.
                status.engine?.let { StatusRow(strings.rowEngine, if (it) strings.on else strings.off) }
                status.doorOpen?.openLabels()?.takeIf { it.isNotEmpty() }
                    ?.let { StatusRow(strings.rowDoorsOpen, localizedOpenLabels(it, strings)) }
                status.windowOpen?.openLabels()?.takeIf { it.isNotEmpty() }
                    ?.let { StatusRow(strings.rowWindowsOpen, localizedOpenLabels(it, strings)) }
                if (status.trunkOpen == true) StatusRow(strings.rowTrunk, strings.open)
                if (status.hoodOpen == true) StatusRow(strings.rowHood, strings.open)
                if (status.acc == true) StatusRow(strings.rowAccessoryPower, strings.on)
            }
            PebbleSection(strings.pebbleClimate, AppIcons.Climate) {
                status.airCtrlOn?.let { StatusRow(strings.rowRunning, if (it) strings.on else strings.off) }
                if (status.defrost == true) StatusRow(strings.rowDefrost, strings.on)
                status.airTemp?.let { t ->
                    t.value?.let { StatusRow(strings.rowSetpoint, degLabel(it, appearance.useFahrenheit, t.unit)) }
                }
                // Comfort heaters (read-only; mirror/rear-window heat track defrost).
                status.steerWheelHeat?.takeIf { it != 0 }?.let { StatusRow(strings.rowSteeringWheelHeat, strings.on) }
                status.sideMirrorHeat?.takeIf { it != 0 }?.let { StatusRow(strings.rowMirrorHeat, strings.on) }
                status.sideBackWindowHeat?.takeIf { it != 0 }?.let { StatusRow(strings.rowRearDefroster, strings.on) }
            }
            if (status.battery?.level != null || plugged) PebbleSection(if (hasBattery) strings.sectionBatteryCharging else strings.section12v, AppIcons.Bolt) {
                // Charge or fuel and range are tiles above; the 12V and the charging detail are here.
                status.battery?.level?.let { StatusRow(strings.section12v, "$it%") }
                // Only while plugged: what the charge is doing, in the same group as the charge itself.
                if (plugged) {
                    ev?.minutesToFull?.let { StatusRow(strings.rowTimeToFull, fmtMinutes(it)) }
                    plugKind(ev?.batteryPlugin)?.let { StatusRow(strings.rowCharger, it.short) }
                    ev?.targetForCurrentPlug()?.let { StatusRow(strings.rowChargeLimit, "$it%") }
                }
            }
            // Phone keeps the long form, which has the room for it.
            val place = location?.let {
                (if (glance) placeZipsNow[v.vin] ?: placeNamesNow[v.vin] else placeNamesNow[v.vin]) ?: it.coordString()
            }
            val fetchedAt by vm.lastFetched.collectAsStateWithLifecycle()
            val refreshed = rememberRelativeTime(fetchedAt[v.vin])
            if (place != null || refreshed != null) {
                PebbleSection(strings.pebbleLocation, Icons.Filled.Place) {
                    // The address is long: it gets its own line under the label rather than the squeezed half of a row.
                    place?.let { StackedRow(strings.rowParkedAt, it) }
                    refreshed?.let { StatusRow(strings.rowLastRefreshed, it) }
                }
            }
        }

        // Service/identity and owner links are lookup surfaces with no glance value, and they overflow a glance tile.
        if (glance) {
            odoInt?.let { StatusRow(strings.statOdometer, formatDistanceGrouped(it, metric)) }
        } else {
            PebbleSection(strings.sectionServiceIdentity, Icons.Filled.Build) {
                SelectionContainer { StatusRow(strings.rowVin, v.vin, valueMono = true) }
                if (!plate.isNullOrBlank()) StatusRow(strings.rowLicencePlate, plate)
                odoInt?.let { StatusRow(strings.statOdometer, formatDistanceGrouped(it, metric)) }
                lastSvc?.let { StatusRow(strings.rowLastServiceAt, formatDistance(it, metric)) }
                nextDue?.let {
                    val note = remaining?.let { r ->
                        if (r >= 0) strings.serviceToGoTpl.replace("%1\$s", formatDistance(r, metric)) else strings.serviceOverdueTpl.replace("%1\$s", formatDistance(-r, metric))
                    } ?: ""
                    StatusRow(strings.rowNextServiceDue, "${formatDistance(it, metric)}$note")
                }
                if (lastSvc == null || interval == null) {
                    DsText(strings.serviceSetInSettings, role = DsTextRole.Muted, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            PebbleSection(strings.ownersSectionTpl.replace("%1\$s", v.brand.label), Icons.Filled.Person, panel = false) {
                OwnerLinks(v, state, context, vm)
            }
        }
    }
}

/** Owner/assistance links as compact labelled buttons, 2+ per row where they fit; the phone icon dials. */
@Composable
internal fun OwnerLinks(v: Vehicle, state: UiState, context: Context, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val links = v.brand.links
    var showCarStore by remember { mutableStateOf(false) }
    var showChargeHistory by remember { mutableStateOf(false) }
    var showChargers by remember { mutableStateOf(false) }
    var showTrip by remember { mutableStateOf(false) }
    var showSurround by remember { mutableStateOf(false) }
    var showLimits by remember { mutableStateOf(false) }
    var show3DSurround by remember { mutableStateOf(false) }

    val isSamsung = remember { Build.MANUFACTURER.lowercase() == "samsung" }

    val caps = v.brand.capabilities
    // Nearby chargers and trips need the car's position; they are offered once the car has reported one.
    val locationsNow by vm.locations.collectAsStateWithLifecycle()
    val at = locationsNow[v.vin]
    val headUnitsNow by vm.headUnitChoices.collectAsStateWithLifecycle()
    val surroundNow by vm.surroundUi.collectAsStateWithLifecycle()
    val isGen5W = state.isGen5WEffective(v, headUnitsNow)
    // Each group is a list of what can be done; ActionButtons lays it out. A link that does not apply to this car is left out.
    val appAndAccount = buildList {
        add(UiAction(strings.ownersAppTpl.replace("%1\$s", links.appName), Icons.AutoMirrored.Filled.OpenInNew) { openApp(context, listOf(links.appPackage), links.playStoreUrl) })
        add(UiAction(strings.ownersSite, Icons.Filled.Person) { openUrl(context, links.ownersUrl) })
        // Features-on-Demand store, offered for every car: in the app (with its token) where it can open there, else the brand's site.
        add(UiAction(strings.carStore, Icons.Filled.Storefront) { if (caps.store) showCarStore = true else openUrl(context, links.storeUrl) })
        if (caps.inAppCharging) add(UiAction(strings.chargingHistory, AppIcons.Bolt) { showChargeHistory = true })
        if (caps.inAppCharging && at != null) {
            add(UiAction(strings.chargersNearby, AppIcons.Bolt) { showChargers = true })
            add(UiAction(strings.planTrip, AppIcons.Bolt) { showTrip = true })
        }
        // Charge limits and the charge port, for electric cars whose brand has them (see BrandCapabilities).
        if (caps.chargeLimitsSetOnly && v.isEv) add(UiAction(strings.chargeLimits, AppIcons.Bolt) { showLimits = true })
        if (caps.chargePortAndPreconditioning && v.isEv) {
            add(UiAction(strings.openChargePort, AppIcons.Bolt) { vm.setChargePort(v, true) })
            add(UiAction(strings.closeChargePort, AppIcons.Bolt) { vm.setChargePort(v, false) })
            add(UiAction(strings.preconditionBattery, AppIcons.Bolt) { vm.setBatteryPreconditioning(v, true) })
            add(UiAction(strings.stopPreconditioning, AppIcons.Bolt) { vm.setBatteryPreconditioning(v, false) })
        }
        if (surroundOnFor(v, caps.surroundView, headUnitsNow, surroundNow)) {
            add(UiAction(strings.surroundView, AppIcons.Bolt) { showSurround = true })
        } else if (caps.surroundView && surroundNow.refused[v.vin] == true) {
            // Bluelink refused this account's photo request: greyed with the reason, not hidden.
            add(UiAction(strings.surroundView, AppIcons.Bolt, enabled = false, unavailableReason = strings.surroundRefused) {})
        }
        // The 3D surroundings are built from the newest surround-view set, so they are offered where that set can be had.
        if (surroundOnFor(v, caps.surround3D, headUnitsNow, surroundNow)) add(UiAction(strings.surround3d, AppIcons.DirectionsCar) { show3DSurround = true })
    }
    val service = listOf(
        UiAction(strings.scheduleService, Icons.Filled.Build) { openUrl(context, links.serviceScheduleUrl) },
        UiAction(if (v.brand == Brand.GENESIS) strings.findRetailer else strings.findDealer, Icons.Filled.Place) { openUrl(context, links.dealerUrl) },
        UiAction(strings.manuals, Icons.AutoMirrored.Filled.MenuBook) { openUrl(context, links.manualsUrl) },
        UiAction(strings.roadside, Icons.Filled.Call) { dial(context, links.roadsidePhone) },
    )
    // Digital Key: Gen5W head units use DK1 (the brand's own BLE/NFC app, US Hyundai and Genesis only); Gen3+ and all Kia use DK2
    // (UWB, through the phone's wallet). Kia has no gen field, so isGen5W is always false there.
    val digitalKey = buildList {
        if (isGen5W) {
            val keyApp = when (v.brand) {
                Brand.HYUNDAI -> "com.hyundaiusa.hyundai.digitalcarkey"
                Brand.GENESIS -> "com.genesisusa.genesis.digitalcarkey"
                Brand.KIA, Brand.HYUNDAI_CA, Brand.GENESIS_CA, Brand.KIA_CA, Brand.HYUNDAI_EU, Brand.KIA_EU, Brand.GENESIS_EU -> null
            }
            if (keyApp != null) add(UiAction(strings.digitalKey, Icons.Filled.VpnKey) { openApp(context, listOf(keyApp), "https://play.google.com/store/apps/details?id=$keyApp") })
        } else if (isSamsung) {
            add(UiAction(strings.digitalKey, Icons.Filled.CreditCard) { openApp(context, listOf("com.samsung.android.spay"), "https://www.samsung.com/us/samsung-wallet/") })
        } else {
            add(UiAction(strings.digitalKey, Icons.Filled.AccountBalanceWallet) {
                openApp(context, listOf("com.google.android.apps.walletnfcrel", "com.google.android.apps.wallet"), "https://pay.google.com/")
            })
        }
    }
    // One grid of equal tiles: stacked full-width pills under three subheadings ran a screen long.
    LinkTiles(appAndAccount + service + digitalKey)
    if (showCarStore) CarStoreDialog(vm, v) { showCarStore = false }
    if (showChargeHistory) ChargeHistoryDialog(vm, v) { showChargeHistory = false }
    if (showChargers && at != null) ChargersNearbyDialog(vm, v, at) { showChargers = false }
    if (showTrip && at != null) TripPlannerDialog(vm, v, at) { showTrip = false }
    if (showSurround) SurroundViewDialog(vm, v) { showSurround = false }
    if (showLimits) ChargeLimitsSetOnlyDialog(vm, v) { showLimits = false }
    if (show3DSurround) Surround3DDialog(v) { show3DSurround = false }
}

/** Open-position tokens ("front-left") in the active language; the shared tokens stay canonical data. */
private fun localizedOpenLabels(labels: List<String>, strings: com.bloo.bluelink.ui.strings.BlooStrings): String =
    labels.joinToString(", ") { token ->
        when (token) {
            "front-left" -> strings.posFrontLeft
            "front-right" -> strings.posFrontRight
            "rear-left" -> strings.posRearLeft
            "rear-right" -> strings.posRearRight
            else -> token
        }
    }

/** Links as equal tiles, the symbol over its name, three across (two where three would break a word). */
@Composable
private fun LinkTiles(links: List<UiAction>) {
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    // One measurer over the longest words, once, not one per word.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val widest = remember(links.map { it.label }, style, density) {
        with(density) { links.flatMap { it.label.split(' ') }.maxOfOrNull { measurer.measure(it, style).size.width.toDp() } }
    } ?: return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val perRow = if ((widest + GapRow * 2) * 3 + GapRow * 2 <= maxWidth) 3 else 2
        Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
            links.chunked(perRow).forEach { row ->
                // The tiles of a row are as tall as its tallest.
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                    row.forEach { link ->
                        androidx.compose.material3.Surface(
                            onClick = link.onClick,
                            enabled = link.enabled,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (link.enabled) 1f else 0.4f),
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Column(
                                Modifier.padding(horizontal = GapRow, vertical = GapGroup),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(GapRow, Alignment.CenterVertically),
                            ) {
                                link.icon?.let { com.bloo.uicommon.BlooIcon(it, size = com.bloo.uicommon.IconSize.Feature) }
                                androidx.compose.material3.Text(link.label, style = style, textAlign = TextAlign.Center)
                            }
                        }
                    }
                    // A short last row keeps the columns.
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    links.mapNotNull { it.unavailableReason }.forEach { DsText(it, role = DsTextRole.Muted) }
}
