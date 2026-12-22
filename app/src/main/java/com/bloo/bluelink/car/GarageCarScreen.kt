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
import kotlinx.coroutines.launch

/** One garage car as the car screen shows it: a name and a one-line status. */
data class CarLine(val name: String, val detail: String)

/**
 * The garage as a car template: one row per car, read from the same on-device snapshot the phone
 * app writes, so the car shows the last known status without a network call.
 *
 * [load] is injectable so the template can be rendered in a test without the app's stored data.
 */
class GarageCarScreen(
    carContext: CarContext,
    private val load: suspend () -> List<CarLine> = { carLines(SnapshotStore(carContext).current()) },
) : Screen(carContext) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lines: List<CarLine>? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) { scope.cancel() }
        })
        reload()
    }

    private fun reload() {
        scope.launch {
            lines = load()
            invalidate()
        }
    }

    override fun onGetTemplate(): Template {
        val pane = Pane.Builder()
        val current = lines
        when {
            current == null -> pane.setLoading(true).addRow(Row.Builder().setTitle("Loading").build())
            current.isEmpty() -> pane.addRow(
                Row.Builder()
                    .setTitle("No cars yet")
                    .addText("Sign in to Bloo on your phone first.")
                    .build(),
            )
            else -> current.forEach { line ->
                pane.addRow(Row.Builder().setTitle(line.name).addText(line.detail).build())
            }
        }
        // Refresh re-reads the phone's snapshot: the car's last status may have changed since this
        // screen was built (the car app has no live link of its own).
        val refresh = Action.Builder()
            .setTitle("Refresh")
            .setOnClickListener { reload() }
            .build()
        return PaneTemplate.Builder(pane.build())
            .setHeader(
                Header.Builder()
                    .setTitle("Bloo")
                    .setStartHeaderAction(Action.APP_ICON)
                    .addEndHeaderAction(refresh)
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
