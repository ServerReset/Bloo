package com.bloo.bluelink.data

import kotlinx.serialization.Serializable

/**
 * The wire shape the phone PUSHES to a paired watch over the Wearable Data Layer, and the watch
 * MIRRORS. The watch is an AUXILIARY surface: it never talks to the network and never touches
 * Drive.
 */
@Serializable
data class WatchSyncPayload(
    val vehicles: List<VehicleSnapshot> = emptyList(),
    val selectedVin: String? = null,
    val sentAtMs: Long = 0L,
    /**
     * The newest watch build the phone knows about, and the direct APK URL for it. Null when the
     * phone has not seen a newer watch build than the one the watch runs.
     */
    val watchUpdateRunNumber: Int? = null,
    /** Advanced logging is on at the phone, so the watch keeps its own log and sends it back (see [WatchSyncProtocol.PATH_WATCH_LOG]). */
    val advancedLogging: Boolean = false,
    /** The phone's feel answers for each car, so the watch's smart climate plans from the same history. */
    val climateFeedback: Map<String, List<ClimateFeedback>> = emptyMap(),
    /** What smart climate has learned for each car, as the short string [encodeClimateModel] writes: the same numbers on every device. */
    val climateModels: Map<String, String> = emptyMap(),
    /** What each car can heat and cool, as [ComfortCaps.encode] writes it. */
    val comfortCaps: Map<String, String> = emptyMap(),
    /** What smart comfort has learned for each car, as [ComfortModel.encode] writes it. */
    val comfortModels: Map<String, String> = emptyMap(),
    val watchUpdateApkUrl: String? = null,
    val watchUpdateNotes: String? = null,
    /**
     * The phone's choices for the notifications the watch raises itself, so the two always agree
     * (the watch edits them too, via [WatchSyncProtocol.PATH_NOTIF_PREFS]).
     */
    val notify: WatchNotifyPrefs = WatchNotifyPrefs(),
    /**
     * How the watch looks and behaves (face controls, reduced effects, auto lock), as the phone keeps it (it is stored with
     * the phone's settings, so Drive carries it). Null until anything has been stored: the watch then offers its own.
     */
    val look: WatchLookPrefs? = null,
    /** The phone's saved climate presets for each car (by VIN), so the watch can start any of them. */
    val climatePresets: Map<String, List<ClimatePreset>> = emptyMap(),
    /** Whether the phone shows temperatures in Fahrenheit, so a preset reads the same on the watch. */
    val fahrenheit: Boolean = true,
    /** Whether the phone shows distances in kilometres, so the watch's range reads in the same unit (false from an older phone). */
    val metricDistance: Boolean = false,
    /** The colours of the phone's palette, so the watch wears the same ones (null from an older phone: the watch keeps the brand's). */
    val accent: WatchAccent? = null,
    /** The phone's Glass setting, so the watch's glass reads as glassy as the phone's (null from an older phone: the watch keeps its own). */
    val glass: WatchGlass? = null,
    /** The phone's typeface and classical headings, so the watch sets its text in the phone's font (null from an older phone). */
    val type: WatchType? = null,
    /** The person's own past climate starts for each car (by VIN), so the watch's smart climate weighs them as the phone's does. */
    val climateChoices: Map<String, List<ClimateChoice>> = emptyMap(),
)

/**
 * The phone's typeface: the font it chose and whether its headings are the classical serif. The watch builds its text from the same
 * [com.bloo.uicommon.blooTypography], so the two read as one app.
 */
@Serializable
data class WatchType(
    val font: FontChoice = FontChoice.SYSTEM,
    val classicHeadings: Boolean = false,
)

/**
 * The phone's Glass setting: how clear the glass is, from 0 (frosted, a thick soft pane) to 1 (clear), and whether Ultra glass is on (no
 * backing at all, the strongest refraction). The watch's glass follows these, so it reads as glassy as the phone's.
 */
@Serializable
data class WatchGlass(
    val clarity: Float = 0.8f,
    val ultra: Boolean = false,
)

/**
 * The accent colours of the phone's current palette (its dark scheme: the watch is dark), as packed ARGB ints. The watch draws
 * its buttons, headings and aurora from these, so a palette chosen on the phone (or Material You's, from its wallpaper) shows on
 * the wrist too.
 */
@Serializable
data class WatchAccent(
    val primary: Int,
    val onPrimary: Int,
    val secondary: Int,
    val tertiary: Int,
)

/**
 * The watch's own settings, one thing for both sides: the four face controls (stored keys of the face's control list, in
 * quarter order; empty means the defaults), the manual reduced-effects mode, and the watch's own auto lock.
 */
@Serializable
data class WatchLookPrefs(
    val slots: List<String> = emptyList(),
    val reduceEffects: Boolean = false,
    val autoLock: Boolean = false,
)

/**
 * Which watch notifications are on. Shared so the phone's settings and the watch's toggles are one
 * thing.
 */
@Serializable
data class WatchNotifyPrefs(
    val charging: Boolean = true,
    val chargeComplete: Boolean = true,
    val lowBattery: Boolean = true,
    /** AutoLock events ("Locked <car>"): on by default on every device, the watch included. One switch for the phone and the watch. */
    val autoLock: Boolean = true,
)

