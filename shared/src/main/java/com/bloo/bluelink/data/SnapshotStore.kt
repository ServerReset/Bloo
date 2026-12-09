package com.bloo.bluelink.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import com.bloo.bluelink.suspendRunCatching

/**
 * A small, on-disk projection of each vehicle's latest state. Background
 * workers and command runners run outside the in-memory ViewModel and can't
 * reach it, so the app mirrors what they need here.
 */
@Serializable
data class VehicleSnapshot(
    val vin: String,
    val name: String,
    val model: String,
    val isEv: Boolean,
    /** Has a chargeable battery, per the user's powertrain override (a PHEV the API reports as gas). Defaults to [isEv]. */
    val hasBattery: Boolean = isEv,
    val regId: String = "",
    val generation: String = "2",
    val brandIndicator: String = "H",
    val percent: Int? = null,
    val rangeMi: Int? = null,
    /** Unrounded [rangeMi], so km surfaces convert the car's own figure (rounding first turned 263 km into 262). Null from an older phone. */
    val rangeMiExact: Double? = null,
    val locked: Boolean? = null,
    val charging: Boolean? = null,
    val climateOn: Boolean? = null,
    val engineOn: Boolean? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    /** The short name of the place the car is at, from the phone's lookup of its position (null until one is made). */
    val place: String? = null,
    /** The car's raw reported speed VALUE from the API's `{value, unit}` pair, unit discarded at capture,
     *  so the actual unit is unestablished. Only safe for "above zero" checks ([isDriving]); resolve the
     *  unit (and rename) before displaying it. */
    val speedMph: Double? = null,
    val updated: String? = null,
    /** Wall-clock ms of the last fresh data from the car; 0 = unknown. Lets glanceable surfaces flag stale data. */
    val fetchedAt: Long = 0L,
    val odometer: String? = null,
    /** User-entered license plate and service-due tracking, mirrored for other snapshot readers. */
    val licensePlate: String? = null,
    val lastServiceMiles: Int? = null,
    val serviceIntervalMiles: Int? = null,
    /** Charge limit (1..100) for the current plug (see [EvStatus.targetForCurrentPlug]), or null; for out-of-process "will charge" splits. */
    val chargeLimitPct: Int? = null,
    /** Minutes until charged, while charging and reported; null otherwise. For glanceable surfaces. */
    val chargeMinutes: Int? = null,
    /** What this car can heat and cool (see [ComfortCaps.encode]), for smart comfort in the background. Null until the phone has it. */
    val comfortCaps: String? = null,
    /** What smart comfort has learned for this car (see [ComfortModel.encode]). */
    val comfortModel: String? = null,
) {
    /** Rebuild the command-capable Vehicle. */
    fun toVehicle(): Vehicle = Vehicle(
        vin = vin,
        regId = regId,
        name = name,
        model = model,
        generation = generation,
        brandIndicator = brandIndicator,
        isEv = isEv,
        odometer = odometer,
    )
}

/** Snapshot equivalent of AppViewModel.isDriving(), for out-of-process command runners. */
val VehicleSnapshot.isDriving: Boolean get() = (speedMph ?: 0.0) > 0.0

/**
 * Fold a freshly fetched status into an existing snapshot.
 *
 * [location] is a separately-fetched position for brands (Canada, Europe) whose STATUS carries
 * none. The status wins when it has a coordinate.
 */
fun VehicleSnapshot.merged(status: VehicleStatus, location: GeoLocation? = null): VehicleSnapshot {
    // hasBattery, not isEv: a PHEV the API reports as gas must keep battery (not fuel) readouts.
    val pct = status.percentFor(hasBattery)
    val rangeExact = status.rangeMiFor(hasBattery)
    val range = rangeExact?.let { kotlin.math.round(it).toInt() }
    // Local so the nullable property smart-casts reliably.
    val ev = status.evStatus
    return copy(
        percent = pct ?: percent,
        rangeMi = range ?: rangeMi,
        rangeMiExact = rangeExact ?: rangeMiExact,
        locked = status.doorLock ?: locked,
        charging = status.evStatus?.batteryCharge ?: charging,
        climateOn = status.airCtrlOn ?: climateOn,
        engineOn = status.engine ?: engineOn,
        // GeoLocation is flat (latitude/longitude/speed); VehicleLocation nests them under coord/speed.value.
        lat = status.vehicleLocation?.coord?.lat ?: location?.latitude ?: lat,
        lon = status.vehicleLocation?.coord?.lon ?: location?.longitude ?: lon,
        speedMph = status.vehicleLocation?.speed?.value ?: location?.speed ?: speedMph,
        updated = status.dateTime ?: updated,
        // Not the `new ?: old` shape: only a status with no evStatus keeps the old value.
        // displayChargeLimit (not targetForCurrentPlug) so an unplugged EV still resolves to its configured limit.
        chargeLimitPct = if (ev != null) ev.displayChargeLimit() else chargeLimitPct,
        // Time left belongs to the charge session this status describes, so a status with an evStatus replaces it (or clears it).
        chargeMinutes = if (ev != null) ev.minutesToFull?.takeIf { ev.batteryCharge == true && it > 0 } else chargeMinutes,
        // A just-fetched status makes the data current.
        fetchedAt = System.currentTimeMillis(),
    )
}

