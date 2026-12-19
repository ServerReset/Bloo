package com.bloo.bluelink.ui

import com.bloo.uicommon.Pebble

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.PebbleHeaderAction

import com.bloo.uicommon.ExpandVisibility

import com.bloo.bluelink.design.DsPebble

import com.bloo.uicommon.LocalForceExpanded

import com.bloo.bluelink.data.smartClimateMode
import com.bloo.bluelink.data.smartComfort
import com.bloo.bluelink.data.SeatConfig
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import com.bloo.bluelink.data.CLIMATE_TEMP_RANGE_F
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.WheelHeatLevel
import com.bloo.bluelink.data.ambientFahrenheit
import com.bloo.bluelink.data.cToF
import com.bloo.bluelink.data.climatePresets
import com.bloo.bluelink.data.deleteClimatePreset
import com.bloo.bluelink.data.saveClimatePreset
import com.bloo.bluelink.data.settingsMode
import com.bloo.bluelink.data.ClimateChoices
import com.bloo.bluelink.data.smartClimatePlan
import androidx.compose.ui.platform.LocalContext
import com.bloo.bluelink.data.smartClimateTargetF
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.snapshotFlow
import com.bloo.uicommon.denyTone
import com.bloo.uicommon.container
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.Powertrain
import com.bloo.bluelink.data.brand
import com.bloo.uicommon.content

// --- Climate --------------------------------------------------------------

