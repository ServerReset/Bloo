package com.bloo.bluelink.ui

import com.bloo.uicommon.ExpandVisibility

/** The climate pebble's controls section: [ClimateControlsSection]. */

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import com.bloo.bluelink.data.CLIMATE_DURATION_RANGE
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.DEFAULT_CLIMATE_DURATION_MIN
import com.bloo.bluelink.data.DEFAULT_CLIMATE_TEMP_F
import com.bloo.bluelink.data.CLIMATE_TEMP_RANGE_F
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.SeatHeaterVentState
import com.bloo.bluelink.data.SeatLevel
import com.bloo.bluelink.data.WheelHeatLevel
import com.bloo.bluelink.data.degLabel
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.tempColor
import com.bloo.bluelink.data.ClimateSync

/** The editable climate state (temp, duration, defrost, wheel, four seats) in one holder shared by pebble and preset editor. */
@Stable
internal class ClimateFormState(initial: ClimateRequest? = null) {
    var tempF by mutableIntStateOf(initial?.tempF ?: DEFAULT_CLIMATE_TEMP_F)
    var duration by mutableIntStateOf(initial?.durationMinutes ?: DEFAULT_CLIMATE_DURATION_MIN)
    var defrost by mutableStateOf(initial?.defrost ?: false)
    var steeringHeat by mutableStateOf(initial?.steeringWheelHeat ?: WheelHeatLevel.OFF)
    var driver by mutableStateOf(initial?.seatFrontLeft ?: SeatLevel.OFF)
    var passenger by mutableStateOf(initial?.seatFrontRight ?: SeatLevel.OFF)
    var rearLeft by mutableStateOf(initial?.seatRearLeft ?: SeatLevel.OFF)
    var rearRight by mutableStateOf(initial?.seatRearRight ?: SeatLevel.OFF)

    /** Copies [r] into the form (restoring saved settings, applying a preset). */
    fun load(r: ClimateRequest) {
        tempF = r.tempF
        duration = r.durationMinutes
        defrost = r.defrost
        steeringHeat = r.steeringWheelHeat
        driver = r.seatFrontLeft
        passenger = r.seatFrontRight
        rearLeft = r.seatRearLeft
        rearRight = r.seatRearRight
    }

    /** Copies another live copy of this car's card's settings into the form (they travel as raw API levels). */
    fun loadSync(r: ClimateSync) {
        tempF = r.tempF
        duration = r.durationMinutes
        defrost = r.defrost
        steeringHeat = WheelHeatLevel.fromApi(r.steering)
        driver = SeatLevel.fromApi(r.seatFrontLeft)
        passenger = SeatLevel.fromApi(r.seatFrontRight)
        rearLeft = SeatLevel.fromApi(r.seatRearLeft)
        rearRight = SeatLevel.fromApi(r.seatRearRight)
    }

    /** What the form says right now, as a request. */
    fun toRequest() = ClimateRequest(
        tempF = tempF,
        defrost = defrost,
        durationMinutes = duration,
        steeringWheelHeat = steeringHeat,
        seatFrontLeft = driver,
        seatFrontRight = passenger,
        seatRearLeft = rearLeft,
        seatRearRight = rearRight,
    )
}

/** The levels a seat function really has. The car's API reports only the current seat state, never how many levels the hardware
 * has, so this follows the hardware: the front row steps three each way, and a rear heated seat is a single on (the EV6
 * owner's report, and most cars). What the car [reported] wins when it is higher: the slider must reach the level the car is at. */
internal fun heatSteps(available: Boolean, rear: Boolean, reported: Int?): Int {
    val assumed = when {
        !available -> 0
        rear -> 1
        else -> SeatScale.MAX
    }
    return maxOf(assumed, SeatLevel.fromApi(reported).let { if (it.isHeat) SeatScale.stepOf(it) else 0 })
}

internal fun coolSteps(available: Boolean, reported: Int?): Int {
    val assumed = if (available) SeatScale.MAX else 0
    return maxOf(assumed, SeatLevel.fromApi(reported).let { if (it.isCool) -SeatScale.stepOf(it) else 0 })
}

/** A [ClimateFormState] that lives as long as [key] stays the same, starting from [initial]. */
@Composable
internal fun rememberClimateForm(key: Any?, initial: ClimateRequest? = null): ClimateFormState =
    remember(key) { ClimateFormState(initial) }

