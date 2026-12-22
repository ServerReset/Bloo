package com.bloo.bluelink.wear

import android.annotation.SuppressLint

import com.bloo.bluelink.data.hasPermission
import com.bloo.bluelink.data.rangeLabel
import com.bloo.bluelink.data.clearsAfterAWhile
import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.Notification
import androidx.core.app.NotificationCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import androidx.core.content.edit
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.ensureNotificationChannel
import com.bloo.bluelink.data.privatePrefs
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

    var charging by flag("charging")
    var chargeComplete by flag("charge_complete")
    var lowBattery by flag("low_battery")

    /** Alerts for what Auto lock did (on by default, like the phone's, and one switch with it). */
    var autoLock by flag("auto_lock")

    /** A switch stored under [key], on until turned off. */
    private fun flag(key: String) = object : kotlin.properties.ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>) = prefs.getBoolean(key, true)
        override fun setValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>, value: Boolean) = prefs.edit { putBoolean(key, value) }
    }
}

/**
 * The watch's own notifications, raised on any car state change (phone push or watch refresh) so they work with
 * the phone out of range: an ongoing "Charging" card with Stop, "Charged" near full, and "Low battery" under
 * [WEAR_LOW_PERCENT] when not charging.
 */
object WearNotifier {
    /** The strings for [context]'s locale (notifications are built outside composition). */
    private fun strings(context: Context): WearStrings =
        wearStringsResolved(context.applicationContext.resources.configuration.locales[0]?.language)

    private const val CHANNEL_CHARGING = "watch_charging"
    private const val CHANNEL_ALERTS = "watch_alerts"
    private const val CHANNEL_LIVE = "watch_live"

    /** Compare [old] with [new] and raise/clear whatever changed. [old] empty means first sight: no alerts. */
    fun onVehicles(context: Context, old: List<VehicleSnapshot>, new: List<VehicleSnapshot>) {
        val app = context.applicationContext
        val s = strings(app)
        // The unit choice lives with the presets, which the process warms on another thread: read them before an
        // alert formats a range (the same guard the complication path takes).
        WearPresets.ensureLoaded(app)
        // The tiles and complications show the same cars, so they all redraw whenever the cars change.
        if (old != new) WearSurfaces.refresh(app)
        if (!canPost(app)) return
        val prefs = WearNotificationPrefs(app)
        ensureChannels(app, s)
        val manager = app.getSystemService(NotificationManager::class.java)
        new.forEach { now ->
            val before = old.firstOrNull { it.vin == now.vin }
            val plan = planWearAlerts(before, now, prefs.current())
            val pct = now.percent
            val cardId = idFor(now.vin, "charging")
            if (plan.chargingCard) manager.notify(cardId, chargingCard(app, now, s)) else manager.cancel(cardId)
            // Climate running is a live activity too, with its own Stop, so the car's climate is visible and can be ended from the watch.
            val climateId = idFor(now.vin, "climate")
            if (now.climateOn == true) manager.notify(climateId, climateCard(app, now, s)) else manager.cancel(climateId)
            if (plan.chargeComplete) {
                manager.notify(idFor(now.vin, "complete"), alert(app, s.chargedTitleTpl.replace("%1\$s", now.name), s.batteryAtTpl.replace("%1\$s", pct.toString())))
            }
            if (plan.lowBattery) {
                manager.notify(idFor(now.vin, "low"), alert(app, s.batteryLowTitleTpl.replace("%1\$s", now.name), s.percentLeftTpl.replace("%1\$s", pct.toString()) + (now.rangeLabel(com.bloo.bluelink.wear.WearPresets.metricDistance)?.let { " · $it" } ?: "")))
            }
        }
    }

    /**
     * A notification id per (car, kind). Hashing the pair, since `vin.hashCode()` + 1/+ 2 overlapped across
     * cars and let one alert silently replace another.
     */
    private fun idFor(vin: String, kind: String): Int = (vin + kind).hashCode()

    /**
     * The live charging card: an ongoing notification plus ongoing activity, so the charge shows on the watch
     * face and in Recents. Rebuilt on each state change; stopping the charge cancels it.
     */
    /**
     * Debug builds only: posts the real ongoing charging card for [v], so the live-update path can be
     * exercised on an emulator with no paired phone (see WearDebugFixturesReceiver).
     */
    internal fun debugPostChargingCard(context: Context, v: VehicleSnapshot) {
        val app = context.applicationContext
        val s = strings(app)
        ensureChannels(app, s)
        app.getSystemService(NotificationManager::class.java).notify(idFor(v.vin, "charge"), chargingCard(app, v, s))
    }

