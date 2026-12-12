package com.bloo.bluelink.ui

import com.bloo.bluelink.data.Screen

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/**
 * Carries out a keyboard [shortcut]: car actions against the pager's car, the rest broadcast on
 * [AppViewModel.shortcutEvents]. Nothing runs unless the garage is showing.
 */
internal fun AppViewModel.onShortcut(shortcut: Shortcut) {
    val state = _state.value
    if (state.screen != Screen.Garage) {
        if (shortcut is Shortcut.Help || shortcut is Shortcut.Back) viewModelScope.launch { shortcutEvents.emit(shortcut) }
        return
    }
    val cars = state.vehicles
    val index = _currentIndex.value
    val car = cars.getOrNull(index)
    when (shortcut) {
        Shortcut.Refresh -> car?.let { refreshStatus(it) }
        Shortcut.Lock -> car?.let { lock(it) }
        Shortcut.Unlock -> car?.let { unlock(it) }
        Shortcut.Climate -> car?.let {
            if (state.statuses[it.vin]?.airCtrlOn == true) stopClimate(it) else startSmartClimate(it)
        }
        Shortcut.NextCar -> if (cars.size > 1) selectIndex((index + 1) % cars.size)
        Shortcut.PreviousCar -> if (cars.size > 1) selectIndex((index - 1 + cars.size) % cars.size)
        is Shortcut.GoToCar -> if (shortcut.index in cars.indices) selectIndex(shortcut.index)
        Shortcut.Help, Shortcut.Search, Shortcut.Settings, Shortcut.Back -> viewModelScope.launch { shortcutEvents.emit(shortcut) }
    }
}
