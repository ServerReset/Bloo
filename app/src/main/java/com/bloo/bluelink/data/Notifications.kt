package com.bloo.bluelink.data

import androidx.core.net.toUri
import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.bloo.bluelink.R
import com.bloo.bluelink.Shortcuts
import com.bloo.bluelink.suspendRunCatching
import kotlinx.coroutines.flow.first

/** Strings for notifications built outside composition, following the Configuration locale. */
internal fun notificationStrings(context: Context): com.bloo.bluelink.ui.strings.BlooStrings =
    com.bloo.bluelink.ui.strings.stringsFor(
        com.bloo.bluelink.ui.strings.resolveLanguage("system", context.resources.configuration.locales[0]?.language ?: ""),
    )

/**
 * Pref-resolved strings for notification builders in suspend contexts (workers, evaluations):
 * the in-app language preference wins over the Configuration locale, the same resolution the UI
 * and [CarAlerts]/[LiveCharge] use. Falls back to "system" if the preference can't be read, so a
 * notification path never crashes on settings.
 */
internal suspend fun notificationStringsPref(context: Context, settings: SettingsStore): com.bloo.bluelink.ui.strings.BlooStrings =
    com.bloo.bluelink.ui.strings.stringsFor(
        com.bloo.bluelink.ui.strings.resolveLanguage(
            suspendRunCatching { settings.appearance.first().language }.getOrDefault("system"),
            context.resources.configuration.locales[0]?.language ?: "",
        ),
    )

/** Posts Bloo's local alerts (service due, door left open, car left running). */
object Notifications {
    /**
     * The base every car notification starts from: the app's small icon and accent, the title, and the text in a big-text style so a long
     * line is not cut. Callers add their own category, priority, intent and visibility.
     */
    fun baseBuilder(context: Context, channelId: String, title: String, text: String): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_bloo)
            .setColor(ACCENT)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)

    // One channel per kind, so the user can tune or silence each one in system settings.
    /** State alerts: service due, door left open, unlocked/running too long. */
    const val CHANNEL_ALERTS = "bloo_alerts"
    /** Events: the car was started, a charge session completed. */
    const val CHANNEL_EVENTS = "bloo_events"
    /** Bloo's own app updates: a newer build is available / was downloaded. */
    const val CHANNEL_UPDATES = "bloo_updates"
    /** AutoLock could not lock a car, or could not run. Its own high-importance channel so muting car alerts can't hide it. */
    const val CHANNEL_AUTOLOCK_PROBLEMS = "bloo_autolock_problems"

    /** Kept as the alerts channel for the many existing call sites that mean "an alert". */
    private const val CHANNEL = CHANNEL_ALERTS

    /** The channels whose notifications are car alerts the watch raises itself when it has Bloo (see [post]). */
    private val WatchAlertChannels = setOf(CHANNEL_ALERTS, CHANNEL_EVENTS, CHANNEL_AUTOLOCK_PROBLEMS)
    /** Bloo's accent, used to tint the small icon in the shade. */
    private const val ACCENT = BlooColors.brandAccent

    /** A tappable action on an alert that issues a remote command for [vin]. */
    data class Action(val label: String, val vin: String, val carAction: String)

    /** Makes sure the "bloo_alerts" channel exists before posting to it. */
    private fun ensureChannel(context: Context, s: com.bloo.bluelink.ui.strings.BlooStrings) {
        ensureNotificationChannel(
            context,
            id = CHANNEL_ALERTS,
            name = s.carAlertsGroup,
            importance = NotificationManager.IMPORTANCE_DEFAULT,
            description = s.channelAlertsDesc,
        )
    }

    /** Idempotently creates [channelId], so only channels actually posted to are created. */
    private fun ensureChannel(context: Context, channelId: String, s: com.bloo.bluelink.ui.strings.BlooStrings) {
        when (channelId) {
            CHANNEL_EVENTS -> ensureNotificationChannel(
                context,
                id = CHANNEL_EVENTS,
                name = s.channelEventsName,
                importance = NotificationManager.IMPORTANCE_DEFAULT,
                description = s.channelEventsDesc,
            )
            CHANNEL_AUTOLOCK_PROBLEMS -> ensureNotificationChannel(
                context,
                id = CHANNEL_AUTOLOCK_PROBLEMS,
                name = s.channelAutolockProblemsName,
                importance = NotificationManager.IMPORTANCE_HIGH,
                description = s.channelAutolockProblemsDesc,
            )
            CHANNEL_UPDATES -> ensureNotificationChannel(
                context,
                id = CHANNEL_UPDATES,
                name = s.channelUpdatesName,
                importance = NotificationManager.IMPORTANCE_DEFAULT,
                description = s.channelUpdatesDesc,
            )
            else -> ensureChannel(context, s)
        }
    }

    /**
     * Whether a notification on [channelId] can actually reach the user: the API 33+ grant, app-level
     * enable, and the channel not blocked. `notify()` silently succeeds when blocked, so callers that
     * record "the user has been told" depend on all three.
     */
    fun hasPermission(context: Context, channelId: String = CHANNEL): Boolean {
        @Suppress("InlinedApi") // gated by the minSdk arg below
        val runtimeGranted = context.hasPermission(Manifest.permission.POST_NOTIFICATIONS, Build.VERSION_CODES.TIRAMISU)
        if (!runtimeGranted) return false
        val mgr = NotificationManagerCompat.from(context)
        if (!mgr.areNotificationsEnabled()) return false
        // Check the channel actually posted to (LiveCharge passes its own). An absent channel is
        // not a block: ensureChannel creates it on the way to posting.
        return runCatching {
            // No SDK guard: channels exist since O and the app minSdk is 26.
            val ch = mgr.getNotificationChannel(channelId)
            ch == null || ch.importance != NotificationManager.IMPORTANCE_NONE
        }.getOrDefault(true)
    }

    /**
     * A notification button that runs [a]'s command on the car through [AlertActionReceiver], which then replaces notification
     * [id] with whether it worked. Data is unique per (notification, action) because extras aren't part of PendingIntent identity,
     * and the request code (`id * 16 + index`) keeps each button distinct. Requires the phone unlocked before it runs.
     */
    fun commandAction(context: Context, id: Int, index: Int, a: Action): NotificationCompat.Action {
        val actionIntent = Intent(context, AlertActionReceiver::class.java).apply {
            action = AlertActionReceiver.ACTION_RUN
            data = "bloo://alert/$id/${a.carAction}".toUri()
            putExtra(AlertActionReceiver.EXTRA_VIN, a.vin)
            putExtra(AlertActionReceiver.EXTRA_ACTION, a.carAction)
            putExtra(AlertActionReceiver.EXTRA_NOTIF_ID, id)
            putExtra(AlertActionReceiver.EXTRA_LABEL, a.label)
        }
        val actionPi = PendingIntent.getBroadcast(
            context, id * 16 + index, actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Action.Builder(0, a.label, actionPi).setAuthenticationRequired(true).build()
    }

    /**
     * Posts one alert with optional action buttons. Returns false when it could not be delivered, so a
     * caller that records "the user has been told" stays truthful (see UpdateCheckWorker).
     */
    fun post(
        context: Context,
        id: Int,
        title: String,
        text: String,
        actions: List<Action> = emptyList(),
        /** Which of the app's channels this belongs on -- see the CHANNEL_* consts. */
        channelId: String = CHANNEL_ALERTS,
        /** Don't bridge this to a paired watch (it raises its own version). */
        localOnly: Boolean = false,
        /** Whether the system takes it down after [NOTICE_CLEAR_AFTER_MS] if it is left alone; false for what must wait to be dealt with. */
        clears: Boolean = true,
        /** The caller's pref-resolved strings, so the channel's name/description follow the in-app language. */
        strings: com.bloo.bluelink.ui.strings.BlooStrings,
    ): Boolean {
        if (!hasPermission(context)) return false
        ensureChannel(context, channelId, strings)
        // A car alert the watch can raise itself goes to it directly (see WatchAlerts); this copy stays on the phone.
        val toWatch = !localOnly && channelId in WatchAlertChannels && com.bloo.bluelink.wear.WatchAlerts.sendsToWatch(context)
        if (toWatch) {
            val first = actions.firstOrNull()
            com.bloo.bluelink.wear.WatchAlerts.send(
                context,
                WatchAlert(id, title, text, vin = first?.vin, action = first?.carAction, actionLabel = first?.label, lasting = !clears),
            )
        }
        // Tapping opens the car the alert is about, not always the garage.
        val pi = Shortcuts.openCardPendingIntent(context, vin = alertTargetVin(actions))
        val builder = baseBuilder(context, channelId, title, text)
            .setLocalOnly(localOnly || toWatch)
            .setCategory(channelCategory(channelId))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .apply {
                setContentIntent(pi)
                if (clears) clearsAfterAWhile()
            }

        actions.forEachIndexed { i, a -> builder.addAction(commandAction(context, id, i, a)) }
        // postBuilt re-reads the permission right before notify() (lint's contract at the call site) and guards the race.
        return postBuilt(context, id, builder)
    }
}

