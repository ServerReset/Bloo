package com.bloo.bluelink.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.SnapshotStore.SnapshotData
import com.bloo.bluelink.data.StatusCache
import com.bloo.bluelink.data.VehicleSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** One garage car as the car screen shows it: the car, a one-line status, and when it was fetched. */
data class CarLine(val car: VehicleSnapshot, val detail: String, val updatedAt: Long? = null) {
    val name: String get() = car.name
}

/**
 * The garage as a car template: one row per car, following the same on-device snapshot the phone
 * app writes. The snapshot is a DataStore flow that re-emits on every write (even from the phone
 * process), so the car display updates itself; there is nothing to refresh by hand. A row opens
 * [CarDetailScreen] for that car.
 *
 * [lines] is injectable so the template can be rendered and updated in a test.
 */
class GarageCarScreen(
    carContext: CarContext,
    lines: Flow<List<CarLine>> = SnapshotStore(carContext).payload.map { snap ->
        // The snapshot alone does not say when each car was read: the status cache's fetch times do.
        carLines(snap, StatusCache(carContext).load().fetched, carStrings(carContext))
    },
) : Screen(carContext) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var cars: List<CarLine>? = null
    private val strings = carStrings(carContext)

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
        val list = ItemList.Builder()
        val current = cars
        val loading = current == null
        if (current.isNullOrEmpty()) {
            if (current != null) list.setNoItemsMessage(strings.widgetSignInToSeeCar)
            list.addItem(
                Row.Builder()
                    .setTitle(if (loading) strings.loading else strings.noCarsYetHeader)
                    .build(),
            )
        } else {
            current.forEach { line ->
                val row = Row.Builder()
                    .setTitle(line.name)
                    .addText(line.detail)
                    // A list row is selectable: it opens the car details.
                    .setOnClickListener { screenManager.push(CarDetailScreen(carContext, line)) }
                // How old the status is: the car display may show a snapshot hours old.
                line.updatedAt?.let { row.addText(strings.updatedTpl.replace("%1\$s", timeFormat.format(java.util.Date(it)))) }
                list.addItem(row.build())
            }
        }
        return ListTemplate.Builder()
            .setLoading(loading)
            .setHeader(Header.Builder().setTitle("Bloo").setStartHeaderAction(Action.APP_ICON).build())
            .setSingleList(list.build())
            .build()
    }

    private val timeFormat = android.text.format.DateFormat.getTimeFormat(carContext)
}

/** The car screen's rows from the stored garage snapshot: pure, so the mapping is unit-tested. */
internal fun carLines(
    snap: SnapshotData,
    fetched: Map<String, Long> = emptyMap(),
    strings: com.bloo.bluelink.ui.strings.BlooStrings = com.bloo.bluelink.ui.strings.StringsEn,
): List<CarLine> = snap.vehicles.map { v ->
    val parts = listOfNotNull(
        v.percent?.let { "$it%" },
        v.rangeMi?.let { "$it mi" },
        v.locked?.let { if (it) strings.locked else strings.unlocked },
        v.charging?.let { if (it) strings.charging else null },
        v.climateOn?.let { if (it) strings.climateOnWord else null },
    )
    CarLine(v, parts.joinToString(" · ").ifEmpty { "No status yet" }, updatedAt = fetched[v.vin])
}
