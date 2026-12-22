package com.bloo.bluelink.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.SnapshotStore.SnapshotData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** One garage car as the car screen shows it: a name and a one-line status. */
data class CarLine(val name: String, val detail: String)

/**
 * The garage as a car template: one row per car, following the same on-device snapshot the phone
 * app writes. The snapshot is a DataStore flow that re-emits on every write (even from the phone
 * process), so the car display updates itself; there is nothing to refresh by hand.
 *
 * [lines] is injectable so the template can be rendered and updated in a test.
 */
class GarageCarScreen(
    carContext: CarContext,
    lines: Flow<List<CarLine>> = SnapshotStore(carContext).payload.map { carLines(it) },
) : Screen(carContext) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var cars: List<CarLine>? = null
    // The same locale resolution as the app's notifications: the car host has no Compose theme.
    private val strings = com.bloo.bluelink.ui.strings.stringsFor(
        com.bloo.bluelink.ui.strings.resolveLanguage(
            "system",
            carContext.resources.configuration.locales[0]?.language ?: "",
        ),
    )

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) { scope.cancel() }
        })
        scope.launch {
            lines.collect { latest ->
                cars = latest
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val pane = Pane.Builder()
        val current = cars
        when {
            current == null -> pane.setLoading(true).addRow(Row.Builder().setTitle(strings.loading).build())
            current.isEmpty() -> pane.addRow(
                Row.Builder()
                    .setTitle(strings.noCarsYetHeader)
                    .addText(strings.widgetSignInToSeeCar)
                    .build(),
            )
            else -> current.forEach { line ->
                pane.addRow(Row.Builder().setTitle(line.name).addText(line.detail).build())
            }
        }
        return PaneTemplate.Builder(pane.build())
            .setHeader(
                Header.Builder()
                    .setTitle("Bloo")
                    .setStartHeaderAction(Action.APP_ICON)
                    .build(),
            )
            .build()
    }
}

/** The car screen's rows from the stored garage snapshot: pure, so the mapping is unit-tested. */
internal fun carLines(snap: SnapshotData): List<CarLine> = snap.vehicles.map { v ->
    val parts = listOfNotNull(
        v.percent?.let { "$it%" },
        v.rangeMi?.let { "$it mi" },
        v.locked?.let { if (it) "Locked" else "Unlocked" },
        v.charging?.let { if (it) "Charging" else null },
        v.climateOn?.let { if (it) "Climate on" else null },
    )
    CarLine(v.name, parts.joinToString(" · ").ifEmpty { "No status yet" })
}
