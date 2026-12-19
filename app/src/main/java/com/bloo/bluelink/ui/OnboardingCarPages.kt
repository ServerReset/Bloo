package com.bloo.bluelink.ui

import com.bloo.uicommon.DsToggle

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.SectionDivider

import com.bloo.uicommon.innerGlassPanel
import com.bloo.uicommon.SettingsGroup


import com.bloo.uicommon.ToggleRow

import com.bloo.uicommon.SeatConfigRow

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.setPowertrain
import com.bloo.bluelink.data.setSeatFlag
import com.bloo.uicommon.GapSection

/**
 * Card 1 of a car: what powers it, which decides whether it shows a battery, a fuel gauge, or both.
 * Picking an option applies it straight away; there is no separate confirm step.
 */
@Composable
internal fun OnboardingPowertrainPage(vehicle: Vehicle, state: UiState, vm: AppViewModel) {
    // No intro line on the car cards: the card's summary already asks the question.
    PowertrainPicker(current = state.powertrainOf(vehicle)) { pt ->
        vm.setPowertrain(vehicle, pt)
    }
}


/**
 * The car's surround-view choice: limited trims, every car the brand has it on, or none. The default needs no answer.
 */
@Composable
internal fun OnboardingSurroundPage(vehicle: Vehicle, state: UiState, vm: AppViewModel) {
    SurroundViewPicker(current = state.surroundAccessOf(vehicle)) { a ->
        vm.setSurroundView(vehicle, a)
    }
}

/**
 * Card 3 of a car: which seats heat or cool, and whether the wheel heats, so the climate controls
 * match.
 */
@Composable
internal fun OnboardingClimatePage(vehicle: Vehicle, state: UiState, vm: AppViewModel) {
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
