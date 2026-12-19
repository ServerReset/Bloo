package com.bloo.bluelink.ui

import com.bloo.uicommon.DsToggle

import com.bloo.bluelink.data.Powertrain

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsButton



import com.bloo.uicommon.MilesField

import com.bloo.uicommon.BlooTextField

import com.bloo.uicommon.StatusRow
import com.bloo.uicommon.ToggleRow

/**
 * Search results surface: the ranked settings/car-data result list, its stagger timing constant,
 * and the per-result pop-in helper.
 */

import com.bloo.bluelink.data.brand
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Style
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.bloo.bluelink.data.SettingsCatalog
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.lastServiceMiles
import com.bloo.bluelink.data.serviceIntervalMiles
import com.bloo.bluelink.data.setLastServiceMiles
import com.bloo.bluelink.data.setLicensePlate
import com.bloo.bluelink.data.setPowertrain
import com.bloo.bluelink.data.setServiceIntervalMiles
import com.bloo.bluelink.data.settingsMode
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.FieldShape
import com.bloo.uicommon.content
import com.bloo.bluelink.Shortcuts
import com.bloo.uicommon.rememberRelativeTime

/**
 * Every searchable setting as a [SearchEntry]: its title, the words that find it, and the control
 * itself to draw in the result, built from live state so each control shows its real value.
 */
