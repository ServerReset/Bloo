package com.bloo.bluelink.data

/**
 * The accessibility suite, decided in [resolveAccessibility] from the user's switches, Android's settings and Battery Saver;
 * an overridden setting carries its [OverrideReason]. Pure: the caller passes [AccessibilityDevice] in.
 */

/** Why a setting is held at a value other than the one the user chose. */
enum class OverrideReason {
    /** Battery Saver is on: it turns reduce motion on, whatever the switch says. */
    BATTERY_SAVER,

    /** Android's own "Remove animations" is on: the app cannot turn animation back on. */
    SYSTEM_SETTING,
}

/** The switches the user set, as stored. A switch is only what they chose; [resolveAccessibility] decides what they get. */
data class AccessibilityChoices(
    val reduceMotion: Boolean = false,
    val keyboardShortcuts: Boolean = true,
)

/** What the device reports that the suite has to respect. Gathered once, by the caller. */
data class AccessibilityDevice(
    /** Android's "Remove animations" (animator duration scale 0). */
    val systemReduceMotion: Boolean = false,
    /** The system Battery Saver switch. */
    val batterySaver: Boolean = false,
    /** A screen reader (TalkBack or another) is on. Reported to the user; it changes no setting by itself. */
    val screenReaderOn: Boolean = false,
)

/** One switch as the app will use it: its [value], and the [override] holding it there, or null when the user's choice stands. */
data class ResolvedSwitch(val value: Boolean, val override: OverrideReason? = null) {
    /** True when a reason holds the switch, so the control is shown but cannot be changed. */
    val locked: Boolean get() = override != null
}

/** Every accessibility switch, resolved. The rest of the app reads [reduceMotion] and [keyboardShortcuts]. */
data class AccessibilityResolved(
    val reduceMotion: ResolvedSwitch,
    val keyboardShortcuts: ResolvedSwitch,
    val screenReaderOn: Boolean,
) {
    companion object {
        /** The resolution before the device has reported anything: every choice at its default, nothing overridden. */
        val Default: AccessibilityResolved = resolveAccessibility(AccessibilityChoices(), AccessibilityDevice())
    }
}

/**
 * Precedence: "Remove animations", then Battery Saver, lock reduce motion on (the user's choice is kept for later);
 * otherwise the user's switch. Keyboard shortcuts are never overridden.
 */
fun resolveAccessibility(choices: AccessibilityChoices, device: AccessibilityDevice): AccessibilityResolved {
    val reduceMotion = when {
        device.systemReduceMotion -> ResolvedSwitch(true, OverrideReason.SYSTEM_SETTING)
        device.batterySaver -> ResolvedSwitch(true, OverrideReason.BATTERY_SAVER)
        else -> ResolvedSwitch(choices.reduceMotion)
    }
    return AccessibilityResolved(
        reduceMotion = reduceMotion,
        keyboardShortcuts = ResolvedSwitch(choices.keyboardShortcuts),
        screenReaderOn = device.screenReaderOn,
    )
}
