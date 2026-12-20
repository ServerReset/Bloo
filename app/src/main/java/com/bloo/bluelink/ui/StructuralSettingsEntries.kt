package com.bloo.bluelink.ui

import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.ChoicePicker


import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsButtonTone






import com.bloo.uicommon.StatusRow

import com.bloo.uicommon.SegmentOption
import com.bloo.uicommon.ExpressiveButtonGroup
import com.bloo.uicommon.MorphIconButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.bloo.bluelink.data.DEFAULT_SECTIONS
import com.bloo.bluelink.data.SettingsCatalog
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.PrefKeys
import com.bloo.bluelink.data.Vehicle
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.content

/**
 * Search controls for the settings that are layout rather than a switch or a slider: car order, saved
 * palettes, the weather place, and each car's pinned pebble, pebble order, collapsed pebbles and photo.
 * Each is the real control (reorder, pick, reset, clear), not a read-only value, so every setting the
 * catalog marks searchable can be changed from the search box as well as found by it.
 */
internal fun addStructuralEntries(
    entries: MutableList<SearchEntry>,
    state: UiState,
    appearance: SettingsStore.Appearance,
    vm: AppViewModel,
    settingsMode: String,
    strings: com.bloo.bluelink.ui.strings.BlooStrings,
    /** Catalog families these entries provide controls for (see buildSettingsSearchEntries). */
    covered: MutableSet<String> = mutableSetOf(),
) {
    fun words(key: String) = SettingsCatalog.families.firstOrNull { it.key == key }?.keywords.orEmpty()
    fun add(title: String, key: String, extra: String = "", content: @Composable () -> Unit) {
        if (!isSettingAvailableInMode(title, settingsMode)) return
        covered += key
        entries.add(SearchEntry(title, "$title ${words(key)} $extra".lowercase(), content))
    }

    if (state.vehicles.size > 1) {
        add(strings.carOrderTitle, "vehicle_order") { CarOrderControl(state, vm) }
    }
    add(strings.customPalettes, "custom_palettes") { CustomPaletteControl(appearance, vm) }
    add(strings.weatherLocationTitle, "weather_label", "weather follows my location device gps") {
        WeatherPlaceControls(appearance, vm)
    }
    // The weather entry's own controls include the follows-device switch.
    covered += PrefKeys.WEATHER_FOLLOWS_DEVICE
    state.vehicles.forEach { v ->
        add(strings.pinnedPebbleForTpl.replace("%1\$s", v.name), "hotspots_", v.name) { PinnedPebbleControl(v, state, vm) }
        add(strings.pebbleOrderForTpl.replace("%1\$s", v.name), "sections_", v.name) { PebbleOrderControl(v, state, vm) }
        add(strings.collapsedPebblesForTpl.replace("%1\$s", v.name), "collapsed_", v.name) { CollapsedPebblesControl(v, state, vm) }
        add(strings.carPhotoForTpl.replace("%1\$s", v.name), "img_", v.name) { CarPhotoControl(v, state, vm) }
    }
}

/** The pebble names a person sees, by section id. Defaults to English for builders not yet threaded. */
internal fun sectionLabel(section: String, strings: com.bloo.bluelink.ui.strings.BlooStrings = com.bloo.bluelink.ui.strings.StringsEn): String = when (section) {
    "summary" -> strings.heroCardWord
    "update" -> strings.updateButton
    "controls" -> strings.controlsWord
    "charge" -> strings.pebbleCharge
    "climate" -> strings.pebbleClimate
    "ai" -> strings.pebbleAi
    "info" -> strings.pebbleCarInfo
    "location" -> strings.pebbleLocation
    "trips" -> strings.pebbleTrips
    "diagnostics" -> strings.pebbleDiagnostics
    else -> section.replaceFirstChar { it.uppercase() }
}

/** The pebbles that can be pinned to the hot seat: the movable ones this car actually has. */
internal fun pinnablePebbles(v: Vehicle, state: UiState): List<String> =
    state.sectionsFor(v).filter { it !in setOf("summary", "update", "controls") && state.isSectionAvailable(v, it) }