/**
 * Reconcile with stored [old] for [SnapshotStore.saveVehiclesNewerStatusWins]: identity from this one, status from the more
 * recently fetched (tie keeps this), gaps filled from the other, place kept when this has none.
 */
internal fun VehicleSnapshot.reconciledWith(old: VehicleSnapshot): VehicleSnapshot {
    val statusFrom = if (old.fetchedAt > fetchedAt) withStatusOf(old).keepingStatusOf(this) else keepingStatusOf(old)
    return statusFrom.copy(place = place ?: old.place)
}

/** This snapshot's identity with [other]'s status fields (the same fields [keepingStatusOf] carries). */
internal fun VehicleSnapshot.withStatusOf(other: VehicleSnapshot): VehicleSnapshot = copy(
    percent = other.percent,
    rangeMi = other.rangeMi,
    rangeMiExact = other.rangeMiExact,
    locked = other.locked,
    charging = other.charging,
    chargeMinutes = other.chargeMinutes,
    climateOn = other.climateOn,
    engineOn = other.engineOn,
    lat = other.lat,
    lon = other.lon,
    speedMph = other.speedMph,
    updated = other.updated,
    chargeLimitPct = other.chargeLimitPct,
    fetchedAt = other.fetchedAt,
)

/** Status fields this snapshot lacks filled from [old] (`new ?: old`); identity and user-entered fields are not carried forward. */
internal fun VehicleSnapshot.keepingStatusOf(old: VehicleSnapshot): VehicleSnapshot = copy(
    percent = percent ?: old.percent,
    rangeMi = rangeMi ?: old.rangeMi,
    rangeMiExact = rangeMiExact ?: old.rangeMiExact,
    locked = locked ?: old.locked,
    charging = charging ?: old.charging,
    // Time left goes with the charging flag: a snapshot that says whether the car charges owns its figure.
    chargeMinutes = if (charging != null) chargeMinutes else old.chargeMinutes,
    climateOn = climateOn ?: old.climateOn,
    engineOn = engineOn ?: old.engineOn,
    lat = lat ?: old.lat,
    lon = lon ?: old.lon,
    speedMph = speedMph ?: old.speedMph,
    updated = updated ?: old.updated,
    chargeLimitPct = chargeLimitPct ?: old.chargeLimitPct,
    // 0 means "unknown", so it follows the same rule.
    fetchedAt = if (fetchedAt > 0L) fetchedAt else old.fetchedAt,
)

/** Persisted as one JSON blob under one key so list + selection are read and written atomically. */
@Serializable
private data class SnapshotPayload(
    val vehicles: List<VehicleSnapshot> = emptyList(),
    val selectedVin: String? = null,
)

// Corruption handler: a damaged file resets to empty instead of crashing every background reader.
private val Context.snapshotDataStore by safePreferencesDataStore("bloo_snapshots")

/**
 * Apply [updates] onto [existing] by VIN (extracted for JVM testing). Order is the existing
 * list's (user-visible pager order); VINs not in [existing] are ignored, not appended; the last
 * duplicate in [updates] wins.
 */
internal fun mergeVehicleUpdates(existing: List<VehicleSnapshot>, updates: List<VehicleSnapshot>): List<VehicleSnapshot> {
    if (updates.isEmpty()) return existing
    val byVin = updates.associateBy { it.vin }
    return existing.map { byVin[it.vin] ?: it }
}

/**
 * Reads and writes the on-disk [VehicleSnapshot] cache. Mutations are read-modify-write inside
 * DataStore's transactional [edit], so concurrent writers do not stomp on each other.
 */
class SnapshotStore(private val context: Context) {
    private val json = BlooJson

    private object Keys {
        val PAYLOAD = stringPreferencesKey(PrefKeys.PAYLOAD)
    }

    /** Live stream of the snapshot data; re-emits when the DataStore file changes, even from another process. */
    val payload: Flow<SnapshotData> = context.snapshotDataStore.data.map { prefs ->
        decode(prefs[Keys.PAYLOAD])
    }
        // DataStore only moves the file read off main; map{} runs in the collector's context, so parse on IO.
        .flowOn(Dispatchers.IO)

    /** One-shot read of the current snapshot data. */
    suspend fun current(): SnapshotData = withContext(Dispatchers.IO) {
        StartupTrace.markIfStarting(StartupLabels.SNAPSHOT_STORE_CURRENT_BEGIN)
        // .first() resumes on the caller's dispatcher, often main.
        decode(context.snapshotDataStore.data.first()[Keys.PAYLOAD])
    }

    /**
     * Forces the first DataStore read now (file-open + parse) on the startup warm-up thread,
     * so the cold-start garage publish via [current] skips that disk read.
     */
    suspend fun warmUp() {
        suspendRunCatching { context.snapshotDataStore.data.first() }
    }

