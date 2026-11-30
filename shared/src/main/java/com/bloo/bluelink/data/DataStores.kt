package com.bloo.bluelink.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlin.properties.ReadOnlyProperty

/**
 * The app's one DataStore factory: a corrupt file resets to empty rather than crash-looping every read.
 *
 * Use it exactly like [preferencesDataStore][preferencesDataStore]:
 * `private val Context.fooStore by safePreferencesDataStore("bloo_foo")`.
 */
fun safePreferencesDataStore(name: String): ReadOnlyProperty<Context, DataStore<Preferences>> =
    preferencesDataStore(
        name = name,
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    )
