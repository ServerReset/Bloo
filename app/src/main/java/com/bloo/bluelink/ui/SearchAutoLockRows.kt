package com.bloo.bluelink.ui

import com.bloo.uicommon.DsToggle


import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bloo.bluelink.autolock.AutoLockConfig
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.autoLockConfig
import com.bloo.bluelink.data.setAutoLockConfig
import com.bloo.uicommon.BlooSlider
import kotlin.math.roundToInt

// --- AutoLock controls surfaced as search results ---

/** One AutoLock toggle, as a search result. */
@Composable
internal fun AutoLockSearchToggle(
    v: Vehicle,
    vm: AppViewModel,
    label: String,
    checked: (AutoLockConfig) -> Boolean,
    update: (AutoLockConfig, Boolean) -> AutoLockConfig,
    /** The line under the switch, saying what it does (a bare "Dry run" in search said nothing, #19). */
    description: ((AutoLockConfig) -> String)? = null,
) {
    var config by remember(v.vin) { mutableStateOf<AutoLockConfig?>(null) }
    LaunchedEffect(v.vin) { config = vm.autoLockConfig(v.vin) }
    val current = config ?: return
    DsToggle(label, checked(current), description = description?.invoke(current)) { value ->
        val updated = update(current, value)
        config = updated
        vm.setAutoLockConfig(v.vin, updated)
    }
}

/**
 * AutoLock's grace period as a search result: the same slider the AutoLock card shows, loaded and
 * saved the same way.
 */
@Composable
internal fun AutoLockGraceSearchRow(v: Vehicle, vm: AppViewModel) {
    var config by remember(v.vin) { mutableStateOf<AutoLockConfig?>(null) }
    LaunchedEffect(v.vin) { config = vm.autoLockConfig(v.vin) }
    val current = config ?: return
    BlooSlider(
        label = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.gracePeriodLabel,
        lowerTpl = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.lowerTpl,
        raiseTpl = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.raiseTpl,
        valueWord = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.valueWord,
        value = current.graceSeconds.toFloat(),
        valueRange = 10f..120f,
        steps = 10,
        readout = { "${it.roundToInt()}s" },
        snap = { it.roundToInt().toFloat() },
        onValueSettled = {
            val updated = current.copy(graceSeconds = it.roundToInt())
            config = updated
            vm.setAutoLockConfig(v.vin, updated)
        },
    )
}
