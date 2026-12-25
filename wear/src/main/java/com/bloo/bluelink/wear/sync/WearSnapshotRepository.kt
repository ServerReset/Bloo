package com.bloo.bluelink.wear

import android.content.Context
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.WatchCommandResult
import com.bloo.bluelink.ioScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import com.bloo.bluelink.data.ClimateRequest
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

private const val RefreshWaitTimeoutMs = 10_000L
private const val CommandWaitTimeoutMs = 20_000L
private const val StaleCheckMs = 60_000L

/**
 * The watch's one gateway to car state and commands. The cars live in [cache], which [WearDataLayerSync] writes and
 * the screens read as [ui]. Commands run on the watch once signed in ([WearCredentialSync]), else go to the phone.
 */
class WearSnapshotRepository(private val context: Context) {
    private val scope = ioScope()

    /** The cars as the screens show them, live: old readings are marked, and turn old while the screen stays open. */
    val ui: Flow<WearUiState> = combine(cache.state, everyMinute()) { state, _ -> state.toUi(System.currentTimeMillis()) }
        .distinctUntilChanged()

    /** [ui] right now, for the first frame. */
    fun currentUi(): WearUiState = cache.state.value.toUi(System.currentTimeMillis())

    /** Pull fresh status when the watch has its own session. */
    fun refresh() {
        if (_refreshing.value) return
        _refreshing.value = true
        scope.launch {
            try {
                if (WearCredentialSync.hasSession(context)) {
                    WearCredentialSync.refresh(context)
                } else {
                    // A watch the phone has not signed in has nothing to fetch with: ask the phone for fresh status,
                    // and hold the pull's spinner until its answer arrives (or a few seconds pass).
                    val before = WearDataLayerSync.lastCommandResult.value
                    WearDataLayerSync.sendCommand(context, "", CarAction.REFRESH)
                    withTimeoutOrNull(RefreshWaitTimeoutMs) {
                        WearDataLayerSync.lastCommandResult.first { it != before && it?.action == CarAction.REFRESH }
                    }
                }
            } finally {
                _refreshing.value = false
            }
        }
    }

    private val _refreshing = MutableStateFlow(false)

    /** True while a refresh is in flight, so a pull-to-refresh indicator can spin. */
    val refreshing: StateFlow<Boolean> = _refreshing

    /** Send any of the app's command names for [vin]; the face's controls all go through here. */
    fun command(vin: String, action: String, climate: ClimateRequest? = null) {
        // Refresh is not a car command (the runner has no such action): it pulls fresh status, like the pull-down.
        if (action == CarAction.REFRESH) refresh() else run(vin, action, climate)
    }

    private fun run(vin: String, action: String, climate: ClimateRequest? = null) {
        scope.launch { WearCommands.track(vin, action) { runWatchCommand(context, vin, action, climate) } }
    }

    /** The last command result, so the UI can clear pending + show a failure. */
    val lastCommandResult = WearDataLayerSync.lastCommandResult

    private fun everyMinute() = flow {
        while (true) {
            emit(Unit)
            delay(StaleCheckMs)
        }
    }

    companion object {
        /** One per process: the listener service writes it with no Activity, and every screen reads it. */
        internal val cache = WearCarCache()
    }
}

/**
 * Runs [action] for [vin] on the watch itself when it has its own session, else hands it to the
 * phone. The watch's one command path, shared by [WearSnapshotRepository] and [WearActionReceiver]
 * (a notification's Stop action).
 */
internal suspend fun runWatchCommand(
    context: Context,
    vin: String,
    action: String,
    climate: ClimateRequest? = null,
): Boolean = runWatchCommandChecked(context, vin, action, climate) != null

/** [runWatchCommand] that also says how it went: true/false when the watch ran it itself, null when it went to the phone. */
internal suspend fun runWatchCommandChecked(
    context: Context,
    vin: String,
    action: String,
    climate: ClimateRequest? = null,
): Boolean? {
    WearCredentialSync.runLocally(context, vin, action, climate)?.let { return it.ok }
    WearDataLayerSync.sendCommand(context, vin, action, climate)
    return null
}

/**
 * Commands in flight, so a button shows "Sending..." and ignores a second tap. A phone-run command clears on its result
 * or after 20 seconds, so a lost link never leaves a button stuck.
 */
internal object WearCommands {
    private val _pending = MutableStateFlow<Set<String>>(emptySet())
    val pending: StateFlow<Set<String>> = _pending

    fun key(vin: String, action: String) = "$vin:$action"

    /** Whether [result] answers the [action] sent for [vin], and is new since [before] (the last result when it went out). */
    internal fun answers(result: WatchCommandResult?, before: WatchCommandResult?, vin: String, action: String): Boolean =
        result != null && result != before && result.vin == vin && result.action == action

    /** Runs [block] (true = it finished on the watch) and keeps [vin]/[action] marked pending meanwhile. */
    suspend fun track(vin: String, action: String, block: suspend () -> Boolean) {
        val k = key(vin, action)
        if (k in _pending.value) return
        _pending.update { it + k }
        try {
            val before = WearDataLayerSync.lastCommandResult.value
            val ranHere = block()
            if (!ranHere) {
                withTimeoutOrNull(CommandWaitTimeoutMs) {
                    // Its own answer only: another command's result for the same car used to clear this one's pending.
                    WearDataLayerSync.lastCommandResult.first { answers(it, before, vin, action) }
                }
            }
        } finally {
            _pending.update { it - k }
        }
    }
}
