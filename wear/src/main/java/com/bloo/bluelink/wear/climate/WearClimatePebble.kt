package com.bloo.bluelink.wear

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.MaterialTheme
import com.bloo.bluelink.data.FEEL_STEP_F
import com.bloo.bluelink.data.feelLabel
import com.bloo.uicommon.WearPebble
import com.bloo.uicommon.WearCenteredText
import com.bloo.uicommon.WearCaption
import com.bloo.uicommon.WearToggleRow
import com.bloo.uicommon.WearActionRow
import com.bloo.uicommon.AnimatedSlider
import kotlin.math.roundToInt
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.ComfortSwitches
import com.bloo.bluelink.data.anySeatOn
import com.bloo.bluelink.data.differsFromAuto
import com.bloo.bluelink.data.comfortRequest
import com.bloo.bluelink.data.comfortLevelsOf
import com.bloo.bluelink.data.degLabel
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.CarLabels
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.uicommon.AppIcons

/**
 * The car's climate in ONE pebble: smart climate (saying what it will set), then the phone's presets for this car,
 * or a stop while it runs. Starts go through the same path as a face tap ([requestCommand]).
 */
@Composable
internal fun WearClimatePebble(
    repo: WearSnapshotRepository,
    v: VehicleSnapshot,
    pending: Set<String>,
    requestCommand: ((() -> Unit)) -> Unit,
) {
    val presets by WearPresets.presets.collectAsStateWithLifecycle()
    val hints by WearSmartClimate.hints.collectAsStateWithLifecycle()
    LaunchedEffect(v.vin, v.lat, v.lon) { WearSmartClimate.refresh(v) }
    val saved = presets[v.vin].orEmpty()
    fun busy(action: String) = WearCommands.key(v.vin, action) in pending
    WearPebble(title = "Climate", icon = AppIcons.Climate) {
        if (v.climateOn == true) {
            WearActionRow(CarLabels.STOP_CLIMATE, icon = AppIcons.Close, pending = busy(CarAction.CLIMATE_OFF)) {
                requestCommand { repo.command(v.vin, CarAction.CLIMATE_OFF) }
            }
            return@WearPebble
        }
        WearClimateRows(
            smartSubtitle = hints[v.vin]?.let(WearSmartClimate::describe),
            saved = saved,
            smartPending = busy(CarAction.CLIMATE_SMART),
            presetPending = busy(CarAction.CLIMATE_ON),
            smallCaption = true,
            onSmart = { requestCommand { repo.command(v.vin, CarAction.CLIMATE_SMART) } },
            onPreset = { preset -> requestCommand { repo.command(v.vin, CarAction.CLIMATE_ON, preset.request) } },
        )
        // Colder, normal or hotter than the smart plan on the standard slider; it opens on normal. Set starts the car there and tells
        // smart climate how it felt.
        hints[v.vin]?.let { hint ->
            val context = LocalContext.current
            var feel by remember(hint.targetF) { mutableFloatStateOf(0f) }
            val step = feel.roundToInt().coerceIn(-1, 1)
            val target = hint.targetF + step * FEEL_STEP_F
            val fahrenheit = WearPresets.fahrenheit
            val scheme = MaterialTheme.colorScheme
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                WearCenteredText(feelLabel(step))
                WearCenteredText(degLabel(target.toString(), fahrenheit))
            }
            AnimatedSlider(
                value = feel,
                onValueChange = { feel = it },
                valueRange = -1f..1f,
                steps = 1,
                accent = scheme.primary,
                inactiveColor = scheme.onSurface.copy(alpha = com.bloo.uicommon.BlooGlass.Watch.SliderTrack),
                dotOnActive = scheme.onPrimary,
                dotOnInactive = scheme.onSurfaceVariant,
                enabled = !busy(CarAction.CLIMATE_ON),
            )
            // Seats, wheel and defrost, switched on or off from the smart choice, for what the car has. Only what the car has is shown.
            val c = hint.comfort
            val caps = WearClimateChoices.comfortCapsFor(v.vin)
            var seatsOn by remember(hint.targetF, hint.mode, c) { mutableStateOf(c?.anySeatOn == true) }
            var wheelOn by remember(hint.targetF, hint.mode, c) { mutableStateOf(c?.wheel?.isOn == true) }
            var defrostOn by remember(hint.targetF, hint.mode, c) { mutableStateOf(c?.defrost == true) }
            if (caps.hasSeats) WearToggleRow("Seats", icon = null, checked = seatsOn, description = "Heat or cool the seats") { seatsOn = it }
            if (caps.wheel) WearToggleRow("Wheel", icon = null, checked = wheelOn, description = "Warm the steering wheel") { wheelOn = it }
            WearToggleRow("Defrost", icon = null, checked = defrostOn, description = "Clear the glass") { defrostOn = it }

            WearActionRow(
                label = "Set",
                icon = AppIcons.SmartClimate,
                enabled = !busy(CarAction.CLIMATE_ON),
                onClick = {
                    WearClimateChoices.recordFeedback(context, v.vin, hint.ambientF, step * FEEL_STEP_F)
                    val base = presets[v.vin].orEmpty().firstOrNull()?.request
                    val start = base ?: ClimateRequest(tempF = target, defrost = false, durationMinutes = 10)
                    // What the switches say, as the car is to be set: the same rule the phone uses.
                    val request = comfortRequest(
                        start, target, hint.mode, c, caps,
                        ComfortSwitches(seats = seatsOn, wheel = wheelOn, defrost = defrostOn),
                    )
                    // A start that differs from the smart choice teaches the watch what the person wanted, and the phone too.
                    if (c != null && differsFromAuto(request, c, hint.mode, target)) {
                        WearClimateChoices.recordComfortChoice(context, v.vin, hint.mode, comfortLevelsOf(request, hint.mode))
                    }
                    requestCommand { repo.command(v.vin, CarAction.CLIMATE_ON, request) }
                },
            )
        }
    }
}

/**
 * The rows every climate list on the watch shows: smart climate saying what it will set, then each of the phone's presets
 * saying what it sets, or a caption when there are none. The details page and the climate picker differ only in what a press does.
 */
@Composable
internal fun WearClimateRows(
    smartSubtitle: String?,
    saved: List<ClimatePreset>,
    smartPending: Boolean = false,
    presetPending: Boolean = false,
    smallCaption: Boolean = false,
    onSmart: () -> Unit,
    onPreset: (ClimatePreset) -> Unit,
) {
    WearActionRow(
        label = CarLabels.SMART_CLIMATE, description = smartSubtitle ?: "For the weather at the car",
        icon = AppIcons.SmartClimate, pending = smartPending, onClick = onSmart,
    )
    saved.forEach { preset ->
        WearActionRow(
            label = preset.name,
            description = WearPresets.detail(preset.request),
            icon = AppIcons.Thermostat,
            pending = presetPending,
        ) { onPreset(preset) }
    }
    if (saved.isEmpty()) {
        val text = "Presets from your phone show here."
        if (smallCaption) WearCaption(text, small = true) else WearCaption(text)
    }
}
