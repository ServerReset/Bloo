package com.bloo.bluelink.data

import android.content.Context
import kotlinx.coroutines.sync.withLock
import com.bloo.bluelink.suspendRunCatching

/** Commands in flight by car and action group; every path claims the same keys, so a car never gets one twice at once. */
object CarCommandGate {
    private val inFlight = HashSet<String>()

    /** The key for [action] on [vin], using the group of actions that cannot run together. */
    fun keyFor(vin: String, action: String): String = "$vin:${groupOf(action)}"

    /** Claims [key]; false when a command for it is already in flight. */
    @Synchronized
    fun begin(key: String): Boolean = inFlight.add(key)

    @Synchronized
    fun end(key: String) {
        inFlight.remove(key)
    }

    /** True while a command for [key] is in flight. */
    @Synchronized
    fun busy(key: String): Boolean = key in inFlight

    private fun groupOf(action: String): String = when (action) {
        CarAction.TOGGLE_LOCK, CarAction.LOCK, CarAction.UNLOCK -> "doors"
        CarAction.TOGGLE_CLIMATE, CarAction.CLIMATE_ON, CarAction.CLIMATE_OFF, CarAction.CLIMATE_SMART -> "climate"
        CarAction.TOGGLE_CHARGE, CarAction.CHARGE_ON, CarAction.CHARGE_OFF -> "charge"
        CarAction.SET_CHARGE_LIMITS -> "chargeLimit"
        CarAction.FLASH_LIGHTS, CarAction.HORN_AND_LIGHTS -> "hornLights"
        else -> action
    }
}

/**
 * The canonical failure sentences [CarCommandRunner] puts in a result's message, as one enum so
 * the phone and the watch each map the kind to their own words in one place. The sentence is
 * data (it crosses to the watch and into logs), so it stays English in every language.
 */
enum class CommandFailure(val sentence: String) {
    ALREADY_SENDING("Already sending that"),
    NO_ANSWER("No answer from the car. It may still have done it; refresh to check."),
    CAR_NOT_FOUND("Car not found"),
    UNKNOWN_ACTION("Unknown action"),
    COULDNT_REFRESH("Couldn't refresh"),
}

/** Which canonical failure [message] is, or null when it is not one of them. */
fun commandFailureOf(message: String?): CommandFailure? =
    CommandFailure.entries.firstOrNull { it.sentence == message }

/**
 * Executes a [CarCommand] against the car backend using the stored session, and folds the result
 * into the on-disk [SnapshotStore].
 */
object CarCommandRunner {
    /** The longest a command may take, lock wait and the car's answer together. */
    private const val COMMAND_TIMEOUT_MS = 3 * 60_000L

    /** Runs [command]; failures become a failed [CarCommandResult] rather than throwing. */
    suspend fun execute(context: Context, command: CarCommand): CarCommandResult {
        // REFRESH isn't a car action: it takes the status lock itself, so it runs before ours.
        if (command.action == CarAction.REFRESH) {
            val ok = suspendRunCatching { refresh(context, command.vin, force = false) }.getOrDefault(false)
            return CarCommandResult(command.vin, command.action, ok = ok, message = if (ok) null else CommandFailure.COULDNT_REFRESH.sentence)
        }
        // A repeat of an in-flight command is refused, not queued; the first one reports.
        val key = CarCommandGate.keyFor(command.vin, command.action)
        val door = LockLog.isDoorAction(command.action)
        if (door) LockLog.log("${command.action} requested for ${command.vin} by a background path (widget, watch, notification or AutoLock)")
        if (!CarCommandGate.begin(key)) {
            if (door) LockLog.log("${command.action} refused: another door command for this car is already in flight")
            return CarCommandResult(command.vin, command.action, ok = false, message = CommandFailure.ALREADY_SENDING.sentence, refused = true)
        }
        try {
            val startedAt = System.currentTimeMillis()
            // Capped as a whole (lock wait and the car's answer), as the app's own commands are: a stalled one held its gate for good, so
            // the widget's or watch's button stayed busy and every retry was refused as "Already sending that".
            val result = kotlinx.coroutines.withTimeoutOrNull(COMMAND_TIMEOUT_MS) { dispatch(context, command) }
                ?: CarCommandResult(command.vin, command.action, ok = false, message = CommandFailure.NO_ANSWER.sentence)
            // How long it took, so a report shows a slow command beside the "another command is running" refusals it causes.
            if (door) {
                LockLog.log(
                    "${command.action} ended after ${System.currentTimeMillis() - startedAt}ms: ok=${result.ok} " +
                        "refused=${result.refused} message=${result.message}",
                )
            }
            AppLog.log("${command.action} finished in ${System.currentTimeMillis() - startedAt}ms (${if (result.ok) "ok" else "failed"}).")
            return result
        } finally {
            CarCommandGate.end(key)
        }
    }

