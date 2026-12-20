package com.bloo.bluelink.data

import com.bloo.bluelink.wear.WatchPresence
import com.bloo.bluelink.suspendRunCatching
import kotlinx.coroutines.flow.first

/**
 * Evaluates per-car alert conditions, persisting bookkeeping so each fires once.
 * Returns the alerts that should be shown now (toast + notification).
 */
object CarAlerts {
    data class Alert(
        val id: Int,
        val title: String,
        val text: String,
        val actions: List<Notifications.Action> = emptyList(),
        /** Channel this alert belongs on; defaults to state alerts, transitions pass [Notifications.CHANNEL_EVENTS]. */
        val channelId: String = Notifications.CHANNEL_ALERTS,
        /** Keep it off the watch: set when the watch raises its own version of this alert. */
        val localOnly: Boolean = false,
    )

    /**
     * Runs all enabled alert checks for one car against its latest polled [status] and returns the
     * alerts that should fire this call.
     *
     * Each check is fire-once via a per-check, per-VIN flag in [settings] ([SettingsStore.alertFired]);
     * the flag resets when the condition clears, even when [canDeliver] is false.
     */
    suspend fun evaluate(
        settings: SettingsStore,
        v: Vehicle,
        status: VehicleStatus?,
        // Null default (suspend calls cannot be default values); callers that already loaded prefs pass them in.
        prefs: SettingsStore.NotificationPrefs? = null,
        /**
         * Whether the CALLER can actually get an alert in front of the user. The fire-once flag means
         * "the user has been told", so false makes the fire sites no-ops that touch no flags (re-evaluated
         * next tick); RESET branches still run. Only notification-only callers should pass false
         * (Notifications.post silently skips without POST_NOTIFICATIONS).
         */
        canDeliver: Boolean = true,
        /**
         * The caller's better "is the car driving" answer: a status often has no location, so
         * [VehicleStatus.isDriving] reads 0 mid-drive. Null falls back to the status itself.
         */
        driving: Boolean? = null,
    ): List<Alert> {
        val strings = com.bloo.bluelink.ui.strings.stringsFor(
            com.bloo.bluelink.ui.strings.resolveLanguage(
                suspendRunCatching { settings.appearance.first().language }.getOrDefault("system"),
                settings.context.resources.configuration.locales[0]?.language ?: "",
            ),
        )
        val prefs = prefs ?: settings.notificationPrefs()
        val out = mutableListOf<Alert>()
        // The shared powertrain rule: an EV has no "engine" for the wording below.
        val powertrain = resolvePowertrain(v, settings.powertrain(v.vin))
        val isDriving = driving ?: (status?.isDriving == true)

        with(Check(settings, v, status, prefs, canDeliver, isDriving, powertrain, out, strings)) {
            checkService()
            // A null status is a failed fetch, not "closed": the checks below skip rather than reset their timers.
            checkDoorOpen()
            // Distinct from door-open: a closed car can still be unlocked (doorLock == false).
            checkUnlocked()
            checkRunning()
            // The engine's off-to-on transition.
            checkCarStarted()
            // The charging-to-complete transition.
            checkChargeComplete()
            // A low 12 V reading alerts once per low spell, and re-arms when the battery recovers.
            checkLow12V()
            // The car's own tyre warning alerts once per warning, and re-arms when it goes out.
            checkTirePressure()
        }
        return out
    }

    /** What every check reads: the car, its latest status, the user's choices, and where an alert that fires goes ([out]). */
    private class Check(
        val settings: SettingsStore, val v: Vehicle, val status: VehicleStatus?, val prefs: SettingsStore.NotificationPrefs,
        val canDeliver: Boolean, val isDriving: Boolean, val powertrain: Powertrain, val out: MutableList<Alert>,
        val strings: com.bloo.bluelink.ui.strings.BlooStrings,
    )

    /**
     * Fire once while [on]: [alert] is added (and [key]'s fired flag set) the first call it can be delivered, and the flag clears when
     * [on] goes false, re-arming it. Guarded writes: editTracked writes are costly.
     */
    private suspend fun Check.latch(key: String, on: Boolean, alert: suspend () -> Alert) {
        if (on) {
            if (canDeliver && !settings.alertFired(key)) {
                out += alert()
                settings.setAlertFired(key, true)
            }
        } else if (settings.alertFired(key)) {
            settings.setAlertFired(key, false)
        }
    }

