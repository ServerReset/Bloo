package com.bloo.bluelink.ui

import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Image
import androidx.compose.runtime.mutableStateOf
import com.bloo.uicommon.DsCaption
import com.bloo.uicommon.GlassCardBackdrop

import com.bloo.uicommon.ChoicePicker

import com.bloo.bluelink.data.VehiclePlatform
import com.bloo.bluelink.data.SurroundViewAccess


import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsToggle
import com.bloo.uicommon.DsGroup

import com.bloo.uicommon.PebbleShell

import com.bloo.uicommon.SectionDivider

import com.bloo.uicommon.PanelTone
import com.bloo.uicommon.Notice
import com.bloo.uicommon.MilesField

import com.bloo.uicommon.LabeledField


import com.bloo.uicommon.PopVisible


import com.bloo.uicommon.StatusRow

import com.bloo.uicommon.SeatConfigRow

import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import com.bloo.bluelink.data.brand
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.climatePresets
import com.bloo.bluelink.data.setDefaultClimatePreset
import com.bloo.bluelink.data.setLastServiceMiles
import com.bloo.bluelink.data.setLicensePlate
import com.bloo.bluelink.data.setPowertrain
import com.bloo.bluelink.data.powertrainLabelFor
import com.bloo.bluelink.data.platformOverridable
import com.bloo.bluelink.data.setSeatFlag
import com.bloo.bluelink.data.setServiceIntervalMiles
import com.bloo.bluelink.data.settingsMode
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.MotionShort
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.SegmentOption

