package com.bloo.bluelink.ui

import com.bloo.uicommon.IconLeadRow

import com.bloo.bluelink.design.DsButtonTone

import com.bloo.bluelink.design.DsButton

import com.bloo.uicommon.BlooTextField

import com.bloo.bluelink.design.DsActionList
import com.bloo.bluelink.design.DsCard
import com.bloo.bluelink.design.DsText
import com.bloo.bluelink.design.DsTextRole

import com.bloo.uicommon.UiAction
import com.bloo.uicommon.ActionButtons
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.ImeAction
import com.bloo.bluelink.data.SettingsStore
import kotlinx.coroutines.launch
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.MorphActionButton

/** The "Location" card: the place weather and "my location" follow. */
@Composable
internal fun LocationCardContent(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    val place = appearance.weatherLabel
    DsCard("Location", Icons.Filled.LocationOn, vm, status = place ?: "Device location") {
        WeatherPlaceControls(appearance, vm)
    }
}

/**
 * The weather-place controls, defined once for the Location card and for Settings search: the
 * current place (with Clear), a field to set another, and "My location" to follow the device.
 */
@Composable
internal fun WeatherPlaceControls(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    val place = appearance.weatherLabel
    var query by remember { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.useDeviceLocationForWeather() else vm.reportError("Location permission denied. Type a place instead")
    }
    Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
        if (place == null) {
            DsText("Follows your device until you set a place below.", role = DsTextRole.Caption)
        } else {
            IconLeadRow(
                Icons.Filled.LocationOn,
                tint = MaterialTheme.colorScheme.primary,
                title = place,
                subtitle = "Weather and the map use this place",
                trailing = { DsButton("Clear", onClick = { vm.clearWeatherLocation() }, fillOnPress = false, tone = DsButtonTone.Deny) },
            )
        }
        BlooTextField(
            value = query,
            onValueChange = { query = it },
            label = { DsText("City or place") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        )
        DsActionList(actions = buildList {
            add(UiAction("Set place", icon = Icons.Filled.Place, emphasis = ButtonEmphasis.Confirm, enabled = query.isNotBlank(), onClick = { vm.setWeatherPlace(query); query = "" }))
            add(UiAction("My location", icon = Icons.Filled.MyLocation, onClick = { permission.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) }))
        })
    }
}
