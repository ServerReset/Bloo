package com.bloo.bluelink.wear

import com.bloo.bluelink.data.CommandFailure
import com.bloo.bluelink.data.commandFailureOf

/**
 * Every user-visible watch string in one record per language, mirroring the phone's BlooStrings:
 * English is the source text, Spanish mirrors it field for field, and the watch follows the
 * Configuration locale (there is no language setting on the wrist; the phone's sync does not carry one).
 */
data class WearStrings(
    // Face groups (chooser headings)
    val groupDoors: String,
    val groupClimate: String,
    val groupCharging: String,
    val groupLightsHorn: String,
    val groupCar: String,
    // Face controls: choice names, hints, quarter words
    val lockUnlockChoice: String,
    val lockHint: String,
    val lockWord: String,
    val unlockWord: String,
    val lockOnlyHint: String,
    val unlockOnlyHint: String,
    val climateToggleChoice: String,
    val climateWord: String,
    val climateOffWord: String,
    val climateOnWord: String,
    val climateRunningWord: String,
    val climateOnHint: String,
    val climateStopHint: String,
    val smartClimateHint: String,
    val smartClimateWord: String,
    val climatePresetChoice: String,
    val climatePresetHint: String,
    val chargeToggleChoice: String,
    val chargeWord: String,
    val stopChargeWord: String,
    val chargeOnHint: String,
    val chargeOffHint: String,
    val flashHint: String,
    val flashWord: String,
    val hornChoice: String,
    val hornHint: String,
    val hornWord: String,
    val refreshChoice: String,
    val refreshHint: String,
    val refreshWord: String,
    val presetChoiceTpl: String,
    // Empty states
    val noCarsYet: String,
    val waitingForPhone: String,
    val addCarOnPhone: String,
    val openBlooOnPhone: String,
    // Moment line
    val sendingWord: String,
    val doneWord: String,
    val didntGoThrough: String,
    val updatedAgoTpl: String,
    val controlPickerHint: String,
    val nothingWord: String,
    val leaveEmpty: String,
    val quietQuarter: String,
    // Notifications
    val notifChargingWord: String,
    val chargedTitleTpl: String,
    val batteryAtTpl: String,
    val batteryLowTitleTpl: String,
    val percentLeftTpl: String,
    val chargingTitleTpl: String,
    val stopWord: String,
    val climateOnTitleTpl: String,
    val autolockLockedTitleTpl: String,
    val autolockLockedText: String,
    val autolockLockingTitleTpl: String,
    val autolockLockingText: String,
    val autolockCouldntTitleTpl: String,
    val autolockCouldntText: String,
    val commandWord: String,
    val commandDoneTpl: String,
    val fromYourWatch: String,
    val commandSentTpl: String,
    val phoneSendingText: String,
    val couldntDoTpl: String,
    val couldntDoThat: String,
    val didntGoThroughTryAgain: String,
    val autolockCountdownTitleTpl: String,
    val autolockCountdownText: String,
    val cancelWord: String,
    val channelChargingDesc: String,
    val channelLiveName: String,
    val channelLiveDesc: String,
    val channelAlertsName: String,
    val channelAlertsDesc: String,
    val runWord: String,
    val lockedWord: String,
    val unlockedWord: String,
    val chargingStoppedWord: String,
    // Climate pebble + face editor
    val stopClimateWord: String,
    val seatsWord: String,
    val wheelWord: String,
    val defrostWord: String,
    val setWord: String,
    val presetsFromPhoneNote: String,
    val emptyQuarterLabel: String,
    val tapQuarterHint: String,
    // Facts (labels are canonical lookup keys in WearCarFacts; these are their display words)
    val factBattery: String,
    val factRange: String,
    val factDoors: String,
    val factChargeLimit: String,
    val factEngine: String,
    val factMoving: String,
    val factOdometer: String,
    val factPlate: String,
    val factService: String,
    val onWord: String,
    val offWord: String,
    val yesWord: String,
    val noWord: String,
    val runningWord: String,
    val drivingWord: String,
    val parkedWord: String,
    val dueInTpl: String,
    val overdueByTpl: String,
    val nowHeader: String,
    val dataHeader: String,
    val rangeCaptionTpl: String,
    val serviceCaption: String,
    val odometerCaption: String,
    val mileageEmptyText: String,
    val updatedWord: String,
    val refreshingWord: String,
    val commandFailedWord: String,
    val noAnswerWord: String,
    val watchUpdateTitle: String,
    val updateNowWord: String,
    val downloadingWord: String,
    val watchSettingsTitle: String,
    val chargedWord: String,
    val lowBatteryWord: String,
    val autolockWord: String,
    val chooseAlertsCaption: String,
    val effectsWord: String,
    val reduceEffectsWord: String,
    val lessMotionDesc: String,
    val offInBatterySaverDesc: String,
    val autolockBetaTitle: String,
    val lockWhenWalkAway: String,
    val autolockOnCaption: String,
    val autolockOffCaption: String,
    val autolockNeedsSignIn: String,
    val chargePercentTpl: String,
    val percentLimitTpl: String,
    val addCarOnPhoneShort: String,
    val updatedSuffixTpl: String,
    val openWord: String,
    val carLockedTpl: String,
    val carUnlockedTpl: String,
    val gripPreviewLockDesc: String,
    val rangePreviewDesc: String,
    /** The charge complication: its preview description and its spoken form. Defaulted, so a language that has not translated them compiles. */
    val chargePreviewDesc: String = "Charge",
    val chargeSpokenTpl: String = "%1\$s charge %2\$s",
    val gripPreviewClimateDesc: String,
    val climateSpokenTpl: String,
    val rangeSpokenTpl: String,
    val chargeLeftTpl: String,
    val matchesWeather: String,
    val unlockConfirmTitleTpl: String,
    val unlockConfirmDetail: String,
    val whichClimateTitle: String,
    val signInFromPhoneTitle: String,
    val checkCodeMatches: String,
    val posTopLeft: String,
    val posTopRight: String,
    val posBottomLeft: String,
    val posBottomRight: String,
    val downloadFailedWord: String,
    val allowInstallsWord: String,
    val updateFailedWord: String,
    val yourCarWord: String,
    val cmdAlreadySending: String,
    val cmdNoAnswer: String,
    val cmdCarNotFound: String,
    val cmdUnknownAction: String,
    val cmdCouldntRefresh: String,
    val languageWord: String,
    val systemWord: String
)

