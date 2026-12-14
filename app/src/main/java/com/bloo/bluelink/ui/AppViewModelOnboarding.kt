package com.bloo.bluelink.ui

import com.bloo.bluelink.data.Screen

import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.finishOnboarding
import com.bloo.bluelink.data.setCarsConfigured
import com.bloo.bluelink.data.snapshot
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.bloo.uicommon.content

// --- Onboarding completion and sync-restore choice --

/** The onboarding deck's restore card. */
fun AppViewModel.restoreFromSyncThenContinue(context: android.content.Context, uri: android.net.Uri) = viewModelScope.launch {
    importSettingsAndSyncSuspend(context, uri)
    val vehicles = _vehicles.value
    val screen = if (vehicles.isEmpty()) {
        Screen.Onboarding
    } else {
        resolveScreen(vehicles, settingsStore.snapshot(), firstRunScreen = Screen.Onboarding)
    }
    _state.update { it.copy(screen = screen) }
}

/** Finish first-run onboarding (wizard complete) and land in the app. */
fun AppViewModel.finishOnboarding() {
    val vins = _vehicles.value.map { it.vin }
    viewModelScope.launch { settingsStore.finishOnboarding(vins) }
    landInApp()
}

/** Leaves a setup flow for the garage, clearing any stale load error. */
private fun AppViewModel.landInApp() = _state.update { it.copy(screen = Screen.Garage, garageLoadError = null) }

/** Mark newly-detected cars as configured and return to the garage. */
fun AppViewModel.finishCarSetup(vins: List<String>) {
    viewModelScope.launch { settingsStore.setCarsConfigured(vins) }
    landInApp()
}

/** Dismisses the post-onboarding Settings hint (in-memory only: a one-time nudge). */
fun AppViewModel.dismissSettingsHint() = _state.update { it.copy(showSettingsHint = false) }

/** Summon the welcome cards again from Settings. They sit over whatever screen is showing. */
fun AppViewModel.showWelcomeCards() = _state.update { it.copy(welcomeCardsOpen = true) }

/** Dismiss the welcome cards; they go away until summoned from Settings again. */
fun AppViewModel.dismissWelcomeCards() = _state.update { it.copy(welcomeCardsOpen = false) }
