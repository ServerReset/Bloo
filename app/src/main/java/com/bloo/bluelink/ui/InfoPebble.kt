package com.bloo.bluelink.ui

/** Car-info pebble and owner links: InfoPebble, OwnerLinks. */

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.semantics.onClick
import com.bloo.bluelink.data.Brand
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.chargerLabel
import com.bloo.bluelink.data.coordString
import com.bloo.bluelink.data.degLabel
import com.bloo.bluelink.data.doorLockLabel
import com.bloo.bluelink.data.fmtMinutes
import com.bloo.bluelink.data.formatDistance
import com.bloo.bluelink.data.isGen5W
import com.bloo.bluelink.data.isPluggedOrCharging
import com.bloo.bluelink.data.lastServiceMiles
import com.bloo.bluelink.data.links
import com.bloo.bluelink.data.nextServiceMiles
import com.bloo.bluelink.data.openLabels
import com.bloo.bluelink.data.parseOdometerMiles
import com.bloo.bluelink.data.percentFor
import com.bloo.bluelink.data.rangeMiFor
import com.bloo.bluelink.data.serviceDue
import com.bloo.bluelink.data.serviceIntervalMiles
import com.bloo.bluelink.data.targetForCurrentPlug
import com.bloo.uicommon.ExpressiveButtonGroup
import com.bloo.uicommon.PrimaryTextStyle
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.MorphActionButton
import com.bloo.uicommon.content
import androidx.compose.ui.text.font.FontWeight
import com.bloo.uicommon.rememberRelativeTime

// --- Car info (status + service + links combined) -------------------------

