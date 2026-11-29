package com.bloo.bluelink.wear

import com.bloo.bluelink.data.hasPermission
import com.bloo.bluelink.data.rangeLabel
import com.bloo.bluelink.data.clearsAfterAWhile
import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.app.Notification
import androidx.core.app.NotificationCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.ensureNotificationChannel
import com.bloo.bluelink.data.privatePrefs
import com.bloo.bluelink.ioScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.bloo.bluelink.data.IntentExtras
import com.bloo.bluelink.data.WatchSyncProtocol
import com.bloo.bluelink.data.WatchAlert
import kotlinx.serialization.json.Json

/** Which watch notifications the user wants. Plain prefs: nothing here is secret. */
class WearNotificationPrefs(context: Context) {
    private val prefs = context.privatePrefs("bloo_watch_notifications")

    /** Take the phone's choices (it is the source of truth; see [WatchNotifyPrefs]). */
    fun apply(p: com.bloo.bluelink.data.WatchNotifyPrefs) {
        prefs.edit {
            putBoolean("charging", p.charging); putBoolean("charge_complete", p.chargeComplete)
            putBoolean("low_battery", p.lowBattery); putBoolean("auto_lock", p.autoLock)
        }
    }

    fun current() = com.bloo.bluelink.data.WatchNotifyPrefs(charging, chargeComplete, lowBattery, autoLock)

    /** Tell the phone about a change made here, so both sides stay the same. */
    fun sendToPhone(context: Context) {
        val bytes = Json.encodeToString(com.bloo.bluelink.data.WatchNotifyPrefs.serializer(), current()).encodeToByteArray()
        WearMessages.sendLater(context, WatchSyncProtocol.PATH_NOTIF_PREFS, bytes)
    }

    var charging: Boolean
        get() = prefs.getBoolean("charging", true)
        set(v) = prefs.edit { putBoolean("charging", v) }
    var chargeComplete: Boolean
        get() = prefs.getBoolean("charge_complete", true)
        set(v) = prefs.edit { putBoolean("charge_complete", v) }
    var lowBattery: Boolean
        get() = prefs.getBoolean("low_battery", true)
        set(v) = prefs.edit { putBoolean("low_battery", v) }

    /** Alerts for what Auto lock did (on by default, like the phone's, and one switch with it). */
    var autoLock: Boolean
        get() = prefs.getBoolean("auto_lock", true)
        set(v) = prefs.edit { putBoolean("auto_lock", v) }
}

/**
 * The watch's own notifications, raised whenever a car's state changes on the watch -- whether the
 * change came from the phone's push or from the watch's own refresh -- so they appear even with the
 * phone out of range. - an ongoing "Charging" card with a progress bar and a Stop action, while a
 * car charges; - "Charged" when a charge finishes near full; - "Low battery" when a car drops under
 * [WEAR_LOW_PERCENT] and isn't charging.
 */
object WearNotifier {
    private const val CHANNEL_CHARGING = "watch_charging"
    private const val CHANNEL_ALERTS = "watch_alerts"
    private const val CHANNEL_LIVE = "watch_live"

    /**
     * Compare [old] with [new] and raise/clear whatever changed. [old] empty means first sight: no
     * alerts.
     */
    fun onVehicles(context: Context, old: List<VehicleSnapshot>, new: List<VehicleSnapshot>) {
        val app = context.applicationContext
        // The Tile shows the same cars, so it refreshes whenever they change.
        if (old != new) runCatching { androidx.wear.tiles.TileService.getUpdater(app).requestUpdate(BlooTileService::class.java) }
        if (!canPost(app)) return
        val prefs = WearNotificationPrefs(app)
        ensureChannels(app)
        val manager = app.getSystemService(NotificationManager::class.java)
        new.forEach { now ->
            val before = old.firstOrNull { it.vin == now.vin }
            val plan = planWearAlerts(before, now, prefs.current())
            val pct = now.percent
            val cardId = idFor(now.vin, "charging")
            if (plan.chargingCard) manager.notify(cardId, chargingCard(app, now)) else manager.cancel(cardId)
            // Climate running is a live activity too, with its own Stop, so the car's climate is visible and can be ended from the watch.
            val climateId = idFor(now.vin, "climate")
            if (now.climateOn == true) manager.notify(climateId, climateCard(app, now)) else manager.cancel(climateId)
            if (plan.chargeComplete) {
                manager.notify(idFor(now.vin, "complete"), alert(app, "${now.name} is charged", "Battery at $pct%"))
            }
            if (plan.lowBattery) {
                manager.notify(idFor(now.vin, "low"), alert(app, "${now.name} battery is low", "$pct% left" + (now.rangeLabel(com.bloo.bluelink.wear.WearPresets.metricDistance)?.let { " · $it" } ?: "")))
            }
        }
    }

