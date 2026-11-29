package com.bloo.bluelink.autolock

import android.app.Service
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.hasPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.bloo.bluelink.data.IntentExtras
import com.bloo.uicommon.content

/**
 * Short-lived foreground service that runs while one or more AutoLock evaluations are in
 * flight. Starts when a car's Bluetooth disconnects, drives [AutoLockController], reflects
 * progress in a per-car notification, and stops itself once every evaluation it's tracking
 * has reached a terminal state. Ported/simplified from i5-AutoLock's `AutoLockService` -- no persistent
 * "watching" mode, since Bloo's manifest-registered [AutoLockBluetoothReceiver] already
 * catches the disconnect without needing a service alive in between.
 *
 * Per-VIN state (`carNames`/`observeJobs`), not a single field of each: a Service is one
 * instance handling every onStartCommand call, so a second car's Bluetooth disconnecting
 * while the first is still mid-evaluation reaches the SAME instance. A single `carName`/
 * `observeJob` field here (this class's first version) meant the second car's live progress
 * was silently dropped by an "already observing" guard keyed on nothing car-specific, and
 * whichever car resolved its name last stomped the other's notification text -- exactly the
 * multi-car scenario this whole app is built around (one phone, more than one garage car).
 */
class AutoLockService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val observeJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()
    private val carNames = java.util.concurrent.ConcurrentHashMap<String, String>()
    private var watcher: BroadcastReceiver? = null
    /** Cars whose notification is currently holding this service in the foreground (see postNotification). */
    private val foregroundVins = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    /**
     * The car the persistent watcher was started for, or null when this instance is only showing an evaluation's progress. While it is
     * set the service stays up between evaluations: it used to stop itself as soon as the first evaluation finished, which took the
     * watcher's Bluetooth receiver with it, so AutoLock worked once and then not again until the app was opened.
     */
    @Volatile private var watchVin: String? = null

    /** The state each car's notification last showed, so the countdown's first update (and only that one) is heard. */
    private val lastShown = java.util.concurrent.ConcurrentHashMap<String, DetectionState>()

    /** What every start returns: sticky while watching, so the system brings the watcher back after killing the process. */
    private fun startMode(): Int = if (watchVin != null) START_STICKY else START_NOT_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                // The generic getParcelableExtra; its typed overload only exists from API 33.
                @Suppress("DEPRECATION")
                val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    ?: return
                val address = runCatching { device.address }.getOrNull() ?: return
                // The same synchronous mirror the manifest receiver reads, not an asynchronous settings read: that read could finish
                // after the car's RECONNECT had already been handled, and start an evaluation for a car the person was sitting in.
                val vin = AutoLockAddresses.vinFor(applicationContext, address) ?: return
                AppLog.log("AutoLock: watcher received ${intent.action} for $vin")
                if (intent.action == BluetoothDevice.ACTION_ACL_DISCONNECTED &&
                    !AutoLockEvents.disconnectMeansLeaving(AutoLockBluetoothReceiver.bluetoothState(context))
                ) {
                    return
                }
                if (intent.action == BluetoothDevice.ACTION_ACL_DISCONNECTED) {
                    AutoLockTrigger.onCarDisconnected(applicationContext, vin)
                } else if (intent.action == BluetoothDevice.ACTION_ACL_CONNECTED) {
                    AutoLockTrigger.onCarConnected(applicationContext, vin)
                }
            }
        }
        // System Bluetooth broadcasts require an exported dynamic receiver on modern Android.
        // The exact configured address is checked before any action is taken.
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            receiver,
            IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            },
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
        )
        watcher = receiver
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Sealed after a phone restart (see BootGate): stand down until the user has signed in.
        if (com.bloo.bluelink.data.BootGate.isLocked(applicationContext)) {
            AppLog.log("AutoLock: service standing down - the app is sealed after a restart (BootGate).")
            promoteThenStop()
            return START_NOT_STICKY
        }
        // A STICKY RESTART arrives with a NULL intent. That is the watcher coming back from a process
        // kill -- and it used to fall straight through to the `vin == null` guard further down, which
        // returns START_NOT_STICKY without ever promoting to foreground. So the watcher was gone for
        // good, silently, taking the notification the settings screen promises with it, and it only
        // came back the next time the app was opened. Re-resolve it from the mirror instead.
        if (intent == null) {
            val vin = AutoLockAddresses.anyVin(applicationContext)
            if (vin == null) {
                stopSelf()
                return START_NOT_STICKY
            }
            AppLog.log("AutoLock: the system restarted the watcher; re-promoting it for $vin.")
            watchVin = vin
            startForegroundCompat(vin, DetectionState.IDLE, 0)
            return START_STICKY
        }
        if (intent.action == ACTION_START_WATCH) {
            // Is any car's AutoLock still on? The address mirror says, synchronously (it is rewritten before every start and stop).
            // A start that raced a turn-off (the app coming to the foreground just as AutoLock was switched off) used to bring the
            // watcher back after the stop, with nothing to watch for.
            if (AutoLockAddresses.anyVin(applicationContext) == null) {
                AppLog.log("AutoLock: watcher start ignored - AutoLock is off for every car.")
                watchVin = null
                promoteThenStop()
                return START_NOT_STICKY
            }
            val vin = intent.getStringExtra(EXTRA_VIN)
            AppLog.log("AutoLock: background Bluetooth watcher started")
            if (vin != null) {
                watchVin = vin
                startForegroundCompat(vin, DetectionState.IDLE, 0)
            } else {
                // A start must still promote, or Android kills the process for not doing so (see promoteThenStop).
                promoteThenStop()
                return START_NOT_STICKY
            }
            return START_STICKY
        }
        if (intent.action == ACTION_STOP_WATCH) {
            // Belt-and-suspenders alongside AutoLockController.cancel in setAutoLockConfig: if
            // the watcher is being torn down, make sure no evaluation it may have kicked off is
            // still counting down toward a lock. `forgetAll` needs the vins, which the service
            // doesn't hold here, so cancel every VIN the controller currently tracks.
            runCatching {
                AutoLockController.state.value.keys.forEach { AutoLockController.cancel(it) }
            }
            watchVin = null
            // Normally stopped with stopService (see stopWatch); a stop that still arrives as a foreground start must promote first.
            promoteThenStop()
            return START_NOT_STICKY
        }
        val vin = intent.getStringExtra(EXTRA_VIN)
        if (vin == null) {
            if (watchVin == null) promoteThenStop()
            return startMode()
        }

        when (intent.action) {
            ACTION_CANCEL -> {
                AutoLockPending.clear(applicationContext, vin)
                AutoLockController.cancel(vin)
                // Promote first if this is the service's first command (Android's five-second rule), then take it down.
                if (!foregroundVins.contains(vin)) startForegroundCompat(vin, DetectionState.ABORTED, 0)
                finishTracking(vin)
                return startMode()
            }
            ACTION_LOCK_NOW -> {
                // "Lock now" from the notification: skip the rest of the grace countdown. The
                // evaluation lives in the controller (started by the trigger), so this only
                // nudges it -- no separate fallback path to reconcile any more (see
                // AutoLockTrigger's own doc).
                AutoLockController.lockNow(this, vin)
                startForegroundCompat(vin, AutoLockController.stateFor(vin).detection, 0)
                observe(vin)
                return startMode()
            }
        }

        // Default: a trigger fired (Bluetooth disconnect). The FIRST
        // startForegroundCompat call here is deliberately synchronous and unconditional --
        // Android requires startForeground() promptly and unconditionally after
        // startForegroundService(), and a coroutine dispatch (even on Main.immediate) is one
        // more thing that could theoretically be delayed under load. It posts with a
        // placeholder name; the coroutine below resolves the real one and reposts (posting
        // again to the SAME notification id updates it in place, not a new notification) as
        // soon as that fast local read completes, which is normally well before the
        // CONFIRMING phase's own 20s window is even half over.
        if (!startForegroundCompat(vin, DetectionState.CONFIRMING, 0)) {
            // The process could not become a foreground service. The evaluation is already
            // running in AutoLockController's own scope (the trigger started it before this
            // service was even asked for), so there is nothing to start here -- this service
            // is only the notification wrapper. Just stand down; the lock still happens.
            if (watchVin == null) stopSelf()
            return startMode()
        }
        scope.launch {
            SnapshotStore(applicationContext).current().vehicles.firstOrNull { it.vin == vin }?.name?.let { carNames[vin] = it }
            startForegroundCompat(vin, DetectionState.CONFIRMING, 0)
        }
        // No onTriggerFired here any more: AutoLockTrigger already started the controller's
        // evaluation, and calling it again would cancel and restart that very job (see
        // onTriggerFired). This service just observes.
        observe(vin)
        return startMode()
    }

    private fun observe(vin: String) {
        // computeIfAbsent, not the plain get-then-put this class used before: two
        // onStartCommand calls for the SAME vin arriving close together (a real disconnect
        // racing a "Simulate leaving" tap, say) must still only ever start one collector.
        observeJobs.computeIfAbsent(vin) {
            scope.launch {
                // Whether this car has ever had a state in the map. Its own evaluation sets
                // that on its first step, so the very first emission arriving before that must
                // not be read as "forgotten" -- but a map entry that GOES AWAY (forgetAll on
                // sign-out) is exactly that, and this service must not sit in the foreground
                // watching a car nothing will ever evaluate again.
                var sawState = false
                AutoLockController.state.collect { all ->
                    val s = all[vin]
                    if (s == null) {
                        if (sawState) finishTracking(vin)
                        return@collect
                    }
                    sawState = true
                    if (s.detection.isTerminal) {
                        // Finished: the in-progress notification goes at once. The outcome is its own notification (locked,
                        // didn't lock, couldn't lock), so showing a result here as well made two of them for one lock.
                        finishTracking(vin)
                        return@collect
                    }
                    startForegroundCompat(vin, s.detection, s.graceRemaining)
                }
            }
        }
    }

    /**
     * Stand down WITHOUT tripping Android's five-second rule.
     *
     * After `startForegroundService()` a service MUST call `startForeground()` within a few seconds, or
     * the whole PROCESS is killed with `ForegroundServiceDidNotStartInTimeException`. `stopSelf()` does
     * NOT satisfy that contract -- and this service crashed the app exactly that way: on a phone that
     * had just restarted, BootGate had it stand down, it called `stopSelf()` without ever promoting,
     * and Android killed Bloo. The crash is in the report as
     * `ForegroundServiceDidNotStartInTimeException ... AutoLockService`.
     *
     * So a stand-down promotes first, with the quietest notification this service has, and stops
     * immediately after. A notification that exists for one frame is a far better outcome than the app
     * dying on a phone that has just booted.
     */
    private fun promoteThenStop() {
        val vin = AutoLockAddresses.anyVin(applicationContext) ?: ""
        runCatching {
            ServiceCompat.startForeground(
                this,
                AutoLockNotification.notificationId(vin),
                AutoLockNotification.build(this, vin, "", DetectionState.IDLE, 0),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                } else {
                    0
                },
            )
        }.onFailure {
            AppLog.log("⚠ AutoLock: could not promote while standing down (${it.javaClass.simpleName}).")
        }
        stopSelf()
    }

    /** Drops a finished (or cancelled) car's own notification and live-state collector, then
     *  stops the service entirely once nothing else is being tracked. */    private fun finishTracking(vin: String) {
        observeJobs.remove(vin)?.cancel()
        carNames.remove(vin)
        // Out of the foreground set too, or a later evaluation for this car would take the `notify`
        // path and never promote the service at all.
        val wasForeground = foregroundVins.remove(vin)
        // Android ignores cancel() on the notification a foreground service stands behind, so detach it first: without this the
        // last countdown frame ("Locking in 1s") stayed on screen after the lock.
        if (wasForeground) runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        runCatching { NotificationManagerCompat.from(this).cancel(AutoLockNotification.notificationId(vin)) }
        when {
            observeJobs.isNotEmpty() -> reanchorForeground()
            // Back to watching: the quiet watcher notification takes the foreground again, so the service (and its receiver) stays.
            watchVin != null -> watchVin?.let { w -> postNotification(w, DetectionState.IDLE, 0, promote = true) }
            else -> stopSelf()
        }
    }

    /** Foreground promotion is tied to whichever notification id was posted LAST via
     *  startForeground() -- if that car's notification just got cancelled above and others
     *  are still being tracked, re-post one of the survivors so the service (and their own
     *  live updates) keeps running instead of losing its foreground standing. */
    private fun reanchorForeground() {
        val vin = observeJobs.keys.firstOrNull() ?: return
        val s = AutoLockController.stateFor(vin)
        // promote = true: the notification that was holding the foreground standing has just been
        // cancelled, so a survivor has to TAKE IT OVER for real -- a plain notify would update a
        // notification the service no longer stands behind.
        postNotification(vin, s.detection, s.graceRemaining, promote = true)
    }

    /** Returns false when the process could not be promoted -- see the guard's own comment. */
    private fun startForegroundCompat(vin: String, state: DetectionState, grace: Int): Boolean =
        postNotification(vin, state, grace, promote = !foregroundVins.contains(vin))

    /**
     * The one place the notification is posted, and the only place [ServiceCompat.startForeground] is
     * called.
     *
     * [promote] is false once this car's notification is already the one holding the service in the
     * foreground. The grace countdown ticks once a second, and re-promoting is a Binder round trip to
     * the activity manager -- so a drive spent a hundred of them animating one line. An ordinary
     * `notify` on the same id updates the notification in place.
     */
    private fun postNotification(vin: String, state: DetectionState, grace: Int, promote: Boolean): Boolean {
        val carName = carNames[vin] ?: "your car"
        val countdownStarted = state == DetectionState.GRACE && lastShown.put(vin, state) != DetectionState.GRACE
        if (state != DetectionState.GRACE) lastShown[vin] = state
        val notification = AutoLockNotification.build(this, vin, carName, state, grace, countdownStarted)
        val id = AutoLockNotification.notificationId(vin)
        if (!promote) {
            runCatching { NotificationManagerCompat.from(this).notify(id, notification) }
            return true
        }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        } else {
            0
        }
        // A connectedDevice foreground service needs one of the Bluetooth (or network)
        // permissions on top of FOREGROUND_SERVICE_CONNECTED_DEVICE. A device without
        // BLUETOOTH_CONNECT granted -- the permission AutoLock's own device picker asks for,
        // so a car that is actually configured has it, but a revoked or never-granted one does
        // not -- makes startForeground throw SecurityException. Uncaught, that killed the WHOLE
        // APP every time an evaluation started. A background convenience must never do that.
        // (The caller asks first now, so this should not be reached without it -- see
        // AutoLockService.start.)
        val ok = runCatching {
            ServiceCompat.startForeground(this, id, notification, type)
        }.onFailure {
            AppLog.log("⚠ AutoLock: couldn't promote the service to foreground (${it.javaClass.simpleName}).")
        }.isSuccess
        if (ok) foregroundVins.add(vin)
        return ok
    }

    override fun onDestroy() {
        watcher?.let { runCatching { unregisterReceiver(it) } }
        watcher = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_CANCEL = "com.bloo.bluelink.AUTOLOCK_CANCEL"
        const val ACTION_LOCK_NOW = "com.bloo.bluelink.AUTOLOCK_LOCK_NOW"
        const val ACTION_START_WATCH = "com.bloo.bluelink.AUTOLOCK_START_WATCH"
        const val ACTION_STOP_WATCH = "com.bloo.bluelink.AUTOLOCK_STOP_WATCH"
        const val EXTRA_VIN = IntentExtras.VIN

        /**
         * Stops the watcher and every evaluation it may have started. With stopService, never a foreground start: a service asked to
         * start in the foreground must call startForeground within seconds even when all it is going to do is stop, or the app is
         * killed; turning AutoLock off crashed it that way.
         */
        fun stopWatch(context: Context) {
            runCatching {
                AutoLockController.state.value.keys.forEach { AutoLockPending.clear(context, it); AutoLockController.cancel(it) }
            }
            runCatching { context.stopService(Intent(context, AutoLockService::class.java)) }
            AppLog.log("AutoLock: watcher stopped")
        }

        /** Starts the notification wrapper for [vin] (Bluetooth disconnect / a manual
         *  "Simulate leaving" test from Settings). Best-effort: returns false when the OS
         *  refuses a background foreground-service start (the norm on Android 12+), which is
         *  fine now -- the evaluation itself runs in AutoLockController's own scope, started by
         *  the trigger, and does not depend on this. */
        fun start(context: Context, vin: String, action: String? = null): Boolean {
            // SEALED AFTER A RESTART: nothing may run, and starting this service at all is what made
            // the app CRASH -- see promoteThenStop. Refusing here is the first of three guards.
            if (com.bloo.bluelink.data.BootGate.isLocked(context)) {
                AppLog.log("AutoLock: not starting the service - the app is sealed after a restart (BootGate).")
                return false
            }
            // The connectedDevice type needs a prerequisite permission (BLUETOOTH_CONNECT on 31+), and
            // startForeground() throws SecurityException without it. Catching that AFTER
            // startForegroundService() is too late: Android has already armed the five-second rule, so
            // the process can be killed for failing to promote in time -- a missing permission turning
            // "AutoLock is broken" into "Bloo crashed". Ask before starting anything.
            if (!context.hasPermission(android.Manifest.permission.BLUETOOTH_CONNECT, Build.VERSION_CODES.S)) {
                AppLog.log("AutoLock: not starting the progress service - BLUETOOTH_CONNECT is not granted, so it could not be promoted to foreground.")
                return false
            }
            val intent = Intent(context, AutoLockService::class.java).putExtra(EXTRA_VIN, vin)
            if (action != null) intent.action = action
            return try {
                context.startForegroundService(intent)
                true
            } catch (t: Throwable) {
                AppLog.log("AutoLock: progress notification service not allowed in the background (${t.javaClass.simpleName}); the lock still runs.")
                false
            }
        }
    }
}