    /**
     * [latch] for a state that must last [minutes] first (a door open, the car unlocked, running): the clock starts the first time [on]
     * is seen and is left alone after, so it measures when the state began. Never while driving (an unlatched trunk or a running engine
     * is expected on a drive); the clock is not reset by a drive, so a car still in that state alerts right after it, from the start.
     */
    private suspend fun Check.lastedLatch(
        key: String, on: Boolean, minutes: Int, since: suspend () -> Long?, setSince: suspend (Long?) -> Unit, alert: () -> Alert,
    ) {
        val now = System.currentTimeMillis()
        if (on) {
            val started = since()
            if (started == null) {
                setSince(now)
            } else if (canDeliver && !isDriving && now - started > minutes * 60_000L && !settings.alertFired(key)) {
                out += alert()
                settings.setAlertFired(key, true)
            }
        } else {
            if (since() != null) setSince(null)
            if (settings.alertFired(key)) settings.setAlertFired(key, false)
        }
    }

    private suspend fun Check.checkService() {
        if (!prefs.service) return
        // Odometer strings may have thousands separators and fractions; parseOdometerMiles floors to Int.
        val odo = parseOdometerMiles(v.odometer)
        val last = settings.lastServiceMiles(v.vin)
        val interval = settings.serviceIntervalMiles(v.vin)
        // Due only once both the last-serviced mileage and the interval are known (nextServiceMiles is the shared formula).
        val due = if (last != null && interval != null) nextServiceMiles(last, interval) else null
        // Raw signed miles remaining; `remaining <= 0` fires the moment odo reaches the interval.
        val remaining = serviceDue(odo, last, interval)
        latch("service_${v.vin}", remaining != null && remaining <= 0) {
            val metric = settings.metricDistance()
            // odo and due are non-null whenever remaining is; the empty fallbacks are unreachable.
            Alert(
                serviceId(v),
                strings.serviceDueTitleTpl.replace("%1\$s", v.name),
                strings.serviceDueTextTpl.replace("%1\$s", odo?.let { formatDistance(it, metric) } ?: "").replace("%2\$s", due?.let { formatDistance(it, metric) } ?: ""),
            )
        }
    }

    private suspend fun Check.checkDoorOpen() {
        val status = status ?: return
        if (!prefs.doorOpen) return
        val open = status.doorOpen?.anyOpen == true || status.trunkOpen == true || status.hoodOpen == true
        lastedLatch("door_${v.vin}", open, prefs.doorOpenMinutes, { settings.doorOpenSince(v.vin) }, { settings.setDoorOpenSince(v.vin, it) }) {
            Alert(
                doorId(v),
                strings.doorOpenTitleTpl.replace("%1\$s", v.name),
                strings.doorOpenTextTpl.replace("%1\$s", prefs.doorOpenMinutes.toString()),
                actions = listOf(Notifications.Action(strings.lockAction, v.vin, CarAction.LOCK)),
            )
        }
    }

    private suspend fun Check.checkUnlocked() {
        val status = status ?: return
        if (!prefs.unlocked) return
        // Some cars report doorLock == false mid-drive: lastedLatch never alerts while driving.
        lastedLatch("unlocked_${v.vin}", status.doorLock == false, prefs.unlockedMinutes, { settings.unlockedSince(v.vin) }, { settings.setUnlockedSince(v.vin, it) }) {
            Alert(
                unlockedId(v),
                strings.unlockedTitleTpl.replace("%1\$s", v.name),
                strings.unlockedTextTpl.replace("%1\$s", prefs.unlockedMinutes.toString()),
                actions = listOf(Notifications.Action(strings.lockAction, v.vin, CarAction.LOCK)),
            )
        }
    }

    private suspend fun Check.checkRunning() {
        val status = status ?: return
        if (!prefs.running) return
        // Remote start / climate (and on some cars the engine) report as "on".
        val on = status.engine == true || status.airCtrlOn == true
        lastedLatch("running_${v.vin}", on, prefs.runningMinutes, { settings.engineOnSince(v.vin) }, { settings.setEngineOnSince(v.vin, it) }) {
            Alert(
                runningId(v),
                strings.runningTitleTpl.replace("%1\$s", v.name),
                // A pure EV has no engine to mention; every other powertrain keeps "engine/climate" (airCtrlOn can be either).
                strings.runningEvTextTpl.replace("%1\$s", prefs.runningMinutes.toString()).takeIf { powertrain == Powertrain.EV }
                    ?: strings.runningIceTextTpl.replace("%1\$s", prefs.runningMinutes.toString()),
                actions = listOf(Notifications.Action(strings.turnOffWord, v.vin, CarAction.CLIMATE_OFF)),
            )
        }
    }