    private suspend fun dispatch(context: Context, command: CarCommand): CarCommandResult {
        val store = SnapshotStore(context)
        // Smart climate's weather lookup is network, so it happens BEFORE the lock (the lock is the whole account's).
        val smart = if (command.action == CarAction.CLIMATE_SMART) smartClimateRequestFor(context, command.vin) else null
        // The account-wide lock every command path uses: BlueLink 502s on overlapping requests.
        val queuedAt = System.currentTimeMillis()
        return BlueLinkGate.statusMutex.withLock {
            // Read the target vehicle's snapshot INSIDE the lock so the toggle direction is decided
            // from state serialized against every other command path.
            val snap = store.current().vehicles.firstOrNull { it.vin == command.vin }
                ?: return@withLock CarCommandResult(command.vin, command.action, ok = false, message = CommandFailure.CAR_NOT_FOUND.sentence)
            val v = snap.toVehicle()
            if (LockLog.isDoorAction(command.action)) {
                LockLog.log("${command.action} got the request queue after ${System.currentTimeMillis() - queuedAt}ms; ${LockLog.snapshot(snap)}")
            }
            val repo = repositoryFor(v.brand, SessionStore(context), CredentialStore(context))
            val climate = ClimateRequest(
                tempF = command.tempF, defrost = command.defrost, durationMinutes = command.durationMinutes,
                steeringWheelHeat = WheelHeatLevel.fromApi(command.steeringWheelHeat),
                seatFrontLeft = SeatLevel.fromApi(command.seatFrontLeft),
                seatFrontRight = SeatLevel.fromApi(command.seatFrontRight),
                seatRearLeft = SeatLevel.fromApi(command.seatRearLeft),
                seatRearRight = SeatLevel.fromApi(command.seatRearRight),
            )
            suspendRunCatching {
                // Optimistic climate flag only where status can confirm it (Brand.reportsClimateState); else unknown.
                fun climateFlag(on: Boolean): Boolean? =
                    if (v.brand.reportsClimateState) on else null
                val updated = when (command.action) {
                    CarAction.TOGGLE_LOCK ->
                        if (snap.locked == true) { repo.unlock(v); snap.copy(locked = false) }
                        else { repo.lock(v); snap.copy(locked = true) }
                    CarAction.LOCK -> { repo.lock(v); snap.copy(locked = true) }
                    CarAction.UNLOCK -> { repo.unlock(v); snap.copy(locked = false) }
                    CarAction.TOGGLE_CLIMATE ->
                        if (snap.climateOn == true) { repo.stopClimate(v); snap.copy(climateOn = climateFlag(false)) }
                        else {
                            // The car rejects remote climate while moving.
                            if (snap.isDriving) error("Can't start climate while driving")
                            repo.startClimate(v, climate); snap.copy(climateOn = climateFlag(true))
                        }
                    CarAction.CLIMATE_ON -> {
                        if (snap.isDriving) error("Can't start climate while driving")
                        repo.startClimate(v, climate); snap.copy(climateOn = climateFlag(true))
                    }
                    CarAction.CLIMATE_SMART ->
                        if (snap.climateOn == true) { repo.stopClimate(v); snap.copy(climateOn = climateFlag(false)) }
                        else {
                            if (snap.isDriving) error("Can't start climate while driving")
                            repo.startClimate(v, smart ?: error("No weather for smart climate"))
                            snap.copy(climateOn = climateFlag(true))
                        }
                    CarAction.CLIMATE_OFF -> { repo.stopClimate(v); snap.copy(climateOn = climateFlag(false)) }
                    CarAction.TOGGLE_CHARGE ->
                        if (snap.charging == true) { repo.stopCharge(v); snap.copy(charging = false) }
                        else { repo.startCharge(v); snap.copy(charging = true) }
                    CarAction.CHARGE_ON -> { repo.startCharge(v); snap.copy(charging = true) }
                    CarAction.CHARGE_OFF -> { repo.stopCharge(v); snap.copy(charging = false) }
                    CarAction.SET_CHARGE_LIMITS -> { repo.setChargeTargets(v, command.acLimit, command.dcLimit); snap }
                    // Momentary: no snapshot field to flip.
                    CarAction.FLASH_LIGHTS -> { repo.flashLights(v); snap }
                    CarAction.HORN_AND_LIGHTS -> { repo.hornAndLights(v); snap }
                    CarAction.LOCATE -> {
                        val loc = repo.location(v) ?: error("Couldn't get the car's location")
                        snap.copy(lat = loc.latitude, lon = loc.longitude)
                    }
                    else -> return@withLock CarCommandResult(command.vin, command.action, ok = false, message = CommandFailure.UNKNOWN_ACTION.sentence)
                }
                store.updateVehicle(updated)
                AppLog.log("${command.action} → ${v.name}")
                CarCommandResult(command.vin, command.action, ok = true)
            }.getOrElse { e ->
                if (LockLog.isDoorAction(command.action)) LockLog.log("${command.action} threw ${LockLog.failure(e)}")
                AppLog.log("Command failed (${command.action}): ${e.message}")
                CarCommandResult(command.vin, command.action, ok = false, message = e.message ?: "Command failed")
            }
        }
    }