@Composable
private fun CarOrderControl(state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        state.vehicles.forEachIndexed { i, v ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DsText("${i + 1}. ${v.name}", role = DsTextRole.Secondary, modifier = Modifier.weight(1f))
                MorphIconButton(
                    onClick = { vm.reorderVehicles(state.vehicles.toMutableList().also { it.add(i - 1, it.removeAt(i)) }) },
                    enabled = i > 0,
                    description = strings.moveCarUpTpl.replace("%1\$s", v.name),
                ) { com.bloo.uicommon.BlooIcon(Icons.Filled.KeyboardArrowUp, size = com.bloo.uicommon.IconSize.Standard, description = strings.moveCarUpTpl.replace("%1\$s", v.name)) }
                MorphIconButton(
                    onClick = { vm.reorderVehicles(state.vehicles.toMutableList().also { it.add(i + 1, it.removeAt(i)) }) },
                    enabled = i < state.vehicles.lastIndex,
                    description = strings.moveCarDownTpl.replace("%1\$s", v.name),
                ) { com.bloo.uicommon.BlooIcon(Icons.Filled.KeyboardArrowDown, size = com.bloo.uicommon.IconSize.Standard, description = strings.moveCarDownTpl.replace("%1\$s", v.name)) }
            }
        }
    }
}

@Composable
private fun CustomPaletteControl(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        if (appearance.customPalettes.isEmpty()) {
            DsCaption(strings.noCustomPalettesYet)
        } else {
            ChoicePicker(
                options = listOf(SegmentOption("", strings.builtinPaletteOption, null)) + appearance.customPalettes.map { SegmentOption(it.id, it.name, null) },
                selectedKey = appearance.activeCustomPaletteId.orEmpty(),
                onSelect = { key -> vm.setActiveCustomPaletteId(key.ifEmpty { null }) },
            )
        }
    }
}

@Composable
private fun PinnedPebbleControl(v: Vehicle, state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val pinned = state.hotspotSections[v.vin]
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        ChoicePicker(
            options = listOf(SegmentOption("", strings.noneOption, null)) + pinnablePebbles(v, state).map { SegmentOption(it, sectionLabel(it, strings), null) },
            selectedKey = pinned.orEmpty(),
            // setHotspot toggles: "None" unpins the pinned pebble, and a pebble is pinned only when it is not already.
            onSelect = { key -> if (key.isEmpty()) pinned?.let { vm.setHotspot(v, it) } else if (pinned != key) vm.setHotspot(v, key) },
        )
    }
}

@Composable
private fun PebbleOrderControl(v: Vehicle, state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val order = state.sectionsFor(v).filter { state.isSectionAvailable(v, it) }
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        DsText(order.joinToString(" · ") { sectionLabel(it, strings) }, role = DsTextRole.Secondary)
        DsButton(
            strings.resetDefaultOrder,
            enabled = state.sectionOrders[v.vin] != null && state.sectionOrders[v.vin] != DEFAULT_SECTIONS,
            onClick = { vm.setSectionOrder(v, DEFAULT_SECTIONS) },
        )
    }
}

@Composable
private fun CollapsedPebblesControl(v: Vehicle, state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val sections = state.sectionsFor(v).filter { it != "summary" && state.isSectionAvailable(v, it) }
    val open = sections.count { state.isPebbleExpanded(v.vin, it) }
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        StatusRow(strings.openPebblesRow, strings.openCountTpl.replace("%1\$s", open.toString()).replace("%2\$s", sections.size.toString()))
        ExpressiveButtonGroup(spacing = GapRow) {
            DsButton(strings.collapseAllButton, onClick = {
                sections.filter { state.isPebbleExpanded(v.vin, it) }.forEach { vm.togglePebble(v, it) }
            })
            DsButton(strings.expandAllButton, onClick = {
                sections.filter { !state.isPebbleExpanded(v.vin, it) }.forEach { vm.togglePebble(v, it) }
            })
        }
    }
}

@Composable
private fun CarPhotoControl(v: Vehicle, state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val imageUrlsNow by vm.imageUrls.collectAsStateWithLifecycle()
    val hasPhoto = !imageUrlsNow[v.vin].isNullOrBlank()
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        StatusRow(strings.photoGroup, if (hasPhoto) strings.customPhotoSet else strings.usingDefaultPhoto)
        CarPhotoButtons(hasPhoto, onPick = { vm.requestPhotoPick(v.vin) }, onClear = { vm.setVehicleImage(v.vin, "") })
        CarPictureButton(v, imageUrlsNow[v.vin], vm)
    }
}

/** The car photo's two actions, shared by the car settings card and settings search: choose (or change) and clear. */
@Composable
internal fun CarPhotoButtons(hasPhoto: Boolean, onPick: () -> Unit, onClear: () -> Unit) {
    // A group, not a plain Row: the buttons share the row's width and press against each other.
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    ExpressiveButtonGroup(spacing = GapRow) {
        DsButton(if (hasPhoto) strings.changePhotoAction else strings.choosePhotoAction, onClick = onPick)
        if (hasPhoto) DsButton(strings.clearDesc, onClick = onClear, tone = DsButtonTone.Deny)
    }
}