/** The record for a language tag ("es" and friends get Spanish; everything else English). */
/** Every shipped wear language record, by language tag prefix. Adding a language: its file + one entry here. */
private val wearLanguageRecords: List<Pair<String, WearStrings>> = listOf(
    "es" to WearStringsEs,
    "fr" to WearStringsFr,
    "pt" to WearStringsPt,
    "hi" to WearStringsHi,
    "ar" to WearStringsAr,
    "zh" to WearStringsZh,
    "en" to WearStringsEn,
)

/** Every language the watch speaks, as (tag, endonym) for the wrist picker. Tags mirror the registry above. */
val wearLanguageOptions: List<Pair<String, String>> = listOf(
    "en" to "English",
    "es" to "Español",
    "fr" to "Français",
    "pt" to "Português",
    "hi" to "हिन्दी",
    "ar" to "العربية",
    "zh" to "中文",
)

fun wearStringsFor(language: String?): WearStrings =
    wearLanguageRecords.firstOrNull { (tag, _) -> language?.startsWith(tag) == true }?.second ?: WearStringsEn

/** The active language's wear strings, provided at the app root. */
val LocalWearStrings = androidx.compose.runtime.staticCompositionLocalOf { WearStringsEn }

/** [com.bloo.bluelink.data.VehicleSnapshot.bigValue] with the lock words in this language. */
fun com.bloo.bluelink.data.VehicleSnapshot.localizedBigValue(strings: WearStrings): String =
    percent?.let { "$it%" }
        ?: when (locked) {
            true -> strings.lockedWord
            false -> strings.unlockedWord
            null -> null
        }
        ?: "-"

/** [com.bloo.bluelink.data.VehicleSnapshot.carStateLine] in this language (shared text stays canonical). */
fun com.bloo.bluelink.data.VehicleSnapshot.localizedCarStateLine(strings: WearStrings): String = listOfNotNull(
    if (charging == true) strings.notifChargingWord
    else engineOn?.let { if (it) strings.runningWord else strings.parkedWord },
    when (locked) {
        true -> strings.lockedWord
        false -> strings.unlockedWord
        null -> null
    },
    if (climateOn == true) strings.climateOnWord else null,
).joinToString(" · ")

/** The shared command runner's canonical failure sentences (shared module, so they stay English
 * data), mapped to the active language for display. Unknown messages pass through unchanged. */
fun wearCommandFailureText(message: String?, strings: WearStrings): String? = when (commandFailureOf(message)) {
    CommandFailure.ALREADY_SENDING -> strings.cmdAlreadySending
    CommandFailure.NO_ANSWER -> strings.cmdNoAnswer
    CommandFailure.CAR_NOT_FOUND -> strings.cmdCarNotFound
    CommandFailure.UNKNOWN_ACTION -> strings.cmdUnknownAction
    CommandFailure.COULDNT_REFRESH -> strings.cmdCouldntRefresh
    null -> message
}
