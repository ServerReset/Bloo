package com.bloo.bluelink.widget

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkerParameters
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.CarCommand
import com.bloo.bluelink.data.CarCommandGate
import com.bloo.bluelink.data.CarCommandRunner
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.withDefaultStart
import com.bloo.bluelink.suspendRunCatching
import com.bloo.bluelink.ui.strings.BlooStrings
import com.bloo.bluelink.ui.strings.commandFailureText
import com.bloo.bluelink.ui.strings.resolveLanguage
import com.bloo.bluelink.ui.strings.stringsFor
import com.bloo.bluelink.work.BlooWorker
import com.bloo.bluelink.work.WorkManagerInit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** How long a command may count as pending: just past the runner's own three-minute cap, so a button can never stick. */
internal const val PENDING_MS = 210_000L

/** A tap older than this when its work finally starts is not sent: nobody expects a car to unlock minutes later. */
private const val SEND_WITHIN_MS = 60_000L

/** Identifies this process: a pending mark left by one that died has nobody left to clear it. */
private val PROCESS: String = java.util.UUID.randomUUID().toString()

/** The command a widget is sending: which car, which button, since when, and from which process. */
internal data class PendingMark(val vin: String, val action: String, val at: Long, val process: String) {
    fun encode() = "$vin|$action|$at|$process"
}

private fun Preferences.pendingMark(): PendingMark? = this[WidgetKeys.PENDING]?.split("|")?.takeIf { it.size == 4 }
    ?.let { PendingMark(it[0], it[1], it[2].toLongOrNull() ?: 0L, it[3]) }

/** The button of [vin] still being sent, or null: a timed out mark, or one whose process died, is over. */
internal fun Preferences.pendingFor(vin: String, now: Long = System.currentTimeMillis(), process: String = PROCESS): String? =
    pendingMark()?.takeIf { it.vin == vin && it.process == process && now - it.at < PENDING_MS }?.action

/** Marks [action] pending unless it already is. Run inside the widget state's transaction, so two taps cannot both win. */
internal fun MutablePreferences.claimPending(vin: String, action: String, now: Long = System.currentTimeMillis(), process: String = PROCESS): Boolean {
    if (pendingFor(vin, now, process) == action) return false
    this[WidgetKeys.PENDING] = PendingMark(vin, action, now, process).encode()
    remove(WidgetKeys.NOTE)
    return true
}

/** The explicit command a button means for [car] as it is now, so a state that changes on the way cannot flip it. */
internal fun widgetCommandFor(car: VehicleSnapshot, button: String): String = CarCommandRunner.resolveToggle(car, button)

/** Unlocking and starting keep the app's authentication; locking, stopping, charging and lights do not ask. */
internal fun isSensitive(command: String): Boolean = command == CarAction.UNLOCK || command == CarAction.CLIMATE_ON

/** The app lock as the app itself applies it: switched on, and a device that can authenticate. */
internal suspend fun appLockArmed(context: Context): Boolean =
    suspendRunCatching { SettingsStore(context).appearance.first().biometricLock }.getOrDefault(false) &&
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
        ) == BiometricManager.BIOMETRIC_SUCCESS

internal fun phoneLocked(context: Context): Boolean = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

internal suspend fun widgetStrings(context: Context): BlooStrings {
    val language = suspendRunCatching { SettingsStore(context).appearance.first().language }.getOrDefault("system")
    return stringsFor(resolveLanguage(language, context.resources.configuration.locales[0]?.language ?: ""))
}

/** Changes one widget's state and redraws. */
internal suspend fun editWidget(context: Context, appWidgetId: Int, block: (MutablePreferences) -> Unit) {
    val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
    updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { it.toMutablePreferences().also(block) }
    BlooWidgetUpdater.update(context)
}

/** Shows [note] in the car name's place for a few seconds. Suspends until it has expired. */
internal suspend fun showWidgetNote(context: Context, appWidgetId: Int, note: String) {
    editWidget(context, appWidgetId) { it.note(note) }
    delay(NOTE_MS + 300)
    BlooWidgetUpdater.update(context)
}

private fun MutablePreferences.note(text: String) {
    this[WidgetKeys.NOTE] = "${text.replace('|', ' ').take(90)}|${System.currentTimeMillis()}"
}

/**
 * Shows [button] as pending at once and hands [command] to WorkManager: a car call outlives the few seconds a broadcast may
 * run. A repeat of what is already on its way (from here, the app, an alert or the watch) sends and shows nothing.
 */
internal suspend fun sendWidgetCommand(context: Context, appWidgetId: Int, vin: String, button: String, command: String) {
    if (CarCommandGate.busy(CarCommandGate.keyFor(vin, command))) return
    var claimed = false
    editWidget(context, appWidgetId) { claimed = it.claimPending(vin, button) }
    if (!claimed) return
    val request = OneTimeWorkRequestBuilder<WidgetCommandWorker>().setInputData(
        Data.Builder()
            .putInt(WidgetCommandWorker.KEY_WIDGET, appWidgetId)
            .putString(WidgetCommandWorker.KEY_VIN, vin)
            .putString(WidgetCommandWorker.KEY_BUTTON, button)
            .putString(WidgetCommandWorker.KEY_COMMAND, command)
            .putLong(WidgetCommandWorker.KEY_AT, System.currentTimeMillis())
            .build(),
    )
    // Before Android 12 expedited work needs a foreground notification; unconstrained work starts at once there anyway.
    if (Build.VERSION.SDK_INT >= 31) request.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
    WorkManagerInit.of(context).enqueue(request.build())
}

/** Sends one widget command and reports on the widget. It never sends a second time: a retried run only says so. */
class WidgetCommandWorker(context: Context, params: WorkerParameters) : BlooWorker(context, params) {
    override suspend fun run(): Result {
        val app = applicationContext
        val id = inputData.getInt(KEY_WIDGET, 0)
        val vin = inputData.getString(KEY_VIN) ?: return Result.failure()
        val button = inputData.getString(KEY_BUTTON) ?: return Result.failure()
        val command = inputData.getString(KEY_COMMAND) ?: return Result.failure()
        val strings = widgetStrings(app)
        val retried = runAttemptCount > 0
        val failure = if (retried) {
            // The attempt that was cut off may have reached the car.
            strings.cmdNoAnswer
        } else if (System.currentTimeMillis() - inputData.getLong(KEY_AT, 0L) > SEND_WITHIN_MS) {
            strings.widgetNotSentNote
        } else {
            // Stamped again: this may be a new process, which should still show the command as pending.
            editWidget(app, id) { it[WidgetKeys.PENDING] = PendingMark(vin, button, System.currentTimeMillis(), PROCESS).encode() }
            val result = suspendRunCatching { CarCommandRunner.execute(app, CarCommand(vin, command).withDefaultStart(app)) }.getOrNull()
            if (result != null && (result.ok || result.refused)) null
            else commandFailureText(result?.message, strings) ?: result?.message ?: strings.couldntReachCarText
        }
        editWidget(app, id) {
            // Only this command's own mark: another button tapped meanwhile replaced it and is still being sent.
            if (it[WidgetKeys.PENDING]?.startsWith("$vin|$button|") == true) it.remove(WidgetKeys.PENDING)
        }
        if (failure != null) showWidgetNote(app, id, failure)
        return Result.success()
    }

    internal companion object {
        const val KEY_WIDGET = "widget"
        const val KEY_VIN = "vin"
        const val KEY_BUTTON = "button"
        const val KEY_COMMAND = "command"
        const val KEY_AT = "at"
    }
}
