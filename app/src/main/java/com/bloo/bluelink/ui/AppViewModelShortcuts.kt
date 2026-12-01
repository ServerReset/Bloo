package com.bloo.bluelink.ui

import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.CarCommandIds
import android.app.Application
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.DEFAULT_CLIMATE_DURATION_MIN
import com.bloo.bluelink.data.DEFAULT_CLIMATE_TEMP_F
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.links
import com.bloo.bluelink.data.setEnabledShortcuts
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.bloo.bluelink.Shortcuts
import com.bloo.uicommon.content

// --- App-icon shortcuts and OEM app launch --

/** Handles an app-icon shortcut, queued until the garage loads. */
fun AppViewModel.handleShortcut(vin: String, cmd: String, backgroundedAtMs: Long = 0L, screenTurnedOff: Boolean = false) {
    pendingShortcut = vin to cmd
    viewModelScope.launch {
        // Decide the re-lock first, so a shortcut on a backgrounded app never runs while it is due to lock.
        if (backgroundedAtMs > 0L) relockIfDue(backgroundedAtMs, screenTurnedOff)
        tryRunPendingShortcut()
    }
}

internal fun AppViewModel.tryRunPendingShortcut() {
    val (vin, cmd) = pendingShortcut ?: return
    // Locked: it waits (unlocked() runs it); the app lock must come before any car command.
    if (_state.value.locked) return
    val v = _state.value.vehicles.firstOrNull { it.vin == vin } ?: return
    pendingShortcut = null
    val idx = _state.value.vehicles.indexOf(v)
    if (idx >= 0) selectIndex(idx)
    // A shortcut tap always means "look at this car," so force back to the garage.
    _state.update { it.copy(screen = Screen.Garage) }
    val status = _state.value.statusFor(v)
    when (cmd) {
        // Toggles: do the opposite of the last-known state.
        "doors" -> if (status?.doorLock == true) unlock(v) else lock(v)
        "climate" -> if (status?.airCtrlOn == true) stopClimate(v) else {
            // Gate on !isDriving like the in-app control: the car rejects remote climate while moving.
            if (!_state.value.isDriving(v)) {
                startClimate(v, ClimateRequest(tempF = DEFAULT_CLIMATE_TEMP_F, defrost = false, durationMinutes = DEFAULT_CLIMATE_DURATION_MIN))
            }
        }
        CarCommandIds.LOCK -> lock(v)
        CarCommandIds.UNLOCK -> unlock(v)
        CarCommandIds.LOCATE -> locate(v)
        "bluelink" -> openOemApp(v)
        // "open" just selects the car (done above).
    }
}

/** Launch the OEM Bluelink/Genesis/Kia app for this car's brand. */
private fun AppViewModel.openOemApp(v: Vehicle) {
    val ctx = getApplication<Application>()
    val links = v.brand.links
    val launch = ctx.packageManager.getLaunchIntentForPackage(links.appPackage)
        ?: android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            links.playStoreUrl.toUri(),
        )
    runCatching {
        ctx.startActivity(launch.apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) })
    }
}

/** Toggle whether a given car+action app-icon shortcut is shown. */
fun AppViewModel.setShortcutEnabled(vin: String, cmd: String, enabled: Boolean) {
    val universe = _state.value.vehicles.flatMap { v ->
        Shortcuts.ACTIONS.map { "${it}_${v.vin}" }
    }.toSet()
    val current = _state.value.shortcutSet ?: universe
    val updated = if (enabled) current + "${cmd}_$vin" else current - "${cmd}_$vin"
    _state.update { it.copy(shortcutSet = updated) }
    viewModelScope.launch {
        settingsStore.setEnabledShortcuts(updated)
        Shortcuts.refresh(getApplication(), _state.value.vehicles, updated)
    }
}