/** The steering wheel heater on a Gen 5W car: one level, so it steps Off and On. */
internal val Gen5WSteeringLevels: List<WheelHeatLevel> = listOf(WheelHeatLevel.OFF, WheelHeatLevel.LOW)

/** The climate controls wired to a [form]: every slider and switch reads and writes it. */
@Composable
internal fun ClimateControlsSection(
    form: ClimateFormState,
    fahrenheit: Boolean,
    seats: SeatConfig,
    showSeats: Boolean,
    onSaveAsPreset: (() -> Unit)?,
    steeringLevels: List<WheelHeatLevel> = WheelHeatLevel.entries,
    /** Turns on cooling for the front seats, offered while they can only heat; null offers nothing (the preset editor). */
    onAddSeatCooling: (() -> Unit)? = null,
    /** What the car itself reports for its seats, when it reports anything: a level it is at is always offered. */
    reportedSeats: SeatHeaterVentState? = null,
) = ClimateControlsSection(
    fahrenheit = fahrenheit,
    tempF = form.tempF, onTempF = { form.tempF = it },
    duration = form.duration, onDuration = { form.duration = it },
    defrost = form.defrost, onDefrost = { form.defrost = it },
    steeringHeat = form.steeringHeat, onSteeringHeat = { form.steeringHeat = it },
    seats = seats,
    showSeats = showSeats,
    steeringLevels = steeringLevels,
    driver = form.driver, onDriver = { form.driver = it },
    passenger = form.passenger, onPassenger = { form.passenger = it },
    rearLeft = form.rearLeft, onRearLeft = { form.rearLeft = it },
    rearRight = form.rearRight, onRearRight = { form.rearRight = it },
    onSaveAsPreset = onSaveAsPreset,
    onAddSeatCooling = onAddSeatCooling,
    reportedSeats = reportedSeats,
)