    /**
     * Replace the vehicle list, keeping each surviving car's last-known status per field ([keepingStatusOf]).
     * For re-fetches that know identity but not state; [saveVehicles] stays wholesale (sign-out clears with it).
     */
    suspend fun saveVehiclesKeepingStatus(vehicles: List<VehicleSnapshot>) {
        if (vehicles.isEmpty()) return
        editPayload { existing ->
            val known = existing.vehicles.associateBy { it.vin }
            val merged = vehicles.map { fresh -> known[fresh.vin]?.let { fresh.keepingStatusOf(it) } ?: fresh }
            val selected = existing.selectedVin?.takeIf { sel -> merged.any { it.vin == sel } }
                ?: merged.firstOrNull()?.vin
            SnapshotPayload(merged, selected)
        }
    }

    /**
     * The app's save of its cars: identity from the app, but a stored status NEWER than the app's (written by a widget, watch or
     * background job) wins, so a just-locked car isn't overwritten with stale "unlocked".
     */
    suspend fun saveVehiclesNewerStatusWins(vehicles: List<VehicleSnapshot>) {
        editPayload { existing ->
            val known = existing.vehicles.associateBy { it.vin }
            val merged = vehicles.map { fresh -> known[fresh.vin]?.let { fresh.reconciledWith(it) } ?: fresh }
            val selected = existing.selectedVin?.takeIf { sel -> merged.any { it.vin == sel } } ?: merged.firstOrNull()?.vin
            SnapshotPayload(merged, selected)
        }
    }

    /** Replace the entire vehicle list. Keeps the selected VIN if still present, else selects the first car. */
    suspend fun saveVehicles(vehicles: List<VehicleSnapshot>) {
        editPayload { existing ->
            val selected = existing.selectedVin?.takeIf { sel -> vehicles.any { it.vin == sel } }
                ?: vehicles.firstOrNull()?.vin
            SnapshotPayload(vehicles, selected)
        }
    }

    /** Replace a single vehicle's snapshot (e.g. after a status refresh). */
    suspend fun updateVehicle(snapshot: VehicleSnapshot) = updateVehicles(listOf(snapshot))

    /** Merge several vehicles in one store write (cost and emissions are per write). Unknown VINs are ignored. */
    suspend fun updateVehicles(snapshots: List<VehicleSnapshot>) {
        if (snapshots.isEmpty()) return
        editPayload { existing -> SnapshotPayload(mergeVehicleUpdates(existing.vehicles, snapshots), existing.selectedVin) }
    }

    /** Fold fetched statuses into stored snapshots by VIN atomically, for pollers with no snapshot. Unknown VINs are skipped. */
    suspend fun mergeStatuses(statuses: Map<String, VehicleStatus>) {
        if (statuses.isEmpty()) return
        editPayload { existing ->
            if (existing.vehicles.isEmpty()) return@editPayload null
            SnapshotPayload(
                existing.vehicles.map { snap -> statuses[snap.vin]?.let { snap.merged(it) } ?: snap },
                existing.selectedVin,
            )
        }
    }

    /**
     * The one read-modify-write of the payload, inside the edit transaction; [transform] returns null to leave it unchanged.
     * On IO because it re-encodes the whole payload and is called from Main.immediate.
     */
    private suspend fun editPayload(transform: (SnapshotData) -> SnapshotPayload?) {
        withContext(Dispatchers.IO) {
            context.snapshotDataStore.edit { prefs ->
                val next = transform(decode(prefs[Keys.PAYLOAD])) ?: return@edit
                val encoded = json.encodeToString(SnapshotPayload.serializer(), next)
                prefs[Keys.PAYLOAD] = encoded
                // Warm the one-entry decode cache with what was just written, so the read that follows
                // a write (widget, watch push, AutoLock) does not decode the same JSON again.
                lastDecoded = encoded to SnapshotData(next.vehicles, next.selectedVin)
            }
        }
    }

    /** Parse the stored JSON into [SnapshotData]; null or corrupt input yields an empty payload rather than throwing. */
    private fun decode(raw: String?): SnapshotData {
        // Readers ask for the same blob in bursts (cold start reads it several times), so reuse the last parse for identical text.
        val last = lastDecoded
        if (raw != null && last != null && last.first == raw) return last.second
        val payload = raw?.let {
            runCatching { json.decodeFromString(SnapshotPayload.serializer(), it) }.getOrNull()
        } ?: SnapshotPayload()
        return SnapshotData(payload.vehicles, payload.selectedVin).also { if (raw != null) lastDecoded = raw to it }
    }

    /** Decoded view of the store: every known vehicle plus the selected VIN. */
    data class SnapshotData(
        val vehicles: List<VehicleSnapshot>,
        val selectedVin: String?,
    ) {
        /** The selected vehicle's snapshot, else the first vehicle, else null. */
        val selected: VehicleSnapshot?
            get() = vehicles.firstOrNull { it.vin == selectedVin } ?: vehicles.firstOrNull()
    }
}

/** The most recent parse of the stored blob and the text it came from, shared by every [SnapshotStore] (they are cheap and made per use). */
@Volatile private var lastDecoded: Pair<String, SnapshotStore.SnapshotData>? = null
