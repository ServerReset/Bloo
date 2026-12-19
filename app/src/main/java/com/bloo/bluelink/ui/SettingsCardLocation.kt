package com.bloo.bluelink.ui

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsButtonTone
import com.bloo.uicommon.DsActionList

import com.bloo.uicommon.IconLeadRow



import com.bloo.uicommon.BlooTextField

import com.bloo.bluelink.design.DsCard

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
    DsCard(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.pebbleLocation, Icons.Filled.LocationOn, vm, status = place ?: com.bloo.bluelink.ui.strings.LocalBlooStrings.current.deviceLocationStatus) {
        WeatherPlaceControls(appearance, vm)
    }
}

/**
 * The weather-place controls, defined once for the Location card and for Settings search: the
 * current place (with Clear), a field to set another, and "My location" to follow the device.
 */
@Composable
internal fun WeatherPlaceControls(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val place = appearance.weatherLabel
    var query by remember { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.useDeviceLocationForWeather() else vm.reportError(strings.locationDeniedMsg)
    }
    Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
        if (place == null) {
            DsText(strings.followsDeviceCaption, role = DsTextRole.Caption)
        } else {
            IconLeadRow(
                Icons.Filled.LocationOn,
                tint = MaterialTheme.colorScheme.primary,
                title = place,
                subtitle = strings.weatherPlaceSubtitle,
                trailing = { DsButton(strings.clearDesc, onClick = { vm.clearWeatherLocation() }, fillOnPress = false, tone = DsButtonTone.Deny) },
            )
        }
        BlooTextField(
            value = query,
            onValueChange = { query = it },
            label = { DsText(strings.cityOrPlaceLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        )
        DsActionList(actions = buildList {
            add(UiAction(strings.setPlaceAction, icon = Icons.Filled.Place, emphasis = ButtonEmphasis.Confirm, enabled = query.isNotBlank(), onClick = { vm.setWeatherPlace(query); query = "" }))
            add(UiAction(strings.myLocationAction, icon = Icons.Filled.MyLocation, onClick = { permission.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) }))
        })
    }
}
