package com.bloo.bluelink.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first

/**
 * The process's settings, read from disk once and kept in memory.
 *
 * The app reads settings in bursts: a garage load reads about twenty, a watch push reads
 * `5 + 6N`, one Drive sync pass reads fifteen. Each of those used to be its own collection of
 * `settingsDataStore.data.first()`. A Preferences object is immutable and every writer in this
 * process replaces it wholesale, so one cached reference is exactly as fresh as the store --
 * provided every writer updates it, which is what [editRaw] is for.
 *
 * Single-writer assumption: this DataStore is today only written by the app process (widgets and
 * the config activity share it; CrashActivity uses the separate update store). If a second process
 * ever writes it, [read] must go back to the DataStore flow.
 */
internal object SettingsSnapshot {
    @Volatile
    private var cached: Preferences? = null

    /** The current settings: the cache once anything in this process has read or written them. */
    suspend fun read(context: Context): Preferences =
        cached ?: context.settingsDataStore.data.first().also { cached = it }

    /** Publishes what a write just persisted; only [editRaw] should call this. */
    fun put(prefs: Preferences) { cached = prefs }
}

/**
 * The one write funnel for the settings DataStore: persists [block] and publishes the result to
 * [SettingsSnapshot], so a read straight after a write sees it. Raw writes that bypass this would
 * leave the cache stale -- use it instead of `settingsDataStore.edit` everywhere.
 */
internal suspend fun SettingsStore.editRaw(block: suspend (MutablePreferences) -> Unit): Preferences =
    context.settingsDataStore.edit(block).also { SettingsSnapshot.put(it) }
