package com.bloo.bluelink.wear

import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.uicommon.AppIcons

import com.bloo.uicommon.RevealText
import com.bloo.uicommon.fitRound

/**
 * The car's state: the battery or engine and range up top, then a card for each thing it is doing now and for charging. Each is
 * shown only when the car reports it. One list item each, so they morph at the edges and only what is near the screen is built.
 */
internal fun TransformingLazyColumnScope.wearStatusItems(v: VehicleSnapshot, strings: WearStrings, spec: TransformationSpec) {
    val facts = WearCarFacts.status(v, strings = strings).toMap()
    val battery = facts["Battery"]
    if (battery != null) {
        item(key = "hero") { WearHeroCard(battery, facts["Range"]?.let { strings.rangeCaptionTpl.replace("%1\$s", it) }, v.percent, spec) }
    } else {
        facts["Engine"]?.let { engine -> item(key = "hero") { WearHeroCard(engine, strings.factEngine, null, spec) } }
    }
    fun cards(header: String, keys: List<String>) {
        val shown = keys.mapNotNull { key -> facts[key]?.let { key to it } }
        if (shown.isEmpty()) return
        item(key = "header-$header") { ListHeader(Modifier.transformedHeight(this, spec), transformation = SurfaceTransformation(spec)) { Text(header) } }
        shown.forEach { (key, value) ->
            item(key = key) {
                val tone = when {
                    key == "Doors" && v.locked == false -> FactTone.Warning
                    key == "Climate" && v.climateOn == true -> FactTone.Active
                    key == "Charging" && v.charging == true -> FactTone.Active
                    else -> FactTone.Plain
                }
                WearFactCard(factIcon(key, v.locked), factLabel(key, strings), value, spec, tone)
            }
        }
    }
    cards(strings.nowHeader, listOf("Doors", "Climate", "Moving"))
    cards(strings.notifChargingWord, listOf("Charging", "Charge limit"))
}

/**
 * The car's upkeep and the data behind it: the next service leads, then the odometer and plate, then how fresh the reading is and
 * the Refresh button. The watch does not show where the car is.
 */
internal fun TransformingLazyColumnScope.wearCareItems(
    v: VehicleSnapshot,
    updated: String?,
    stale: Boolean,
    refreshing: Boolean,
    canRefresh: Boolean,
    onRefresh: () -> Unit,
    strings: WearStrings,
    spec: TransformationSpec,
) {
    val care = WearCarFacts.care(v, strings = strings).toMap()
    val service = care["Service"]
    // Each part only with something in it: a car that has reported nothing showed a bare "odometer" and an empty box.
    val hero = service ?: care["Odometer"]
    if (hero != null) item(key = "hero") { WearHeroCard(hero, if (service != null) strings.serviceCaption else strings.odometerCaption, null, spec) }
    // The figure already leading the page is not said again under it.
    listOfNotNull("Odometer".takeIf { service != null }, "Plate").forEach { key ->
        care[key]?.let { value -> item(key = key) { WearFactCard(factIcon(key, null), factLabel(key, strings), value, spec) } }
    }
    if (hero == null && care.isEmpty() && !refreshing && updated == null && !canRefresh) {
        item(key = "empty") {
            Text(
                strings.mileageEmptyText,
                modifier = Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.WearContentPadH),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
    if (refreshing || updated != null) {
        item(key = "Updated") {
            WearFactCard(
                factIcon("Updated", null), strings.updatedWord, if (refreshing) strings.refreshingWord else updated.orEmpty(), spec,
                if (stale && !refreshing) FactTone.Warning else FactTone.Plain,
            )
        }
    }
    if (canRefresh) {
        item(key = "refresh") {
            Button(
                onClick = onRefresh,
                modifier = Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.WatchListInset).transformedHeight(this, spec),
                transformation = SurfaceTransformation(spec),
                label = { Text(strings.refreshWord) },
                icon = { Icon(AppIcons.Refresh, contentDescription = null) },
            )
        }
    }
}


/** A canonical fact key's display word (the keys stay English for lookup). */
internal fun factLabel(key: String, strings: WearStrings): String = when (key) {
    "Battery" -> strings.factBattery
    "Range" -> strings.factRange
    "Doors" -> strings.factDoors
    "Climate" -> strings.groupClimate
    "Charging" -> strings.notifChargingWord
    "Charge limit" -> strings.factChargeLimit
    "Engine" -> strings.factEngine
    "Moving" -> strings.factMoving
    "Odometer" -> strings.factOdometer
    "Plate" -> strings.factPlate
    "Service" -> strings.factService
    else -> key
}
