package com.bloo.bluelink.ui

import com.bloo.bluelink.data.hasPermission
import android.app.Application
import android.content.Context
import android.media.MediaPlayer
import com.bloo.bluelink.R
import com.bloo.bluelink.data.StartupLabels
import com.bloo.bluelink.data.StartupTrace
import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.saveCustomPalette
import com.bloo.bluelink.data.searchBubblePosition
import com.bloo.bluelink.data.setActiveCustomPaletteId
import com.bloo.bluelink.data.setColorPalette
import com.bloo.bluelink.data.setDynamicColor
import com.bloo.bluelink.data.setGlassClarity
import com.bloo.bluelink.data.setSeamlessInstallShizuku
import com.bloo.bluelink.data.setSearchBubblePosition
import com.bloo.bluelink.data.setThemeMode
import com.bloo.bluelink.data.setLanguage
import com.bloo.bluelink.data.setLayoutDirection
import com.bloo.bluelink.data.setUiScale
import com.bloo.bluelink.data.setKeyboardShortcuts
import com.bloo.bluelink.data.setClassicHeadings
import com.bloo.bluelink.data.setReduceMotion
import com.bloo.bluelink.data.setReduceTransparency
import com.bloo.bluelink.data.setMirrorBlueLink
import com.bloo.bluelink.data.setUltraGlass
import com.bloo.bluelink.data.setVibrancy
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import com.bloo.bluelink.update.shizukuInstall
import com.bloo.bluelink.wear.PhoneWatchSyncService
import kotlinx.coroutines.launch

// --- Appearance / UI preference setters ------
// Each writes one SettingsStore field; `appearance` mirrors the store, so the UI follows once the write re-emits.
// setDynamicColor is the exception (see its own comment above).

fun AppViewModel.setThemeMode(mode: ThemeMode) = viewModelScope.launch {
    settingsStore.setThemeMode(mode)
}
fun AppViewModel.setLanguage(preference: String) = viewModelScope.launch {
    settingsStore.setLanguage(preference)
}
fun AppViewModel.setLayoutDirection(direction: String) = viewModelScope.launch {
    settingsStore.setLayoutDirection(direction)
}
fun AppViewModel.setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsStore.setDynamicColor(enabled); pushPaletteToWatch() }
fun AppViewModel.setColorPalette(palette: ColorPalette) = viewModelScope.launch { settingsStore.setColorPalette(palette); pushPaletteToWatch() }
fun AppViewModel.saveCustomPalette(palette: CustomPaletteData) = viewModelScope.launch { settingsStore.saveCustomPalette(palette); pushPaletteToWatch() }
fun AppViewModel.setActiveCustomPaletteId(id: String?) = viewModelScope.launch { settingsStore.setActiveCustomPaletteId(id); pushPaletteToWatch() }

/** Swap which dual-column side the "hot spot" pebble lives on. */

// Deferred for the settings sliders: these values recompose nearly the whole app, so the commit waits past release
// to give the settle-bounce a clean run.
fun AppViewModel.setUiScaleSoon(value: Float) =
    persist { setUiScale(value) }
fun AppViewModel.setGlassClaritySoon(value: Float) =
    persist { setGlassClarity(value) }

fun AppViewModel.setUltraGlass(value: Boolean): Job {
    if (value) playUltraGlassDing(getApplication<Application>())
    return persist { setUltraGlass(value) }
}

/** The sound that marks Ultra glass switching on. Played from the user's own tap; a failed play is ignored. */
private fun playUltraGlassDing(context: Context) {
    runCatching {
        MediaPlayer.create(context, R.raw.ultra_glass_ding)?.apply {
            setOnCompletionListener { release() }
            start()
        }
    }
}

fun AppViewModel.setClassicHeadings(value: Boolean) =
    persist { setClassicHeadings(value) }

fun AppViewModel.setReduceMotion(value: Boolean) =
    persist { setReduceMotion(value) }

fun AppViewModel.setMirrorBlueLink(value: Boolean) =
    persist { setMirrorBlueLink(value) }

fun AppViewModel.setReduceTransparency(value: Boolean) =
    persist { setReduceTransparency(value) }

fun AppViewModel.setKeyboardShortcuts(value: Boolean) =
    persist { setKeyboardShortcuts(value) }

fun AppViewModel.setVibrancySoon(value: Float) =
    viewModelScope.launch { settingsStore.setVibrancy(value); pushPaletteToWatch() }

/** The watch wears the phone's palette (see WatchAccent), so a change to it is sent along at once. */
private fun AppViewModel.pushPaletteToWatch() = PhoneWatchSyncService.pushNow(getApplication())

// Same appearance-setter pattern as above: DataStore write only, UI follows the `appearance` mirror.

/** Where the search bubble was last dragged (fractions of its drag range), or null if never. See SettingsStore. */
suspend fun AppViewModel.searchBubblePosition(): Pair<Float, Float>? = settingsStore.searchBubblePosition()
fun AppViewModel.setSearchBubblePosition(xFrac: Float, yFrac: Float) =
    persist { setSearchBubblePosition(xFrac, yFrac) }

/**
 * Toggles the opt-in Shizuku silent-install path. Turning it on requests the Shizuku permission at once, which is also
 * what lists Bloo in the Shizuku manager; if Shizuku is not running, guides the user.
 */
fun AppViewModel.setSeamlessInstallShizuku(value: Boolean) {
    persist { setSeamlessInstallShizuku(value) }
    if (value) {
        val installer = shizukuInstall()
        if (installer.hasPermission()) return
        val queued = installer.requestPermissionOnEnable(SHIZUKU_INSTALL_REQUEST_CODE)
        if (!queued && !installer.isAvailable()) {
            reportInfo(strings().startShizukuFirst)
        }
    }
}

/** Re-probes Shizuku off the main thread, on init and warm resume, so starting Shizuku reveals the toggle without a restart. */
fun AppViewModel.refreshShizukuAvailable() {
    StartupTrace.markIfStarting(StartupLabels.SHIZUKU_PROBE_BEGIN)
    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
        val avail = shizukuInstall().isAvailable()
        _state.update { it.copy(shizukuAvailable = avail) }
    }
}


/** Imperial vs. metric display throughout the app. */


