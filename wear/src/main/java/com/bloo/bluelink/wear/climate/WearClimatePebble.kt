package com.bloo.bluelink.wear

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.Slider
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import com.bloo.bluelink.data.FEEL_STEP_F
import com.bloo.bluelink.data.feelLabel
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
import com.bloo.uicommon.fitRound

/**
 * The car's climate in ONE standard group: smart climate (saying what it will set), then the phone's presets for this car,
 * or a stop while it runs. Starts go through the same path as a face tap ([requestCommand]).
 */
@Composable
internal fun WearClimatePebble(
    repo: WearSnapshotRepository,
    v: VehicleSnapshot,
    pending: Set<String>,
    requestCommand: ((() -> Unit)) -> Unit,
    /** False where a card above already names the page. */
    heading: Boolean = true,
) {
    val presets by WearPresets.presets.collectAsStateWithLifecycle()
    val hints by WearSmartClimate.hints.collectAsStateWithLifecycle()
    LaunchedEffect(v.vin, v.lat, v.lon) { WearSmartClimate.refresh(v) }
    val saved = presets[v.vin].orEmpty()
    fun busy(action: String) = WearCommands.key(v.vin, action) in pending
    Column(verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.WearTightGap), horizontalAlignment = Alignment.CenterHorizontally) {
        if (heading) ListHeader(modifier = Modifier.fitRound()) { Text(LocalWearStrings.current.groupClimate) }
        if (v.climateOn == true) {
            Button(
                onClick = { requestCommand { repo.command(v.vin, CarAction.CLIMATE_OFF) } },
                modifier = Modifier.fitRound(),
                label = { Text(LocalWearStrings.current.stopClimateWord) },
                icon = { Icon(AppIcons.Close, contentDescription = null) },
            )
            return@Column
        }
        WearClimateRows(
            smartSubtitle = hints[v.vin]?.let(WearSmartClimate::describe),
            saved = saved,
            smartPending = busy(CarAction.CLIMATE_SMART),
            presetPending = busy(CarAction.CLIMATE_ON),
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
            Row(Modifier.fillMaxWidth().fitRound().padding(horizontal = com.bloo.uicommon.BlooSize.WearContentPadH), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(feelLabel(step), style = MaterialTheme.typography.bodySmall)
                Text(degLabel(target.toString(), fahrenheit), style = MaterialTheme.typography.bodySmall)
            }
            Slider(
                value = feel,
                onValueChange = { feel = it },
                valueRange = -1f..1f,
                steps = 1,
                modifier = Modifier.fillMaxWidth().fitRound(),
                enabled = !busy(CarAction.CLIMATE_ON),
            )
            // Seats, wheel and defrost, switched on or off from the smart choice, for what the car has. Only what the car has is shown.
            val c = hint.comfort
            val caps = WearClimateChoices.comfortCapsFor(v.vin)
            var seatsOn by remember(hint.targetF, hint.mode, c) { mutableStateOf(c?.anySeatOn == true) }
            var wheelOn by remember(hint.targetF, hint.mode, c) { mutableStateOf(c?.wheel?.isOn == true) }
            var defrostOn by remember(hint.targetF, hint.mode, c) { mutableStateOf(c?.defrost == true) }
            if (caps.hasSeats) ComfortSwitch(LocalWearStrings.current.seatsWord, seatsOn) { seatsOn = it }
            if (caps.wheel) ComfortSwitch(LocalWearStrings.current.wheelWord, wheelOn) { wheelOn = it }
            ComfortSwitch(LocalWearStrings.current.defrostWord, defrostOn) { defrostOn = it }

            Button(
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
                modifier = Modifier.fitRound(),
                enabled = !busy(CarAction.CLIMATE_ON),
                label = { Text(LocalWearStrings.current.setWord) },
                icon = { Icon(AppIcons.SmartClimate, contentDescription = null) },
            )
        }
    }
}

/** A comfort switch as the standard toggle row. */
@Composable
private fun ComfortSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    SwitchButton(modifier = Modifier.fitRound(), checked = checked, onCheckedChange = onCheckedChange, label = { Text(label) })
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
    Button(
        onClick = onSmart,
        modifier = Modifier.fitRound(),
        enabled = !smartPending,
        label = { Text(LocalWearStrings.current.smartClimateWord) },
        icon = { Icon(AppIcons.SmartClimate, contentDescription = null) },
    )
    saved.forEach { preset ->
        Button(
            onClick = { onPreset(preset) },
            modifier = Modifier.fitRound(),
            enabled = !presetPending,
            label = { Text(preset.name) },
            icon = { Icon(AppIcons.Thermostat, contentDescription = null) },
        )
    }
    if (saved.isEmpty()) {
        Text(
            LocalWearStrings.current.presetsFromPhoneNote,
            modifier = Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.WearContentPadH, vertical = com.bloo.uicommon.BlooSize.WearTightGap),
            style = if (smallCaption) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