/**
 * The Data Layer paths the sync uses. Kept in :shared so BOTH the phone (writer) and the watch
 * (reader) compile against the same constants and cannot drift.
 */
object WatchSyncProtocol {
    /** Phone → watch: the snapshot + lock config. Written by the phone, read by the watch. */
    const val PATH_SNAPSHOT = "/bloo/snapshot"
    /** Phone → watch, a message: one car alert the phone has just raised, for the watch to raise as its own ([WatchAlert]). */
    const val PATH_ALERT = "/bloo/alert"
    /**
     * Phone → watch: the full WATCH APK bytes for a seamless in-watch update. The phone downloads
     * the watch APK (it has the network; the watch does not) and streams it here as an asset; the
     * watch writes it to a cache file and hands it to the system package installer, so the user
     * never leaves the watch or opens a browser.
     */
    const val PATH_WATCH_APK = "/bloo/watch_apk"
    /** Phone → watch: a command the watch wants run (see [WatchCommandRequest]). */
    const val PATH_COMMAND = "/bloo/command"
    /** Watch → phone: how the person felt about a smart climate plan on the watch (a [WatchClimateFeedback], JSON). */
    const val PATH_CLIMATE_FEEDBACK = "/bloo/climate_feedback"
    /** A comfort choice the person made on the watch (seats, wheel, defrost), for the phone to learn from. */
    const val PATH_COMFORT_CHOICE = "/bloo/comfort_choice"
    /** Watch → phone: a batch of the watch's own log lines, newline-separated, while advanced logging is on. */
    const val PATH_WATCH_LOG = "/bloo/watch_log"

    /**
     * Each command travels on a path of its own ([PATH_COMMAND], a slash and the request id). One shared path made a new command
     * REPLACE one the phone had not received yet (two cars locked in a row, two quick taps), so only the last survived.
     */
    fun commandPath(requestId: String) = "$PATH_COMMAND/$requestId"

    /** Whether [path] is a command request (the old shared path, or one made by [commandPath]); not the "_result" path. */
    fun isCommandPath(path: String) = path == PATH_COMMAND || path.startsWith("$PATH_COMMAND/")
    /**
     * Phone → watch: the result of a command the watch asked for, so the watch can clear its
     * pending state and surface failures.
     */
    const val PATH_COMMAND_RESULT = "/bloo/command_result"
    /**
     * Watch → phone message: a [WatchNotifyPrefs] (JSON) the user changed on the watch.
     */
    const val PATH_NOTIF_PREFS = "/bloo/notif_prefs"
    /** Watch → phone message: a [WatchLookPrefs] (JSON) the user changed on the watch. */
    const val PATH_LOOK_PREFS = "/bloo/look_prefs"
    /**
     * Capability the watch app advertises, so the phone can tell a Bloo watch from any other Wear
     * device.
     */
    const val CAPABILITY_WATCH_APP = "bloo_watch_app"
    /**
     * Phone → watch message: "I'd like to sign you in" -- the watch answers with [PATH_CRED_KEY].
     */
    const val PATH_CRED_OFFER = "/bloo/cred_offer"
    /** Watch → phone message: the public half of the watch's Keystore transfer key. */
    const val PATH_CRED_KEY = "/bloo/cred_key"
    /**
     * Phone → watch message: the sealed [WatchCredentialBundle] (see [WatchCredentialTransfer]).
     */
    const val PATH_CRED_PAYLOAD = "/bloo/cred_payload"
    const val PATH_CRED_ACK = "/bloo/cred_ack"
    /**
     * Phone → watch message: "forget that sign-in". Sent when the user dismisses or cancels the
     * dialog on the phone, so the code screen clears itself instead of waiting for someone to press
     * Cancel on the watch as well.
     */
    const val PATH_CRED_CANCEL = "/bloo/cred_cancel"
}

/** A command request the watch sends to the phone to run. */
@Serializable
data class WatchCommandRequest(
    val requestId: String,
    val command: CarCommand,
)

/** The phone's answer to a [WatchCommandRequest]. */
@Serializable
data class WatchCommandResult(
    val requestId: String,
    val vin: String,
    val action: String,
    val ok: Boolean,
    val message: String? = null,
)

/** A feel answer sent from the watch: [deltaF] degrees warmer (positive) or cooler (negative) than the plan at [ambientF]. */
@Serializable
data class WatchClimateFeedback(val vin: String, val ambientF: Int, val deltaF: Int)

/** A comfort choice made on the watch: the kind of day ([mode], a [SmartClimateMode] name) and the levels, as [comfortLevelsOf] reads them. */
@Serializable
data class WatchComfortChoice(val vin: String, val mode: String, val levels: List<Int>)

/**
 * A car alert the phone raised, sent to the watch as it is raised so the watch shows it as its own notification. The watch is set not
 * to show the phone's bridged copy, so there is one notification on the wrist, and its [action] (Lock, say) runs from the watch: a tap
 * on the alert runs it too. [id] is the phone's notification id, so a newer alert of the same kind replaces the older one.
 */
@Serializable
data class WatchAlert(
    val id: Int,
    val title: String,
    val text: String,
    val vin: String? = null,
    /** A [CarAction] the alert offers, or null for an alert to read only. */
    val action: String? = null,
    val actionLabel: String? = null,
    /** Stays until it is dealt with, rather than clearing itself after a while. */
    val lasting: Boolean = false,
)
