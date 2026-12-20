package com.bloo.bluelink.data

import androidx.core.net.toUri
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.bloo.bluelink.Shortcuts
import com.bloo.bluelink.wear.WatchPresence
import com.bloo.bluelink.R
import com.bloo.bluelink.suspendRunCatching
import kotlinx.coroutines.flow.first

/**
 * Android 16's "Live Update" notification for an actively-charging car -- the ongoing progress bar
 * Google documents at developer.android.com under "Create live update notifications" and
 * "Progress-centric notifications" (the Android 16 feature page).
 */
object LiveCharge {
    // Own channel: this reposts every poll, which would be noise on the alerts channel.
    private const val CHANNEL = "bloo_live_charge"
    private const val ACCENT = BlooColors.brandAccent

    // The shared charge green, so every charge readout changes together.
    private const val CHARGE_GREEN = BlooColors.chargeGreen

    private const val CHARGE_BLUE = BlooColors.chargeBlue

    private const val TRACK = 0x40FFFFFF

    // The "won't fill past here" segment, past either the limit or (once the charge is already
    // there) the current charge itself.
    private const val TRACK_DIM = 0x14FFFFFF

    internal fun idFor(vin: String) = ("live_charge_$vin").hashCode()

    internal fun ensureChannel(context: Context, strings: com.bloo.bluelink.ui.strings.BlooStrings) {
        ensureNotificationChannel(
            context,
            id = CHANNEL,
            name = strings.chargingGroup,
            importance = NotificationManager.IMPORTANCE_LOW,
            description = strings.liveChargeChannelDesc,
            // No launcher badge: a persistent live-progress bar shouldn't dot the app icon.
            showBadge = false,
        )
    }

    /** Clears every car's live-charge notification at once, when the feature is turned off. */
    fun cancelAll(context: Context, vins: List<String>) {
        val mgr = NotificationManagerCompat.from(context)
        vins.forEach { vin -> runCatching { mgr.cancel(idFor(vin)) } }
    }

