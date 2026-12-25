package com.bloo.bluelink.wear

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.Text
import com.bloo.bluelink.data.VehicleSnapshot

/**
 * The climate presets as a scrolling list: smart climate first (the temperature the weather at the car calls for), then every
 * preset saved on the phone for this car, each with what it sets. A tap hands back its key -- [WearFaceControls.CLIMATE_SMART_KEY]
 * or "preset:" and the id -- and the caller decides what that means: assign it to a face quarter, or start it now.
 */
@Composable
internal fun WearClimateList(car: VehicleSnapshot, title: String, onPick: (String) -> Unit, onBack: () -> Unit) {
    val presets by WearPresets.presets.collectAsStateWithLifecycle()
    val hints by WearSmartClimate.hints.collectAsStateWithLifecycle()
    LaunchedEffect(car.vin, car.lat, car.lon) { WearSmartClimate.refresh(car) }
    val saved = presets[car.vin].orEmpty()
    WearBackable(onBack) {
        WearListScreen {
            item(key = "title") {
                ListHeader { Text(title, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
            }
            // The same rows as the details page's Climate section: smart climate saying what it will set, then each preset
            // saying what it sets.
            item(key = "climate") {
                // Centred: a row that shrinks to the curve shrinks about its own middle, which must be the screen's.
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    WearClimateRows(
                        smartSubtitle = hints[car.vin]?.let(WearSmartClimate::describe),
                        saved = saved,
                        onSmart = { onPick(WearFaceControls.CLIMATE_SMART_KEY) },
                        onPreset = { preset -> onPick(WearFaceControls.PRESET_PREFIX + preset.id) },
                    )
                }
            }
        }
    }
}
