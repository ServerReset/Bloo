package com.bloo.bluelink.work

import com.bloo.bluelink.data.hasPermission
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.lastKnownStatus
import android.content.Context
import androidx.work.WorkerParameters
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.BlueLinkGate
import com.bloo.bluelink.data.CarAlerts
import com.bloo.bluelink.data.CredentialStore
import com.bloo.bluelink.data.LiveCharge
import com.bloo.bluelink.data.Notifications
import com.bloo.bluelink.data.SessionStore
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.isDriving
import com.bloo.bluelink.data.notificationPrefs
import com.bloo.bluelink.data.repositoryFor
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.sync.withLock
import com.bloo.bluelink.suspendRunCatching

/**
 * Periodically refreshes each signed-in car's status in the background and posts
 * service-due / door-open notifications even when the app is closed.
 */
class AlertWorker(context: Context, params: WorkerParameters) : BlooWorker(context, params) {
    /**
     * One ~30-minute tick: per signed-in brand and car, fetch last-known status under
     * [BlueLinkGate.statusMutex] (Blue Link 502s on overlapping requests), post [CarAlerts] and fold
     * the statuses into [SnapshotStore]. Per-car failures are absorbed; always returns success.
     */
    override suspend fun run(): Result {
        if (skipWhenLean(applicationContext, "alerts", 30 * 60_000L)) return Result.success()

        val store = SessionStore(applicationContext)
        val settings = SettingsStore(applicationContext)
        val prefs = settings.notificationPrefs()
        // Every type this poll drives, the live charging bar included, or a user who kept only one never gets it.
        if (!prefs.service && !prefs.doorOpen && !prefs.running && !prefs.unlocked && !prefs.charging &&
            !prefs.carStarted && !prefs.chargeComplete && !prefs.low12V && !prefs.tirePressure
        ) {
            return Result.success()
        }
        val strings = com.bloo.bluelink.data.notificationStringsPref(applicationContext, settings)
        // Logged so a slow foreground status fetch can be told apart from this worker holding the shared mutex.
        val workerStartedAt = System.currentTimeMillis()
        AppLog.log("AlertWorker: starting")

        // Collected and written ONCE below: each write re-encodes and commits the whole vehicle blob.
        val fetched = mutableMapOf<String, VehicleStatus>()
        // Best-known speed per car from the snapshot: many statuses carry no location, so isDriving alone
        // reads 0 mid-drive and the parked-car alerts would fire.
        val snapshots = suspendRunCatching { SnapshotStore(applicationContext).current().vehicles }.getOrDefault(emptyList())
        // Only a recent reading counts, or a stale mid-drive speed keeps a parked car "driving" forever.
        val now = System.currentTimeMillis()
        val snapshotDriving = snapshots.associate { it.vin to (it.isDriving && now - it.fetchedAt <= DRIVING_FRESH_MS) }
        // Vehicle identity from the snapshot too, saving a fleet fetch per brand; fetched only with no snapshot.
        val snapshotsByBrand = snapshots.groupBy { it.brand }

        val credentials = CredentialStore(applicationContext)
        for (brand in store.loggedInBrands()) {
            val repo = suspendRunCatching { repositoryFor(brand, store, credentials) }.getOrNull() ?: continue
            // Share the app-wide status gate so a foregrounded app and this worker
            // never issue overlapping requests (Blue Link 502s otherwise).
            val vehicles = snapshotsByBrand[brand]?.map { it.toVehicle() }.orEmpty().ifEmpty {
                AppLog.log("AlertWorker: requesting statusMutex for ${brand.label} vehicles()")
                suspendRunCatching { BlueLinkGate.statusMutex.withLock { repo.vehicles() } }.getOrElse { emptyList() }
            }
            for (v in vehicles) {
                AppLog.log("AlertWorker: requesting statusMutex for ${v.name}")
                val status = repo.lastKnownStatus(v)
                // Only a car we actually heard back about; a failed fetch contributes nothing.
                if (status != null) fetched[v.vin] = status
                suspendRunCatching {
                    // canDeliver keeps an undeliverable alert from being marked fired; re-read per tick so a grant applies next tick.
                    CarAlerts.evaluate(
                        settings, v, status, prefs,
                        canDeliver = Notifications.hasPermission(applicationContext),
                        // The status's own speed when it carries a location (it is the newest reading); the snapshot's otherwise.
                        driving = if (status?.vehicleLocation != null) status.isDriving else snapshotDriving[v.vin],
                    ).forEach {
                        Notifications.post(applicationContext, it.id, it.title, it.text, it.actions, it.channelId, it.localOnly, strings = strings)
                    }
                }
                // The live charging bar rides this poll too. `status != null`: a failed fetch would read as
                // "not charging" and cancel the bar.
                if (prefs.charging && status != null) {
                    val ev = status.evStatus
                    // Hand off to the 5-minute chain once charging starts; 30 minutes is too coarse.
                    if (ev?.batteryCharge == true) LiveChargePollWorker.kick(applicationContext)
                    suspendRunCatching {
                        LiveCharge.sync(context = applicationContext, settings = settings, v = v, ev = ev)
                    }
                }
            }
        }
        // One write for every car, every brand.
        suspendRunCatching { SnapshotStore(applicationContext).mergeStatuses(fetched) }
        AppLog.log("AlertWorker: done in ${System.currentTimeMillis() - workerStartedAt}ms, ${fetched.size} status(es)")
        return Result.success()
    }

    companion object {
        /**
         * Registers the 30-minute alert poll. Needs a network, so an offline device doesn't wake to
         * hold the status mutex on doomed fetches; no battery-not-low constraint, since these alerts
         * guard the car. UPDATE, not KEEP, so a changed request reaches existing installs while keeping the schedule.
         */
        fun schedule(context: Context) = enqueuePeriodic<AlertWorker>(context, "bloo_alerts", 30, TimeUnit.MINUTES)
    }
}

/** How old a snapshot's speed may be and still say the car is moving: a quarter of an hour. */
private const val DRIVING_FRESH_MS = 15L * 60_000L
