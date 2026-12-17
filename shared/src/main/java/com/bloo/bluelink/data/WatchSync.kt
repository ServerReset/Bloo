package com.bloo.bluelink.data

import kotlinx.serialization.Serializable

/** What the phone pushes to the watch over the Data Layer; the watch never touches the network or Drive. */
@Serializable
data class WatchSyncPayload(
    val vehicles: List<VehicleSnapshot> = emptyList(),
    val selectedVin: String? = null,
    val sentAtMs: Long = 0L,
    /** The newest watch build the phone knows of (with [watchUpdateApkUrl]); null when none is newer. */
    val watchUpdateRunNumber: Int? = null,
    /** Advanced logging is on at the phone, so the watch keeps its own log and sends it back (see [WatchSyncProtocol.PATH_WATCH_LOG]). */
    val advancedLogging: Boolean = false,
    /** The phone's feel answers for each car, so the watch's smart climate plans from the same history. */
    val climateFeedback: Map<String, List<ClimateFeedback>> = emptyMap(),
    /** What smart climate has learned for each car, as [encodeClimateModel] writes it. */
    val climateModels: Map<String, String> = emptyMap(),
    /** What each car can heat and cool, as [ComfortCaps.encode] writes it. */
    val comfortCaps: Map<String, String> = emptyMap(),
    /** What smart comfort has learned for each car, as [ComfortModel.encode] writes it. */
    val comfortModels: Map<String, String> = emptyMap(),
    val watchUpdateApkUrl: String? = null,
    val watchUpdateNotes: String? = null,
    /** Prefs for the watch's own notifications, shared with the phone (edited back via [WatchSyncProtocol.PATH_NOTIF_PREFS]). */
    val notify: WatchNotifyPrefs = WatchNotifyPrefs(),
    /** The watch's look and behaviour, stored with the phone's settings (so Drive carries it); null until stored. */
    val look: WatchLookPrefs? = null,
    /** The phone's saved climate presets for each car (by VIN), so the watch can start any of them. */
    val climatePresets: Map<String, List<ClimatePreset>> = emptyMap(),
    /** Whether the phone shows temperatures in Fahrenheit, so a preset reads the same on the watch. */
    val fahrenheit: Boolean = true,
    /** Whether the phone shows kilometres (false from an older phone). */
    val metricDistance: Boolean = false,
    /** The phone's palette colours (null from an older phone: the watch keeps the brand's). */
    val accent: WatchAccent? = null,
    /** The phone's Glass setting (null from an older phone). */
    val glass: WatchGlass? = null,
    /** The phone's typeface and classical headings (null from an older phone). */
    val type: WatchType? = null,
    /** The person's past climate starts per car, for the watch's smart climate. */
    val climateChoices: Map<String, List<ClimateChoice>> = emptyMap(),
)

/** The phone's font and classical-heading choice; the watch builds text from the same [com.bloo.uicommon.blooTypography]. */
@Serializable
data class WatchType(
    val font: FontChoice = FontChoice.SYSTEM,
    val classicHeadings: Boolean = false,
)

/** The phone's Glass setting: clarity 0 (frosted) to 1 (clear), and Ultra (no backing). */
@Serializable
data class WatchGlass(
    val clarity: Float = 0.8f,
    val ultra: Boolean = false,
)

/** The phone palette's dark-scheme accents as packed ARGB, so the watch wears the same colours. */
@Serializable
data class WatchAccent(
    val primary: Int,
    val onPrimary: Int,
    val secondary: Int,
    val tertiary: Int,
)

/** The watch's settings, shared with the phone: face control keys in quarter order (empty = defaults), reduced effects, auto lock. */
@Serializable
data class WatchLookPrefs(
    val slots: List<String> = emptyList(),
    val reduceEffects: Boolean = false,
    val autoLock: Boolean = false,
)

/** Which watch notifications are on, shared by phone and watch. */
@Serializable
data class WatchNotifyPrefs(
    val charging: Boolean = true,
    val chargeComplete: Boolean = true,
    val lowBattery: Boolean = true,
    /** AutoLock events ("Locked <car>"); on by default. */
    val autoLock: Boolean = true,
)

/** Data Layer paths, in :shared so phone and watch cannot drift. */
object WatchSyncProtocol {
    /** Phone → watch: the snapshot + lock config. Written by the phone, read by the watch. */
    const val PATH_SNAPSHOT = "/bloo/snapshot"
    /** Phone → watch, a message: one car alert the phone has just raised, for the watch to raise as its own ([WatchAlert]). */
    const val PATH_ALERT = "/bloo/alert"
    /** Watch → phone message: "push the snapshot now". A fresh watch install has nothing to seed from, and the
     *  phone only writes when its own state changes, so without this it can wait on "Open Bloo on your phone" forever. */
    const val PATH_SYNC_REQUEST = "/bloo/sync_request"
    /** Phone → watch: the watch APK as an asset for an in-watch update (the watch has no network). */
    const val PATH_WATCH_APK = "/bloo/watch_apk"
    /** Phone → watch: a command the watch wants run (see [WatchCommandRequest]). */
    const val PATH_COMMAND = "/bloo/command"
    /** Watch → phone: how the person felt about a smart climate plan on the watch (a [WatchClimateFeedback], JSON). */
    const val PATH_CLIMATE_FEEDBACK = "/bloo/climate_feedback"
    /** A comfort choice the person made on the watch (seats, wheel, defrost), for the phone to learn from. */
    const val PATH_COMFORT_CHOICE = "/bloo/comfort_choice"
    /** Watch → phone: a batch of the watch's own log lines, newline-separated, while advanced logging is on. */
    const val PATH_WATCH_LOG = "/bloo/watch_log"

    /** One path per command: on a shared path a new command replaced one not yet received. */
    fun commandPath(requestId: String) = "$PATH_COMMAND/$requestId"

    /** Whether [path] is a command request (the old shared path, or one made by [commandPath]); not the "_result" path. */
    fun isCommandPath(path: String) = path == PATH_COMMAND || path.startsWith("$PATH_COMMAND/")
    /** Phone → watch: the result of a watch-requested command. */
    const val PATH_COMMAND_RESULT = "/bloo/command_result"
    /** Watch → phone message: a [WatchNotifyPrefs] (JSON) the user changed on the watch. */
    const val PATH_NOTIF_PREFS = "/bloo/notif_prefs"
    /** Watch → phone message: a [WatchLookPrefs] (JSON) the user changed on the watch. */
    const val PATH_LOOK_PREFS = "/bloo/look_prefs"
    /** Capability the watch app advertises, so the phone can tell a Bloo watch from other Wear devices. */
    const val CAPABILITY_WATCH_APP = "bloo_watch_app"
    /** Phone → watch message: "I'd like to sign you in"; the watch answers with [PATH_CRED_KEY]. */
    const val PATH_CRED_OFFER = "/bloo/cred_offer"
    /** Watch → phone message: the public half of the watch's Keystore transfer key. */
    const val PATH_CRED_KEY = "/bloo/cred_key"
    /** Phone → watch message: the sealed [WatchCredentialBundle] (see [WatchCredentialTransfer]). */
    const val PATH_CRED_PAYLOAD = "/bloo/cred_payload"
    const val PATH_CRED_ACK = "/bloo/cred_ack"
    /** Phone → watch message: "forget that sign-in", when the phone dialog is cancelled, so the watch clears its code screen. */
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
 * A phone car alert the watch raises as its own (the bridged copy is suppressed), so its [action] runs from the watch.
 * [id] is the phone's notification id, so a newer alert of the same kind replaces the older.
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