    /** Resolve a TOGGLE_* verb into its explicit direction from [snap]. */
    fun resolveToggle(snap: VehicleSnapshot, action: String): String = when (action) {
        CarAction.TOGGLE_LOCK ->
            if (snap.locked == true) CarAction.UNLOCK else CarAction.LOCK
        CarAction.TOGGLE_CLIMATE, CarAction.CLIMATE_SMART ->
            if (snap.climateOn == true) CarAction.CLIMATE_OFF else CarAction.CLIMATE_ON
        CarAction.TOGGLE_CHARGE ->
            if (snap.charging == true) CarAction.CHARGE_OFF else CarAction.CHARGE_ON
        else -> action
    }

    /**
     * The snapshot a command is expected to produce, for instant optimistic UI. Climate is gated by
     * [Brand.reportsClimateState], the same flag [execute]'s own `climateFlag` helper reads.
     */
    fun optimistic(snap: VehicleSnapshot, action: String): VehicleSnapshot {
        val climateKnown = snap.brand.reportsClimateState
        return when (action) {
            CarAction.TOGGLE_LOCK -> snap.copy(locked = !(snap.locked ?: false))
            CarAction.LOCK -> snap.copy(locked = true)
            CarAction.UNLOCK -> snap.copy(locked = false)
            CarAction.TOGGLE_CLIMATE, CarAction.CLIMATE_SMART ->
                snap.copy(climateOn = if (climateKnown) !(snap.climateOn ?: false) else null)
            CarAction.CLIMATE_ON -> snap.copy(climateOn = if (climateKnown) true else null)
            CarAction.CLIMATE_OFF -> snap.copy(climateOn = if (climateKnown) false else null)
            CarAction.TOGGLE_CHARGE -> snap.copy(charging = !(snap.charging ?: false))
            CarAction.CHARGE_ON -> snap.copy(charging = true)
            CarAction.CHARGE_OFF -> snap.copy(charging = false)
            else -> snap
        }
    }

