package com.bloo.bluelink.work

import android.content.Context
import androidx.core.content.edit
import com.bloo.bluelink.data.DeviceStatus
import com.bloo.bluelink.data.PowerPolicy
import com.bloo.bluelink.data.privatePrefs

/**
 * The periodic workers are scheduled once at a fixed interval, so the device's lean mode (see
 * [PowerPolicy.pollIntervalMultiplier]) is applied here: when lean, a run that
 * comes sooner than [baseIntervalMs] times the multiplier after the last real one does nothing. Returns
 * true to skip this run.
 */
internal fun skipWhenLean(context: Context, name: String, baseIntervalMs: Long): Boolean {
    val scale = DeviceStatus.policy(context).pollIntervalMultiplier
    val prefs = context.privatePrefs("bloo_lean_runs")
    val now = System.currentTimeMillis()
    val last = prefs.getLong(name, 0L)
    // A few minutes of slack: WorkManager runs periodic work flexibly, not on the dot.
    if (shouldSkipRun(scale, last, now, baseIntervalMs, SLACK_MS)) return true
    prefs.edit { putLong(name, now) }
    return false
}

/**
 * Whether this run is too soon after [lastMs] for the current lean [scale] (1 = not lean). Pure.
 * A gap that is negative or zero means the clock moved -- a manual change, a time-zone jump, a
 * restored backup with a future timestamp -- and says nothing about a recent run, so it runs
 * (the old subtraction skipped every alert until the wall clock caught up again).
 */
internal fun shouldSkipRun(scale: Int, lastMs: Long, nowMs: Long, baseIntervalMs: Long, slackMs: Long = SLACK_MS): Boolean {
    if (scale <= 1 || lastMs <= 0L) return false
    val since = nowMs - lastMs
    if (since <= 0L) return false
    return since < baseIntervalMs * scale - slackMs
}

private const val SLACK_MS = 5 * 60_000L
