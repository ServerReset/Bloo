package com.bloo.bluelink.autolock

import com.bloo.bluelink.data.SettingsStore

/**
 * Per-car AutoLock configuration, persisted in [SettingsStore]
 * (`autoLockConfig`/`setAutoLockConfig`). Defaults are the safe/inert ones: disabled, and
 * [dryRun] true so turning AutoLock on for the first time never sends a real lock command
 * until the user has watched it "would have locked" a few times and trusts it -- the same
 * safety-rail the i5-AutoLock reference app ships with.
 */
data class AutoLockConfig(
    val enabled: Boolean = false,
    /** The car's paired Bluetooth device (its head unit), by MAC address. Null until the
     *  user picks one in Settings -- AutoLock can't trigger without it. */
    val deviceAddress: String? = null,
    val deviceName: String? = null,
    val graceSeconds: Int = 30,
    /** Runs the full detect -> verify flow but never sends the real lock command -- logs
     *  "would have locked" instead. Defaults on; the user turns it off once they trust it. */
    val dryRun: Boolean = true,
    /**
     * Whether a confirmed walk (Activity Recognition) must follow the disconnect before it locks. On by default. Off locks on the
     * disconnect alone, after the countdown and the "still beside the car" check, for phones whose walk detection is unreliable
     * (GitHub issue #15).
     */
    val requireWalk: Boolean = true,
) {
    /** Whether this car has enough configured to ever actually trigger: the head unit whose disconnect starts an evaluation. */
    val isUsable: Boolean get() = deviceAddress != null
}
