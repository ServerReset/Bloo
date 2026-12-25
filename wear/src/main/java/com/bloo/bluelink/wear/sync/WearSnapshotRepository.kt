package com.bloo.bluelink.wear

import android.content.Context
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.ioScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.bloo.bluelink.data.ClimateRequest
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

private const val RefreshWaitTimeoutMs = 10_000L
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
                    WearCommands.run("", CarAction.REFRESH, watchLink(context), timeoutMs = RefreshWaitTimeoutMs)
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
        if (action == CarAction.REFRESH) refresh()
        else scope.launch { WearCommands.run(vin, action, watchLink(context), climate) }
    }

    /** The last command result, so the UI can clear pending + show a failure. */
    val lastCommandResult = WearCommands.lastResult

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
