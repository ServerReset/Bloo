package com.bloo.bluelink.car

import android.text.format.DateFormat
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.ui.strings.BlooStrings
import java.util.Date

/** One labeled fact on the detail screen; [text] is null when the title is the whole statement. */
internal data class CarFact(val title: String, val text: String? = null)

/**
 * One car on the car display, opened from the garage list: its facts, localized, and when they were
 * fetched. Back returns to the garage.
 */
class CarDetailScreen(carContext: CarContext, private val line: CarLine) : Screen(carContext) {
    private val strings = carStrings(carContext)
    private val timeFormat = DateFormat.getTimeFormat(carContext)

    override fun onGetTemplate(): Template {
        val pane = Pane.Builder()
        carFacts(line.car, strings, line.climate).forEach { fact ->
            val row = Row.Builder().setTitle(fact.title)
            fact.text?.let { row.addText(it) }
            pane.addRow(row.build())
        }
        line.updatedAt?.let { at ->
            pane.addRow(
                Row.Builder()
                    .setTitle(strings.updatedTpl.replace("%1\$s", timeFormat.format(Date(at))))
                    .build(),
            )
        }
        return PaneTemplate.Builder(pane.build())
            .setHeader(
                Header.Builder()
                    .setTitle(line.name)
                    .setStartHeaderAction(Action.BACK)
                    .build(),
            )
            .build()
    }
}

/**
 * The facts a car's detail page lists, from the snapshot and the cached climate: pure, so the
 * mapping is unit-tested. Everything is read-only - there is no control to reach for while driving.
 */
internal fun carFacts(car: VehicleSnapshot, strings: BlooStrings, climate: CarClimate? = null): List<CarFact> = listOfNotNull(
    car.percent?.let { CarFact(strings.batteryWord, "$it%") },
    car.rangeMi?.let { CarFact(strings.statRange, "$it mi") },
    car.locked?.let { CarFact(if (it) strings.locked else strings.unlocked) },
    car.charging?.takeIf { it }?.let { CarFact(strings.charging) },
    // Climate from the cached status when there is one (richer), else the snapshot's on/off.
    if (climate == null) {
        car.climateOn?.let { CarFact(if (it) strings.climateOnWord else strings.climateOffWord) }
    } else {
        val title = when (climate.on) {
            true -> strings.climateOnWord
            false -> strings.climateOffWord
            null -> strings.climateSetpoint
        }
        CarFact(title, climate.setpoint)
    },
    climate?.defrost?.takeIf { it }?.let { CarFact(strings.rowDefrost, strings.on) },
    climate?.wheelHeat?.let { CarFact(strings.rowSteeringWheelHeat, "$it") },
) + climate?.seats.orEmpty().map { (seat, level) ->
    CarFact(strings.seatHeatLabelTpl.replace("%1\$s", seat), "$level")
}