@Composable
internal fun InfoPebble(v: Vehicle, status: VehicleStatus?, state: UiState, vm: AppViewModel, modifier: Modifier) {
    val context = LocalContext.current
    val appearance = LocalAppearance.current
    val metric = appearance.metricDistance
    val location = state.locations[v.vin]
    val odoInt = parseOdometerMiles(v.odometer)
    val plate = state.licensePlates[v.vin]
    val lastSvc = state.lastServiceMiles[v.vin]
    val interval = state.serviceIntervalMiles[v.vin]
    val nextDue = if (lastSvc != null && interval != null) nextServiceMiles(lastSvc, interval) else null
    val remaining = serviceDue(odoInt, lastSvc, interval)

    val ev = status?.evStatus
    val plugged = ev.isPluggedOrCharging

    // A null summary is omitted, so the header shows no lock word until known rather than asserting a state.
    val infoSummary = doorLockLabel(status?.doorLock)
    val glance = LocalForceExpanded.current
    Pebble(v, "info", "Car info", AppIcons.Info, state, vm, modifier, summary = infoSummary) {
        PebbleStatusGate(status, state.refreshing) { status ->
            val hasBattery = state.hasBattery(v)
            // What needs doing, first: anything open, or unlocked while parked. Only when there is something.
            val attention = buildList {
                status.doorOpen?.openLabels()?.takeIf { it.isNotEmpty() }?.let { add("${it.joinToString(", ")} open") }
                status.windowOpen?.openLabels()?.takeIf { it.isNotEmpty() }?.let { add("windows open: ${it.joinToString(", ")}") }
                if (status.trunkOpen == true) add("trunk open")
                if (status.hoodOpen == true) add("hood open")
                if (status.doorLock == false && status.engine != true) add("unlocked while parked")
            }
            if (attention.isNotEmpty()) Notice(attention.joinToString(" · ").replaceFirstChar { it.uppercase() }, PanelTone.Alert, icon = AppIcons.Warning)
            // The figures that matter most, large: locks, charge or fuel, range, odometer.
            com.bloo.uicommon.StatTiles(
                listOfNotNull(
                    doorLockLabel(status.doorLock)?.let { com.bloo.uicommon.StatTile("Doors", it, alert = status.doorLock == false) },
                    status.percentFor(hasBattery)?.let { com.bloo.uicommon.StatTile(if (hasBattery) "Charge" else "Fuel", "$it%", alert = it <= 15) },
                    status.rangeMiFor(hasBattery)?.let { com.bloo.uicommon.StatTile("Range", formatDistance(it, metric)) },
                    odoInt?.let { com.bloo.uicommon.StatTile("Odometer", formatDistance(it, metric)) },
                ),
            )
            PebbleSection("Status", AppIcons.Info) {
                status.engine?.let { StatusRow("Engine", if (it) "On" else "Off") }
                doorLockLabel(status.doorLock)?.let { StatusRow("Doors", it) }
                status.doorOpen?.openLabels()?.takeIf { it.isNotEmpty() }
                    ?.let { StatusRow("Doors open", it.joinToString(", ")) }
                status.windowOpen?.openLabels()?.takeIf { it.isNotEmpty() }
                    ?.let { StatusRow("Windows open", it.joinToString(", ")) }
                if (status.trunkOpen == true) StatusRow("Trunk", "Open")
                if (status.hoodOpen == true) StatusRow("Hood", "Open")
                if (status.acc == true) StatusRow("Accessory power", "On")
            }
            PebbleSection("Climate", AppIcons.Climate) {
                status.airCtrlOn?.let { StatusRow("Running", if (it) "On" else "Off") }
                if (status.defrost == true) StatusRow("Defrost", "On")
                status.airTemp?.let { t ->
                    t.value?.let { StatusRow("Setpoint", degLabel(it, appearance.useFahrenheit, t.unit)) }
                }
                // Comfort heaters (read-only; mirror/rear-window heat track defrost).
                status.steerWheelHeat?.takeIf { it != 0 }?.let { StatusRow("Steering wheel heat", "On") }
                status.sideMirrorHeat?.takeIf { it != 0 }?.let { StatusRow("Mirror heat", "On") }
                status.sideBackWindowHeat?.takeIf { it != 0 }?.let { StatusRow("Rear defroster", "On") }
            }
            PebbleSection(if (hasBattery) "Battery & range" else "Fuel & range", AppIcons.Bolt) {
                status.percentFor(hasBattery)?.let { StatusRow(if (hasBattery) "Charge" else "Fuel", "$it%") }
                status.rangeMiFor(hasBattery)?.let { StatusRow("Range", formatDistance(it, metric)) }
                status.battery?.level?.let { StatusRow("12V battery", "$it%") }
                // Only while plugged: what the charge is doing, in the same group as the charge itself.
                if (plugged) {
                    ev?.minutesToFull?.let { StatusRow("Time to full", fmtMinutes(it)) }
                    chargerLabel(ev?.batteryPlugin)?.let { StatusRow("Charger", it) }
                    ev?.targetForCurrentPlug()?.let { StatusRow("Charge limit", "$it%") }
                }
            }
            // Phone keeps the long form, which has the room for it.
            val place = location?.let {
                (if (glance) state.placeZips[v.vin] ?: state.placeNames[v.vin] else state.placeNames[v.vin]) ?: it.coordString()
            }
            val refreshed = rememberRelativeTime(state.fetchedAt(v))
            if (place != null || refreshed != null) {
                PebbleSection("Location", Icons.Filled.Place) {
                    // The address is long: it gets its own line under the label rather than the squeezed half of a row.
                    place?.let { StackedRow("Parked at", it) }
                    refreshed?.let { StatusRow("Last refreshed", it) }
                }
            }
        }

        // Service/identity and owner links are lookup surfaces with no glance value, and they overflow a glance tile.
        if (glance) {
            odoInt?.let { StatusRow("Odometer", formatDistance(it, metric)) }
        } else {
            PebbleSection("Service & identity", Icons.Filled.Build) {
                SelectionContainer { StatusRow("VIN", v.vin, valueMono = true) }
                if (!plate.isNullOrBlank()) StatusRow("Licence plate", plate)
                odoInt?.let { StatusRow("Odometer", formatDistance(it, metric)) }
                lastSvc?.let { StatusRow("Last service at", formatDistance(it, metric)) }
                nextDue?.let {
                    val note = remaining?.let { r ->
                        if (r >= 0) " · ${formatDistance(r, metric)} to go" else " · overdue ${formatDistance(-r, metric)}"
                    } ?: ""
                    StatusRow("Next service due", "${formatDistance(it, metric)}$note")
                }
                if (lastSvc == null || interval == null) {
                    RevealMutedText("Set service mileage in Settings.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            PebbleSection("${v.brand.label} owners", Icons.Filled.Person, panel = false) {
                OwnerLinks(v, state, context, vm)
            }
        }
    }
}

/** Owner/assistance links as compact labelled buttons, 2+ per row where they fit; the phone icon dials. */
@Composable
internal fun OwnerLinks(v: Vehicle, state: UiState, context: Context, vm: AppViewModel) {
    val links = v.brand.links
    var showCarStore by remember { mutableStateOf(false) }
    var showChargeHistory by remember { mutableStateOf(false) }
    var showChargers by remember { mutableStateOf(false) }
    var showTrip by remember { mutableStateOf(false) }
    var showSurround by remember { mutableStateOf(false) }
    var showLimits by remember { mutableStateOf(false) }
    var show3DSurround by remember { mutableStateOf(false) }

    @Composable
    fun group(title: String, content: @Composable () -> Unit) {
        // A quiet subheading: the group of links is already under "<brand> owners".
        RevealText(
            title,
            style = PrimaryTextStyle(),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExpressiveButtonGroup(modifier = Modifier.fillMaxWidth(), spacing = GapRow, lineSpacing = GapRow) {
            content()
        }
    }

    val isSamsung = remember { Build.MANUFACTURER.lowercase() == "samsung" }

    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        group("App & account") {
            MorphActionButton(
                label = "${links.appName} app",
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                onClick = { openApp(context, listOf(links.appPackage), links.playStoreUrl) },
            )
            MorphActionButton(
                label = "Owners site",
                icon = Icons.Filled.Person,
                onClick = { openUrl(context, links.ownersUrl) },
            )
            // Features-on-Demand store, offered for every car (as the README describes); other brands open their site.
            val caps = v.brand.capabilities
            MorphActionButton(
                label = "Car store",
                icon = Icons.Filled.Storefront,
                // Where the store can open in the app (with its token), it does; the other brands open their site.
                onClick = { if (caps.store) showCarStore = true else openUrl(context, links.storeUrl) },
            )
            if (showCarStore) CarStoreDialog(vm, v) { showCarStore = false }
            if (caps.inAppCharging) {
                MorphActionButton(
                    label = "Charging history",
                    icon = AppIcons.Bolt,
                    onClick = { showChargeHistory = true },
                )
            }
            if (showChargeHistory) ChargeHistoryDialog(vm, v) { showChargeHistory = false }
            // Nearby chargers need the car's position; they are offered once the car has reported one.
            val at = state.locations[v.vin]
            if (caps.inAppCharging && at != null) {
                MorphActionButton(
                    label = "Chargers nearby",
                    icon = AppIcons.Bolt,
                    onClick = { showChargers = true },
                )
            }
            if (showChargers && at != null) ChargersNearbyDialog(vm, v, at) { showChargers = false }
            if (caps.inAppCharging && at != null) {
                MorphActionButton(
                    label = "Plan a trip",
                    icon = AppIcons.Bolt,
                    onClick = { showTrip = true },
                )
            }
            if (showTrip && at != null) TripPlannerDialog(vm, v, at) { showTrip = false }
            // Charge limits and the charge port, for electric cars whose brand has them (see BrandCapabilities).
            if (caps.chargeLimitsSetOnly && v.isEv) {
                MorphActionButton(label = "Charge limits", icon = AppIcons.Bolt, onClick = { showLimits = true })
            }
            if (caps.chargePortAndPreconditioning && v.isEv) {
                MorphActionButton(label = "Open charge port", icon = AppIcons.Bolt, onClick = { vm.setChargePort(v, true) })
                MorphActionButton(label = "Close charge port", icon = AppIcons.Bolt, onClick = { vm.setChargePort(v, false) })
                MorphActionButton(label = "Precondition battery", icon = AppIcons.Bolt, onClick = { vm.setBatteryPreconditioning(v, true) })
                MorphActionButton(label = "Stop preconditioning", icon = AppIcons.Bolt, onClick = { vm.setBatteryPreconditioning(v, false) })
            }
            if (state.surroundOn(v, caps.surroundView)) {
                MorphActionButton(
                    label = "Surround view",
                    icon = AppIcons.Bolt,
                    onClick = { showSurround = true },
                )
            }
            if (showSurround) SurroundViewDialog(vm, v) { showSurround = false }
            if (showLimits) ChargeLimitsSetOnlyDialog(vm, v) { showLimits = false }
            // The 3D surroundings are built from the newest surround-view set, so they are offered where that set can be had.
            if (state.surroundOn(v, caps.surround3D)) {
                MorphActionButton(label = "3D surroundings", icon = AppIcons.DirectionsCar, onClick = { show3DSurround = true })
            }
            if (show3DSurround) Surround3DDialog(v) { show3DSurround = false }
        }
        group("Service") {
            MorphActionButton(
                label = "Schedule service",
                icon = Icons.Filled.Build,
                onClick = { openUrl(context, links.serviceScheduleUrl) },
            )
            MorphActionButton(
                label = links.dealerLabel,
                icon = Icons.Filled.Place,
                onClick = { openUrl(context, links.dealerUrl) },
            )
            MorphActionButton(
                label = "Manuals",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                onClick = { openUrl(context, links.manualsUrl) },
            )
            MorphActionButton(
                label = "Roadside",
                icon = Icons.Filled.Call,
                onClick = { dial(context, links.roadsidePhone) },
            )
        }
        // Digital Key: Gen5W head units use DK1 (dedicated BLE/NFC app); Gen3+ and all Kia use DK2 (UWB via wallet). Kia has no
        // gen field, so isGen5W is always false there.
        val isGen5W = state.isGen5WEffective(v)
        group("Digital Car Key") {
            if (isGen5W) {
                // The brand's own Digital Key app (DK1): only the US Hyundai and Genesis apps exist for these head units.
                val keyApp = when (v.brand) {
                    Brand.HYUNDAI -> "com.hyundaiusa.hyundai.digitalcarkey"
                    Brand.GENESIS -> "com.genesisusa.genesis.digitalcarkey"
                    Brand.KIA, Brand.HYUNDAI_CA, Brand.GENESIS_CA, Brand.KIA_CA, Brand.HYUNDAI_EU, Brand.KIA_EU, Brand.GENESIS_EU -> null
                }
                if (keyApp != null) {
                    MorphActionButton(
                        label = "Digital Key",
                        icon = Icons.Filled.VpnKey,
                        onClick = { openApp(context, listOf(keyApp), "https://play.google.com/store/apps/details?id=$keyApp") },
                    )
                }
            } else {
                if (isSamsung) {
                    MorphActionButton(
                        label = "Digital Key",
                        icon = Icons.Filled.CreditCard,
                        onClick = {
                            openApp(context, listOf("com.samsung.android.spay"), "https://www.samsung.com/us/samsung-wallet/")
                        },
                    )
                } else {
                    MorphActionButton(
                        label = "Digital Key",
                        icon = Icons.Filled.AccountBalanceWallet,
                        onClick = {
                            openApp(
                                context,
                                listOf("com.google.android.apps.walletnfcrel", "com.google.android.apps.wallet"),
                                "https://pay.google.com/",
                            )
                        },
                    )
                }
            }
        }
    }
}