internal fun buildSettingsSearchEntries(
    state: UiState,
    appearance: SettingsStore.Appearance,
    notif: SettingsStore.NotificationPrefs,
    vm: AppViewModel,
    canBio: Boolean,
    settingsMode: String,
    service: ServiceInfo,
    /** Every stored preference, so settings with no control of their own can still be found and read. */
    prefs: Map<String, Any> = emptyMap(),
    strings: com.bloo.bluelink.ui.strings.BlooStrings,
): List<SearchEntry> {
    val entries = ArrayList<SearchEntry>()
    fun add(title: String, keywords: String, modeKey: String = title, content: @Composable () -> Unit) {
        // Filter by mode: don't add advanced-only settings when in simple mode. The mode key is the
        // canonical (English) title where the display title is localized, so filtering never depends on language.
        if (!isSettingAvailableInMode(modeKey, settingsMode)) return
        entries.add(SearchEntry(title, "$title $keywords".lowercase(), content))
    }

    // --- App-wide settings ---
    // Every plain toggle in ToggleSettings renders itself here with no per-toggle code.
    toggleSettings(strings).forEach { spec ->
        if (!spec.visible(state)) return@forEach
        // Additional mode filter for ToggleSettings
        if (!isSettingAvailableInMode(spec.title, settingsMode)) return@forEach
        add(spec.title, "${spec.keywords} ${spec.phrases}") {
            DsToggle(spec.rowLabel, spec.checked(appearance, notif, state)) { spec.onToggle(vm, it) }
        }
    }
    // Security's own biometric and lock controls; those are exactly the words someone would type.
    if (canBio) {
        add(strings.appLockEntryTitle, "biometric biometrics fingerprint face lock security app unlock require timing grace re-lock screen off immediate") {
            AppLockRow(appearance, vm, LocalContext.current)
        }
    }
    // SettingsCardLook draws this button by hand, so unlike registry-driven settings it needs its own entry.
    add(strings.showWelcomeCards, "welcome cards onboarding intro tour replay walkthrough tips tutorial bring back show visuals") {
        DsButton(strings.showWelcomeCards, onClick = { vm.showWelcomeCards() }, icon = Icons.Filled.Style)
    }
    // Every range and every picker, straight from the registry: no per-setting code here.
    (RangeSettings + ChoiceSettings).forEach { spec ->
        if (!spec.visible(state)) return@forEach
        add(spec.title, "${spec.keywords} ${spec.phrases}") { spec.content(appearance, notif, state, vm) }
    }
    // --- Per-car ---
    // What each car KNOWS (battery, range, odometer, lock, location...) is answered as live facts by [carFacts], above the
    // settings; only the settings and controls belong in this index.
    state.vehicles.forEach { v ->
        val plate = service.plates[v.vin] ?: ""
        add(strings.licencePlateForTpl.replace("%1\$s", v.name), "plate licence registration ${v.name} $plate", modeKey = "Licence plate · ${v.name}") {
            BlooTextField(
                value = plate,
                onValueChange = { vm.setLicensePlate(v.vin, it) },
                label = { DsText(strings.licencePlateLabel) },
                singleLine = true, shape = FieldShape, modifier = Modifier.fillMaxWidth(),
            )
        }
        // The last six digits as their own word: that is how a VIN is usually quoted.
        add(strings.vinForTpl.replace("%1\$s", v.name), "vin identification ${v.name} ${v.vin} ${v.vin.takeLast(6)}", modeKey = "VIN · ${v.name}") {
            SelectionContainer { StatusRow(strings.rowVin, v.vin) }
        }
        // rememberRelativeTime must stay inside the entry's @Composable content: it ticks, so it can't be captured here.
        if (vm.lastFetched.value[v.vin] != null) {
            add(strings.lastRefreshedForTpl.replace("%1\$s", v.name), "updated refreshed time ${v.name}") {
                val at = vm.lastFetched.collectAsStateWithLifecycle().value[v.vin]
                rememberRelativeTime(at)?.let { rel -> StatusRow(strings.rowLastRefreshed, rel) }
            }
        }
        add(strings.powertrainForTpl.replace("%1\$s", v.name), "powertrain ev gas hybrid phev ${v.name}") {
            PowertrainPicker(current = state.powertrainOf(v)) { pt -> vm.setPowertrain(v, pt) }
        }
        if (v.brand.capabilities.surroundView) {
            add(strings.surroundForTpl.replace("%1\$s", v.name), "surround view 360 cameras photos limited trims always off ${v.name}") {
                SurroundViewPicker(current = state.surroundAccessOf(v)) { a -> vm.setSurroundView(v, a) }
            }
        }
        add(strings.lastServiceForTpl.replace("%1\$s", v.name), "service maintenance mileage ${v.name}") {
            MilesField(service.lastService[v.vin], strings.lastServiceMi, Modifier.fillMaxWidth()) {
                vm.setLastServiceMiles(v.vin, it)
            }
        }
        // The service interval, searchable alongside "Last service" above.
        add(strings.serviceIntervalForTpl.replace("%1\$s", v.name), "service interval maintenance mileage due ${v.name}") {
            MilesField(service.interval[v.vin], strings.intervalMi, Modifier.fillMaxWidth()) {
                vm.setServiceIntervalMiles(v.vin, it)
            }
        }
        // Every seat heat/cool flag, the steering wheel and hideable sections for THIS car, from VehicleToggleSettings.
        vehicleToggleSettings(strings).forEach { spec ->
            if (!spec.visible(v, state)) return@forEach
            add(spec.title(v), spec.keywords(v)) {
                val seatsNow by vm.seatConfigs.collectAsStateWithLifecycle()
                DsToggle(spec.label, spec.checked(v, state, seatsNow)) { spec.onToggle(vm, v, it) }
            }
        }
        // AutoLock's own toggles, one entry each. Not via VehicleToggleSpec: AutoLockConfig lives in SettingsStore's
        // DataStore, not UiState, so there is nothing synchronous to read.
        add(strings.autolockForTpl.replace("%1\$s", v.name), "autolock automatic lock leave walk away bluetooth disconnect ${v.name}") {
            AutoLockSearchToggle(v, vm, strings.autolockForTpl.replace("%1\$s", v.name), { it.enabled }, { c, x -> c.copy(enabled = x) }) {
                if (it.enabled) strings.autolockOnDescTpl.replace("%1\$s", v.name)
                else strings.autolockSetupHintTpl.replace("%1\$s", v.name)
            }
        }
        add(strings.autolockGraceForTpl.replace("%1\$s", v.name), "autolock grace period seconds wait delay countdown before locking ${v.name} how long before it locks") {
            AutoLockGraceSearchRow(v, vm)
        }
        Shortcuts.ACTIONS.forEach { cmd ->
            val action = Shortcuts.actionLabel(cmd)
            add(strings.shortcutForTpl.replace("%1\$s", action).replace("%2\$s", v.name), "app shortcut launcher icon long press quick action $action ${v.name}") {
                val sc by vm.shortcutSet.collectAsStateWithLifecycle()
                DsToggle(action, sc.isShortcutEnabled(v.vin, cmd)) { vm.setShortcutEnabled(v.vin, cmd, it) }
            }
        }
        add(strings.dryRunForTpl.replace("%1\$s", v.name), "autolock dry run test simulate safety ${v.name}") {
            AutoLockSearchToggle(v, vm, strings.dryRunSearchTitle, { it.dryRun }, { c, x -> c.copy(dryRun = x) }) {
                strings.dryRunSearchDescTpl.replace("%1\$s", v.name)
            }
        }
    }
    // The rest of the store: every searchable setting the catalog knows that has no control above,
    // read straight from the same preferences Drive sync carries, so what syncs is what can be found.
    addStructuralEntries(entries, state, appearance, vm, settingsMode, strings)
    addCardEntries(entries, state, appearance, notif, vm, canBio, settingsMode, strings)
    addCatalogReadOnlyEntries(entries, state, prefs, settingsMode)
    return entries
}

/**
 * Read-only results for the catalog settings that have no control of their own in search (colour
 * palette, car order, weather place, pinned pebble, photo set or not...). Per-car families get one
 * entry per car. Anything that already has a control is skipped, so nothing appears twice.
 */
private fun addCatalogReadOnlyEntries(entries: MutableList<SearchEntry>, state: UiState, prefs: Map<String, Any>, settingsMode: String) {
    SettingsCatalog.searchable.filter { !it.control }.forEach { family ->
        fun add(title: String, key: String, car: String?) {
            if (!isSettingAvailableInMode(family.title, settingsMode)) return
            val value = SettingsCatalog.describe(family, prefs[key])
            entries.add(
                SearchEntry(title, "$title ${family.keywords} ${car.orEmpty()}".lowercase()) { StatusRow(family.title, value) },
            )
        }
        when (family.scope) {
            SettingsCatalog.Scope.APP -> add(family.title, family.key, null)
            SettingsCatalog.Scope.CAR -> state.vehicles.forEach { v -> add("${family.title} · ${v.name}", family.key + v.vin, v.name) }
        }
    }
}
