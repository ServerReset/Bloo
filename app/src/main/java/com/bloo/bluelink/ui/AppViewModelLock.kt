package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.ToastKind

import androidx.biometric.BiometricManager
import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.Brand
import com.bloo.bluelink.data.LockTiming
import com.bloo.bluelink.data.STALE_STATUS_MS
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.setBiometricLock
import com.bloo.bluelink.data.setLockTiming
import com.bloo.bluelink.data.setShowSmartClimate
import com.bloo.bluelink.data.shouldRelockAfter
import com.bloo.bluelink.data.wireKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.bloo.bluelink.autolock.AutoLockBootReceiver
import com.bloo.bluelink.data.BootReauthNotice
import com.bloo.bluelink.data.forgetRepository
import com.bloo.bluelink.widget.BlooWidgetUpdater
import kotlinx.coroutines.withContext

// --- Lock timing and the biometric lock --

/** Fix a wrong/locked service PIN without re-entering the whole account. */
fun AppViewModel.updatePin(brand: Brand, pin: String) {
    if (pin.isBlank()) return
    viewModelScope.launch {
        store.updatePin(brand, pin.trim())
        credentialStore.updatePin(brand, pin.trim())
        _accounts.value = credentialStore.loadAll()
        postMessage("PIN updated for ${brand.label}.", ToastKind.SUCCESS)
        AppLog.log("Updated PIN for ${brand.label}")
    }
}

/** The phone's lock (or the lock screen's own credential) has been passed: the app opens. */
fun AppViewModel.unlocked() {
    // Passing the lock from the sign-in screen must also leave it: Screens shows Login while addingAccount is set.
    _locked.value = false
    _state.update { it.copy(lockedToLogin = false, addingAccount = if (it.lockedToLogin) false else it.addingAccount) }
    // A launcher shortcut that arrived while the lock was up waits for this moment (see tryRunPendingShortcut).
    tryRunPendingShortcut()
    if (_vehicles.value.isEmpty() && !loadingGarage) loadGarage()
    if (deferredStatusLoad) {
        deferredStatusLoad = false
        val vehicles = _vehicles.value
        val index = _currentIndex.value
        logStartup("unlocked(): deferred status fetch starting")
        viewModelScope.launch {
            delay(com.bloo.uicommon.MotionUnlockBlur)
            vehicles.getOrNull(index)?.let {
                logStartup("unlocked(): fetching status for ${it.name} (current car)")
                ensureStatus(it, logStartupTiming = true)
            }
            launch {
                vehicles.forEachIndexed { i, v -> if (i != index) ensureStatus(v) }
            }
            prefetchCardWeather(vehicles)
        }
    }
}

/** From the lock overlay, back out to login; lockedToLogin makes Cancel there re-lock instead of bypassing auth. */
fun AppViewModel.lockToLogin() { _locked.value = false; _state.update { it.copy(addingAccount = true, lockedToLogin = true) } }

/** Persists how long after backgrounding the app re-locks (read back by [maybeRelock]). */
fun AppViewModel.setLockTiming(value: LockTiming) {
    persist { setLockTiming(value) }
}

/**
 * Locks the app again if it was in the background long enough (per the user's lock timing). Suspending, so a caller
 * that must act AFTER the decision (a launcher shortcut) can wait for it.
 */
internal suspend fun AppViewModel.relockIfDue(backgroundedAtMs: Long, screenTurnedOff: Boolean) {
    if (_locked.value) return
    val a = settingsStore.appearance.first()
    // Re-arms when the lock is on and the device has a lock to unlock with (there is no app PIN).
    val armed = withContext(Dispatchers.IO) { a.biometricLock && canUseBiometrics() }
    if (!armed) return
    // Monotonic: a wall-clock jump while backgrounded must not extend (or cut short) the lock window.
    val elapsed = android.os.SystemClock.elapsedRealtime() - backgroundedAtMs
    // See LockTiming.wireKey (exhaustive) and shouldRelockAfter for the legacy wire keys it honours.
    if (shouldRelockAfter(elapsed, a.lockTiming.wireKey, screenTurnedOff)) _locked.value = true
}

fun AppViewModel.maybeRelock(backgroundedAtMs: Long, screenTurnedOff: Boolean = false) {
    if (_locked.value) return
    viewModelScope.launch { relockIfDue(backgroundedAtMs, screenTurnedOff) }
    // Prompt to refresh if data is stale after returning from background.
    if (backgroundedAtMs > 0 && android.os.SystemClock.elapsedRealtime() - backgroundedAtMs > STALE_STATUS_MS) {
        val anyStale = _lastFetched.value.values.any { System.currentTimeMillis() - it > STALE_STATUS_MS }
        if (anyStale) reportInfo("Data may be stale, pull down to refresh")
    }
}

/** Whether usable biometrics are enrolled; without them [UiState.locked] can never apply. */
fun AppViewModel.canUseBiometrics(): Boolean =
    BiometricManager.from(getApplication())
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL) ==
        BiometricManager.BIOMETRIC_SUCCESS

