package com.bloo.bluelink.ui






import com.bloo.uicommon.DsSegmented









import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Power
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.bloo.bluelink.data.Powertrain
import com.bloo.bluelink.data.SettingsStore
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.SegmentOption
import com.bloo.bluelink.data.SurroundViewAccess
import com.bloo.uicommon.SettingsSegmentedRow

/** One option in a [DsSegmented] control; re-exported from :uicommon. */
typealias SegmentOption = SegmentOption

/**
 * A [DsSegmented] over every entry of an enum: the option key is the enum's name, so call sites
 * state only labels and icons.
 */
@Composable
internal fun <T : Enum<T>> EnumSegmented(
    entries: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    icon: (T) -> ImageVector? = { null },
) {
    // An icon per option (Gas/Hybrid/PHEV/EV) instead of text-only segments -- a quick visual
    // "shape" for each choice, not just a label to read.
    DsSegmented(
        options = entries.map { SegmentOption(it.name, label(it), icon(it)) },
        selectedKey = selected.name,
        onSelect = { key -> entries.firstOrNull { it.name == key }?.let(onSelect) },
    )
}

/** Which generation of head unit a car has. */
@Composable
internal fun HeadUnitPicker(current: com.bloo.bluelink.data.VehiclePlatform, onSelect: (com.bloo.bluelink.data.VehiclePlatform) -> Unit) = EnumSegmented(
    listOf(com.bloo.bluelink.data.VehiclePlatform.CCNC, com.bloo.bluelink.data.VehiclePlatform.GEN5W), current, onSelect = onSelect,
    label = { if (it == com.bloo.bluelink.data.VehiclePlatform.CCNC) "ccNC" else "Gen5W" },
)

/** A car's powertrain (Gas/Hybrid/PHEV/EV), an icon per option. */
@Composable
internal fun PowertrainPicker(current: Powertrain, onSelect: (Powertrain) -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    EnumSegmented(
        Powertrain.entries, current, onSelect = onSelect,
        label = { when (it) { Powertrain.GAS -> strings.powertrainGas; Powertrain.HYBRID -> strings.powertrainHybrid; Powertrain.PHEV -> strings.powertrainPhev; Powertrain.EV -> strings.powertrainEv } },
        icon = { when (it) { Powertrain.GAS -> Icons.Filled.LocalGasStation; Powertrain.HYBRID -> AppIcons.Bolt; Powertrain.PHEV -> Icons.Filled.Power; Powertrain.EV -> Icons.Filled.FlashOn } },
    )
}


/** Which cars show the surround-view features: limited ccNC trims (the default), every car the brand has them on, or none. */
@Composable
internal fun SurroundViewPicker(current: SurroundViewAccess, onSelect: (SurroundViewAccess) -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    EnumSegmented(
        SurroundViewAccess.entries, current, onSelect = onSelect,
        label = { when (it) {
            SurroundViewAccess.AUTO -> strings.surroundLimitedTrims
            SurroundViewAccess.ON -> strings.surroundAlways
            SurroundViewAccess.OFF -> strings.off
        } },
    )
}

/**
 * The Display card's "Appearance" segmented row, shared with the Settings search entry and
 * onboarding.
 */
@Composable
fun ThemeModeSegmentedRow(appearance: SettingsStore.Appearance, modifier: Modifier = Modifier, onSelect: (ThemeMode) -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    SettingsSegmentedRow(
        label = strings.appearanceLabel,
        options = ThemeMode.entries.map { mode ->
            SegmentOption(mode.name, when (mode) {
                ThemeMode.SYSTEM -> strings.themeSystem
                ThemeMode.LIGHT -> strings.themeLight
                ThemeMode.DARK -> strings.themeDark
            }, null)
        },
        selectedKey = appearance.themeMode.name,
        modifier = modifier,
        onSelect = { onSelect(ThemeMode.valueOf(it)) },
    )
}
