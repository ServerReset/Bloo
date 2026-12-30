package com.bloo.bluelink.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.UiState

/**
 * True while a Settings card is drawn INSIDE a search result: the result pill already is the container, so the card
 * draws only its controls (no second shell, no collapse toggle) and the controls behave exactly as on the page.
 */
internal val LocalBareSettingsCards = staticCompositionLocalOf { false }

/**
 * One searchable Settings CARD: the words someone would type for the whole group ("backup", "sign out", "face unlock",
 * "dark mode") find the live card itself, so search reaches everything on the Settings page, not only the individual
 * controls that have their own entry.
 */
private class CardSpec(val title: String, val words: String, val advancedOnly: Boolean = false, val content: @Composable () -> Unit)

internal fun addCardEntries(
    entries: MutableList<SearchEntry>,
    state: UiState,
    appearance: SettingsStore.Appearance,
    notif: SettingsStore.NotificationPrefs,
    vm: AppViewModel,
    canBio: Boolean,
    settingsMode: String,
    strings: com.bloo.bluelink.ui.strings.BlooStrings,
) {
    val advanced = settingsMode == "advanced"
    val cards = buildList {
        add(CardSpec(strings.accountsTitle, "account accounts sign in sign out login log out password pin service pin hyundai kia genesis brand add another account email region") {
            AccountsCardContent(state, vm)
        })
        if (state.aiSupported) add(CardSpec(strings.aiCardTitle, "ai gemini nano assistant on-device summary smart answers") { AiCardContent(state, vm, advanced) })
        add(CardSpec(strings.appShortcutsTitle, "launcher icon long press home screen shortcuts quick actions", advancedOnly = true) { AppShortcutsCardContent(state, vm) })
        add(CardSpec(strings.backupSyncTitle, "backup sync restore export import drive google drive devices wifi only transfer move phone new phone") {
            BackupSyncCardContent(state, vm, LocalContext.current, advanced)
        })
        add(CardSpec(strings.carGroup, "car cars vehicle powertrain head unit surround camera seats climate steering wheel heated photo picture autolock automatic lock service garage plate licence") {
            CarsCardContent(state, vm) { vin -> vm.requestPhotoPick(vin) }
        })
        add(CardSpec(strings.visualsTitle, "visuals look appearance theme dark light colour color palette font text size scale units metric imperial glass blur hand left handed right handed mirror layout flip welcome cards accessibility motion language locale translate translation") {
            VisualsCardContent(appearance, advanced, vm)
        })
        add(CardSpec(strings.accessibilityGroupTitle, "accessibility a11y reduce motion animations movement battery talkback screen reader keyboard shortcuts hardware keyboard shortcut help text size scale haptics vibration transparency solid glass") {
            AccessibilityCardContent(appearance, advanced, vm)
        })
        add(CardSpec(strings.pebbleLocation, "location weather place city gps my location device temperature forecast") { LocationCardContent(appearance, vm) })
        add(CardSpec(strings.setupNotifTitle, "notifications alerts push charge complete door unlocked running service reminders sounds quiet") {
            NotificationsCardContent(notif, state, advanced, vm)
        })
        add(CardSpec(strings.securityTitle, "security privacy app lock biometric fingerprint face pin screen capture screenshots timing") {
            SecurityCardContent(vm, canBio, LocalContext.current, appearance, advanced)
        })
        add(CardSpec(strings.soundsVibrationTitle, "sound sounds vibration vibrate haptics haptic feedback buzz tick") { SoundsVibrationCardContent(appearance, vm) })
    }
    cards.forEach { c ->
        if (c.advancedOnly && !advanced) return@forEach
        entries.add(
            SearchEntry(c.title, "${c.title} Settings card ${c.words}".lowercase()) {
                CompositionLocalProvider(LocalBareSettingsCards provides true) { c.content() }
            },
        )
    }
}
