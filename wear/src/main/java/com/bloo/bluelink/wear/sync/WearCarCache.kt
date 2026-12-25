package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.isStale
import com.bloo.bluelink.data.reconciledWith
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The cars the watch holds. Immutable; [version] rises each time anything in it changes. */
data class WearCarState(
    val version: Long = 0L,
    val cars: List<VehicleSnapshot> = emptyList(),
    /** The car selected on the phone; null until the phone says. */
    val selectedVin: String? = null,
    /** True once the phone has pushed this session. Never cleared: the Data Layer has no disconnect to clear it with. */
    val connected: Boolean = false,
)

/** [WearCarState] as a screen shows it: [staleVins] are the cars whose reading is old enough to doubt. */
data class WearUiState(
    val cars: List<VehicleSnapshot> = emptyList(),
    val selectedVin: String? = null,
    val connected: Boolean = false,
    val staleVins: Set<String> = emptySet(),
)

internal fun WearCarState.toUi(now: Long) =
    WearUiState(cars, selectedVin, connected, cars.filter { it.isStale(now) }.mapTo(HashSet()) { it.vin })

/**
 * The one holder of [WearCarState], merging monotonically: the newest push says which cars there are, and for each car
 * an older reading never overwrites a newer one, whether it came from the phone, the store or the watch's own refresh.
 */
internal class WearCarCache {
    class Change(val before: WearCarState, val after: WearCarState)

    private val _state = MutableStateFlow(WearCarState())
    val state: StateFlow<WearCarState> = _state

    private var lastSentAtMs = 0L

    /** Whether a push sent at [sentAtMs] is not older than the last applied; 0 (an older phone) is always taken. */
    @Synchronized
    fun accepts(sentAtMs: Long): Boolean = sentAtMs == 0L || sentAtMs >= lastSentAtMs

    /** The cars stored on the watch, taken only while nothing has arrived yet. */
    @Synchronized
    fun seed(cars: List<VehicleSnapshot>) {
        if (_state.value.version == 0L && cars.isNotEmpty()) apply(_state.value.copy(cars = cars))
    }

    /** A push from the phone, or null when it is older than one already applied. */
    @Synchronized
    fun push(cars: List<VehicleSnapshot>, selectedVin: String?, sentAtMs: Long): Change? {
        if (!accepts(sentAtMs)) return null
        lastSentAtMs = maxOf(lastSentAtMs, sentAtMs)
        return apply(_state.value.copy(cars = merged(cars), selectedVin = selectedVin, connected = true))
    }

    /** What the watch's own command or refresh left in the store. The phone's selection stays as it was. */
    @Synchronized
    fun local(cars: List<VehicleSnapshot>): Change = apply(_state.value.copy(cars = merged(cars)))

    private fun merged(incoming: List<VehicleSnapshot>): List<VehicleSnapshot> {
        val held = _state.value.cars.associateBy { it.vin }
        return incoming.map { car -> held[car.vin]?.let { car.reconciledWith(it) } ?: car }
    }

    private fun apply(next: WearCarState): Change {
        val before = _state.value
        if (next != before) _state.value = next.copy(version = before.version + 1)
        return Change(before, _state.value)
    }
}
