package com.bloo.bluelink.ui

import com.bloo.bluelink.data.batteryOf
import com.bloo.bluelink.data.fuelOf

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.summaryPrompt

import com.bloo.uicommon.carText

import com.bloo.bluelink.data.CarCommandIds
import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.NaturalIntent
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.parseClockMinute
import java.time.LocalDateTime
import com.bloo.bluelink.data.aiAutoSummarize
import com.bloo.bluelink.data.aiEnabled
import com.bloo.bluelink.data.setAiAutoSummarize
import com.bloo.bluelink.data.setAiEnabled
import kotlinx.coroutines.flow.update
import com.bloo.bluelink.data.DeviceStatus
import kotlinx.coroutines.launch
import com.bloo.bluelink.suspendRunCatching

// --- On-device AI (Gemini Nano): summaries, free-form questions, command resolution ---

/**
 * The only actions [AppViewModel.aiResolveCommand] may return: exactly the ids VehicleCommandRunner handles. Not
 * derived from a broader list, so the model can never name something the runner cannot execute.
 */
private val AI_COMMANDS = setOf(
    CarCommandIds.LOCK, CarCommandIds.UNLOCK, CarCommandIds.CHARGE_ON, CarCommandIds.CHARGE_OFF, CarCommandIds.CLIMATE_ON, CarCommandIds.CLIMATE_OFF,
    CarCommandIds.LIGHTS, CarCommandIds.HORN,
)
// charge_limit is absent: a model could get its number wrong undetectably, so the deterministic parser reads it.

fun AppViewModel.setAiEnabled(value: Boolean) {
    _state.update { it.copy(aiEnabled = value) }
    persist { setAiEnabled(value) }
}

fun AppViewModel.setAiAutoSummarize(value: Boolean) {
    _state.update { it.copy(aiAutoSummarize = value) }
    persist { setAiAutoSummarize(value) }
}

/** Re-reads the AI switches, so a change arriving through Drive sync shows without a restart. */
internal suspend fun AppViewModel.refreshAiSettings() {
    val enabled = settingsStore.aiEnabled()
    val auto = settingsStore.aiAutoSummarize()
    _state.update { it.copy(aiEnabled = enabled, aiAutoSummarize = auto) }
}

/** Auto-summarizes a car after open/refresh/command when enabled. Silent: the user did not ask. */
internal fun AppViewModel.autoSummarize(v: Vehicle) {
    val s = _state.value
    // Only when asked for: on-device AI on, AND the automatic option on (off by default).
    if (!s.aiActive || !s.aiAutoSummarize) return
    // Lean (Battery Saver / a throttling phone): the model is still there on a tap, just not run unasked.
    if (!DeviceStatus.policy(getApplication()).autoSummarize) return
    // The on-device model only runs while the app is on screen (GenAiException code 30); missing summaries are written on
    // next foreground (see summarizeMissingOnForeground).
    if (!appForeground.value) return
    if (v.vin in _ai.value.busy) return
    val status = _statuses.value[v.vin] ?: return
    _ai.update { it.copy(busy = it.busy + v.vin) }
    viewModelScope.launch {
        val result = runCatching { ai.summarize(summaryPrompt(v, status, batteryOf(v, _powertrains.value), fuelOf(v, _powertrains.value), _state.value.drivingLabel(v, status), _placeNames.value[v.vin])) }
        result.onSuccess { sum -> _ai.update { it.copy(busy = it.busy - v.vin, summaries = it.summaries + (v.vin to sum)) } }
        result.onFailure { e ->
            AppLog.log("⚠ Auto AI summary: ${e.message}")
            _ai.update { it.copy(busy = it.busy - v.vin) }
        }
    }
}

/** Writes the automatic summary for every car that has none yet, once the app is on screen. */
internal fun AppViewModel.summarizeMissingOnForeground() {
    _vehicles.value.filter { it.vin !in _ai.value.summaries }.forEach { autoSummarize(it) }
}

/**
 * A sentence for why the on-device model could not answer, with plain fixes for the common causes: app not on screen
 * (code 30) or busy/out of quota (code 9, 27).
 */
internal fun aiFailureMessage(e: Throwable, carName: String, strings: com.bloo.bluelink.ui.strings.BlooStrings): String {
    val text = e.message.orEmpty()
    return when {
        "code 30" in text -> strings.aiOnScreenOnly
        "code 9" in text || "code 27" in text -> strings.aiBusyTpl.replace("%1\$s", carName)
        else -> strings.couldntSummarizeTpl.replace("%1\$s", carName)
    }
}

/** Manual "Summarize" tap. Needs a status already in [UiState.statuses], else asks the user to refresh. */
fun AppViewModel.summarizeCar(v: Vehicle) {
    if (v.vin in _ai.value.busy) return
    val status = _statuses.value[v.vin] ?: run {
        reportInfo(strings().refreshBeforeSummarizeTpl.replace("%1\$s", v.name))
        return
    }
    _ai.update { it.copy(busy = it.busy + v.vin) }
    viewModelScope.launch {
        // Build the prompt for THIS car only, so the result reflects just it.
        val prompt = summaryPrompt(v, status, batteryOf(v, _powertrains.value), fuelOf(v, _powertrains.value), _state.value.drivingLabel(v, status), _placeNames.value[v.vin])
        val result = runCatching { ai.summarize(prompt) }
        result.exceptionOrNull()?.let { e ->
            // The exception text is AICore detail: log it, show the user a sentence.
            AppLog.log("⚠ AI summary: ${e.message}")
            postMessage(aiFailureMessage(e, v.name, strings()))
        }
        result.onSuccess { sum -> _ai.update { it.copy(busy = it.busy - v.vin, summaries = it.summaries + (v.vin to sum)) } }
        result.onFailure { _ai.update { it.copy(busy = it.busy - v.vin) } }
    }
}