    private fun chargingCard(app: Context, v: VehicleSnapshot, s: WearStrings): Notification = ongoingCard(
        app, v, kind = "charging", channel = CHANNEL_CHARGING, category = NotificationCompat.CATEGORY_PROGRESS,
        title = s.chargingTitleTpl.replace("%1\$s", v.name),
        status = Status.Builder()
            .addTemplate("#what# #level#")
            .addPart("what", Status.TextPart(s.notifChargingWord))
            .addPart("level", Status.TextPart(v.percent?.let { "$it%" } ?: ""))
            .build(),
    ) {
        setContentText(listOfNotNull(v.percent?.let { "$it%" }, v.rangeLabel(com.bloo.bluelink.wear.WearPresets.metricDistance)).joinToString(" · "))
        v.percent?.let { setProgress(100, it.coerceIn(0, 100), false) }
        addAction(0, s.stopWord, actionIntent(app, v.vin, CarAction.CHARGE_OFF))
    }

    /**
     * The live climate card: an ongoing notification and activity while the car's climate runs, with a Stop. Same shape as the charging card.
     */
    private fun climateCard(app: Context, v: VehicleSnapshot, s: WearStrings): Notification = ongoingCard(
        app, v, kind = "climate", channel = CHANNEL_LIVE, category = NotificationCompat.CATEGORY_STATUS,
        title = s.climateOnTitleTpl.replace("%1\$s", v.name),
        status = Status.Builder()
            .addTemplate("#what#")
            .addPart("what", Status.TextPart(s.climateOnWord))
            .build(),
    ) {
        addAction(0, s.stopWord, actionIntent(app, v.vin, CarAction.CLIMATE_OFF))
    }

    /**
     * An ongoing notification that opens the app, paired with an ongoing activity carrying [status] (watch face
     * and Recents). [extra] adds the card's own text, progress and actions.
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
     * What the watch's Auto lock did, as a lasting alert. [ok] true is done here, null is handed to the phone,
     * false is a failure. Off only if the wearer turned the Auto lock alerts off.
     */
    fun autoLockResult(context: Context, vin: String, carName: String, ok: Boolean?) {
        val app = context.applicationContext
        val s = strings(app)
        if (!canPost(app) || !WearNotificationPrefs(app).autoLock) return
        ensureChannels(app, s)
        val (title, text) = when (ok) {
            true -> s.autolockLockedTitleTpl.replace("%1\$s", carName) to s.autolockLockedText
            null -> s.autolockLockingTitleTpl.replace("%1\$s", carName) to s.autolockLockingText
            false -> s.autolockCouldntTitleTpl.replace("%1\$s", carName) to s.autolockCouldntText
        }
        app.getSystemService(NotificationManager::class.java).notify(idFor(vin, "autolock"), alert(app, title, text))
    }

    /**
     * A car alert the phone raised ([WatchAlert]), raised here as the watch's own, with the alert's action as its
     * button and on tap. An alert with no action opens the watch app.
     */
    fun phoneAlert(context: Context, bytes: ByteArray) {
        val app = context.applicationContext
        val s = strings(app)
        val alert = runCatching { Json.decodeFromString(WatchAlert.serializer(), bytes.decodeToString()) }.getOrNull() ?: return
        if (!canPost(app)) return
        ensureChannels(app, s)
        val id = phoneAlertId(alert.id)
        val vin = alert.vin
        val action = alert.action
        val run = if (vin != null && action != null) actionIntent(app, vin, action, notifId = id, label = alert.actionLabel) else null
        val builder = alertBuilder(app, alert.title, alert.text, NotificationCompat.CATEGORY_REMINDER, run ?: openApp(app))
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        if (run != null) builder.addAction(0, alert.actionLabel ?: s.runWord, run)
        if (!alert.lasting) builder.clearsAfterAWhile()
        app.getSystemService(NotificationManager::class.java).notify(id, builder.build())
    }

    /** The watch's id for a phone alert: its own range, so it never lands on one of the watch's own alerts. */
    private fun phoneAlertId(phoneId: Int): Int = ("phone" + phoneId).hashCode()

