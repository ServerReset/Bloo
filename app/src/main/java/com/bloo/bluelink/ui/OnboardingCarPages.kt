package com.bloo.bluelink.ui

import com.bloo.uicommon.LocalGroupsFold
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsText
import com.bloo.uicommon.AppIcons
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.Icons
import com.bloo.uicommon.DsToggle

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.SectionDivider

import com.bloo.uicommon.innerGlassPanel
import com.bloo.uicommon.SettingsGroup



import com.bloo.uicommon.SeatConfigRow

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.setPowertrain
import com.bloo.bluelink.data.setSeatFlag
import com.bloo.uicommon.GapSection

/**
 * Everything one car needs, on one card: a tile each for what powers it, its cameras where the brand has them, its seats and
 * AutoLock, with the chosen one below. Each choice applies as it is made, and every default is usable, so Next is never blocked.
 */
@Composable
internal fun OnboardingCarPage(vehicle: Vehicle, state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val parts = buildList {
        add(CarPart.Power to CarSection(strings.powertrainLabel, AppIcons.Bolt))
        if (vehicle.brand.capabilities.surroundView) add(CarPart.Cameras to CarSection(strings.surroundView, Icons.Filled.PhotoCamera))
        add(CarPart.Seats to CarSection(strings.pebbleClimate, Icons.Filled.AcUnit))
        add(CarPart.AutoLock to CarSection("AutoLock", AppIcons.Lock))
    }
    var chosen by rememberSaveable(vehicle.vin) { mutableStateOf(0) }
    val part = parts[chosen.coerceIn(parts.indices)].first
    CarSectionTiles(parts.map { it.second }, selected = chosen, onSelect = { chosen = it })
    CompositionLocalProvider(LocalGroupsFold provides false) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            when (part) {
                CarPart.Power -> {
                    DsText(strings.powertrainSummary, role = DsTextRole.Muted)
                    PowertrainPicker(current = state.powertrainOf(vehicle)) { pt -> vm.setPowertrain(vehicle, pt) }
                }
                CarPart.Cameras -> {
                    DsText(strings.surroundSummary, role = DsTextRole.Muted)
                    SurroundViewPicker(current = state.surroundAccessOf(vehicle)) { a -> vm.setSurroundView(vehicle, a) }
                }
                CarPart.Seats -> {
                    DsText(strings.climateSummary, role = DsTextRole.Muted)
                    CarSeats(vehicle, vm)
                }
                CarPart.AutoLock -> AutoLockSettingsGroup(vehicle, vm, state.isGen5WEffective(vehicle))
            }
        }
    }
}

private enum class CarPart { Power, Cameras, Seats, AutoLock }

/** Which seats heat or cool, and whether the wheel heats, so the climate controls match. */
@Composable
private fun CarSeats(vehicle: Vehicle, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val seatMap by vm.seatConfigs.collectAsStateWithLifecycle()
    val sc = seatMap[vehicle.vin] ?: SeatConfig()
    // innerGlassPanel(GapSection) and a 0.5 divider, matching the alerts list and SettingsGroup.
    Column(Modifier.fillMaxWidth().innerGlassPanel(GapSection)) {
        SeatPositions.forEachIndexed { i: Int, pos: SeatPosition ->
            if (i > 0) SectionDivider()
            SeatConfigRow(
                seatPositionLabel(pos, strings),
                pos.heat(sc),
                pos.cool(sc),
                onHeat = { enabled: Boolean -> vm.setSeatFlag(vehicle, pos.heatKey, enabled) },
                onCool = { enabled: Boolean -> vm.setSeatFlag(vehicle, pos.coolKey, enabled) },
                heatLabel = strings.heatChip, coolLabel = strings.coolChip,
            )
        }
    }
    DsToggle(strings.heatedSteeringWheel, sc.steeringWheel) { vm.setSeatFlag(vehicle, "sw", it) }
}
