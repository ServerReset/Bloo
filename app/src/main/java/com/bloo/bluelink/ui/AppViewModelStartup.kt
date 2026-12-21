package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.Screen

import com.bloo.bluelink.data.StartupLabels
import com.bloo.bluelink.data.StartupTrace
import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.aiAutoSummarize
import com.bloo.bluelink.data.aiEnabled
import com.bloo.bluelink.rethrowIfCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.bloo.bluelink.data.AiAvailability
import com.bloo.bluelink.data.AiProbePolicy
import kotlinx.coroutines.withContext

/**
 * The cold-start path, run once from init: probe AI and Shizuku, check for updates, restore cached status, then
 * silently auto-login and load the garage (pausing on the lock screen when required).
 */
internal fun AppViewModel.bootstrapColdStart() {
    // Probe Gemini Nano once; the AI toggle only appears if present. Off the main thread: ai.isSupported() builds an
    // ML Kit client synchronously.
    probeAi()
    // The "seamless install" toggle needs Shizuku running; pingBinder() is a binder call, so off the main thread.
    refreshShizukuAvailable()
    // Not on the Play Store, so check our own build channel (debounced; see UpdateChecker). Also re-run on user refresh.
    checkForUpdate()
    StartupTrace.markIfStarting(StartupLabels.APP_VIEW_MODEL_INIT_TAIL_DONE)
    // Restore last-known status/location so the UI shows useful data before any network call returns.
    viewModelScope.launch {
        val startedAt = System.currentTimeMillis()
        val cached = statusCache.load()
        logStartup(
            "Status cache restored in ${System.currentTimeMillis() - startedAt}ms: " +
                "${cached.statuses.size} status(es), ${cached.locations.size} location(s)",
        )
        if (cached.statuses.isNotEmpty() || cached.locations.isNotEmpty()) {
            _lastFetched.value = cached.fetched + _lastFetched.value
            _statuses.value = cached.statuses + _statuses.value
            _locations.value = cached.locations + _locations.value
            _placeNames.value = cached.placeNames + _placeNames.value
            _state.update {
                it.copy(
                )
            }
        }
    }
    coldStartAutoLogin()
}

/**
 * Cold-start auto-login: silently restores every brand with saved credentials and loads the garage. After a phone
 * restart (see BootGate) it stops at the sign-in form and runs again once re-auth passes.
 */
