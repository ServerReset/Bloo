package com.bloo.bluelink.wear

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.Text
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.uicommon.AppIcons

import com.bloo.uicommon.RevealText
import com.bloo.uicommon.fitRound
import com.bloo.uicommon.rememberRelativeTime

/**
 * The one number a page is about, large, with what it measures under it: the way the face shows the charge. Each page leads with one, so
 * the wearer reads the car's main figure first and the rest of the page after it.
 */
@Composable
internal fun WearHero(value: String, caption: String?, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.WatchListInset).fitRound(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RevealText(
            value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        if (!caption.isNullOrBlank()) {
            Text(
                caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** One fact, in the standard type scale, centred so it fits the round display. */
@Composable
private fun WearFact(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color? = null) {
    Text(
        "$label · $value",
        // As wide as its words, so only a long fact near the top or bottom shrinks to the curve.
        modifier = Modifier.padding(horizontal = com.bloo.uicommon.BlooSize.WearContentPadH).fitRound(),
        style = MaterialTheme.typography.bodyMedium,
        color = valueColor ?: MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
    )
}

/**
 * The car's state, in two pages: the battery or engine and range at the top, then what the car is doing now, and the charging figures on
 * their own page when it has a battery. Each fact is shown only when the car reports it.
 */
@Composable
internal fun WearStatusPebble(v: VehicleSnapshot, stale: Boolean) {
    val strings = LocalWearStrings.current
    val facts = WearCarFacts.status(v, strings = strings).toMap()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.WearTightGap)) {
        val battery = facts["Battery"]
        if (battery != null) {
            WearHero(battery, facts["Range"]?.let { range -> strings.rangeCaptionTpl.replace("%1\$s", range) })
        } else facts["Engine"]?.let { engine -> WearHero(engine, null) }
        val now = listOf("Doors", "Climate", "Moving").mapNotNull { label -> facts[label]?.let { factLabel(label, strings) to it } }
        if (now.isNotEmpty()) {
            ListHeader { Text(strings.nowHeader) }
            now.forEach { (label, value) -> WearFact(label, value) }
        }
        val charging = listOf("Charging", "Charge limit").mapNotNull { label -> facts[label]?.let { factLabel(label, strings) to it } }
        if (charging.isNotEmpty()) {
            ListHeader { Text(strings.notifChargingWord) }
            charging.forEach { (label, value) -> WearFact(label, value) }
        }
    }
}

/**
 * The car's upkeep and the data behind it: the next service leads, then the odometer and plate, then how fresh the reading is and the
 * Refresh button. The watch does not show where the car is.
 */
@Composable
internal fun WearCarCarePebble(
    v: VehicleSnapshot,
    stale: Boolean,
    refreshing: Boolean,
    canRefresh: Boolean,
    onRefresh: () -> Unit,
) {
    val strings = LocalWearStrings.current
    val care = WearCarFacts.care(v, strings = strings).toMap()
    val service = care["Service"]
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.WearTightGap)) {
        // Each part only with something in it: a car that has reported nothing showed a bare "odometer" and an empty box.
        val hero = service ?: care["Odometer"]
        if (hero != null) WearHero(hero, caption = if (service != null) strings.serviceCaption else strings.odometerCaption)
        val car = listOf("Odometer", "Plate").mapNotNull { label -> care[label]?.let { factLabel(label, strings) to it } }
        if (car.isNotEmpty()) {
            ListHeader { Text(strings.groupCar) }
            car.forEach { (label, value) -> WearFact(label, value) }
        }
        // Live: the phone's own label (:uicommon), so "5 min ago" moves on while the page stays open.
        val updated = rememberRelativeTime(v.fetchedAt)?.takeIf { it.isNotBlank() }
        if (hero == null && car.isEmpty() && !refreshing && updated == null && !canRefresh) {
            Text(
                strings.mileageEmptyText,
                modifier = Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.WearContentPadH),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (refreshing || updated != null || canRefresh) {
            ListHeader { Text(strings.dataHeader) }
            if (refreshing || updated != null) {
                WearFact(
                    strings.updatedWord,
                    if (refreshing) strings.refreshingWord else updated.orEmpty(),
                    valueColor = if (stale && !refreshing) MaterialTheme.colorScheme.error else null,
                )
            }
            if (canRefresh) {
                Button(
                    onClick = onRefresh,
                    label = { Text(strings.refreshWord) },
                    icon = { Icon(AppIcons.Refresh, contentDescription = null) },
                )
            }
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