    /**
     * Refresh one car (blank [vin] → all) into the snapshots. [force] wakes the car for a live pull; false reads the
     * server's last-known status, light enough for background polls without draining the 12V battery.
     */
    suspend fun refresh(
        context: Context,
        vin: String,
        force: Boolean = true,
        /** Receives every full VehicleStatus fetched, by VIN (the snapshot keeps only a few fields). */
        onStatuses: (suspend (Map<String, VehicleStatus>) -> Unit)? = null,
    ): Boolean {
        val store = SnapshotStore(context)
        val targets = store.current().vehicles.let { all ->
            if (vin.isBlank()) all else all.filter { it.vin == vin }
        }
        val merged = mutableListOf<VehicleSnapshot>()
        val fetched = mutableMapOf<String, VehicleStatus>()
        BlueLinkGate.statusMutex.withLock {
            // One repo per brand, so its account-wide vehicle-list cache is reused across cars.
            val reposByBrand = mutableMapOf<Brand, VehicleRepository>()
            // Written once at the end, not per car.
            targets.forEach { snap ->
                suspendRunCatching {
                    val v = snap.toVehicle()
                    val brand = v.brand
                    val repo = reposByBrand.getOrPut(brand) {
                        repositoryFor(brand, SessionStore(context), CredentialStore(context))
                    }
                    repo.status(v, refresh = force)?.let {
                        // Only when the status carried no GPS.
                        val fix = if (it.vehicleLocation == null) {
                            suspendRunCatching { repo.location(v) }.getOrNull()
                        } else {
                            null
                        }
                        merged += snap.merged(it, fix)
                        fetched[v.vin] = it
                    }
                }
            }
            // Still INSIDE the lock, deliberately.
            store.updateVehicles(merged)
        }
        // Outside the lock (caller code), and only when something was fetched, so a total failure isn't read as "clear everything".
        if (fetched.isNotEmpty()) onStatuses?.invoke(fetched)
        return merged.isNotEmpty()
    }
}

/** The smart-climate request for [w]: [smartClimatePlan]'s target, plus seats/wheel/defrost when [caps] are known. */
fun smartClimateRequest(
    w: Weather,
    choices: List<ClimateChoice> = emptyList(),
    caps: ComfortCaps? = null,
    model: ComfortModel? = null,
): ClimateRequest {
    val base = ClimateRequest(
        tempF = smartClimatePlan(w, choices).targetF,
        defrost = false,
        durationMinutes = DEFAULT_CLIMATE_DURATION_MIN,
    )
    val comfort = caps?.let { smartComfort(w, it, model) } ?: return base
    return base.copy(
        defrost = comfort.defrost,
        steeringWheelHeat = comfort.wheel,
        seatFrontLeft = comfort.seatDriver,
        seatFrontRight = comfort.seatPassenger,
        seatRearLeft = comfort.seatRearLeft,
        seatRearRight = comfort.seatRearRight,
    )
}

/** Smart-climate request for [vin] from the weather where it's parked, or null. Network: call outside the account lock. */
suspend fun smartClimateRequestFor(context: Context, vin: String): ClimateRequest? {
    val snap = SnapshotStore(context).current().vehicles.firstOrNull { it.vin == vin } ?: return null
    if (snap.climateOn == true) return null
    return smartClimateRequestFor(context, snap)
}

/** The smart-climate request for [snap] from the weather where it is parked, or null with no location or no weather. Network. */
suspend fun smartClimateRequestFor(context: Context, snap: VehicleSnapshot): ClimateRequest? {
    val lat = snap.lat ?: return null
    val lon = snap.lon ?: return null
    val weather = WeatherApi.fetch(lat, lon) ?: return null
    return smartClimateRequest(weather, ClimateChoices.list(context, snap.vin), ComfortCaps.decode(snap.comfortCaps), snap.comfortModel?.let { ComfortModel.decode(it) })
}