internal fun AppViewModel.coldStartAutoLogin(
    /** The person has just been confirmed (the restart sign-in's prompt): the app lock is not put up again on top of it. */
    justConfirmed: Boolean = false,
) {
    // Debug-only sample garage for store screenshots, so no real car's name or location is published (see
    // DebugSampleGarage). BuildConfig.DEBUG is false in release, so R8 drops it. First, as this decides Login vs Garage.
    if (DebugSampleGarage.enabled(getApplication())) {
        val sampleLocked = DebugSampleGarage.locked(getApplication())
        logStartup("Cold start: DEBUG SAMPLE GARAGE (locked=$sampleLocked), not a real account")
        val sample = DebugSampleGarage.apply(_state.value, sampleLocked, DebugSampleGarage.full(getApplication()))
        _statuses.value = sample.statuses
        _locations.value = sample.locations
        _vehicles.value = sample.vehicles
        _locked.value = sample.locked
        _state.value = sample.copy(statuses = emptyMap(), locations = emptyMap(), vehicles = emptyList(), locked = false)
        // The sample path returns before the garage load, so per-car config (photos included) is folded in here:
        // the bench then honours the same seeded prefs a real cold start would.
        viewModelScope.launch { refreshLocalCarConfig() }
        return
    }
    if (com.bloo.bluelink.data.BootGate.isLocked(getApplication())) {
        logStartup("Cold start: phone restarted -> re-auth required before anything runs")
        _state.update { it.copy(screen = Screen.Login, bootReauth = true) }
        reportInfo(strings().phoneRestartedSignIn)
        return
    }
    viewModelScope.launch {
        val brands = store.loggedInBrands()
        if (brands.isEmpty()) {
            logStartup("Cold start: no saved logins -> Screen.Login")
            _state.update { it.copy(screen = Screen.Login) }
            return@launch
        }
        logStartup("Cold start: ${brands.size} saved login(s) (${brands.joinToString { it.label }})")
        // repoFor(it) lazily creates and caches one VehicleRepository per brand.
        try {
            // The lock decision first: it needs only appearance and the app lock, not repos or credentials (run in parallel below).
            val appearance = settingsStore.appearance.first()
            val lockMechanisms = withContext(Dispatchers.IO) { appearance.biometricLock && canUseBiometrics() }
            // Just after a reboot the device unlock was just passed, so skip the app's fingerprint in that window only, once the
            // device is unlocked.
            val keyguard = getApplication<android.app.Application>().getSystemService(android.content.Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
            val justBooted = android.os.SystemClock.elapsedRealtime() < JUST_BOOTED_MS
            if (BootReauthPolicy.coldStartLocks(lockMechanisms, justBooted, keyguard.isDeviceLocked, justConfirmed)) {
                logStartup("Cold start: lock screen required, deferring garage load until unlock")
                _locked.value = true
            }
            // The two independent blocking pieces, started together: each brand's OkHttp client and the encrypted credential load.
            val parallelIoStartedAt = System.currentTimeMillis()
            val accounts = withContext(Dispatchers.IO) {
                coroutineScope {
                    val repos = async { brands.forEach { repoFor(it) } }
                    val creds = async { credentialStore.loadAll() }
                    repos.await()
                    creds.await()
                }
            }
            logStartup(
                "Cold start: repos + credentials loaded in " +
                    "${System.currentTimeMillis() - parallelIoStartedAt}ms: ${accounts.size} account(s)",
            )
            _accounts.value = accounts
            logStartup("Cold start: calling loadGarage()")
            loadGarage()
        } catch (e: Exception) {
            rethrowIfCancellation(e)
            AppLog.log("⚠ cold-start auto-login failed: ${e.message}")
            _state.update { if (it.screen == Screen.Loading) it.copy(screen = Screen.Login) else it }
        }
    }
}

/** When the AI probe last ran, so coming back to the app does not hammer it. */
private var lastAiProbeMs = 0L

/** The one probe loop in flight: a new request while it runs would race it and could overwrite its answer. */
private var aiProbeJob: kotlinx.coroutines.Job? = null

/**
 * Asks whether Gemini Nano is usable and records the answer (with any failure reason) in [UiState.aiAvailability].
 * Not usable is retried with growing waits and on foreground; [restart] cancels a running loop. A transient exception
 * never downgrades a "usable" answer; only a definite "Unavailable" does.
 */
internal fun AppViewModel.probeAi(restart: Boolean = false) {
    if (aiProbeJob?.isActive == true) {
        if (!restart) return
        aiProbeJob?.cancel()
    }
    lastAiProbeMs = System.currentTimeMillis()
    aiProbeJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
        var attempt = 0
        while (true) {
            val startedAt = System.currentTimeMillis()
            val result = ai.availability()
            val tookMs = System.currentTimeMillis() - startedAt
            logStartup("AI probe: ${result.describe()} (${tookMs}ms, attempt ${attempt + 1})")
            val enabled = if (result.usable) settingsStore.aiEnabled() else false
            val auto = if (result.usable) settingsStore.aiAutoSummarize() else false
            _state.update {
                val keep = !result.usable && it.aiSupported && result is AiAvailability.Error
                it.copy(
                    aiAvailability = result,
                    aiSupported = if (keep) true else result.usable,
                    aiEnabled = if (result.usable) enabled else it.aiEnabled,
                    aiAutoSummarize = if (result.usable) auto else it.aiAutoSummarize,
                )
            }
            val wait = AiProbePolicy.nextDelayMs(result, attempt) ?: break
            kotlinx.coroutines.delay(wait)
            attempt++
        }
    }
}

/** Probes again on returning to the app if Gemini Nano was not found, at most once a minute. */
internal fun AppViewModel.recheckAiOnForeground() {
    val now = System.currentTimeMillis()
    if (AiProbePolicy.shouldRecheckOnForeground(_state.value.aiAvailability, lastAiProbeMs, now)) probeAi()
}

/** The Debug card's "Check again": probe now, whatever the last result was. */
fun AppViewModel.reprobeAi() = probeAi(restart = true)

/** How long after boot the device's own unlock counts as the app's unlock too (see the cold-start lock). */
private const val JUST_BOOTED_MS = 10L * 60_000L
