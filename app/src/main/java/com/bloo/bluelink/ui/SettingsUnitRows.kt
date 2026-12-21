package com.bloo.bluelink.ui

import com.bloo.bluelink.data.setDistanceUnit
import com.bloo.bluelink.data.setHandMode
import com.bloo.bluelink.data.setTempUnit
import com.bloo.bluelink.data.setUnitSystem
import com.bloo.uicommon.segmentsOf
import androidx.compose.runtime.Composable
import com.bloo.bluelink.data.SettingsStore
import com.bloo.uicommon.SettingsSegmentedRow

/** The unit pickers, defined once for the Look card and for Settings search. */
@Composable
internal fun UnitSystemRow(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    SettingsSegmentedRow(
        label = strings.unitsLabel,
        options = segmentsOf("imperial" to strings.unitImperial, "metric" to strings.unitMetric),
        selectedKey = appearance.unitSystem,
        onSelect = { vm.persist { setUnitSystem(it) } },
    )
}

@Composable
internal fun HandModeRow(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    SettingsSegmentedRow(
        label = strings.phoneHandLabel,
        options = segmentsOf("auto" to strings.autoOption, "right" to strings.handRight, "left" to strings.handLeft),
        selectedKey = appearance.handMode,
        onSelect = { vm.persist { setHandMode(it) } },
    )
}

@Composable
internal fun TempUnitRow(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    SettingsSegmentedRow(
        label = strings.temperature,
        options = segmentsOf("auto" to strings.autoOption, "f" to "°F", "c" to "°C"),
        selectedKey = appearance.tempUnit,
        onSelect = { vm.persist { setTempUnit(it) } },
    )
}

@Composable
internal fun DistanceUnitRow(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    SettingsSegmentedRow(
        label = strings.distanceMileageLabel,
        options = segmentsOf("auto" to strings.autoOption, "mi" to strings.milesOption, "km" to strings.kmOption),
        selectedKey = appearance.distanceUnit,
        onSelect = { vm.persist { setDistanceUnit(it) } },
    )
}
