package com.bloo.bluelink.autolock

import com.bloo.bluelink.data.hasPermission
import com.bloo.bluelink.data.brand
import android.content.Context
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.BlueLinkGate
import com.bloo.bluelink.data.CredentialStore
import com.bloo.bluelink.data.SessionStore
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.toSnapshot
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.reportedAtMillis
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.CarCommand
import com.bloo.bluelink.data.CarCommandRunner
import com.bloo.bluelink.data.notificationPrefs
import com.bloo.bluelink.data.autoLockConfig
import com.bloo.bluelink.data.repositoryFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import com.bloo.bluelink.suspendRunCatching

private const val AutoLockPollMs = 250L
private const val AutoLockGraceTickMs = 1000L
private const val LocationTimeoutMs = 10_000L
private const val StatusTimeoutMs = 30_000L

/** Snapshot the UI/notification observe for one car's in-flight (or last) evaluation. */
/**
 * [AutoLockEvalState.graceRemaining] while the lock is held because the phone is still beside the car. Its own value, not 0: every
 * other way into the countdown starts at 0, and the notification read 0 as "you're still beside it" even with nobody near the car
 * (a 0 s grace period, which the Gen 5W note suggests, showed that until the car locked).
 */
const val BESIDE_HOLD = -1

data class AutoLockEvalState(
    val detection: DetectionState = DetectionState.IDLE,
    /** Seconds left in the countdown; [BESIDE_HOLD] while the lock waits for the phone to leave the car's side. */
    val graceRemaining: Int = 0,
    val lastLockAtEpochMs: Long? = null,
    val lastOutcome: String? = null,
    /** [lastOutcome]'s kind for display: the UI maps it to the active language; the string stays the English log line. */
    val outcome: AutoLockOutcome? = null,
    /** Interpolation args for [outcome]'s template, in order. */
    val outcomeArgs: List<String> = emptyList(),
)

/**
 * Why an evaluation ended the way it did, for display: the UI maps each kind to the active
 * language (see AutoLockSettingsParts), while [AutoLockEvalState.lastOutcome] keeps the
 * canonical English line for logs.
 */
enum class AutoLockOutcome {
    CANT_DETECT_WALKING, SKIPPED_NO_WALK, SKIPPED_BESIDE, SKIPPED_ALREADY_LOCKING,
    SKIP_POLICY, LOCKED, DRY_RUN,
    ERROR_NOT_FOUND, ERROR_STATUS, ERROR_STATUS_DETAIL, ERROR_GENERIC, ERROR_LOCK_FAILED,
}

/**
 * Single source of truth for AutoLock evaluations, one per VIN so two cars never race. Ported from
 * i5-AutoLock (github.com/Vel-San/i5-AutoLock). Reads
 * status via [repositoryFor]/[BlueLinkGate] and locks via [runCarCommand], the path every surface uses.
 */