    /** Whether the system currently allows a promoted chip (the per-app Live Updates toggle); false below API 36. */
    fun isPromotable(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 36 &&
            NotificationManagerCompat.from(context).canPostPromotedNotifications()

    /** Convenience overload: derive the five charge fields from an [EvStatus] and delegate. */
    suspend fun sync(context: Context, settings: SettingsStore, vin: String, carName: String, ev: EvStatus?) = sync(
        context = context,
        settings = settings,
        vin = vin,
        carName = carName,
        charging = ev?.batteryCharge == true,
        percent = ev?.batteryStatus,
        minutesToFull = ev?.minutesToFull,
        pluggedInLabel = ev?.pluggedInLabel,
        // Fallback for a status whose charging and plug fields disagree.
        chargeLimit = ev?.displayChargeLimit(),
    )

    /** [sync] for a caller holding a [Vehicle] and its current [EvStatus], as both workers do. */
    suspend fun sync(context: Context, settings: SettingsStore, v: Vehicle, ev: EvStatus?) = sync(
        context = context,
        settings = settings,
        vin = v.vin,
        carName = v.name,
        ev = ev,
    )

    /** The one entry point callers should use: applies the dismissal rule, then delegates to [update]. */
    suspend fun sync(
        context: Context,
        settings: SettingsStore,
        vin: String,
        carName: String,
        charging: Boolean,
        percent: Int? = null,
        minutesToFull: Int? = null,
        pluggedInLabel: String? = null,
        chargeLimit: Int? = null,
    ) {
        val strings = com.bloo.bluelink.ui.strings.stringsFor(
            com.bloo.bluelink.ui.strings.resolveLanguage(
                suspendRunCatching { settings.appearance.first().language }.getOrDefault("system"),
                context.resources.configuration.locales[0]?.language ?: "",
            ),
        )
        if (!charging) {
            // Guarded: every write is a full-file fsync, and this runs per car on every poll.
            suspendRunCatching { if (settings.liveChargeDismissed(vin)) settings.setLiveChargeDismissed(vin, false) }
            update(context, vin, carName, charging = false, strings = strings)
            return
        }
        if (suspendRunCatching { settings.liveChargeDismissed(vin) }.getOrDefault(false)) return
        update(
            context = context,
            vin = vin,
            carName = carName,
            strings = strings,
            charging = true,
            percent = percent,
            minutesToFull = minutesToFull,
            pluggedInLabel = pluggedInLabel,
            enabled = true,
            chargeLimit = chargeLimit,
        )
    }

    /** Shows, updates, or cancels [vin]'s live-charge notification to match its charge state. */
    fun update(
        context: Context,
        vin: String,
        carName: String,
        strings: com.bloo.bluelink.ui.strings.BlooStrings,
        charging: Boolean,
        percent: Int? = null,
        minutesToFull: Int? = null,
        pluggedInLabel: String? = null,
        enabled: Boolean = true,
        chargeLimit: Int? = null,
    ) {
        val id = idFor(vin)
        // Check this feature's own channel, not the alerts channel.
        if (!enabled || !charging || !Notifications.hasPermission(context, CHANNEL)) {
            runCatching { NotificationManagerCompat.from(context).cancel(id) }
            return
        }
        ensureChannel(context, strings)

        val style = NotificationCompat.ProgressStyle()
        val limit = chargeLimit?.takeIf { it in 1..99 }
        if (percent != null) {
            val pct = percent.coerceIn(0, 100)
            val stuck = limit != null && pct >= limit
            // Filled to the charge, track to the limit, dim past it; two segments once at the limit.
            val segments = buildList {
                if (pct > 0) add(NotificationCompat.ProgressStyle.Segment(pct).setColor(if (stuck) CHARGE_BLUE else CHARGE_GREEN))
                when {
                    limit == null -> if (pct < 100) add(NotificationCompat.ProgressStyle.Segment(100 - pct).setColor(TRACK))
                    stuck -> if (pct < 100) add(NotificationCompat.ProgressStyle.Segment(100 - pct).setColor(TRACK_DIM))
                    else -> {
                        if (limit > pct) add(NotificationCompat.ProgressStyle.Segment(limit - pct).setColor(TRACK))
                        if (limit < 100) add(NotificationCompat.ProgressStyle.Segment(100 - limit).setColor(TRACK_DIM))
                    }
                }
            }
            // false: the setting confirmed working on a real device.
            style.setStyledByProgress(false)
                .setProgressSegments(segments)
                .setProgress(pct)
        } else {
            style.setProgressIndeterminate(true)
        }

        val detail = listOfNotNull(
            percent?.let { "$it%" },
            limit?.takeIf { percent == null || percent < it }?.let { strings.toLimitTpl.replace("%1\$s", it.toString()) },
            minutesToFull?.takeIf { it > 0 }?.let { strings.chargeLeftTpl.replace("%1\$s", fmtMinutes(it)) },
            pluggedInLabel?.takeIf { it.isNotBlank() && !it.startsWith("Not ") },
        ).joinToString(" · ")

        val contentPi = Shortcuts.openCardPendingIntent(context, vin, requestCode = id)
        val stopIntent = Intent(context, AlertActionReceiver::class.java).apply {
            action = AlertActionReceiver.ACTION_RUN
            data = "bloo://live_charge/$vin".toUri()
            putExtra(AlertActionReceiver.EXTRA_VIN, vin)
            putExtra(AlertActionReceiver.EXTRA_ACTION, CarAction.CHARGE_OFF)
            putExtra(AlertActionReceiver.EXTRA_NOTIF_ID, id)
            // The confirmation must NOT land on `id`.
            putExtra(AlertActionReceiver.EXTRA_CONFIRM_ID, ("live_charge_confirm_$vin").hashCode())
            putExtra(AlertActionReceiver.EXTRA_LABEL, strings.cmdStopCharging)
        }
        val stopPi = PendingIntent.getBroadcast(
            context, id, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // deleteIntent: the only way to learn of a swipe-away, so the next poll doesn't repost it.
        val dismissIntent = Intent(context, AlertActionReceiver::class.java).apply {
            action = AlertActionReceiver.ACTION_LIVE_CHARGE_DISMISSED
            data = "bloo://live_charge_dismissed/$vin".toUri()
            putExtra(AlertActionReceiver.EXTRA_VIN, vin)
        }
        val dismissPi = PendingIntent.getBroadcast(
            context, id + 1, dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL)
            // The watch shows its own charging card, so the phone's isn't copied onto it.
            .setLocalOnly(WatchPresence.appInstalled(context))
            .setSmallIcon(R.drawable.ic_stat_bloo)
            .setColor(ACCENT)
            .setContentTitle(strings.chargingTitleTpl.replace("%1\$s", carName))
            .setContentText(detail.ifBlank { strings.charging })
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            // Public, or a secured lock screen and AOD hide a Live Update's content. No RemoteViews: they block promotion.
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setRequestPromotedOngoing(true)
            .setStyle(style)
            .addAction(androidx.core.app.NotificationCompat.Action.Builder(0, strings.cmdStopCharging, stopPi).setAuthenticationRequired(true).build())
            .setDeleteIntent(dismissPi)
            .setContentIntent(contentPi)
            // The status bar chip's text, paired with setShowWhen(false).
        .setShowWhen(false)
        .apply { percent?.let { setShortCriticalText("${it.coerceIn(0, 100)}%") } }

        postBuilt(context, id, builder)
    }
}