    /**
     * A notification id per (car, kind).
     *
     * These used to be `vin.hashCode()`, `+ 1` and `+ 2` -- ids that OVERLAP across cars: one car's
     * "charged" alert lands on the same id as another car's charging card whenever the two hashes
     * happen to be adjacent, so one silently replaces the other. Hashing the pair makes a collision as
     * unlikely as it is for any single key, rather than near-certain for adjacent ones.
     */
    private fun idFor(vin: String, kind: String): Int = (vin + kind).hashCode()

    /**
     * The live charging card: an ongoing notification paired with an ongoing activity, so the car's charge shows on the watch face and in
     * Recents while it charges, not only in the shade. The activity's status carries the percentage, and the card is rebuilt (and so
     * re-applied) each time the car's state changes; stopping the charge cancels it.
     */
    private fun chargingCard(app: Context, v: VehicleSnapshot): Notification = ongoingCard(
        app, v, kind = "charging", channel = CHANNEL_CHARGING, category = NotificationCompat.CATEGORY_PROGRESS,
        title = "${v.name} charging",
        status = Status.Builder()
            .addTemplate("#what# #level#")
            .addPart("what", Status.TextPart("Charging"))
            .addPart("level", Status.TextPart(v.percent?.let { "$it%" } ?: ""))
            .build(),
    ) {
        setContentText(listOfNotNull(v.percent?.let { "$it%" }, v.rangeLabel(com.bloo.bluelink.wear.WearPresets.metricDistance)).joinToString(" · "))
        v.percent?.let { setProgress(100, it.coerceIn(0, 100), false) }
        addAction(0, "Stop", actionIntent(app, v.vin, CarAction.CHARGE_OFF))
    }

    /**
     * The live climate card: an ongoing notification and activity while the car's climate runs, with a Stop. Same shape as the charging card.
     */
    private fun climateCard(app: Context, v: VehicleSnapshot): Notification = ongoingCard(
        app, v, kind = "climate", channel = CHANNEL_LIVE, category = NotificationCompat.CATEGORY_STATUS,
        title = "${v.name} climate on",
        status = Status.Builder()
            .addTemplate("#what#")
            .addPart("what", Status.TextPart(com.bloo.bluelink.data.climateLabel(true)))
            .build(),
    ) {
        addAction(0, "Stop", actionIntent(app, v.vin, CarAction.CLIMATE_OFF))
    }

    /**
     * An ongoing card for [v]: an ongoing notification that opens the app, paired with an ongoing activity carrying [status], so it shows
     * on the watch face and in Recents as well as in the shade. [extra] adds the card's own text, progress and actions.
     */
    private fun ongoingCard(
        app: Context,
        v: VehicleSnapshot,
        kind: String,
        channel: String,
        category: String,
        title: String,
        status: Status,
        extra: NotificationCompat.Builder.() -> Unit,
    ): Notification {
        val touch = openApp(app)
        val builder = NotificationCompat.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_stat_bloo)
            .setContentTitle(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(category)
            .setContentIntent(touch)
            .apply(extra)
        OngoingActivity.Builder(app, idFor(v.vin, kind), builder)
            .setStaticIcon(R.drawable.ic_stat_bloo)
            .setTouchIntent(touch)
            .setStatus(status)
            .build()
            .apply(app)
        return builder.build()
    }

