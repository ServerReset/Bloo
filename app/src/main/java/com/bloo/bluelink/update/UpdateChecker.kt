package com.bloo.bluelink.update

import android.content.Context
import com.bloo.bluelink.BuildConfig
import com.bloo.bluelink.data.UPDATE_SNOOZE_MS
import com.bloo.bluelink.data.UpdateApi
import com.bloo.bluelink.data.UpdateGate
import com.bloo.bluelink.data.UpdateStore
import com.bloo.bluelink.data.WorkflowRun

/** A newer CI build than what's installed. */
data class UpdateInfo(val run: WorkflowRun)

/** Result of an update check attempt. */
sealed class UpdateCheckResult {
    /** A newer build was found. */
    data class Available(val info: UpdateInfo) : UpdateCheckResult()
    /** No newer build found (current is latest) -- a REAL, network-verified answer. */
    data object UpToDate : UpdateCheckResult()
    /**
     * No network call was made (debounce or snooze), so this says nothing about updates. Distinct
     * from [UpToDate] so a caller holding a valid `Available` doesn't clear it.
     */
    data object Skipped : UpdateCheckResult()
    /** The check failed (network/API error). */
    data class Failed(val error: String?) : UpdateCheckResult()
}

/**
 * Orchestrates the update-check flow. "Newer version" means a newer CI build on the default branch,
 * compared by the Actions run number baked into BuildConfig.BUILD_RUN_NUMBER.
 */
object UpdateChecker {
    /**
     * Check for an update. An unstamped local build is always [UpdateCheckResult.UpToDate]; unless
     * [force], the 1-minute debounce and an active snooze return [UpdateCheckResult.Skipped].
     * Otherwise fetches the newest run (stamping "checked now" even on failure) and compares run numbers.
     */
    suspend fun checkPhone(context: Context, force: Boolean = false): UpdateCheckResult {
        // A Play-installed copy is Play's to update; guarded here too since the workers call this (see UpdateRuntime).
        if (!UpdateRuntime.usesGitHub(context)) return UpdateCheckResult.UpToDate
        // Unstamped local build: no baseline to compare against.
        if (BuildConfig.BUILD_RUN_NUMBER <= 0) return UpdateCheckResult.UpToDate
        val store = UpdateStore(context)
        val now = System.currentTimeMillis()
        // 1-minute debounce or an active snooze -- the shared gate (see UpdateGate).
        // Cold start passes force = false but a fresh lastCheckedAt.
        if (UpdateGate.shouldSkipCheck(
                buildRunNumber = BuildConfig.BUILD_RUN_NUMBER,
                force = force,
                now = now,
                lastCheckedAt = store.lastCheckedAt(),
                snoozeUntil = store.snoozeUntil(),
                minIntervalMs = 60_000L,
            )
        ) return UpdateCheckResult.Skipped

        val run = UpdateApi.fetchLatestSuccessfulRun()
        // Stamp even on failure, so a rate-limited call doesn't retry in a tight loop.
        store.setLastCheckedAt(now)
        if (run == null) return UpdateCheckResult.Failed("Couldn't reach GitHub. Rate limited or offline.")
        if (!UpdateGate.isNewer(run, BuildConfig.BUILD_RUN_NUMBER)) return UpdateCheckResult.UpToDate
        return UpdateCheckResult.Available(UpdateInfo(run))
    }

    /**
     * "Remind me": suppress non-forced checks until [durationMs] from now. The update tile passes 1 day
     * to match UpdateReminderWorker, so a normal refresh revives the tile even if the worker is late.
     */
    suspend fun snooze(context: Context, durationMs: Long = UPDATE_SNOOZE_MS) {
        UpdateStore(context).setSnoozeUntil(System.currentTimeMillis() + durationMs)
    }
}
