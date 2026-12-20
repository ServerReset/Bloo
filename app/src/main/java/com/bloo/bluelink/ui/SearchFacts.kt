package com.bloo.bluelink.ui


import com.bloo.bluelink.data.UiState

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Speed
import androidx.compose.ui.graphics.vector.ImageVector
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.coordString
import com.bloo.bluelink.data.degLabel
import com.bloo.bluelink.data.displayChargeLimit
import com.bloo.bluelink.data.fmtMinutes
import com.bloo.bluelink.data.formatDistance
import com.bloo.bluelink.data.isPluggedIn
import com.bloo.bluelink.data.openLabels
import com.bloo.bluelink.data.parseOdometerMiles
import com.bloo.bluelink.data.percentFor
import com.bloo.bluelink.data.rangeMiFor
import com.bloo.uicommon.AppIcons

/**
 * One thing the app KNOWS about a car, ready to show as an answer: "Battery 80%, charging, 1h 20m to full". Search shows these
 * directly (the live readout, not a control, and not only what the AI says about it), so typing "battery" answers with the
 * battery of every car.
 */
/** What a fact is about: each topic is drawn as ONE piece of the app's own UI lifted out into search (see SearchPieces.kt). */
internal enum class FactTopic { CHARGE, TWELVE_VOLT, DOORS, CLIMATE, ENGINE, ODOMETER, LOCATION, PEBBLE }

/** The shared door/window position tokens ("front-left") are canonical data; mapped here so the words read naturally in the active language. */
internal fun posLabel(token: String, strings: com.bloo.bluelink.ui.strings.BlooStrings): String = when (token) {
    "front-left" -> strings.posFrontLeft
    "front-right" -> strings.posFrontRight
    "rear-left" -> strings.posRearLeft
    "rear-right" -> strings.posRearRight
    else -> token
}

internal class CarFact(
    val vin: String,
    val topic: FactTopic,
    val car: String,
    val label: String,
    val value: String,
    val detail: String?,
    val icon: ImageVector,
    /** The words that find it, beyond its label and the car's name. */
    val keywords: String,
) {
    /** The same "label · car" title the ranker, the group split and the tests use for every per-car result. */
    val title: String get() = "$label · $car"

    /** What the ranker matches a query against. */
    val haystack: String get() = "$title $value ${detail.orEmpty()} $keywords".lowercase()
}

