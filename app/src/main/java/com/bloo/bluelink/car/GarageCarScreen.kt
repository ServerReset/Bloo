package com.bloo.bluelink.car

import android.text.format.DateFormat
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.SectionedItemList
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.bloo.bluelink.R
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.SnapshotStore.SnapshotData
import com.bloo.bluelink.data.StatusCache
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.ui.strings.BlooStrings
import java.util.Date
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** One garage car as the car screen shows it: the car, a one-line status, when it was fetched, and its cached climate. */
data class CarLine(
    val car: VehicleSnapshot,
    val detail: String,
    val updatedAt: Long? = null,
    val climate: CarClimate? = null,
) {
    val name: String get() = car.name
}

/**
 * Read-only climate facts from the LAST status the phone pulled and cached. Nothing here asks the
 * car anything: while driving, a live pull would be slow and useless, so the display shows what is
 * already on the phone.
 */
data class CarClimate(
    val on: Boolean? = null,
    /** The climate setpoint, as the car reported it (unit included). */
    val setpoint: String? = null,
    val defrost: Boolean? = null,
    val wheelHeat: Int? = null,
    /** Seat label to level, only the seats actually heating or venting. */
    val seats: List<Pair<String, Int>> = emptyList(),
)

/** The climate a cached status carries, or null when it carries none. Pure, so it is unit-tested. */
internal fun carClimate(status: VehicleStatus?, strings: BlooStrings): CarClimate? {
    if (status == null) return null
    val seat = status.seatHeaterVentState
    val seats = listOf(
        strings.seatDriver to seat?.flSeatHeatState,
        strings.seatPassenger to seat?.frSeatHeatState,
        strings.seatRearLeft to seat?.rlSeatHeatState,
        strings.seatRearRight to seat?.rrSeatHeatState,
    ).mapNotNull { (label, level) -> level?.takeIf { it > 0 }?.let { label to it } }
    val climate = CarClimate(
        on = status.airCtrlOn,
        setpoint = status.airTemp?.let { temp -> temp.value?.let { v -> "$v°" + if (temp.unit == 0) "C" else "F" } },
        defrost = status.defrost,
        wheelHeat = status.steerWheelHeat?.takeIf { it > 0 },
        seats = seats,
    )
    return climate.takeIf { it.on != null || it.setpoint != null || it.defrost != null || it.wheelHeat != null || it.seats.isNotEmpty() }
}

/** A titled group of cars on the car display. */
data class CarSection(val title: String, val lines: List<CarLine>)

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
        // Already-pulled data only: the snapshot, and the last status the phone cached.
        val cached = StatusCache(carContext).load()
        carLines(snap, cached.fetched, cached.statuses, carStrings(carContext))
    },
) : Screen(carContext) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var cars: List<CarLine>? = null
    private val strings = carStrings(carContext)
    private val timeFormat = DateFormat.getTimeFormat(carContext)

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
        val current = cars
        val loading = current == null
        val list = ListTemplate.Builder()
            .setLoading(loading)
            .setHeader(Header.Builder().setTitle("Bloo").setStartHeaderAction(Action.APP_ICON).build())
        if (current.isNullOrEmpty()) {
            val items = ItemList.Builder()
            items.addItem(Row.Builder().setTitle(if (loading) strings.loading else strings.noCarsYetHeader).build())
            if (current != null) items.setNoItemsMessage(strings.widgetSignInToSeeCar)
            list.setSingleList(items.build())
        } else {
            // Charging cars get their own section first: that is the one thing worth a glance while driving.
            carSections(current, strings).forEach { section ->
                val items = ItemList.Builder()
                section.lines.forEach { items.addItem(carRow(it)) }
                list.addSectionedList(SectionedItemList.create(items.build(), section.title))
            }
        }
        return list.build()
    }

    private fun carRow(line: CarLine): Row {
        val row = Row.Builder()
            .setTitle(line.name)
            .addText(line.detail)
            .setImage(CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_launcher_foreground)).build())
            .setOnClickListener { screenManager.push(CarDetailScreen(carContext, line)) }
        // How old the status is: the car display may show a snapshot hours old.
        line.updatedAt?.let { row.addText(strings.updatedTpl.replace("%1\$s", timeFormat.format(Date(it)))) }
        return row.build()
    }
}

/** The garage grouped for the car list: charging cars under their own header, the rest together. Pure, so it is unit-tested. */
internal fun carSections(lines: List<CarLine>, strings: BlooStrings): List<CarSection> {
    val (charging, rest) = lines.partition { it.car.charging == true }
    return listOfNotNull(
        charging.takeIf { it.isNotEmpty() }?.let { CarSection(strings.chargingGroup, it) },
        rest.takeIf { it.isNotEmpty() }?.let { CarSection(strings.carGroup, it) },
    )
}

/** The car screen's rows from the stored garage snapshot: pure, so the mapping is unit-tested. */
internal fun carLines(
    snap: SnapshotData,
    fetched: Map<String, Long> = emptyMap(),
    statuses: Map<String, VehicleStatus> = emptyMap(),
    strings: BlooStrings = com.bloo.bluelink.ui.strings.StringsEn,
): List<CarLine> = snap.vehicles.map { v ->
    val parts = listOfNotNull(
        v.percent?.let { "$it%" },
        v.rangeMi?.let { "$it mi" },
        v.locked?.let { if (it) strings.locked else strings.unlocked },
        v.charging?.let { if (it) strings.charging else null },
        v.climateOn?.let { if (it) strings.climateOnWord else null },
    )
    CarLine(v, parts.joinToString(" · ").ifEmpty { strings.noStatusYet }, updatedAt = fetched[v.vin], climate = carClimate(statuses[v.vin], strings))
}