    /** After an alert's action ran from the watch: how it went, in place of the alert. [ok] null means it was handed to the phone. */
    internal fun actionResult(context: Context, notifId: Int, action: String, label: String?, ok: Boolean?) {
        val app = context.applicationContext
        val s = strings(app)
        if (!canPost(app)) return
        val done = when (action) {
            CarAction.LOCK -> s.lockedWord
            CarAction.UNLOCK -> s.unlockedWord
            CarAction.CLIMATE_OFF -> s.climateOffWord
            CarAction.CHARGE_OFF -> s.chargingStoppedWord
            else -> s.commandDoneTpl.replace("%1\$s", label ?: s.commandWord)
        }
        val (title, text) = when (ok) {
            true -> done to s.fromYourWatch
            null -> s.commandSentTpl.replace("%1\$s", label ?: s.commandWord) to s.phoneSendingText
            false -> (label?.let { s.couldntDoTpl.replace("%1\$s", it.lowercase()) } ?: s.couldntDoThat) to s.didntGoThroughTryAgain
        }
        app.getSystemService(NotificationManager::class.java).notify(notifId, alert(app, title, text))
    }

    /**
     * Stops Android bridging the phone app's notifications here, since [phoneAlert] already raises them (a bridged
     * copy would duplicate). Kept by the system; cheap to set again.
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
     * "Locking in 45s" with a Cancel: the watch cannot tell walking away from walking TO the car, so the wearer can always stop it.
     */
    fun autoLockCountdown(context: Context, seconds: Int) {
        val app = context.applicationContext
        val s = strings(app)
        if (!canPost(app)) return
        ensureChannels(app, s)
        val cancel = PendingIntent.getBroadcast(
            app, AUTOLOCK_COUNTDOWN_ID,
            Intent(app, WearAutoLockReceiver::class.java).setAction(WearAutoLock.ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = alertBuilder(app, s.autolockCountdownTitleTpl.replace("%1\$s", seconds.toString()), s.autolockCountdownText,
            NotificationCompat.CATEGORY_REMINDER, openApp(app))
            .setAutoCancel(false)
            .setTimeoutAfter(seconds * 1000L + 5_000L)
            .addAction(0, s.cancelWord, cancel)
            .build()
        app.getSystemService(NotificationManager::class.java).notify(AUTOLOCK_COUNTDOWN_ID, n)
    }

    /** Takes the countdown down (it ran, or it was cancelled). */
    fun clearAutoLockCountdown(context: Context) {
        runCatching { context.applicationContext.getSystemService(NotificationManager::class.java).cancel(AUTOLOCK_COUNTDOWN_ID) }
    }

    private fun alert(app: Context, title: String, text: String) =
        alertBuilder(app, title, text, NotificationCompat.CATEGORY_STATUS, openApp(app)).clearsAfterAWhile().build()

    /** Every watch alert's common shape: Bloo's icon, the alerts channel, gone once tapped. */
    private fun alertBuilder(app: Context, title: String, text: String, category: String, tap: PendingIntent) =
        NotificationCompat.Builder(app, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_bloo)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setCategory(category)
            .setContentIntent(tap)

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

    private fun ensureChannels(app: Context, s: WearStrings) {
        ensureNotificationChannel(app, CHANNEL_CHARGING, s.notifChargingWord, NotificationManager.IMPORTANCE_LOW, s.channelChargingDesc, showBadge = false)
        ensureNotificationChannel(app, CHANNEL_LIVE, s.channelLiveName, NotificationManager.IMPORTANCE_LOW, s.channelLiveDesc, showBadge = false)
        ensureNotificationChannel(app, CHANNEL_ALERTS, s.channelAlertsName, NotificationManager.IMPORTANCE_DEFAULT, s.channelAlertsDesc)
    }

    /** Notifications need a runtime grant from Android 13 (watches included). */
    @SuppressLint("InlinedApi") // hasPermission does the API-33 guard itself.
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
        // The car call runs as work, not in this broadcast: it can outlive the broadcast's timeout, which the system
        // answers with an ANR (see WearCommandWorker).
        WearCommandWorker.enqueue(context.applicationContext, vin, action, notifId, intent.getStringExtra(EXTRA_LABEL))
    }

    companion object {
        const val EXTRA_VIN = IntentExtras.VIN
        const val EXTRA_ACTION = IntentExtras.ACTION
        const val EXTRA_NOTIF_ID = "notif_id"
        const val EXTRA_LABEL = "label"
    }
}