    private suspend fun Check.checkCarStarted() {
        val status = status ?: return
        if (!prefs.carStarted) return
        val engineOn = status.engine == true
        if (engineOn && !settings.engineStartNotificationSent(v.vin)) {
            // A one-time "just turned on" notice: one that arrives after the drive is useless, so a start seen while driving closes
            // out this episode without posting.
            if (isDriving) {
                settings.setEngineStartNotificationSent(v.vin, true)
            } else if (canDeliver) {
                out += Alert(
                    carStartedId(v),
                    strings.carStartedTitleTpl.replace("%1\$s", v.name),
                    // An EV has no engine to call "running".
                    if (powertrain == Powertrain.EV) strings.carStartedEvText else strings.carStartedIceText,
                    // An event, not a state alert: own channel so it can be silenced independently.
                    channelId = Notifications.CHANNEL_EVENTS,
                )
                settings.setEngineStartNotificationSent(v.vin, true)
            }
        } else if (!engineOn && settings.engineStartNotificationSent(v.vin)) {
            settings.setEngineStartNotificationSent(v.vin, false)
        }
    }

    private suspend fun Check.checkChargeComplete() {
        val status = status ?: return
        if (!prefs.chargeComplete) return
        // No EV block is "unknown", not "stopped charging", so a partial reading can't read as complete.
        val ev = status.evStatus ?: return
        val isCharging = ev.batteryCharge == true
        if (!isCharging && settings.chargeCompleteNotificationSent(v.vin)) {
            // Stopped while still plugged in is a finished charge; unplugged mid-charge is not (the session simply ended).
            if (ev.batteryPlugin == 0) {
                settings.setChargeCompleteNotificationSent(v.vin, false)
            } else if (canDeliver) {
                // "Complete" only at its limit (or full); a charge stopped short says where it stopped instead.
                val pct = ev.batteryStatus
                val limit = ev.displayChargeLimit()?.takeIf { it in 1..100 } ?: 100
                val reached = pct == null || pct >= limit - 1
                out += Alert(
                    chargeCompleteId(v),
                    if (reached) strings.chargeCompleteTitleTpl.replace("%1\$s", v.name) else strings.chargeStoppedTitleTpl.replace("%1\$s", v.name),
                    if (reached) strings.chargeCompleteText else strings.chargeStoppedShortTpl.replace("%1\$s", pct.toString()).replace("%2\$s", limit.toString()),
                    channelId = Notifications.CHANNEL_EVENTS,
                    // The watch raises its own "charged" alert, so don't also bridge this one.
                    localOnly = WatchPresence.appInstalled(settings.context),
                )
                // Reset for the next charge only once it could be delivered, so an alert is never consumed unseen.
                settings.setChargeCompleteNotificationSent(v.vin, false)
            }
        } else if (isCharging && !settings.chargeCompleteNotificationSent(v.vin)) {
            settings.setChargeCompleteNotificationSent(v.vin, true)
        }
    }

    private suspend fun Check.checkLow12V() {
        val status = status ?: return
        if (!prefs.low12V) return
        // No reading is not a recovery: the flag is left as it was.
        val level = status.battery?.level ?: return
        latch("low12v_${v.vin}", level < LOW_12V_PERCENT) {
            Alert(
                low12vId(v),
                strings.low12vTitleTpl.replace("%1\$s", v.name),
                strings.low12vTextTpl.replace("%1\$s", level.toString()),
                channelId = Notifications.CHANNEL_EVENTS,
            )
        }
    }

    private suspend fun Check.checkTirePressure() {
        val status = status ?: return
        if (!prefs.tirePressure) return
        // Canada and Hyundai US report the warning lamp; Kia reports the same 0/1 indicator as tirePressure.all.
        val warning = status.tirePressureLamp?.tirePressureWarningLampAll == 1 || status.tirePressure?.all == 1
        latch("tire_${v.vin}", warning) {
            Alert(
                tireId(v),
                strings.tireTitleTpl.replace("%1\$s", v.name),
                strings.tireText,
                channelId = Notifications.CHANNEL_EVENTS,
            )
        }
    }

    /** Below this percentage the 12 V battery is treated as low. */
    private const val LOW_12V_PERCENT = 30
    private fun low12vId(v: Vehicle) = ("low12v" + v.vin).hashCode()
    private fun tireId(v: Vehicle) = ("tire" + v.vin).hashCode()

    // Stable per-VIN ids, one per alert kind, so a car's alerts never overwrite each other.
    private fun serviceId(v: Vehicle) = ("svc" + v.vin).hashCode()
    private fun doorId(v: Vehicle) = ("door" + v.vin).hashCode()
    private fun runningId(v: Vehicle) = ("run" + v.vin).hashCode()
    private fun unlockedId(v: Vehicle) = ("unlocked" + v.vin).hashCode()
    private fun carStartedId(v: Vehicle) = ("started" + v.vin).hashCode()
    private fun chargeCompleteId(v: Vehicle) = ("complete" + v.vin).hashCode()
}