/** Ask Gemini Nano a free-form question answered from the cars' live data. */
fun AppViewModel.askAi(query: String) {
    if (!_state.value.aiActive || query.isBlank()) return
    _ai.update { it.copy(busy = it.busy + "search") }
    viewModelScope.launch {
        val data = _vehicles.value.joinToString("\n\n") { v ->
            carText(v, _statuses.value[v.vin], batteryOf(v, _powertrains.value), fuelOf(v, _powertrains.value), _state.value.drivingLabel(v, _statuses.value[v.vin]), _placeNames.value[v.vin])
        }
        val reply = runCatching {
            ai.summarize("Answer this question using only the data below.\nQuestion: $query\n\nData:\n$data")
        }.onFailure { AppLog.log("⚠ AI search: ${it.message}") }.getOrNull()
        // On failure the card would silently vanish (it renders on `thinking || reply != null`), so say something.
        if (reply == null) postMessage(strings().couldntAnswerTryAgain)
        _ai.update { it.copy(busy = it.busy - "search", reply = reply) }
    }
}

/**
 * Reads a free-form request into an intent with Gemini Nano (ML Kit Prompt API), or null when the model is not ready on this phone or
 * the request is unclear. The model only classifies; what runs is decided by the app.
 */
private suspend fun AppViewModel.readIntent(query: String): NaturalIntent? {
    if (!_state.value.aiActive || query.isBlank()) return null
    val now = LocalDateTime.now().let { String.format(java.util.Locale.US, "%02d:%02d", it.hour, it.minute) }
    return suspendRunCatching { intents.intentFor(query, now, _vehicles.value.map { it.name }) }
        .onFailure { AppLog.log("⚠ AI intent: ${it.message}") }
        .getOrNull()
}

/** The command a free-form request asks for, with its clock time when it names one ("climate off at 9 pm"). Null when there is none. */
internal suspend fun AppViewModel.enhanceCommandParsing(
    query: String,
    initialCommand: ParsedVehicleCommand?,
): ParsedVehicleCommand? {
    if (initialCommand != null) return initialCommand
    return readIntent(query)?.toParsedCommand()
}

/** The app's own command for an intent, with its time when the request named one. Null for an intent the app has no command for. */
internal fun NaturalIntent.toParsedCommand(): ParsedVehicleCommand? {
    val at = time?.let { parseClockMinute(it) }
    return when (intent) {
        // Climate runs now: a clock time does not schedule it.
        "climate_on" -> ParsedVehicleCommand(CarCommandIds.CLIMATE_ON, label = "Starting climate for")
        "climate_off" -> ParsedVehicleCommand(CarCommandIds.CLIMATE_OFF, label = "Stopping climate for")
        "lock" -> ParsedVehicleCommand(CarCommandIds.LOCK, label = "Locking", atMinute = at)
        "unlock" -> ParsedVehicleCommand(CarCommandIds.UNLOCK, label = "Unlocking", atMinute = at)
        else -> null
    }
}

/**
 * Maps a free-form command to an (action, VIN), or null. A request naming a time is left to the scheduling path so it
 * never runs at once by mistake; only [AI_COMMANDS] actions and listed cars survive.
 */
suspend fun AppViewModel.aiResolveCommand(query: String): Pair<String, String>? {
    val cars = _vehicles.value
    if (cars.isEmpty()) return null
    val intent = readIntent(query) ?: return null
    if (intent.time != null) return null
    val action = when (intent.intent) {
        "climate_on" -> CarCommandIds.CLIMATE_ON
        "climate_off" -> CarCommandIds.CLIMATE_OFF
        "lock" -> CarCommandIds.LOCK
        "unlock" -> CarCommandIds.UNLOCK
        else -> return null
    }
    if (action !in AI_COMMANDS) return null
    val car = cars.firstOrNull { it.name.equals(intent.car, ignoreCase = true) }
        ?: cars.singleOrNull()
        ?: return null
    return action to car.vin
}

/**
 * Asks Gemini Nano which of [candidates] a request is about, and on/off. Only a listed id survives
 * [AiSettingResolver.parse], so a hallucination yields null, never a setting change.
 */
internal suspend fun AppViewModel.aiResolveSetting(
    query: String,
    candidates: List<com.bloo.bluelink.data.AiSettingResolver.Candidate>,
): com.bloo.bluelink.data.AiSettingResolver.Resolution? {
    if (!_state.value.aiActive || query.isBlank() || candidates.isEmpty()) return null
    val raw = suspendRunCatching { ai.summarize(com.bloo.bluelink.data.AiSettingResolver.prompt(query, candidates)) }
        .onFailure { AppLog.log("⚠ AI setting: ${it.message}") }
        .getOrNull() ?: return null
    return com.bloo.bluelink.data.AiSettingResolver.parse(raw, candidates)
}

/** Dismiss the AI search-answer card. */
fun AppViewModel.clearAiReply() = _ai.update { it.copy(reply = null) }