/** Every fact the loaded cars can answer, from the status the garage already holds. Cars with no reading yet answer nothing. */
internal fun carFacts(state: UiState, appearance: SettingsStore.Appearance, statuses: Map<String, VehicleStatus>, strings: com.bloo.bluelink.ui.strings.BlooStrings): List<CarFact> = buildList {
    // What the person SAVED for each car needs no live reading, so it is found even before the car has reported: its climate presets
    // (by name, with the temperature each sets).
    state.vehicles.forEach { v ->
        state.climatePresets[v.vin].orEmpty().forEach { p ->
            add(CarFact(v.vin, FactTopic.CLIMATE, v.name, p.name, strings.climatePresetDetail, degLabel(p.request.tempF.toString(), fahrenheit = appearance.useFahrenheit), AppIcons.Thermostat, "preset saved climate start"))
        }
        // Each pebble on the car's page is found by its name, so "trips" or "diagnostics" finds that card of this car.
        state.sectionsFor(v).forEach { section ->
            add(CarFact(v.vin, FactTopic.PEBBLE, v.name, sectionLabel(section, strings), strings.pebbleWord, null, AppIcons.DirectionsCar, "pebble section card panel page $section"))
        }
    }
    state.vehicles.forEach { v ->
        val st = statuses[v.vin] ?: return@forEach
        val name = v.name
        val hasBattery = state.hasBattery(v)
        val ev = st.evStatus
        fun fact(topic: FactTopic, label: String, value: String, detail: String?, icon: ImageVector, keywords: String) =
            add(CarFact(v.vin, topic, name, label, value, detail?.takeIf { it.isNotBlank() }, icon, keywords))

        st.percentFor(hasBattery)?.let { pct ->
            val detail = if (hasBattery) {
                listOfNotNull(
                    if (ev?.batteryCharge == true) strings.charging else if (ev?.isPluggedIn == true) strings.pluggedInWord else null,
                    ev?.minutesToFull?.let { strings.minutesToFullTpl.replace("%1\$s", fmtMinutes(it)) },
                    ev?.displayChargeLimit()?.let { strings.limitPercentTpl.replace("%1\$s", it.toString()) },
                ).joinToString(" · ")
            } else {
                null
            }
            if (hasBattery) {
                fact(FactTopic.CHARGE, strings.batteryWord, "$pct%", detail, AppIcons.BatteryFull, "battery charge charging soc percent level ev plug plugged limit")
            } else {
                fact(FactTopic.CHARGE, strings.pebbleFuel, "$pct%", null, AppIcons.Bolt, "fuel gas tank percent level petrol")
            }
        }
        if (hasBattery) {
            st.fuelLevel?.let { fact(FactTopic.CHARGE, strings.pebbleFuel, "$it%", null, AppIcons.Bolt, "fuel gas tank percent level petrol") }
        }
        st.rangeMiFor(hasBattery)?.let { fact(FactTopic.CHARGE, strings.statRange, formatDistance(it, appearance.metricDistance), null, Icons.Filled.Speed, "range distance dte empty left") }
        st.battery?.level?.let { fact(FactTopic.TWELVE_VOLT, strings.section12v, "$it%", st.battery?.health, AppIcons.BatteryAlert, "battery 12v 12 volt auxiliary accessory starter health") }
        (when (st.doorLock) { true -> strings.locked; false -> strings.unlocked; null -> null })?.let { fact(FactTopic.DOORS, strings.statDoors, it, null, AppIcons.Lock, "door doors lock locked unlock unlocked secure") }
        val open = buildList {
            st.doorOpen?.openLabels()?.forEach { add(strings.doorTpl.replace("%1\$s", posLabel(it, strings))) }
            st.windowOpen?.openLabels()?.forEach { add(strings.windowTpl.replace("%1\$s", posLabel(it, strings))) }
            if (st.trunkOpen == true) add(strings.trunkWord)
            if (st.hoodOpen == true) add(strings.hoodWord)
        }
        if (st.doorOpen != null || st.windowOpen != null) {
            fact(FactTopic.DOORS, strings.open, if (open.isEmpty()) strings.allClosed else open.joinToString(", "), null, AppIcons.DirectionsCar, "open door doors window windows trunk hood closed ajar")
        }
        st.airCtrlOn?.let { on ->
            val setpoint = st.airTemp?.value?.let { degLabel(it, appearance.useFahrenheit, st.airTemp?.unit) }
            fact(FactTopic.CLIMATE, strings.pebbleClimate, if (on) strings.on else strings.off, setpoint?.let { strings.setToDetailTpl.replace("%1\$s", it) }, AppIcons.Climate, "climate ac heat heater cool air conditioning temperature defrost")
        }
        st.engine?.let { fact(FactTopic.ENGINE, strings.rowEngine, if (it) strings.runningWord else strings.parkedWord, null, AppIcons.DirectionsCar, "engine running parked ignition on off") }
        parseOdometerMiles(v.odometer)?.let { fact(FactTopic.ODOMETER, strings.statOdometer, formatDistance(it, appearance.metricDistance), null, Icons.Filled.Speed, "odometer mileage miles km distance driven") }
        (state.placeNames[v.vin] ?: state.locations[v.vin]?.coordString(4))?.let { fact(FactTopic.LOCATION, strings.pebbleLocation, it, null, Icons.Filled.Place, "location where parked place gps address map") }
    }
}

/**
 * The key a piece of a car's page is known by, in the usage store and on its search pill. A pebble is its own piece per section; every
 * other topic is one piece per car, so its label is empty.
 */
internal fun pieceKey(vin: String, topic: FactTopic, label: String): String = "piece:$vin:$topic:$label"

/** The usage key of the piece this fact belongs to (see [pieceKey]). */
internal fun CarFact.usageKey(): String = pieceKey(vin, topic, if (topic == FactTopic.PEBBLE) label else "")

/**
 * The facts [tokens] ask for, best first: the same ranking every other result uses, so a fact and a setting compete fairly. Among equal
 * matches, the ones the person has picked most often (per [usage]) come first.
 */
internal fun rankFacts(tokens: List<String>, facts: List<CarFact>, usage: (CarFact) -> Int = { 0 }): List<CarFact> {
    if (tokens.isEmpty()) return emptyList()
    fun scored(fuzzy: Boolean) = facts.mapNotNull { f ->
        searchScore(tokens, SearchEntry(f.title, f.haystack) {}, fuzzy)?.let { f to it }
    }
    return scored(fuzzy = false).ifEmpty { scored(fuzzy = true) }
        .sortedWith(compareByDescending<Pair<CarFact, Int>> { it.second }.thenByDescending { usage(it.first) })
        .map { it.first }
}

/** One piece of UI to lift into the results: a car's [topic], found by the words that matched its facts. */
internal class SearchPiece(val vin: String, val car: String, val topic: FactTopic, val label: String = "")

/** The pieces [tokens] ask for, best first: each (car, topic) once, in the order its best fact ranked. */
internal fun rankPieces(tokens: List<String>, facts: List<CarFact>, usage: (CarFact) -> Int = { 0 }): List<SearchPiece> =
    rankFacts(tokens, facts, usage)
        // A pebble is its own piece for each section; every other topic is one piece per car.
        .distinctBy { if (it.topic == FactTopic.PEBBLE) Triple(it.vin, it.topic, it.label) else Triple(it.vin, it.topic, "") }
        .map { SearchPiece(it.vin, it.car, it.topic, if (it.topic == FactTopic.PEBBLE) it.label else "") }