/** One reorderable car entry in Settings; tap to expand its setup + photo. */
@Composable
internal fun CarSettingsCard(
    v: Vehicle,
    state: UiState,
    vm: AppViewModel,
    expanded: Boolean,
    dragging: Boolean,
    modifier: Modifier,
    onToggle: () -> Unit,
    onPickPhoto: () -> Unit,
    collapsible: Boolean = true,
) {
    val seatMap by vm.seatConfigs.collectAsStateWithLifecycle()
    val headUnitsNow by vm.headUnitChoices.collectAsStateWithLifecycle()
    val serviceNow by vm.serviceInfo.collectAsStateWithLifecycle()
    val powerNow by vm.powertrains.collectAsStateWithLifecycle()
    val seats = seatMap[v.vin] ?: SeatConfig()
    val cardBg by androidx.compose.animation.animateColorAsState(
        if (dragging) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(MotionShort),
        label = "carCardBg",
    )
    PebbleShell(
        expanded = expanded,
        onToggle = onToggle,
        icon = AppIcons.DirectionsCar,
        title = v.name,
        modifier = modifier,
        summary = "${v.model} · ${powertrainLabelFor(v, powerNow)}",
        containerColor = cardBg,
        glassBackdrop = { shape, tint -> GlassCardBackdrop(shape, tint, ultra = com.bloo.uicommon.LocalGlassSettings.current.ultraGlass) },
        forceExpanded = !collapsible,
    ) {
        val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
        val context = androidx.compose.ui.platform.LocalContext.current
        val settingsModeNow by vm.settingsMode.collectAsStateWithLifecycle()
        val advanced = settingsModeNow == "advanced"
      var section by androidx.compose.runtime.saveable.rememberSaveable(v.vin) { mutableStateOf(0) }
      Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
        // In setup order: looks, identity, capabilities, automation, and service.
        CarSectionTiles(
            listOf(
                CarSection(strings.photoGroup, androidx.compose.material.icons.Icons.Filled.Image),
                CarSection(strings.carGroup, AppIcons.DirectionsCar),
                CarSection(strings.pebbleClimate, androidx.compose.material.icons.Icons.Filled.AcUnit),
                CarSection("AutoLock", AppIcons.Lock),
                CarSection(strings.serviceGroup, androidx.compose.material.icons.Icons.Filled.Build),
            ),
            selected = section,
            onSelect = { section = it },
        )
        androidx.compose.runtime.CompositionLocalProvider(com.bloo.uicommon.LocalGroupsFold provides false) {
        if (section == 0) DsGroup(strings.photoGroup) {
            val imageUrlsNow by vm.imageUrls.collectAsStateWithLifecycle()
            val storedImage = imageUrlsNow[v.vin]
            val hasPhoto = !storedImage.isNullOrBlank()
            // Clear of the photo by default for a cut-out, where text would cover the car; switchable for anything else.
            val textClearMap by vm.textClearPhotos.collectAsStateWithLifecycle()
            val textClear = textClearMap[v.vin] ?: (storedImage != null && isCutoutPhoto(storedImage))
            // A live preview of the hero as the car will show it (gradient included).
            val statusesNow by vm.statuses.collectAsStateWithLifecycle()
            HeroPhotoPreview(state, v, storedImage, LocalAppearance.current.metricDistance, status = statusesNow[v.vin], clearOfText = textClear)
            CarPhotoButtons(hasPhoto, onPick = onPickPhoto, onClear = { vm.setVehicleImage(v.vin, "") })
            CarPictureButton(v, storedImage, vm)
            DsToggle(
                strings.floatingPhoto,
                textClear,
                description = strings.floatingPhotoDesc,
            ) { vm.setTextClearPhoto(v, it) }
        }

        if (section == 1) DsGroup(strings.carGroup) {
            DsText(strings.powertrainLabel)
            PowertrainPicker(current = state.powertrainOf(v)) { pt -> vm.setPowertrain(v, pt) }
            // Always the person's to correct: Hyundai and Genesis US report a generation that can be wrong or missing, and Kia, Europe
            // and Canada report none (an older car, a 2023 EV6 say, has the earlier Gen5W unit).
            DsText(strings.headUnitLabel)
            DsCaption(
                if (v.platformOverridable) strings.headUnitReadCaption
                else strings.headUnitPickCaption,
            )
            // A binary hardware fact, so the expressive toggle group: the checked one morphs to its larger
            // shape (its shapes come from the theme's expressive scale), and tapping the current one is a no-op.
            Row(horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                listOf(VehiclePlatform.CCNC to "ccNC", VehiclePlatform.GEN5W to "Gen5W").forEach { (platform, label) ->
                    ToggleButton(
                        checked = state.platformOf(v) == platform,
                        onCheckedChange = { checked -> if (checked) vm.setHeadUnit(v, platform) },
                        modifier = Modifier.weight(1f),
                    ) { Text(label) }
                }
            }
            // Surround view is a brand feature (see BrandCapabilities); the choice then decides per car, by trim.
            if (v.brand.capabilities.surroundView) {
                DsText(strings.surroundView)
                DsCaption(strings.surroundViewCaption)
                // Only when it matters: a quiet panel, not a paragraph every car carries.
                if (state.isGen5WEffective(v, headUnitsNow)) {
                    Notice(strings.surroundNeedsCcNc, PanelTone.Subtle)
                }
                val surroundNow by vm.surroundUi.collectAsStateWithLifecycle()
                if (surroundNow.refused[v.vin] == true) {
                    Notice(strings.surroundRefusedRetry, PanelTone.Alert)
                }
                SurroundViewPicker(current = surroundNow.access[v.vin] ?: com.bloo.bluelink.data.SurroundViewAccess.AUTO) { a -> vm.setSurroundView(v, a) }
            }
        }

        if (section == 2) DsGroup(strings.pebbleClimate, description = strings.climateGroupDesc) {
            SeatPositions.forEach { pos ->
                SeatConfigRow(seatPositionLabel(pos, strings), pos.heat(seats), pos.cool(seats),
                    { vm.setSeatFlag(v, pos.heatKey, it) }, { vm.setSeatFlag(v, pos.coolKey, it) },
                    heatLabel = strings.heatChip, coolLabel = strings.coolChip)
            }
            DsToggle(strings.heatedSteeringWheel, seats.steeringWheel) { vm.setSeatFlag(v, "sw", it) }
            PopVisible(visible = advanced) {
                Column {
                    SectionDivider()
                    Spacer(Modifier.height(GapRow))
                    DsText(strings.startRunsLabel)
                    val carPresets by vm.climatePresets.collectAsStateWithLifecycle()
                    val carPresetsOfVin = carPresets[v.vin].orEmpty()
                    val startOptions = buildList {
                        add(SegmentOption("smart", strings.smartOption, null))
                        carPresetsOfVin.forEach { p -> add(SegmentOption(p.id, p.name, null)) }
                    }
                    val defaultPresetsNow by vm.defaultClimatePresets.collectAsStateWithLifecycle()
                    val startKey = defaultPresetsNow[v.vin] ?: "smart"
                    val pickStart: (String) -> Unit = { key -> vm.setDefaultClimatePreset(v.vin, key.takeIf { it != "smart" }) }
                    // Side by side while every name fits, a list once they would not (#18): the picker decides.
                    ChoicePicker(options = startOptions, selectedKey = startKey, onSelect = pickStart)
                    // The climate card's smart panel: off leaves its presets and controls (all cars).
                    DsToggle(strings.smartClimatePanel, LocalAppearance.current.showSmartClimate) { vm.setShowSmartClimate(it) }
                }
            }
        }

        if (section == 3) AutoLockSettingsGroup(v, vm, gen5w = state.isGen5WEffective(v, headUnitsNow))

        // Service shows in Simple mode too (it feeds the "service due" alert); only VIN and plate stay advanced.
        if (section == 4) DsGroup(if (advanced) strings.sectionServiceIdentity else strings.serviceGroup) {
            Row(horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                MilesField(serviceNow.lastService[v.vin], strings.lastServiceMi, Modifier.weight(1f)) {
                    vm.setLastServiceMiles(v.vin, it)
                }
                MilesField(serviceNow.interval[v.vin], strings.intervalMi, Modifier.weight(1f)) {
                    vm.setServiceIntervalMiles(v.vin, it)
                }
            }
            if (advanced) {
                SectionDivider()
                SelectionContainer { StatusRow(strings.rowVin, v.vin) }
                // The link another device can open: shares what the deep-link filters accept.
                com.bloo.uicommon.MorphTextButton(strings.shareAction, onClick = {
                    shareCarLink(context, v.vin, v.name)
                })
                LabeledField(serviceNow.plates[v.vin] ?: "", { vm.setLicensePlate(v.vin, it) }, strings.licencePlateLabel)
            }
        }
        }
      }
    }
}