/**
 * The car an alert's tap opens: the car its first action is for, else null (the garage). Pure, so
 * the rule is unit-tested.
 */
internal fun alertTargetVin(actions: List<Notifications.Action>): String? = actions.firstOrNull()?.vin

/**
 * The notification category for a channel. The system reads it for DND, earbud announcements and
 * Wear sorting, and every alert used to claim to be a reminder. Pure, so the mapping is unit-tested.
 */
internal fun channelCategory(channelId: String): String = when (channelId) {
    Notifications.CHANNEL_EVENTS -> NotificationCompat.CATEGORY_STATUS
    Notifications.CHANNEL_UPDATES -> NotificationCompat.CATEGORY_RECOMMENDATION
    Notifications.CHANNEL_AUTOLOCK_PROBLEMS -> NotificationCompat.CATEGORY_ERROR
    else -> NotificationCompat.CATEGORY_REMINDER
}

/**
 * The one place a built notification is handed to the system: re-reads `POST_NOTIFICATIONS` (lint's
 * contract at the call site) and catches the revoke race in `notify()`. Returns whether it went out.
 */
// The permission is checked on the next line (through the app's own hasPermission helper, which
// lint cannot see through) and notify() is wrapped, so a mid-post revoke cannot crash either.
@android.annotation.SuppressLint("MissingPermission")
internal fun postBuilt(context: Context, id: Int, builder: androidx.core.app.NotificationCompat.Builder): Boolean {
    if (!context.hasPermission(android.Manifest.permission.POST_NOTIFICATIONS, 33)) return false
    return runCatching { NotificationManagerCompat.from(context).notify(id, builder.build()) }.isSuccess
}

/** The "Bloo update available" notice both update workers post for [run], on the updates channel; false when it could not be posted. */
internal fun postUpdateAvailable(context: Context, id: Int, run: WorkflowRun, strings: com.bloo.bluelink.ui.strings.BlooStrings): Boolean = Notifications.post(
    context,
    id = id,
    title = strings.updateAvailableTitle,
    text = strings.updateAvailableTextTpl.replace("%1\$s", run.displayTitle?.takeIf { it.isNotBlank() } ?: strings.buildFallbackTpl.replace("%1\$s", run.runNumber.toString())),
    channelId = Notifications.CHANNEL_UPDATES,
    // An update stays on offer until it is taken or replaced.
    clears = false,
    strings = strings,
)