/** The climate control pebble. Editable state is keyed on `v.vin` so switching cars resets it. */
@Composable
internal fun ClimatePebble(
    v: Vehicle,
    status: VehicleStatus?,
    seats: SeatConfig,
    state: UiState,
    vm: AppViewModel,
    modifier: Modifier,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val pendingNow by vm.pending.collectAsStateWithLifecycle()
    // Weather from its own flow: this pebble reads it in three places and re-read the aggregate each time.
    val weatherNow by vm.weatherSlices.collectAsStateWithLifecycle()
    val learnedNow by vm.learned.collectAsStateWithLifecycle()
    val headUnitsNow by vm.headUnitChoices.collectAsStateWithLifecycle()
    val presetsNow: Map<String, List<ClimatePreset>> by vm.climatePresets.collectAsStateWithLifecycle()
    val defaultPresetsNow by vm.defaultClimatePresets.collectAsStateWithLifecycle()
    val pending = pendingNow.isPending(v.vin, "climate")
    val fahrenheit = LocalAppearance.current.useFahrenheit
    // Seats show only where the car has them, and not on a Gen 5 EV that never reports them, except on a brand whose own app is known to
    // control them there (Kia). Shared by the controls and the preset editor.
    val gen5wEv = state.isGen5WEffective(v, headUnitsNow) && state.powertrainOf(v) == Powertrain.EV
    val showSeatControls = seats.any && (!gen5wEv || v.brand.capabilities.seatControlsOnGen5WEv)
    val form = rememberClimateForm(v.vin)
    var settingsLoaded by remember(v.vin) { mutableStateOf(false) }

    // Copies a ClimateRequest into the form for restore and preset-apply (cross-composition sync uses loadSync).
    val applyRequest: (ClimateRequest) -> Unit = form::load

    // Restore the car's last-used climate settings the first time the pebble shows.
    LaunchedEffect(v.vin) {
        vm.climate.loadSavedClimate(v)?.let(applyRequest)
        settingsLoaded = true
    }

    val presets = presetsNow[v.vin].orEmpty()
    val steeringLevels = if (state.isGen5WEffective(v, headUnitsNow)) Gen5WSteeringLevels else WheelHeatLevel.entries
    var showAddPreset by remember { mutableStateOf(false) }

    // Warn if the engine is on before changing climate settings.
    // What was last sent: the car's reading lags a command, so until it reports what was sent (or a minute passes) the
    // slider keeps the sent value instead of snapping to the stale reading.
    var lastSent by remember(v.vin) { mutableStateOf<Pair<ClimateRequest, Long>?>(null) }
    val startClimateWithEngineCheck: (ClimateRequest) -> Unit = { req ->
        if (status?.engine == true) vm.reportInfo(strings.climateEngineWarn)
        lastSent = req to System.currentTimeMillis()
        vm.startClimate(v, req)
    }
    // The applied preset, cleared once live settings drift from it, so the highlight marks a true match.
    var activePresetId by remember(v.vin) { mutableStateOf<String?>(null) }
    // The one-tap "smart" start: [target] °F, defrost off, no highlighted preset.
    val startAtTarget: (Int, ClimateRequest) -> Unit = start@{ target, base ->
        if (pending) return@start
        form.tempF = target; form.defrost = false; activePresetId = null
        // The seats, wheel and defrost follow the weather where the car is, for what this car has and what the person has taught it.
        val w = weatherNow.car[v.vin] ?: weatherNow.home
        val comfort = w?.let { smartComfort(it, comfortCapsOf(seats), learnedNow.comfort[v.vin]) }
        if (w != null && comfort != null) {
            SmartComfortLearning.noteSmart(v.vin, comfort, smartClimateMode(cToF(w.feelsLikeC).roundToInt()))
        }
        startClimateWithEngineCheck(smartStartRequest(base, target, comfort))
    }
    // Read through snapshotFlow, not as a key: a key read the whole form here, so every slider tick recomposed the card.
    LaunchedEffect(presets) {
        snapshotFlow { form.toRequest() to activePresetId }
            .distinctUntilChanged()
            .collect { (req, activeId) ->
                val active = presets.firstOrNull { it.id == activeId }
                if (active != null && active.request != req) activePresetId = null
            }
    }

    // --- Cross-composition climate sync ---------------------------------------
    // Reflect another live composition of this car's pebble: sliders + active preset.
    val climateSyncNow by vm.climateSync.collectAsStateWithLifecycle()
    val remoteClimate = climateSyncNow[v.vin]
    LaunchedEffect(remoteClimate) {
        val r = remoteClimate ?: return@LaunchedEffect
        form.loadSync(r)
        activePresetId = r.activePresetId
    }
    // Persist and publish once settings settle, not per drag tick.
    LaunchedEffect(v.vin) {
        snapshotFlow { form.toRequest() to activePresetId }
            .distinctUntilChanged()
            .collect { (req, activeId) -> if (settingsLoaded) vm.climate.saveClimateDebounced(v, req, activeId) }
    }

    val climateOn = status?.airCtrlOn == true
    // The car rejects remote climate while running (moving or engine on), so the control goes read-only, showing the car's
    // current settings if climate is on.
    val running = state.isRunning(v)
    val weather = weatherNow.car[v.vin] ?: weatherNow.home
    val climateContext = LocalContext.current
    // What smart climate would set now (weather plus this person's past choices), remembered on its inputs: computed in
    // the body it read disk and re-planned on every slider tick.
    val learnedModel = learnedNow.climate[v.vin]
    val smartPlan = remember(v.vin, weather, fahrenheit, learnedModel, lastSent) {
        weather?.let {
            smartClimatePlan(
                it, ClimateChoices.list(climateContext, v.vin), fahrenheit, ClimateChoices.feedback(climateContext, v.vin),
                learned = learnedModel,
            )
        }
    }
    val settingsModeNow by vm.settingsMode.collectAsStateWithLifecycle()
    val simpleMode = settingsModeNow != "advanced"
    // Mirrors Pebble()'s own expanded computation so this and the header Start button agree.
    val expanded = LocalForceExpanded.current || state.isPebbleExpanded(v.vin, "climate")

    // While running the controls are locked, so they mirror what the car reports, not the last slider values.
    val carTempF = status?.airTemp?.asFahrenheit()
    val carDefrost = status?.defrost
    val carWheelHeat = status?.steerWheelHeat
    val syncFromCar: () -> Unit = {
        val sent = lastSent?.takeIf { System.currentTimeMillis() - it.second < CarCatchUpMs }?.first
        val carCaughtUp = sent == null || (
            (carTempF == null || carTempF == sent.tempF) &&
                (carDefrost == null || carDefrost == sent.defrost) &&
                (carWheelHeat == null || carWheelHeat == sent.steeringWheelHeat.apiValue)
            )
        // The car still shows its OLD settings after a start: keep what was sent until it reports them.
        if (carCaughtUp) {
            carTempF?.let { form.tempF = it.coerceIn(CLIMATE_TEMP_RANGE_F.first, CLIMATE_TEMP_RANGE_F.last) }
            carDefrost?.let { form.defrost = it }
            carWheelHeat?.let { form.steeringHeat = WheelHeatLevel.fromApi(it) }
        }
    }
    LaunchedEffect(climateOn, carTempF, carDefrost, carWheelHeat) { if (climateOn) syncFromCar() }
    // Collapsing discards unsent edits: reopening shows the car's settings while running, else the last started climate.
    LaunchedEffect(expanded) {
        if (!expanded && settingsLoaded) {
            if (climateOn) syncFromCar() else vm.climate.loadSavedClimate(v)?.let(applyRequest)
        }
    }

    // Starting a saved preset, or stopping the one running.
    val startPreset: (ClimatePreset) -> Unit = start@{ preset ->
        // A request in flight: pressing again would send a second one.
        if (pending) return@start
        if (activePresetId == preset.id && climateOn) {
            vm.stopClimate(v)
            activePresetId = null
        } else {
            applyRequest(preset.request)
            startClimateWithEngineCheck(preset.request)
            activePresetId = preset.id
        }
    }
    // Smart climate needs the parked car's weather, so load it here (without it, the button fetches on press).
    val locationsNow by vm.locations.collectAsStateWithLifecycle()
    LaunchedEffect(v.vin, locationsNow[v.vin]) {
        if (weatherNow.car[v.vin] == null) vm.loadCarWeather(v)
        if (weatherNow.home == null) vm.loadHomeWeather()
    }

    DsPebble(
        v, "climate", com.bloo.bluelink.ui.strings.LocalBlooStrings.current.pebbleClimate, Icons.Filled.AcUnit, state, onToggle = { vm.togglePebble(v, "climate") }, modifier,
        summary = when {
            climateOn && running -> strings.onRunning
            climateOn -> strings.on
            else -> strings.off
        },
        headerAction = PebbleHeaderAction(
            label = when {
                climateOn && running -> strings.on
                climateOn -> strings.stop
                else -> strings.start
            },
            icon = Icons.Filled.AcUnit,
            onClick = {
                if (climateOn) {
                    vm.stopClimate(v); activePresetId = null
                } else if (expanded) {
                    // Start sends exactly what the sliders show; a hand-set start is recorded so smart climate learns from it.
                    weather?.let { ClimateChoices.record(climateContext, v.vin, ambientFahrenheit(it.tempC), form.toRequest().tempF) }
                    startClimateWithEngineCheck(form.toRequest())
                } else if (simpleMode && weather != null) {
                    startAtTarget(smartPlan?.targetF ?: smartClimateTargetF(ambientFahrenheit(weather.tempC)), form.toRequest())
                } else {
                    val defaultId = defaultPresetsNow[v.vin]
                    val matchingPreset = defaultId?.let { id -> presets.firstOrNull { it.id == id } }
                    if (matchingPreset != null) {
                        applyRequest(matchingPreset.request)
                        startClimateWithEngineCheck(matchingPreset.request)
                        activePresetId = matchingPreset.id
                    } else if (weather != null) {
                        startAtTarget(smartPlan?.targetF ?: smartClimateTargetF(ambientFahrenheit(weather.tempC)), form.toRequest())
                    } else startClimateWithEngineCheck(form.toRequest())
                }
            },
            enabled = !running,
            pending = pending,
            active = climateOn,
            spinning = climateOn,
            // Running means the button is Stop: the deny red.
            activeContainer = denyTone().container,
            activeContent = denyTone().content,
        ),
    ) {
        // No hero: the summary is the same expression and already renders as the tile headline.
        if (running) {
            ClimateWhileRunning(status?.takeIf { climateOn }, fahrenheit)
            return@DsPebble
        }

        // While climate runs, its presets, smart climate and controls go away, and what is running reads back in their place.
        ExpandVisibility(!climateOn && LocalAppearance.current.showSmartClimate) {
            SmartClimateSection(
                ambientF = weather?.let { ambientFahrenheit(it.tempC) },
                plan = smartPlan,
                fahrenheit = fahrenheit,
                enabled = !pending && !climateOn,
                onSubmitFeel = { delta ->
                    // The feel slider: what they wanted, against the plan, is kept, and the car starts at that setting.
                    weather?.let {
                        ClimateChoices.recordFeedback(climateContext, v.vin, ambientFahrenheit(it.tempC), delta)
                        vm.learnClimate(v, ambientFahrenheit(it.tempC), delta)
                    }
                    smartPlan?.let { startAtTarget(it.targetF + delta, form.toRequest()) }
                },
                onStartUnread = {
                    if (!pending) vm.startSmartClimate(v) { req ->
                        form.load(req); activePresetId = null; lastSent = req to System.currentTimeMillis()
                    }
                },
            )
        }

        // Presets and controls inline, each in its own panel; they give way to the running summary while climate is on.
        ExpandVisibility(!climateOn) {
            ClimatePanels(
                presets = presets,
                activePresetId = activePresetId,
                fahrenheit = fahrenheit,
                form = form,
                seats = seats,
                showSeats = showSeatControls,
                steeringLevels = steeringLevels,
                onStartPreset = startPreset,
                onDeletePreset = { id ->
                    if (activePresetId == id) activePresetId = null
                    vm.climate.deleteClimatePreset(v, id)
                },
                onReorderPresets = { vm.climate.reorderClimatePresets(v, it) },
                onUpdatePreset = { id, name, request -> vm.climate.updateClimatePreset(v, id, name, request) },
                onSaveAsPreset = { showAddPreset = true },
                onAddSeatCooling = {
                    vm.setSeatFlag(v, "dc", true)
                    vm.setSeatFlag(v, "pc", true)
                },
                reportedSeats = status?.seatHeaterVentState,
            )
        }

        ExpandVisibility(showAddPreset && !climateOn) {
            SavePresetForm(
                onSave = { name -> vm.climate.saveClimatePreset(v, name, form.toRequest()); showAddPreset = false },
                onCancel = { showAddPreset = false },
            )
        }

        ExpandVisibility(climateOn) {
            ClimateRunningSummary(
                status = status,
                // What was just sent stands in until the car reports it (see CarCatchUpMs).
                sent = lastSent?.takeIf { System.currentTimeMillis() - it.second < CarCatchUpMs }?.first,
                presetName = presets.firstOrNull { it.id == activePresetId }?.name,
                fahrenheit = fahrenheit,
                seats = seats,
            )
        }
    }
}

/** How long after a start the car's old reading of its settings is distrusted (see `lastSent`). */
private const val CarCatchUpMs = 90_000L
