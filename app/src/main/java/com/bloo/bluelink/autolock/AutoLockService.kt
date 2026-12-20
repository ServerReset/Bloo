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
import kotlinx.coroutines.launch
import com.bloo.bluelink.data.IntentExtras
import com.bloo.uicommon.content

/**
 * Short-lived foreground service that runs while one or more AutoLock evaluations are in
 * flight. Starts when a car's Bluetooth disconnects, drives [AutoLockController], reflects
 * progress in a per-car notification, and stops itself once every evaluation it's tracking
 * has reached a terminal state. Ported from i5-AutoLock's `AutoLockService`.
 *
 * State is per VIN: one Service instance handles every start, so a second car's evaluation
 * reaches the same instance and must not clobber the first's.
 */
class AutoLockService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val observeJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()
    private val carNames = java.util.concurrent.ConcurrentHashMap<String, String>()
    private var watcher: BroadcastReceiver? = null
    /** Cars whose notification is currently holding this service in the foreground (see postNotification). */
    private val foregroundVins = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    /**
     * The car the persistent watcher was started for, or null when only showing an evaluation's progress. While set, the service
     * stays up between evaluations so the watcher's Bluetooth receiver survives.
     */
    @Volatile private var watchVin: String? = null

    /** Pref-resolved strings for notifications, refreshed as the language preference changes (cold start falls back to the Configuration locale). */
    @Volatile private var prefStrings: com.bloo.bluelink.ui.strings.BlooStrings? = null

    private fun notificationStrings(): com.bloo.bluelink.ui.strings.BlooStrings =
        prefStrings ?: com.bloo.bluelink.data.notificationStrings(applicationContext)

    /** The state each car's notification last showed, so the countdown's first update (and only that one) is heard. */
    private val lastShown = java.util.concurrent.ConcurrentHashMap<String, DetectionState>()

    /** What every start returns: sticky while watching, so the system brings the watcher back after killing the process. */
    private fun startMode(): Int = if (watchVin != null) START_STICKY else START_NOT_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            com.bloo.bluelink.data.SettingsStore(applicationContext).appearance.collect {
                prefStrings = com.bloo.bluelink.ui.strings.stringsFor(
                    com.bloo.bluelink.ui.strings.resolveLanguage(it.language, resources.configuration.locales[0]?.language ?: ""),
                )
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                // The generic getParcelableExtra; its typed overload only exists from API 33.
                @Suppress("DEPRECATION")
                val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    ?: return
                val address = runCatching { device.address }.getOrNull() ?: return
                // The synchronous mirror, not an async settings read that could finish after a reconnect was handled.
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
        // A sticky restart after a process kill arrives with a null intent: re-resolve the watcher from the mirror.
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
            // Is any car's AutoLock still on? The mirror answers synchronously, so a start that raced a turn-off stands down.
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
            // Belt-and-suspenders: no evaluation may keep counting down once the watcher is torn down.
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
                // "Lock now": skip the rest of the grace countdown in the controller's evaluation.
                AutoLockController.lockNow(this, vin)
                startForegroundCompat(vin, AutoLockController.stateFor(vin).detection, 0)
                observe(vin)
                return startMode()
            }
        }

        // Default: a trigger fired. Promote synchronously first (Android requires startForeground()
        // promptly after startForegroundService()); the coroutine reposts with the real car name.
        if (!startForegroundCompat(vin, DetectionState.CONFIRMING, 0)) {
            // Couldn't promote: stand down. The evaluation runs in the controller, so the lock still happens.
            if (watchVin == null) stopSelf()
            return startMode()
        }
        scope.launch {
            SnapshotStore(applicationContext).current().vehicles.firstOrNull { it.vin == vin }?.name?.let { carNames[vin] = it }
            startForegroundCompat(vin, DetectionState.CONFIRMING, 0)
        }
        // Only observe: AutoLockTrigger started the evaluation, and starting it again would restart it.
        observe(vin)
        return startMode()
    }

    private fun observe(vin: String) {
        // computeIfAbsent: two starts for the same vin close together must start only one collector.
        observeJobs.computeIfAbsent(vin) {
            scope.launch {
                // An entry that appears then goes away (forgetAll on sign-out) ends tracking; one not yet set does not.
                var sawState = false
                AutoLockController.state.collect { all ->
                    val s = all[vin]
                    if (s == null) {
                        if (sawState) finishTracking(vin)
                        return@collect
                    }
                    sawState = true
                    if (s.detection.isTerminal) {
                        // Finished: drop the progress notification; the outcome posts its own.
                        finishTracking(vin)
                        return@collect
                    }
                    startForegroundCompat(vin, s.detection, s.graceRemaining)
                }
            }
        }
    }

    /**
     * Stand down without tripping Android's five-second rule: after `startForegroundService()` the
     * service must call `startForeground()` or the process is killed, and `stopSelf()` doesn't count.
     * So promote with the quietest notification, then stop.
     */
    private fun promoteThenStop() {
        val vin = AutoLockAddresses.anyVin(applicationContext) ?: ""
        runCatching {
            ServiceCompat.startForeground(
                this,
                AutoLockNotification.notificationId(vin),
                AutoLockNotification.build(this, vin, "", DetectionState.IDLE, 0, strings = notificationStrings()),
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

    /** Drops a finished car's notification and collector; stops the service once nothing is tracked. */    private fun finishTracking(vin: String) {
        observeJobs.remove(vin)?.cancel()
        carNames.remove(vin)
        // Out of the foreground set too, or a later evaluation would never promote.
        val wasForeground = foregroundVins.remove(vin)
        // Android ignores cancel() on a foreground service's notification, so detach it first.
        if (wasForeground) runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        runCatching { NotificationManagerCompat.from(this).cancel(AutoLockNotification.notificationId(vin)) }
        when {
            observeJobs.isNotEmpty() -> reanchorForeground()
            // Back to watching: the quiet watcher notification takes the foreground again, so the service (and its receiver) stays.
            watchVin != null -> watchVin?.let { w -> postNotification(w, DetectionState.IDLE, 0, promote = true) }
            else -> stopSelf()
        }
    }

    /** Foreground standing follows the last startForeground() id, so a survivor re-promotes after a cancel. */
    private fun reanchorForeground() {
        val vin = observeJobs.keys.firstOrNull() ?: return
        val s = AutoLockController.stateFor(vin)
        postNotification(vin, s.detection, s.graceRemaining, promote = true)
    }

    /** Returns false when the process could not be promoted -- see the guard's own comment. */
    private fun startForegroundCompat(vin: String, state: DetectionState, grace: Int): Boolean =
        postNotification(vin, state, grace, promote = !foregroundVins.contains(vin))

    /**
     * The one place the notification is posted and [ServiceCompat.startForeground] called. [promote] is
     * false once this car already holds the foreground: a plain `notify` avoids a Binder round trip per countdown tick.
     */
    private fun postNotification(vin: String, state: DetectionState, grace: Int, promote: Boolean): Boolean {
        val carName = carNames[vin] ?: notificationStrings().yourCarWord
        val countdownStarted = state == DetectionState.GRACE && lastShown.put(vin, state) != DetectionState.GRACE
        if (state != DetectionState.GRACE) lastShown[vin] = state
        val notification = AutoLockNotification.build(this, vin, carName, state, grace, countdownStarted, strings = notificationStrings())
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
        // connectedDevice needs BLUETOOTH_CONNECT too; without it startForeground throws, which must never kill the app.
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
         * Stops the watcher and every evaluation it may have started. Uses stopService, never a foreground start, which would
         * still have to call startForeground within seconds or the app is killed.
         */
        fun stopWatch(context: Context) {
            runCatching {
                AutoLockController.state.value.keys.forEach { AutoLockPending.clear(context, it); AutoLockController.cancel(it) }
            }
            runCatching { context.stopService(Intent(context, AutoLockService::class.java)) }
            AppLog.log("AutoLock: watcher stopped")
        }

        /** Starts the notification wrapper for [vin]. Best-effort: false when the OS refuses a background FGS start; the evaluation doesn't depend on it. */
        fun start(context: Context, vin: String, action: String? = null): Boolean {
            // Sealed after a restart: nothing may run (see promoteThenStop). First of three guards.
            if (com.bloo.bluelink.data.BootGate.isLocked(context)) {
                AppLog.log("AutoLock: not starting the service - the app is sealed after a restart (BootGate).")
                return false
            }
            // connectedDevice needs BLUETOOTH_CONNECT (31+). Check before startForegroundService(): once
            // that arms the five-second rule, a failed promotion can kill the process.
            if (!context.hasPermission(android.Manifest.permission.BLUETOOTH_CONNECT, Build.VERSION_CODES.S)) {
                AppLog.log("AutoLock: not starting the progress service - BLUETOOTH_CONNECT is not granted, so it could not be promoted to foreground.")
                // The same notice the Bluetooth receiver posts: without the permission AutoLock silently does nothing,
                // and the field reports show people never learn why (issue #15).
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    val app = context.applicationContext
                    AutoLockNotices.permissionMissing(app, com.bloo.bluelink.data.notificationStringsPref(app, com.bloo.bluelink.data.SettingsStore(app)))
                }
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