object AutoLockController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    // Concurrent: the Bluetooth, service and Activity Recognition paths touch these from different threads.
    private val locks = java.util.concurrent.ConcurrentHashMap<String, Mutex>()
    private val jobs = java.util.concurrent.ConcurrentHashMap<String, Job>()
    private val machines = java.util.concurrent.ConcurrentHashMap<String, LockStateMachine>()

    private val skipGrace = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    /**
     * The cars whose evaluation currently needs Activity Recognition. It is ONE app-wide registration, so it is stopped only when the
     * last of them is done.
     */
    private val arUsers = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val walkAwayConfirmed = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private val _state = MutableStateFlow<Map<String, AutoLockEvalState>>(emptyMap())
    val state: StateFlow<Map<String, AutoLockEvalState>> = _state

    fun stateFor(vin: String): AutoLockEvalState = _state.value[vin] ?: AutoLockEvalState()

    init {
        // Debug builds only: every state change as a test line (no VIN or car name), for the emulator's real-account test.
        if (com.bloo.bluelink.BuildConfig.DEBUG) {
            scope.launch {
                var last = ""
                state.collect { all ->
                    val line = all.values.joinToString(" | ") { s ->
                        "detection=${s.detection} remaining=${s.graceRemaining} outcome=\"${s.lastOutcome.orEmpty()}\""
                    }
                    if (line != last && line.isNotEmpty()) {
                        last = line
                        com.bloo.bluelink.ui.DebugProbe.mark("autolock: $line")
                    }
                }
            }
        }
    }

    private fun mutexFor(vin: String): Mutex = locks.getOrPut(vin) { Mutex() }

    /** Sign-out: forget every car in [vins] -- cancel its evaluation and drop its state. */
    fun forgetAll(vins: Collection<String>) {
        if (vins.isEmpty()) return
        vins.forEach { vin ->
            jobs.remove(vin)?.cancel()
            locks.remove(vin)
            machines.remove(vin)
            skipGrace.remove(vin)
            walkAwayConfirmed.remove(vin)
        }
        _state.update { it - vins.toSet() }
    }

    /**
     * Bluetooth (or manual "simulate leaving") trigger: begin an evaluation for [vin]. The same departure arriving again (the manifest
     * receiver and the watcher both see it) is ignored while it is still being judged, rather than restarting it and losing a walk
     * already seen (see [AutoLockEvents.startsNewEvaluation]).
     */
    fun onTriggerFired(context: Context, vin: String) {
        synchronized(jobs) {
            val running = jobs[vin]?.isActive == true
            if (!AutoLockEvents.startsNewEvaluation(_state.value[vin]?.detection, running)) {
                AppLog.log("AutoLock: $vin is already being evaluated for this departure; the repeat is ignored.")
                return
            }
            jobs[vin]?.cancel()
            AutoLockPending.record(context.applicationContext, vin)
            jobs[vin] = scope.launch { runEvaluation(context.applicationContext, vin) }
        }
    }

    /**
     * A walk arrived in a process that has no evaluation waiting for it (Android stopped the one the disconnect started): resume each
     * departure still on record (see [AutoLockPending]), with the walk already counted.
     */
    private fun resumeAfterWalk(context: Context): Boolean {
        val open = AutoLockPending.open(context, System.currentTimeMillis(), CONFIRM_TIMEOUT_MS)
            .filter { vin -> jobs[vin]?.isActive != true }
        open.forEach { vin ->
            AppLog.log("AutoLock: a walk arrived after the app was restarted; resuming the departure for $vin.")
            // Best effort, as for a fresh departure: the progress notification, and with it a foreground process.
            AutoLockService.start(context.applicationContext, vin)
            jobs[vin] = scope.launch { runEvaluation(context.applicationContext, vin, walked = true) }
        }
        return open.isNotEmpty()
    }

    /**
     * "Lock now" from a notification: the tap is the person saying they have left, so it stands in for the walk and skips the
     * countdown. With nothing running it starts an evaluation marked [forced], which goes straight to the pre-lock check.
     */
    fun lockNow(context: Context, vin: String) {
        skipGrace.add(vin)
        if (jobs[vin]?.isActive != true) {
            forced.add(vin)
            onTriggerFired(context, vin)
        } else {
            onWalkingConfirmed(vin)
        }
    }

    /** Cars whose next evaluation was started by "Lock now": no walk to wait for, no countdown. */
    private val forced = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun onWalkingConfirmed(vin: String) {
        walkAwayConfirmed.add(vin)
        com.bloo.bluelink.data.LockLog.log("autolock: walk confirmed for $vin (state ${stateFor(vin).detection})")
        val machine = machines[vin] ?: return
        // One atomic update, so a cancel landing in between isn't overwritten with GRACE.
        _state.update { all ->
            val current = all[vin] ?: return@update all
            val next = machine.next(current.detection, DetectionEvent.WalkingConfirmed)
            if (next == current.detection) all else all + (vin to current.copy(detection = next))
        }
    }

    /** Activity Recognition transitions are app-wide (one Google Play Services request, not
     *  per-VIN), so a "walking" transition confirms every evaluation currently waiting on it. */
    fun onWalkingConfirmedAny(context: Context? = null) {
        val waiting = _state.value.filterValues { it.detection == DetectionState.CONFIRMING }.keys
        waiting.forEach { onWalkingConfirmed(it) }
        if (waiting.isEmpty() && context != null) resumeAfterWalk(context)
    }

    /**
     * Reconnect or user cancel: abort a pending evaluation for [vin], if any. A lock command already on its way is not interrupted
     * (the car may have locked), and with nothing running the last outcome is kept.
     */
    fun cancel(vin: String) {
        val job = jobs[vin]
        if (job?.isActive != true) {
            AppLog.log("AutoLock: cancel for $vin with nothing running; nothing to do.")
            return
        }
        if (stateFor(vin).detection == DetectionState.LOCKING) {
            AppLog.log("AutoLock: the lock command for $vin is already on its way; it is not cancelled.")
            return
        }
        job.cancel()
        _state.update { it + (vin to AutoLockEvalState(detection = DetectionState.ABORTED)) }
        AppLog.log("AutoLock: cancelled for $vin")
    }

    private suspend fun runEvaluation(context: Context, vin: String, walked: Boolean = false) = mutexFor(vin).withLock {
        var startedActivityRecognition = false
        val force = forced.remove(vin)
        val walkCounted = walked || force
        // When the car was left: the recorded departure for a resumed one, else now (the disconnect has just started this).
        val departedAt = AutoLockPending.departedAt(context, vin) ?: System.currentTimeMillis()
        try {
            if (force) skipGrace.add(vin) else skipGrace.remove(vin)
            walkAwayConfirmed.remove(vin)
            if (walkCounted) walkAwayConfirmed.add(vin)
            // A walk confirmed by Activity Recognition must follow the disconnect, unless the user turned that off for this car.
            val settings = SettingsStore(context).autoLockConfig(vin)
            com.bloo.bluelink.data.LockLog.log(
                "autolock: evaluation for $vin: enabled=${settings.enabled} requireWalk=${settings.requireWalk} " +
                    "grace=${settings.graceSeconds}s dryRun=${settings.dryRun} walkAlreadyCounted=$walkCounted lockNow=$force " +
                    "activityPermission=${ActivityRecognitionManager.hasPermission(context)} " +
                    "secondsSinceLeft=${(System.currentTimeMillis() - departedAt) / 1000}",
            )
            if (!settings.enabled) return@withLock
            val strings = com.bloo.bluelink.data.notificationStringsPref(context, SettingsStore(context))

            // Without Activity Recognition no walk can ever be confirmed, so every evaluation would end in silence. Say so instead.
            if (settings.requireWalk && !walkCounted && !ActivityRecognitionManager.hasPermission(context)) {
                val carName = carNameFor(context, vin, strings)
                _state.update {
                    it + (vin to AutoLockEvalState(
                        detection = DetectionState.ERROR,
                        lastOutcome = "Can't detect walking. Turn on Activity Recognition for this app.",
                        outcome = AutoLockOutcome.CANT_DETECT_WALKING,
                    ))
                }
                AppLog.log("AutoLock: Activity Recognition permission is off, so $vin cannot be locked.")
                AutoLockNotices.notDetected(context, strings, vin, carName, strings.autolockActivityOffText)
                return@withLock
            }

            val sm = LockStateMachine().also { machines[vin] = it }
            // A resumed departure already has its walk: the machine then goes straight to the countdown.
            if (walkCounted) sm.next(DetectionState.IDLE, DetectionEvent.WalkingConfirmed)
            advance(vin, sm.next(DetectionState.IDLE, DetectionEvent.CarBluetoothDisconnected))
            AppLog.log("AutoLock: left the car ($vin) — evaluating.")

            if (walkCounted) {
                // The walk is already counted (a resumed departure, or "Lock now"): nothing to watch for.
            } else if (!settings.requireWalk) {
                // Disconnect alone: no walk to wait for, so straight on to the countdown.
                AppLog.log("AutoLock: walk check is off for $vin; going straight to the countdown.")
                advance(vin, sm.next(stateFor(vin).detection, DetectionEvent.WalkingConfirmed))
            } else {
                arUsers.add(vin)
                ActivityRecognitionManager.start(context)
                startedActivityRecognition = true
            }

            // Wait for Activity Recognition to confirm a walk (CONFIRMING -> GRACE). With no walk by the deadline, skip: a Bluetooth
            // disconnect alone never locks.
            val confirmDeadline = System.currentTimeMillis() + CONFIRM_TIMEOUT_MS
            while (stateFor(vin).detection == DetectionState.CONFIRMING) {
                if (System.currentTimeMillis() > confirmDeadline) {
                    val confirmed = walkAwayConfirmed.contains(vin)
                    if (!confirmed) {
                        _state.update {
                            it + (vin to AutoLockEvalState(
                                detection = DetectionState.SKIPPED,
                                lastOutcome = "Skipped. No walk was detected, so the car was not locked.",
                                outcome = AutoLockOutcome.SKIPPED_NO_WALK,
                            ))
                        }
                        AppLog.log("AutoLock: no walk-away confirmation for $vin — not locking.")
                        AutoLockNotices.notDetected(context, strings, vin, carNameFor(context, vin, strings), strings.autolockNoWalkText)
                        return@withLock
                    }
                    advance(vin, DetectionState.GRACE)
                    break
                }
                delay(AutoLockPollMs)
            }
            if (stateFor(vin).detection == DetectionState.ABORTED) {
                AppLog.log("AutoLock: aborted before grace period ($vin).")
                return@withLock
            }

            // Grace countdown, skippable via "Lock now" or cut short by a cancel/reconnect.
            for (remaining in settings.graceSeconds downTo 1) {
                if (stateFor(vin).detection == DetectionState.ABORTED) return@withLock
                if (skipGrace.contains(vin)) break
                _state.update { it + (vin to AutoLockEvalState(detection = DetectionState.GRACE, graceRemaining = remaining)) }
                delay(AutoLockGraceTickMs)
            }
            if (stateFor(vin).detection == DetectionState.ABORTED) return@withLock
            // Still beside the car (unloading)? Hold and look again. Only good evidence holds it (see WalkAwayGeometry).
            if (!skipGrace.contains(vin) && besideCar(context, vin)) {
                AppLog.log("AutoLock: you're still beside $vin; waiting before locking.")
                // The countdown is over but it is waiting: BESIDE_HOLD is what the notification shows as "waiting for you to step away".
                _state.update { it + (vin to AutoLockEvalState(detection = DetectionState.GRACE, graceRemaining = BESIDE_HOLD)) }
                val until = System.currentTimeMillis() + BESIDE_WAIT_MS
                var beside = true
                while (beside && System.currentTimeMillis() < until) {
                    delay(BESIDE_RECHECK_MS)
                    if (stateFor(vin).detection == DetectionState.ABORTED) return@withLock
                    if (skipGrace.contains(vin)) break
                    beside = besideCar(context, vin)
                }
                if (beside && !skipGrace.contains(vin)) {
                    _state.update {
                        it + (vin to AutoLockEvalState(
                            detection = DetectionState.SKIPPED,
                            lastOutcome = "Skipped. You were still beside the car.",
                            outcome = AutoLockOutcome.SKIPPED_BESIDE,
                        ))
                    }
                    AppLog.log("AutoLock: still beside $vin after ${BESIDE_WAIT_MS / 1000}s; not locking.")
                    AutoLockNotices.notDetected(context, strings, vin, carNameFor(context, vin, strings), strings.autolockStillBesideText)
                    return@withLock
                }
            }
            advance(vin, DetectionState.VERIFYING)

            // Cached status: never wake the car for the pre-lock check.
            val v = ensureVehicleCached(context, vin)?.toVehicle()
            if (v == null) {
                fail(context, vin, "Car no longer found.", strings, AutoLockOutcome.ERROR_NOT_FOUND)
                return@withLock
            }
            val status = suspendRunCatching { statusFor(context, v) }.getOrElse {
                fail(context, vin, "Could not read the car's status: ${it.message}", strings, AutoLockOutcome.ERROR_STATUS_DETAIL, listOf(it.message ?: ""))
                return@withLock
            }
            if (status == null) {
                fail(context, vin, "Could not read the car's status.", strings, AutoLockOutcome.ERROR_STATUS)
                return@withLock
            }

            com.bloo.bluelink.data.LockLog.log("autolock: status for $vin: ${com.bloo.bluelink.data.LockLog.status(status)}")
            // The inputs the decision is made from, so a log can show WHY it skipped (issue #15: a stale
            // "locked" report from before the drive looked exactly like a fresh one). Epoch numbers only.
            AppLog.log(
                "AutoLock: pre-lock check for $vin: car reported at ${status.reportedAtMillis() ?: "unknown"}, " +
                    "left at $departedAt, lock=${status.doorLock}, engine=${status.engine}, driving=${status.isDriving}.",
            )
            val decision = LockPolicy.decide(status, departedAt)
            val verdict = when (decision) {
                is LockDecision.Skip -> "skip (${decision.kind})"
                LockDecision.Lock -> "send the command"
            }
            com.bloo.bluelink.data.LockLog.log("autolock: decision for $vin: $verdict")
            when (decision) {
                is LockDecision.Skip -> {
                    _state.update {
                        it + (vin to AutoLockEvalState(detection = DetectionState.SKIPPED, lastOutcome = "Skipped. ${decision.reason}.", outcome = AutoLockOutcome.SKIP_POLICY, outcomeArgs = listOf(decision.kind.name)))
                    }
                    AppLog.log("AutoLock: skipped for $vin — ${decision.reason}.")
                }
                LockDecision.Lock -> performLock(context, vin, v.name, settings, strings)
            }
        } catch (c: kotlinx.coroutines.CancellationException) {
            throw c
        } catch (t: Throwable) {
            fail(context, vin, "AutoLock hit an error: ${t.message ?: t.javaClass.simpleName}", com.bloo.bluelink.data.notificationStringsPref(context, SettingsStore(context)), AutoLockOutcome.ERROR_GENERIC, listOf(t.message ?: t.javaClass.simpleName))
        } finally {
            // NonCancellable: after cancel(vin) a plain suspend here would throw and leave Activity Recognition registered.
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                // Settled one way or another: nothing for a later walk to resume.
                AutoLockPending.clear(context, vin)
                if (startedActivityRecognition) {
                    arUsers.remove(vin)
                    if (arUsers.isEmpty()) ActivityRecognitionManager.stop(context)
                }
            }
        }
    }

    /** Whether a fresh, trustworthy location fix shows the phone beside [vin]'s last known place (see WalkAwayGeometry). */
    private suspend fun besideCar(context: Context, vin: String): Boolean {
        val car = suspendRunCatching { SnapshotStore(context).current().vehicles.firstOrNull { it.vin == vin } }.getOrNull() ?: return false
        val loc = withTimeoutOrNull(LocationTimeoutMs) { suspendRunCatching { LocationHelper.currentLocation(context) }.getOrNull() } ?: return false
        val ageMs = (android.os.SystemClock.elapsedRealtimeNanos() - loc.elapsedRealtimeNanos) / 1_000_000L
        val mock = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) loc.isMock else @Suppress("DEPRECATION") loc.isFromMockProvider
        // No accuracy reported is "unknown", which is too vague to hold a lock back.
        val accuracy = if (loc.hasAccuracy()) loc.accuracy.toDouble() else Double.MAX_VALUE
        val fix = WalkAwayGeometry.Fix(loc.latitude, loc.longitude, accuracy, ageMs, mock)
        val beside = WalkAwayGeometry.stillBesideCar(fix, car.lat, car.lon)
        // Never the position itself: only how good the fix was and what it decided.
        com.bloo.bluelink.data.LockLog.log("autolock: beside-the-car check for $vin: beside=$beside fixAge=${ageMs / 1000}s accuracy=${if (loc.hasAccuracy()) loc.accuracy.toInt() else -1}m mock=$mock")
        return beside
    }

    private suspend fun ensureVehicleCached(context: Context, vin: String): VehicleSnapshot? {
        val store = SnapshotStore(context)
        store.current().vehicles.firstOrNull { it.vin == vin }?.let { return it }
        val sessions = SessionStore(context)
        val credentials = CredentialStore(context)
        for (brand in suspendRunCatching { sessions.loggedInBrands() }.getOrDefault(emptyList())) {
            // Inside the shared request lock: BlueLink 502s on overlap, and an empty result would skip the lock.
            val fetched = suspendRunCatching { BlueLinkGate.statusMutex.withLock { repositoryFor(brand, sessions, credentials).vehicles() } }
                .getOrDefault(emptyList())
            if (fetched.isEmpty()) continue
            suspendRunCatching { store.saveVehiclesKeepingStatus(fetched.map { it.toSnapshot() }) }
            fetched.firstOrNull { it.vin == vin }?.let { return it.toSnapshot() }
        }
        return null
    }

    private suspend fun statusFor(context: Context, v: Vehicle): VehicleStatus? {
        val repo = repositoryFor(v.brand, SessionStore(context), CredentialStore(context))
        return withTimeoutOrNull(StatusTimeoutMs) { BlueLinkGate.statusMutex.withLock { repo.status(v, refresh = false) } }
    }

    private suspend fun performLock(context: Context, vin: String, carName: String, settings: AutoLockConfig, strings: com.bloo.bluelink.ui.strings.BlooStrings) {
        // The outcome notification is the user's to silence (Settings -> Notifications); a failure
        // notification below is not.
        val announce = suspendRunCatching { SettingsStore(context).notificationPrefs().autoLockAlerts }.getOrDefault(true)
        _state.update { it + (vin to AutoLockEvalState(detection = DetectionState.LOCKING)) }
        if (settings.dryRun) {
            AppLog.log("AutoLock DRY RUN: would have locked $vin now. (No command sent.)")
            // The "it would have locked" notification, so a dry run is noticeable.
            if (announce) AutoLockEventNotifier.notifyLocked(context, vin, carName, dryRun = true, strings = strings)
            _state.update {
                it + (vin to AutoLockEvalState(
                    detection = DetectionState.LOCKED,
                    lastLockAtEpochMs = System.currentTimeMillis(),
                    lastOutcome = "Would have locked (dry run).",
                    outcome = AutoLockOutcome.DRY_RUN,
                ))
            }
            return
        }
        // Up to three attempts (see LockRetry) so a blip doesn't leave the car open; not retried when it can't help.
        // Every failed attempt is logged.
        var result = suspendRunCatching { CarCommandRunner.execute(context, CarCommand(vin, CarAction.LOCK)) }.getOrNull()
        var attempt = 1
        val startedAt = System.currentTimeMillis()
        while (true) {
            com.bloo.bluelink.data.LockLog.log(
                "autolock: attempt $attempt for $vin after ${System.currentTimeMillis() - startedAt}ms: ok=${result?.ok} " +
                    "refused=${result?.refused} message=${result?.message}",
            )
            val wait = LockRetry.nextDelayMs(result, attempt) ?: break
            AppLog.log("AutoLock: lock attempt $attempt failed for $vin (${result?.message ?: "no response"}); trying again.")
            delay(wait)
            result = suspendRunCatching { CarCommandRunner.execute(context, CarCommand(vin, CarAction.LOCK)) }.getOrNull()
            attempt++
        }
        if (result?.refused == true) {
            // Another path (the app, a widget, the watch) is sending this very lock right now: its own result is the one to report.
            AppLog.log("AutoLock: the lock for $vin is already being sent by another path; leaving the outcome to it.")
            _state.update { it + (vin to AutoLockEvalState(detection = DetectionState.SKIPPED, lastOutcome = "Skipped. The car is already being locked.", outcome = AutoLockOutcome.SKIPPED_ALREADY_LOCKING)) }
            return
        }
        if (result?.ok == true) {
            AppLog.log("AutoLock: car locked automatically ($vin).")
            if (announce) AutoLockEventNotifier.notifyLocked(context, vin, carName, dryRun = false, strings = strings)
            _state.update {
                it + (vin to AutoLockEvalState(
                    detection = DetectionState.LOCKED,
                    lastLockAtEpochMs = System.currentTimeMillis(),
                    lastOutcome = "Locked automatically.",
                    outcome = AutoLockOutcome.LOCKED,
                ))
            }
        } else {
            // notifyLockFailed below is this failure's notification; fail() must not post a second one for it.
            fail(context, vin, "AutoLock: lock command failed after $attempt attempts${result?.message?.let { " - $it" } ?: ""}.", strings, AutoLockOutcome.ERROR_LOCK_FAILED, listOf(attempt.toString(), result?.message?.let { " - $it" } ?: ""), notify = false)
            val mayBeRunning = suspendRunCatching { SnapshotStore(context).current().vehicles.firstOrNull { it.vin == vin }?.engineOn == true }.getOrDefault(false)
            AutoLockNotices.lockFailed(context, strings, vin, carName, result?.message, mayBeRunning)
        }
    }

    /**
     * Records a failure that stopped an evaluation from locking the car, and tells the user about it.
     */
    private suspend fun carNameFor(context: Context, vin: String, strings: com.bloo.bluelink.ui.strings.BlooStrings): String =
        suspendRunCatching { SnapshotStore(context).current().vehicles.firstOrNull { it.vin == vin }?.name }.getOrNull() ?: strings.yourCarWord

    private suspend fun fail(context: Context, vin: String, message: String, strings: com.bloo.bluelink.ui.strings.BlooStrings, outcome: AutoLockOutcome, outcomeArgs: List<String> = emptyList(), notify: Boolean = true) {
        AppLog.log("⚠ $message")
        _state.update { it + (vin to AutoLockEvalState(detection = DetectionState.ERROR, lastOutcome = message, outcome = outcome, outcomeArgs = outcomeArgs)) }
        if (notify) AutoLockNotices.couldNotLock(context, strings, vin, message)
    }

    private fun advance(vin: String, next: DetectionState) {
        _state.update { it + (vin to it[vin].let { s -> (s ?: AutoLockEvalState()).copy(detection = next) }) }
    }

    private const val CONFIRM_TIMEOUT_MS = 120_000L

    /** How long a lock waits while the phone is still beside the car, and how often it looks again. */
    private const val BESIDE_WAIT_MS = 120_000L
    private const val BESIDE_RECHECK_MS = 15_000L
}