/** The climate pebble's controls: temperature, run time, defrost, wheel and seat heat, and Save as preset. */
@Composable
internal fun ClimateControlsSection(
    fahrenheit: Boolean,
    tempF: Int,
    onTempF: (Int) -> Unit,
    duration: Int,
    onDuration: (Int) -> Unit,
    defrost: Boolean,
    onDefrost: (Boolean) -> Unit,
    steeringHeat: WheelHeatLevel,
    onSteeringHeat: (WheelHeatLevel) -> Unit,
    /** The levels the steering wheel heater steps through. A car with one level only steps Off and On. */
    steeringLevels: List<WheelHeatLevel> = WheelHeatLevel.entries,
    seats: SeatConfig,
    showSeats: Boolean,
    driver: SeatLevel,
    onDriver: (SeatLevel) -> Unit,
    passenger: SeatLevel,
    onPassenger: (SeatLevel) -> Unit,
    rearLeft: SeatLevel,
    onRearLeft: (SeatLevel) -> Unit,
    rearRight: SeatLevel,
    onRearRight: (SeatLevel) -> Unit,
    onSaveAsPreset: (() -> Unit)?,
    onAddSeatCooling: (() -> Unit)? = null,
    /** What the car itself reports for its seats, when it reports anything: a level it is at is always offered. */
    reportedSeats: SeatHeaterVentState? = null,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        // No "Controls" heading: the pebble is already called Climate.

        // Big temperature and duration with −/+, then feature tiles, then seats. Every control writes the form presets save.
        val tempColor = tempColor(tempF, CLIMATE_TEMP_RANGE_F.first.toFloat(), CLIMATE_TEMP_RANGE_F.last.toFloat())
        ClimateStepper(
            value = degLabel(tempF.toString(), fahrenheit),
            // "°F" and "min" already say what the figure is.
            caption = if (com.bloo.uicommon.roomForTextIsNarrow()) "" else strings.temperature,
            big = true,
            current = tempF,
            range = CLIMATE_TEMP_RANGE_F,
            tint = tempColor,
            onChange = onTempF,
            // A −/+ moves a whole degree in the unit the car is shown in, not a whole Fahrenheit.
            nextValue = { c, d -> stepTempF(c.roundToInt(), d, fahrenheit).toFloat() },
        )
        ClimateStepper(
            value = strings.minutesTpl.replace("%1\$s", duration.toString()),
            // "°F" and "min" already say what the figure is.
            caption = if (com.bloo.uicommon.roomForTextIsNarrow()) "" else strings.durationLabel,
            big = false,
            current = duration,
            range = CLIMATE_DURATION_RANGE,
            tint = MaterialTheme.colorScheme.onSurface,
            onChange = onDuration,
        )

        var seatsOpen by remember { mutableStateOf(false) }
        val hasSeats = showSeats && (seats.driverHeat || seats.driverCool || seats.passHeat || seats.passCool ||
            seats.rearLeftHeat || seats.rearLeftCool || seats.rearRightHeat || seats.rearRightCool)
        val tiles = buildList {
            add(com.bloo.uicommon.DsTile(strings.rowDefrost, Icons.Filled.Air, selected = defrost, detail = if (defrost) strings.on else strings.off) { onDefrost(!defrost) })
            if (seats.steeringWheel) {
                val wheelDetail = if (steeringLevels.size == 2) (if (steeringHeat.isOn) strings.on else strings.off) else when (steeringHeat) {
                    WheelHeatLevel.OFF -> strings.off
                    WheelHeatLevel.LOW -> strings.wheelLow
                    WheelHeatLevel.HIGH -> strings.wheelHigh
                }
                add(com.bloo.uicommon.DsTile(strings.steeringWheel, Icons.Filled.Adjust, selected = steeringHeat.isOn, detail = wheelDetail) {
                    // Off, then each level in turn, then Off again: one tap per step, the way the car's own button steps.
                    val at = steeringLevels.indexOf(steeringHeat).coerceAtLeast(0)
                    onSteeringHeat(steeringLevels[(at + 1) % steeringLevels.size])
                })
            }
            if (hasSeats) {
                add(com.bloo.uicommon.DsTile(strings.seatTemperatures, Icons.Filled.Thermostat, selected = seatsOpen, detail = null) { seatsOpen = !seatsOpen })
            }
        }
        com.bloo.uicommon.DsTileGrid(tiles)

        if (hasSeats) {
            ExpandVisibility(seatsOpen, from = Alignment.Top) {
                // A Column: AnimatedVisibility lays its children on top of each other, which drew the Add cooling button over the
                // first seat's slider.
                Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
                    // Each seat has its own full-width slider, in the car's seat order. A seat the car does not have is not drawn.
                    // How many levels a seat has is the hardware's, not the API's (it reports only the current state): the front
                    // row steps three each way, a rear heated seat is a single on -- the EV6 owner's report, and most cars.
                    val rows = buildList {
                        if (seats.driverHeat || seats.driverCool) {
                            add(SeatSlider(strings.seatDriver, driver, heatSteps(seats.driverHeat, rear = false, reportedSeats?.flSeatHeatState), coolSteps(seats.driverCool, reportedSeats?.flSeatHeatState), onDriver))
                        }
                        if (seats.passHeat || seats.passCool) {
                            add(SeatSlider(strings.seatPassenger, passenger, heatSteps(seats.passHeat, rear = false, reportedSeats?.frSeatHeatState), coolSteps(seats.passCool, reportedSeats?.frSeatHeatState), onPassenger))
                        }
                        if (seats.rearLeftHeat || seats.rearLeftCool) {
                            add(SeatSlider(strings.rearLeft, rearLeft, heatSteps(seats.rearLeftHeat, rear = true, reportedSeats?.rlSeatHeatState), coolSteps(seats.rearLeftCool, reportedSeats?.rlSeatHeatState), onRearLeft))
                        }
                        if (seats.rearRightHeat || seats.rearRightCool) {
                            add(SeatSlider(strings.rearRight, rearRight, heatSteps(seats.rearRightHeat, rear = true, reportedSeats?.rrSeatHeatState), coolSteps(seats.rearRightCool, reportedSeats?.rrSeatHeatState), onRearRight))
                        }
                    }
                    SeatSliders(rows)
                    // Whether a car's seats are ventilated is not in the car's data, so cooling starts off; it is offered here, where it
                    // is looked for, not only in the car's settings (GitHub issue #17). It folds away once cooling is added.
                    ExpandVisibility(onAddSeatCooling != null && !seats.driverCool && !seats.passCool) {
                        MorphTextButton(
                            text = strings.ventilatedSeatsAddCooling, onClick = { onAddSeatCooling?.invoke() },
                            modifier = Modifier.fillMaxWidth(), emphasis = ButtonEmphasis.Tonal,
                        )
                    }
                }
            }
        }

        // No "Save" heading: the button says it. The preset editor passes no save; it has its own.
        if (onSaveAsPreset != null) {
            MorphTextButton(
                text = strings.saveAsPreset, onClick = onSaveAsPreset, modifier = Modifier.fillMaxWidth(),
                emphasis = ButtonEmphasis.Confirm,
            )
        }
    }
}
