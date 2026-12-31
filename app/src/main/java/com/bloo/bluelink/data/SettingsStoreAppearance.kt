package com.bloo.bluelink.data

// --- Appearance and display preference setters --

suspend fun SettingsStore.setHapticsEnabled(value: Boolean) {
    putFlag(SettingsStore.Keys.HAPTICS, value)
}

suspend fun SettingsStore.setSeamlessInstallShizuku(value: Boolean) {
    putFlag(SettingsStore.Keys.SEAMLESS_INSTALL_SHIZUKU, value)
}

suspend fun SettingsStore.setClassicHeadings(value: Boolean) {
    putFlag(SettingsStore.Keys.CLASSIC_HEADINGS, value)
}

suspend fun SettingsStore.setReduceMotion(value: Boolean) {
    putFlag(SettingsStore.Keys.REDUCE_MOTION, value)
}

suspend fun SettingsStore.setMirrorBlueLink(value: Boolean) {
    putFlag(SettingsStore.Keys.MIRROR_BLUELINK, value)
}

suspend fun SettingsStore.setReduceTransparency(value: Boolean) {
    putFlag(SettingsStore.Keys.REDUCE_TRANSPARENCY, value)
}

suspend fun SettingsStore.setKeyboardShortcuts(value: Boolean) {
    putFlag(SettingsStore.Keys.KEYBOARD_SHORTCUTS, value)
}

/** Stores the language preference (any [com.bloo.bluelink.ui.strings.Language] prefValue); anything else is ignored. */
suspend fun SettingsStore.setLanguage(value: String) {
    if (value !in com.bloo.bluelink.ui.strings.Language.entries.map { it.prefValue }) return
    editTracked { it[SettingsStore.Keys.LANGUAGE] = value }
}

/** Stores the layout-direction override ("auto"/"ltr"/"rtl"); anything else falls back to "auto". */
suspend fun SettingsStore.setLayoutDirection(value: String) {
    editTracked { it[SettingsStore.Keys.LAYOUT_DIRECTION] = value.takeIf { it in setOf("auto", "ltr", "rtl") } ?: "auto" }
}

/**
 * The effective layout direction: an explicit [layoutDirection] override wins, then the hand
 * mode's mirroring, then the system (Android per-app language) direction. "auto" at both levels
 * is the default and follows the system setting. Pure so the truth table is unit-testable.
 */
fun effectiveRtl(systemRtl: Boolean, handMode: String, layoutDirection: String): Boolean = when (layoutDirection) {
    "rtl" -> true
    "ltr" -> false
    else -> when (handMode) {
        "left" -> true
        "right" -> false
        else -> systemRtl
    }
}

suspend fun SettingsStore.setShowSmartClimate(show: Boolean) {
    putFlag(SettingsStore.Keys.SHOW_SMART_CLIMATE, show)
}

suspend fun SettingsStore.setBiometricLock(enabled: Boolean) {
    putFlag(SettingsStore.Keys.BIOMETRIC, enabled)
}

/** Stores the enum's name() as a string; read back with LockTiming.valueOf(),
 *  falling back to LockTiming.IMMEDIATE if the stored name no longer matches
 *  an enum constant (e.g. after a rename). */
suspend fun SettingsStore.setLockTiming(value: LockTiming) {
    editTracked { it[SettingsStore.Keys.LOCK_TIMING] = value.name }
}

suspend fun SettingsStore.setColumnsFlipped(flipped: Boolean) {
    putFlag(SettingsStore.Keys.FLIPPED, flipped)
}
