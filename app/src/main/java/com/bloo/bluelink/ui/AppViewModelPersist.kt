package com.bloo.bluelink.ui

import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.SettingsStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Saves preferences off the caller's thread on the view model's scope; every one-line settings write goes through here. */
internal fun AppViewModel.persist(write: suspend SettingsStore.() -> Unit): Job =
    viewModelScope.launch { settingsStore.write() }