/**
 * Persists whether the smart climate panel shows. The write is the settings store's own function of the same name, called on the store
 * explicitly: with the import missing, this name once resolved to this very function, which launched itself forever and froze the app.
 */
fun AppViewModel.setShowSmartClimate(show: Boolean) {
    persist { this.setShowSmartClimate(show) }
}

/** Persists the biometric app-lock switch; locking itself is driven by [maybeRelock] and [unlocked]. */
fun AppViewModel.setBiometricLock(enabled: Boolean) {
    persist { setBiometricLock(enabled) }
}

/**
 * The sign-in after a phone restart: details typed on the form must match a stored account (checked locally), then
 * one prompt, only if needed, that both unseals the sign-in secrets and serves as this sign-in's app lock.
 */
fun AppViewModel.reauthAfterRestart(
    username: String,
    password: String,
    pin: String,
    brand: Brand,
    activity: androidx.fragment.app.FragmentActivity?,
) {
    viewModelScope.launch {
        suspend fun matches() = withContext(Dispatchers.IO) { credentialStore.matchesStoredAccount(brand, username, password, pin) }
        // The vault reports itself locked only once a read has failed, so the details are checked first and the lock looked at after.
        var ok = matches()
        val vaultLocked = withContext(Dispatchers.IO) { credentialStore.secretsLocked }
        val appLockArmed = withContext(Dispatchers.IO) {
            val a = settingsStore.appearance.first()
            a.biometricLock && canUseBiometrics()
        }
        when (BootReauthPolicy.afterDetails(ok, vaultLocked, appLockArmed, canPrompt = canUseBiometrics() && activity != null)) {
            BootReauthPolicy.Step.Reject -> {
                if (!replaceSavedAccountAfterRestart(username, password, pin, brand)) reportError("Those details don't match.")
                return@launch
            }
            BootReauthPolicy.Step.Open -> {
                openAfterBootReauth()
                return@launch
            }
            BootReauthPolicy.Step.CannotPrompt -> {
                reportError(if (activity == null) "Couldn't ask for your phone's lock. Try again." else "Set a screen lock to sign in.")
                return@launch
            }
            BootReauthPolicy.Step.Prompt -> Unit
        }
        activity ?: return@launch
        val passed = awaitBiometricPrompt(activity, title = "Unlock Bloo", subtitle = "Confirm it's you to finish signing in", strong = true)
        if (!passed) {
            reportInfo("Sign in again once your phone's lock is confirmed.")
            return@launch
        }
        // The secrets were sealed: now that the prompt has opened them, the details can be checked.
        if (vaultLocked) ok = matches()
        if (!BootReauthPolicy.opensAfterPrompt(passed, ok)) {
            if (!replaceSavedAccountAfterRestart(username, password, pin, brand)) reportError("Those details don't match.")
            return@launch
        }
        openAfterBootReauth()
    }
}

/** The restart sign-in is complete (details matched, and the one prompt passed when there was one): the app opens without asking again. */
/**
 * The details typed after a restart do not match the account saved here: an old password, or details an earlier build saved (GitHub
 * issue #11: "Those details don't match" with the right email and password, until the app's data was cleared). When that is the only
 * account on the phone, the saved one is dropped and the typed details go through a real sign-in, which only the right details pass:
 * nothing else is unsealed. Returns false, changing nothing, when other accounts are saved (the restart lock guards them too).
 */
private suspend fun AppViewModel.replaceSavedAccountAfterRestart(username: String, password: String, pin: String, brand: Brand): Boolean {
    val others = withContext(Dispatchers.IO) { credentialStore.loadAll() }.filter { it.brand != brand }
    if (others.isNotEmpty()) return false
    withContext(Dispatchers.IO) { credentialStore.clear(brand) }
    repos.remove(brand)
    forgetRepository(brand)
    val app = getApplication<android.app.Application>()
    com.bloo.bluelink.data.BootGate.markOpen(app)
    BootReauthNotice.cancel(app)
    _state.update { it.copy(bootReauth = false) }
    AppLog.log("Restart sign-in: the saved ${brand.label} details did not match; signing in with the ones typed")
    login(username, password, pin, brand)
    return true
}

private fun AppViewModel.openAfterBootReauth() {
    _state.update { it.copy(bootReauth = false) }
    openBootAndStart(justConfirmed = true)
}

/** Opens this boot for good (see BootGate), clears the "sign in" notification and starts as normal. */
private fun AppViewModel.openBootAndStart(justConfirmed: Boolean = false) {
    val app = getApplication<android.app.Application>()
    com.bloo.bluelink.data.BootGate.markOpen(app)
    BootReauthNotice.cancel(app)
    BlooWidgetUpdater.requestUpdate(app)
    AutoLockBootReceiver.startWatchIfEnabled(app)
    // The cold start would otherwise put the app lock up again, a second prompt straight after the sign-in's one.
    coldStartAutoLogin(justConfirmed = justConfirmed)
}