    /**
     * A one-shot alert. It takes no action button, and no longer takes an unused `action` parameter
     * either: both call sites passed null, so the button it could have drawn never appeared.
     */
    /**
     * What the watch's own Auto lock did, as a lasting alert: it locked the car, asked the phone to, or could not. [ok] true is
     * done here, null is handed to the phone, false is a failure. Off only if the wearer turned the Auto lock alerts off.
     */
    fun autoLockResult(context: Context, vin: String, carName: String, ok: Boolean?) {
        val app = context.applicationContext
        if (!canPost(app) || !WearNotificationPrefs(app).autoLock) return
        ensureChannels(app)
        val (title, text) = when (ok) {
            true -> "Locked $carName" to "Auto lock locked it after you walked away."
            null -> "Locking $carName" to "Auto lock asked your phone to lock it."
            false -> "Couldn't lock $carName" to "Auto lock tried and it did not go through."
        }
        app.getSystemService(NotificationManager::class.java).notify(idFor(vin, "autolock"), alert(app, title, text))
    }

    /**
     * A car alert the phone has just raised ([WatchAlert]), raised here as the watch's own: one notification on the wrist, with the
     * alert's action (Lock, say) as its button, and a tap on the alert itself runs that action too, from the watch. An alert with no
     * action opens the watch app.
     */
    fun phoneAlert(context: Context, bytes: ByteArray) {
        val app = context.applicationContext
        val alert = runCatching { Json.decodeFromString(WatchAlert.serializer(), bytes.decodeToString()) }.getOrNull() ?: return
        if (!canPost(app)) return
        ensureChannels(app)
        val id = phoneAlertId(alert.id)
        val run = if (alert.vin != null && alert.action != null) {
            actionIntent(app, alert.vin, alert.action, notifId = id, label = alert.actionLabel)
        } else {
            null
        }
        val builder = NotificationCompat.Builder(app, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_bloo)
            .setContentTitle(alert.title)
            .setContentText(alert.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.text))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(run ?: openApp(app))
        if (run != null) builder.addAction(0, alert.actionLabel ?: "Run", run)
        if (!alert.lasting) builder.clearsAfterAWhile()
        app.getSystemService(NotificationManager::class.java).notify(id, builder.build())
    }

    /** The watch's id for a phone alert: its own range, so it never lands on one of the watch's own alerts. */
    private fun phoneAlertId(phoneId: Int): Int = ("phone" + phoneId).hashCode()

    /** After an alert's action ran from the watch: how it went, in place of the alert. [ok] null means it was handed to the phone. */
    internal fun actionResult(context: Context, notifId: Int, action: String, label: String?, ok: Boolean?) {
        val app = context.applicationContext
        if (!canPost(app)) return
        val done = when (action) {
            CarAction.LOCK -> "Locked"
            CarAction.UNLOCK -> "Unlocked"
            CarAction.CLIMATE_OFF -> "Climate off"
            CarAction.CHARGE_OFF -> "Charging stopped"
            else -> "${label ?: "Command"} done"
        }
        val (title, text) = when (ok) {
            true -> done to "From your watch."
            null -> "${label ?: "Command"} sent" to "Your phone is sending it to the car."
            false -> "Couldn't ${(label ?: "do that").lowercase()}" to "It did not go through. Try again from the app."
        }
        app.getSystemService(NotificationManager::class.java).notify(notifId, alert(app, title, text))
    }

    /**
     * Stops Android bridging the phone app's notifications to this watch: the phone sends its car alerts here instead and this watch
     * raises them itself ([phoneAlert]), so the bridged copy would be a second notification for the same thing. Kept by the system;
     * cheap to set again.
     */
    fun stopPhoneBridging(context: Context) {
        runCatching {
            androidx.wear.phone.interactions.notifications.BridgingManager.fromContext(context.applicationContext)
                .setConfig(androidx.wear.phone.interactions.notifications.BridgingConfig.Builder(context.applicationContext, false).build())
        }
    }

    /** The id of the countdown before the watch's auto lock: one for the whole watch, since one trigger judges every car. */
    internal const val AUTOLOCK_COUNTDOWN_ID = 0x57414C

    /**
     * "Locking in 45s": what the watch is about to do after it felt the wearer set off, with a Cancel. The watch cannot tell walking
     * away from walking TO the car, so the person always gets the chance to stop it.
     */
    fun autoLockCountdown(context: Context, seconds: Int) {
        val app = context.applicationContext
        if (!canPost(app)) return
        ensureChannels(app)
        val cancel = PendingIntent.getBroadcast(
            app, AUTOLOCK_COUNTDOWN_ID,
            Intent(app, WearAutoLockReceiver::class.java).setAction(WearAutoLock.ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(app, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_bloo)
            .setContentTitle("Auto lock in ${seconds}s")
            .setContentText("You set off, so your car will lock. Cancel if you're heading to it.")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setTimeoutAfter(seconds * 1000L + 5_000L)
            .addAction(0, "Cancel", cancel)
            .setContentIntent(openApp(app))
            .build()
        app.getSystemService(NotificationManager::class.java).notify(AUTOLOCK_COUNTDOWN_ID, n)
    }

    /** Takes the countdown down (it ran, or it was cancelled). */
    fun clearAutoLockCountdown(context: Context) {
        runCatching { context.applicationContext.getSystemService(NotificationManager::class.java).cancel(AUTOLOCK_COUNTDOWN_ID) }
    }

    private fun alert(app: Context, title: String, text: String) =
        NotificationCompat.Builder(app, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_bloo)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openApp(app))
            .clearsAfterAWhile()
            .build()

    private fun openApp(app: Context): PendingIntent = PendingIntent.getActivity(
        // No activity flags: the system launches a notification's content intent in the app's own task (WearRecents).
        app, 0, Intent(app, WearMainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun actionIntent(app: Context, vin: String, action: String, notifId: Int? = null, label: String? = null): PendingIntent =
        PendingIntent.getBroadcast(
            app, (vin + action + (notifId ?: "")).hashCode(),
            Intent(app, WearActionReceiver::class.java)
                .putExtra(WearActionReceiver.EXTRA_VIN, vin)
                .putExtra(WearActionReceiver.EXTRA_ACTION, action)
                .apply { if (notifId != null) putExtra(WearActionReceiver.EXTRA_NOTIF_ID, notifId) }
                .apply { if (label != null) putExtra(WearActionReceiver.EXTRA_LABEL, label) },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun ensureChannels(app: Context) {
        ensureNotificationChannel(app, CHANNEL_CHARGING, "Charging", NotificationManager.IMPORTANCE_LOW, "Live charge progress", showBadge = false)
        ensureNotificationChannel(app, CHANNEL_LIVE, "Live car status", NotificationManager.IMPORTANCE_LOW, "Climate and other running states", showBadge = false)
        ensureNotificationChannel(app, CHANNEL_ALERTS, "Car alerts", NotificationManager.IMPORTANCE_DEFAULT, "Charge complete, low battery and Auto lock")
    }

    /** Notifications need a runtime grant from Android 13 (watches included). */
    fun canPost(context: Context): Boolean = context.hasPermission(Manifest.permission.POST_NOTIFICATIONS, 33)
}

/**
 * Runs a car action chosen from a watch notification, then lets the normal update path refresh the
 * card.
 */
class WearActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val vin = intent.getStringExtra(EXTRA_VIN) ?: return
        val action = intent.getStringExtra(EXTRA_ACTION) ?: return
        // An alert's action: the alert goes at once (the tap is the answer), and how it went takes its place.
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 0).takeIf { intent.hasExtra(EXTRA_NOTIF_ID) }
        if (notifId != null) runCatching { context.getSystemService(NotificationManager::class.java).cancel(notifId) }
        val pending = goAsync()
        ioScope().launch {
            try {
                val ok = runWatchCommandChecked(context, vin, action)
                if (notifId != null) WearNotifier.actionResult(context, notifId, action, intent.getStringExtra(EXTRA_LABEL), ok)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_VIN = IntentExtras.VIN
        const val EXTRA_ACTION = IntentExtras.ACTION
        const val EXTRA_NOTIF_ID = "notif_id"
        const val EXTRA_LABEL = "label"
    }
}
