package com.bloo.bluelink.ui.strings

import com.bloo.bluelink.data.CommandFailure
import com.bloo.bluelink.data.commandFailureOf

/**
 * Every user-visible string lives in ONE [BlooStrings] record per language: English is the
 * default, and the setting picks which record the UI reads through [LocalBlooStrings]. This
 * file holds the record types, the accessors and the language registry; each language's
 * values live in their own file (StringsEn.kt, StringsEs.kt, ...).
 *
 * Adding a language (the whole checklist, everything else derives from it):
 * 1. one [Language] case below, with its endonym,
 * 2. one translated copy of StringsEn.kt (StringsXx.kt) + one [languageRecords] entry,
 * 3. the wear twins: WearStringsXx.kt + one wearLanguageRecords entry (WearStrings.kt),
 * 4. one `<locale>` line in each res/xml/locales_config.xml (phone and wear),
 * 5. tests: ResolveLanguageTest / StringsTemplateTest / WearStringsTest /
 *    WearStringsTemplateTest gain the new record (they fail until they do).
 * Picker options and the stored-preference allowlist derive from [Language.entries].
 */

/** A language the app can speak. [SYSTEM] follows the device locale (Spanish devices get Spanish). [endonym] is the language's own name for the picker (null for [SYSTEM], whose label follows the active strings). Adding a language: one case here, its record file, and one registry entry. */
enum class Language(val prefValue: String, val endonym: String? = null) {
    SYSTEM("system"),
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
    FRENCH("fr", "Français"),
    PORTUGUESE("pt", "Português"),
    HINDI("hi", "हिन्दी"),
    ARABIC("ar", "العربية"),
    CHINESE("zh", "中文")
}

/** Resolves a stored preference to the language to speak, given the device's language tag. */
fun resolveLanguage(preference: String, systemLanguage: String): Language {
    Language.entries.firstOrNull { it != Language.SYSTEM && it.prefValue == preference }?.let { return it }
    return Language.entries.firstOrNull { it != Language.SYSTEM && systemLanguage.startsWith(it.prefValue) } ?: Language.ENGLISH
}

/**
 * All user-visible strings for one language, grouped by surface into sibling records.
 * Grouping is load-bearing: a flat record crosses the JVM 255-argument limit in the data-class
 * `copy$default` synthetic once it passes ~244 fields (ClassFormatError at load). Call sites keep
 * reading flat `strings.<field>` through the derived accessors in its body; adding a string means one
 * field in its group record plus one accessor line. English is the source text; Spanish mirrors it.
 */

// Welcome/onboarding opening screens, sign-in, and the language selector.
data class CoreStrings(
    val welcomeTitle: String,
    val welcomeSubtitle: String,
    val tipLiveStatusTitle: String,
    val tipLiveStatusDesc: String,
    val tipClimateTitle: String,
    val tipClimateDesc: String,
    val tipLockTitle: String,
    val tipLockDesc: String,
    val tipFindTitle: String,
    val tipFindDesc: String,
    val tipWidgetsTitle: String,
    val tipWidgetsDesc: String,
    val tipCarsTitle: String,
    val tipCarsDesc: String,
    val nextDismiss: String,
    val nextDone: String,
    val nextEnter: String,
    val nextGetStarted: String,
    val nextNext: String,
    val languageTitle: String,
    val languageSystem: String,
    val noSavedSignIn: String,
    val bluelinkEmail: String,
    val genesisEmail: String,
    val kiaConnectEmail: String,
    val regionUS: String,
    val regionCA: String,
    val regionEU: String,
    val unlockFingerprint: String,
    val passwordLabel: String,
    val servicePin: String,
    val servicePinOptional: String,
    val servicePinCaption: String,
    val signInToTpl: String,
    val forgotPassword: String,
    val savedSignIn: String,
    val copyLogs: String,
    val blooReport: String,
    val logsCopied: String,
    val logsCopiedShort: String,
    val checking: String,
    val updateAvailable: String,
    val checkForUpdates: String,
    val privacyTitle: String,
    val privacyCaptionTpl: String,
    val yourManufacturer: String,
    val readPrivacyPolicy: String,
    val openInBrowser: String,
    val privacyPolicyTitle: String,
    val reauthChannelName: String,
    val reauthChannelDesc: String,
    val reauthTitle: String,
    val reauthText: String,
    val backWord: String,
    val layoutDirectionTitle: String,
    val layoutLtr: String,
    val layoutRtl: String,
    val layoutDirectionHint: String,
    val tapToSelectCarTpl: String,
    val whatsNewTitle: String,
    val showLess: String,
    val showMoreTpl: String,
    val hideThingTpl: String,
    val showThingTpl: String,
    val clipboardDebugLabel: String,
    val clipboardCrashLabel: String,
    val powertrainGasWord: String,
    val powertrainHybridWord: String,
    val powertrainPhevWord: String,
    val powertrainEvWord: String,
    val updatedTpl: String
)

// Settings: Visuals card and its delegated rows, pickers, and the per-car card.
data class SettingsStrings(
    val visualsTitle: String,
    val unitsAutoNote: String,
    val sizeGroup: String,
    val welcomeCardsGroup: String,
    val showWelcomeCards: String,
    val handGroup: String,
    val handGroupDesc: String,
    val keyboardGroup: String,
    val keyboardGroupDesc: String,
    val showKeyboardShortcuts: String,
    val themeSystem: String,
    val themeLight: String,
    val themeDark: String,
    val unitMetric: String,
    val unitImperial: String,
    val fontGroup: String,
    val classicHeadings: String,
    val classicHeadingsDesc: String,
    val soundsVibrationTitle: String,
    val modeGroup: String,
    val dynamicColor: String,
    val dynamicColorDesc: String,
    val styleGroup: String,
    val builtInPalettes: String,
    val customPalettes: String,
    val newCustomPalette: String,
    val newItem: String,
    val unitsLabel: String,
    val phoneHandLabel: String,
    val autoOption: String,
    val handRight: String,
    val handLeft: String,
    val distanceMileageLabel: String,
    val milesOption: String,
    val kmOption: String,
    val glassLabel: String,
    val glassUltraCaption: String,
    val glassFrosted: String,
    val glassMedium: String,
    val glassSoftClear: String,
    val glassClear: String,
    val glassCrystal: String,
    val glassUltra: String,
    val customPaletteName: String,
    val newPaletteTitle: String,
    val editPaletteTpl: String,
    val primaryColour: String,
    val customSecondary: String,
    val secondaryColour: String,
    val customTertiary: String,
    val tertiaryColour: String,
    val vibrancyLabel: String,
    val vibrancyMuted: String,
    val vibrancyNormal: String,
    val vibrancyVivid: String,
    val scaleLabel: String,
    val textLayoutScale: String,
    val appearanceLabel: String,
    val powertrainGas: String,
    val powertrainHybrid: String,
    val powertrainPhev: String,
    val powertrainEv: String,
    val surroundLimitedTrims: String,
    val surroundAlways: String,
    val photoGroup: String,
    val floatingPhoto: String,
    val floatingPhotoDesc: String,
    val carGroup: String,
    val powertrainLabel: String,
    val headUnitLabel: String,
    val headUnitReadCaption: String,
    val headUnitPickCaption: String,
    val surroundViewCaption: String,
    val surroundNeedsCcNc: String,
    val surroundRefusedRetry: String,
    val climateGroupDesc: String,
    val heatedSteeringWheel: String,
    val startRunsLabel: String,
    val smartOption: String,
    val smartClimatePanel: String,
    val serviceGroup: String,
    val lastServiceMi: String,
    val intervalMi: String,
    val licencePlateLabel: String,
    val frontPassenger: String,
    val heatChip: String,
    val coolChip: String,
    val logsReportsTitle: String,
    val loggingOffStatus: String,
    val logLinesTpl: String,
    val loggingGroup: String,
    val loggingGroupDesc: String,
    val logLevelSimple: String,
    val logLevelAdvanced: String,
    val seatConfigProbe: String,
    val seatProbeCaption: String,
    val sendReportGroup: String,
    val reportIncludesPrivate: String,
    val reportStripsPrivate: String,
    val saveToDownloads: String,
    val savedToTpl: String,
    val couldntSaveReport: String,
    val copyActionReport: String,
    val reportCopied: String,
    val reportCopiedShort: String,
    val shareAction: String,
    val sendTheReport: String,
    val takePrivateOutAgain: String,
    val includePrivateDetails: String,
    val howToSendLogGroup: String,
    val logGuideStep1: String,
    val logGuideStep2: String,
    val logGuideStep3: String,
    val logGuideStep4: String,
    val openIssueWithLog: String,
    val wholeReportCopiedMsg: String,
    val openGithubIssue: String,
    val hideTools: String,
    val moreTools: String,
    val performanceGroup: String,
    val performanceGroupDesc: String,
    val runEffectsBenchmark: String,
    val benchmarkWaitingHint: String,
    val recordTrace10s: String,
    val resetTimings: String,
    val onDeviceAiLabel: String,
    val checkAgainButton: String,
    val recentActivityGroup: String,
    val recentActivityDesc: String,
    val noActivityYet: String,
    val clearLogButton: String,
    val includePrivateTitle: String,
    val includePrivateBody: String,
    val continueButton: String,
    val areYouSureTitle: String,
    val areYouSureBody: String,
    val includeThemButton: String,
    val creditsTitle: String,
    val creditCoilDesc: String,
    val creditCarModelDesc: String,
    val creditFilamentDesc: String,
    val creditHazeDesc: String,
    val creditAutoLockDesc: String,
    val creditComposeDesc: String,
    val creditKotlinDesc: String,
    val creditSerializationDesc: String,
    val creditOkHttpDesc: String,
    val creditOnnxDesc: String,
    val creditOsmDesc: String,
    val creditShizukuDesc: String,
    val openLinkDesc: String,
    val hexColourLabel: String,
    val hexColourInvalid: String,
    val huePickerDesc: String,
    val saturationPickerDesc: String,
    val onLatestBuild: String,
    val installAllowAgain: String,
    val installerOpenFailed: String,
    val simpleModeWord: String,
    val advancedModeWord: String,
    val noCarsYetHeader: String,
    val carCountTpl: String,
    val noDeviceLocation: String,
    val checkedWithGooglePlay: String,
    val updateAvailableTpl: String,
    val couldNotReachGitHub: String,
    val useBrowserLinkToUpdate: String,
    val updateFileMissing: String,
    val grantShizukuAccess: String,
    val installingUpdate: String,
    val shizukuDeniedFallback: String,
    val startShizukuFirst: String,
    val phoneRestartedSignIn: String,
    val refreshFailed: String,
    val couldNotLoadStatus: String,
    val chargeRefreshFailed: String,
    val accessibilityGroupTitle: String,
    val a11yScreenReaderOnText: String,
    val a11yTalkbackHintText: String,
    val a11yReduceMotionLabel: String,
    val a11yReduceMotionDesc: String,
    val a11yKeyboardLabel: String,
    val a11yKeyboardDesc: String,
    val heldBatterySaverText: String,
    val heldSystemAnimText: String,
    val editPaletteDesc: String,
    val carSettingsTitle: String,
    val carOrderDragHint: String
)

// Settings panels and search surfaces (split from SettingsStrings at the 255-argument limit).
data class PanelsStrings(
    val accountsTitle: String,
    val noAccountsStatus: String,
    val oneAccountStatus: String,
    val accountsCountTpl: String,
    val notSignedIn: String,
    val signInButton: String,
    val wrongPinCaption: String,
    val updatePinAction: String,
    val tapAgainConfirm: String,
    val armedOkWord: String,
    val widgetUnlockFirstNote: String,
    val widgetNotSentNote: String,
    val signOutAction: String,
    val addAnotherAccount: String,
    val deviceLocationStatus: String,
    val followsDeviceCaption: String,
    val weatherPlaceSubtitle: String,
    val cityOrPlaceLabel: String,
    val setPlaceAction: String,
    val myLocationAction: String,
    val pickCarPicture: String,
    val carPictureTitle: String,
    val noBundledPictures: String,
    val chooseModelPaint: String,
    val pictureInColourTpl: String,
    val choosePhotoAction: String,
    val changePhotoAction: String,
    val atPlaceTpl: String,
    val drivingWord: String,
    val runningWord: String,
    val parkedWord: String,
    val batteryWord: String,
    val chargeSpokenTpl: String,
    val rangeSpokenTpl: String,
    val fuelSpokenTpl: String,
    val noPlaceFoundTpl: String,
    val noRouteToTpl: String,
    val tripPlanFailed: String,
    val tripPlannerIntro: String,
    val destinationLabel: String,
    val searchingLabel: String,
    val navigateGoogleMaps: String,
    val chargingStopsOneTpl: String,
    val chargingStopsManyTpl: String,
    val routeUnreachableNote: String,
    val arriveWithTpl: String,
    val arriveSocTpl: String,
    val leaveSocTpl: String,
    val aboutMinutesTpl: String,
    val aiCardTitle: String,
    val appShortcutsTitle: String,
    val securityTitle: String,
    val appLockEntryTitle: String,
    val licencePlateForTpl: String,
    val vinForTpl: String,
    val lastRefreshedForTpl: String,
    val powertrainForTpl: String,
    val surroundForTpl: String,
    val lastServiceForTpl: String,
    val serviceIntervalForTpl: String,
    val autolockOnDescTpl: String,
    val autolockSetupHintTpl: String,
    val autolockGraceForTpl: String,
    val shortcutForTpl: String,
    val dryRunForTpl: String,
    val dryRunSearchTitle: String,
    val dryRunSearchDescTpl: String,
    val carOrderTitle: String,
    val weatherLocationTitle: String,
    val pinnedPebbleForTpl: String,
    val pebbleOrderForTpl: String,
    val collapsedPebblesForTpl: String,
    val carPhotoForTpl: String,
    val heroCardWord: String,
    val controlsWord: String,
    val moveCarUpTpl: String,
    val moveCarDownTpl: String,
    val noCustomPalettesYet: String,
    val builtinPaletteOption: String,
    val noneOption: String,
    val resetDefaultOrder: String,
    val openPebblesRow: String,
    val openCountTpl: String,
    val collapseAllButton: String,
    val expandAllButton: String,
    val customPhotoSet: String,
    val usingDefaultPhoto: String,
    val climatePresetDetail: String,
    val pluggedInWord: String,
    val minutesToFullTpl: String,
    val limitPercentTpl: String,
    val setToDetailTpl: String,
    val followPhoneOption: String,
    val imperialUnitsOption: String,
    val metricUnitsOption: String,
    val followUnitsOption: String,
    val fahrenheitOption: String,
    val celsiusOption: String,
    val kilometresOption: String,
    val nothingPinnedOption: String,
    val carOrderFirstTitle: String,
    val resetPebbleOrderForTpl: String,
    val collapsePebblesForTpl: String,
    val expandPebblesForTpl: String,
    val chooseNewPhotoForTpl: String,
    val clearPhotoForTpl: String,
    val useMyLocationWeather: String,
    val clearWeatherLocationAction: String,
    val installUpdatesSeamlessly: String,
    val reduceMotionLabel: String,
    val seatHeatLabelTpl: String,
    val seatCoolLabelTpl: String,
    val seatHeatForTpl: String,
    val seatCoolForTpl: String,
    val heatedWheelForTpl: String,
    val minutesUnlockedLabel: String,
    val minutesDoorLabel: String,
    val minutesRunningLabel: String,
    val serviceDueTitleTpl: String,
    val serviceDueTextTpl: String,
    val doorOpenTitleTpl: String,
    val doorOpenTextTpl: String,
    val unlockedTitleTpl: String,
    val unlockedTextTpl: String,
    val runningTitleTpl: String,
    val runningEvTextTpl: String,
    val runningIceTextTpl: String,
    val carStartedTitleTpl: String,
    val carStartedEvText: String,
    val carStartedIceText: String,
    val chargeCompleteTitleTpl: String,
    val chargeStoppedTitleTpl: String,
    val chargeCompleteText: String,
    val chargeStoppedShortTpl: String,
    val low12vTitleTpl: String,
    val low12vTextTpl: String,
    val tireTitleTpl: String,
    val tireText: String,
    val turnOffWord: String,
    val channelAlertsDesc: String,
    val channelEventsName: String,
    val channelEventsDesc: String,
    val channelAutolockProblemsName: String
)

data class PanelsExtraStrings(
    val channelAutolockProblemsDesc: String,
    val channelUpdatesName: String,
    val channelUpdatesDesc: String,
    val autolockDidntLockTpl: String,
    val autolockCouldntLockCar: String,
    val autolockLimitTextTpl: String,
    val autolockFailedTextTpl: String,
    val autolockNoBluetoothTitle: String,
    val autolockNoBluetoothText: String,
    val carDidntLockTitleTpl: String,
    val commandSentTitleTpl: String,
    val commandFailedTitleTpl: String,
    val commandSentText: String,
    val couldntReachCarText: String,
    val scheduledFailedTitleTpl: String,
    val scheduledFailedTextTpl: String,
    val yourCarWord: String,
    val updateAvailableTitle: String,
    val updateAvailableTextTpl: String,
    val buildFallbackTpl: String,
    val watcherChannelDesc: String,
    val countdownChannelName: String,
    val countdownChannelDesc: String,
    val lockNowWord: String,
    val watchingCarTpl: String,
    val confirmingLeftText: String,
    val lockingCarInTpl: String,
    val tapCancelComingBack: String,
    val waitingToLockTitleTpl: String,
    val besideItText: String,
    val lockingCarTitleTpl: String,
    val leftCarLocksNowText: String,
    val checkingCarTpl: String,
    val readingCarStatusText: String,
    val sendingLockCommandText: String,
    val carLockedTitleTpl: String,
    val autolockLockedYouText: String,
    val autolockSkippedTitleTpl: String,
    val autolockSkippedText: String,
    val autolockCancelledTitle: String,
    val carWasntTouchedTpl: String,
    val autolockErrorTitle: String,
    val autolockErrorTextTpl: String,
    val autolockSealedTitle: String,
    val autolockSealedText: String,
    val autolockActivityOffText: String,
    val autolockNoWalkText: String,
    val autolockStillBesideText: String,
    val autolockEventsChannelName: String,
    val autolockEventsChannelDesc: String,
    val autolockLockedTitleTpl: String,
    val autolockWouldLockTitleTpl: String,
    val autolockLockedText: String,
    val autolockDryRunText: String,
    val autolockOutcomeCantDetect: String,
    val autolockOutcomeSkippedNoWalk: String,
    val autolockOutcomeSkippedBeside: String,
    val autolockOutcomeSkippedAlreadyLocking: String,
    val autolockOutcomeSkipPolicyTpl: String,
    val autolockSkipReasonAlreadyLocked: String,
    val autolockSkipReasonEngineRunning: String,
    val autolockSkipReasonCarMoving: String,
    val autolockOutcomeLocked: String,
    val autolockOutcomeDryRun: String,
    val autolockOutcomeErrorNotFound: String,
    val autolockOutcomeErrorStatus: String,
    val autolockOutcomeErrorStatusDetailTpl: String,
    val autolockOutcomeErrorGenericTpl: String,
    val autolockOutcomeErrorLockFailedTpl: String,
    val openingAppForLabel: String,
    val yourBlooWidget: String,
    val widgetMakeItYours: String,
    val widgetPreviewWidth: String,
    val widgetPreviewSize: String,
    val widgetSizeNarrow: String,
    val widgetSizeMedium: String,
    val widgetSizeWide: String,
    val widgetSizeSmall: String,
    val widgetSizeTall: String,
    val widgetSizeLarge: String,
    val widgetSizeHuge: String,
    val widgetSignInToSeeCar: String,
    val widgetNoCarsYet: String,
    val widgetCarGroup: String,
    val widgetShapeGroup: String,
    val widgetCornersLabel: String,
    val stripShapePill: String,
    val stripShapeSquare: String,
    val widgetBackgroundGroup: String,
    val widgetCarPhotoToggle: String,
    val widgetAddPhotoTpl: String,
    val widgetPhotoDesc: String,
    val widgetControlsGroup: String,
    val widgetStripControlsHint: String,
    val widgetControlsHint: String,
    val widgetClimateWord: String,
    val widgetChargeWord: String,
    val widgetFlashWord: String,
    val widgetRefreshWord: String,
    val widgetModuleCharge: String,
    val widgetModuleRange: String,
    val widgetModuleLimit: String,
    val widgetModulesGroup: String,
    val widgetModulesHint: String,
    val widgetOrderGroup: String,
    val widgetOrderHint: String,
    val addWidgetButton: String,
    val doneWord: String,
    val imageLoadFailed: String,
    val usePhotoButton: String,
    val lockedMessage: String,
    val backToSignIn: String,
    val noRemoteActionsYet: String,
    val moreInLastDaysTpl: String,
    val watchNotConnected: String,
    val watchDidNotAnswer: String,
    val watchDidNotConfirm: String,
    val watchUnreachable: String,
    val dataStaleTip: String,
    val carSetupTip: String,
    val commandConfirmedTpl: String,
    val commandNotDoneTpl: String,
    val commandSentUnconfirmedTpl: String,
    val commandNotDoneDetail: String,
    val cmdAlreadySending: String,
    val cmdNoAnswer: String,
    val cmdCarNotFound: String,
    val cmdUnknownAction: String,
    val cmdCouldntRefresh: String,
    val closeDialogWord: String,
    val copyMessageWord: String,
    val copiedWord: String,
    val dismissWord: String,
    val mapCarTab: String,
    val mapMeTab: String,
    val mapRefreshTab: String,
    val mapShareTab: String,
    val mapHideCarDetails: String,
    val mapShowCarDetails: String,
    val openTheMapLabel: String,
    val showTheseCarsLabel: String,
    val onboardingNotifGateText: String,
    val onboardingLockGateText: String,
    val openBrandAppTpl: String,
    val shortcutDoorsWord: String,
    val shortcutLockUnlockTpl: String,
    val shortcutClimateWord: String,
    val shortcutClimateTpl: String,
    val shortcutOpenTpl: String,
    val climateOnWord: String,
    val notChargingWord: String,
    val widgetChargeLimitTpl: String,
    val surround3dUnavailable: String,
    val clipLeftOutTpl: String
)

// Command palette, ViewModel reports, hero/search/share surfaces (split from PanelsStrings at the limit).
data class FlowStrings(
    val cmdStartCharging: String,
    val cmdStopCharging: String,
    val cmdStartClimate: String,
    val cmdSetChargeLimit: String,
    val percentageArgLabel: String,
    val cmdSoundHorn: String,
    val cmdStartEngine: String,
    val cmdStopEngine: String,
    val cmdOpenTrunk: String,
    val cmdLockDesc: String,
    val cmdUnlockDesc: String,
    val cmdStartChargingDesc: String,
    val cmdStopChargingDesc: String,
    val cmdChargeLimitDesc: String,
    val cmdStartClimateDesc: String,
    val cmdStopClimateDesc: String,
    val cmdSmartClimateDesc: String,
    val cmdDefrostDesc: String,
    val cmdFlashLightsDesc: String,
    val cmdSoundHornDesc: String,
    val cmdStartEngineDesc: String,
    val cmdStopEngineDesc: String,
    val cmdOpenTrunkDesc: String,
    val climateOffWord: String,
    val climateOnTpl: String,
    val lightsFlashing: String,
    val chargingStopped: String,
    val chargeLimitsSetTpl: String,
    val carDidntLock: String,
    val carDidntUnlock: String,
    val locationUpdated: String,
    val showingLastKnownLocation: String,
    val couldntGetLocation: String,
    val smartClimateNeedsLocation: String,
    val sentWord: String,
    val successWord: String,
    val failedWord: String,
    val noAnswerMinutesTpl: String,
    val backupPrepareFailed: String,
    val blooSettingsBackupSubject: String,
    val exportSettingsChooser: String,
    val shareSheetFailed: String,
    val couldntReadFile: String,
    val settingsRestored: String,
    val couldntKeepAccess: String,
    val autoSyncEnabledMsg: String,
    val syncedWithDrive: String,
    val syncFailedTpl: String,
    val pulledLatestSettings: String,
    val couldntPullTpl: String,
    val aiOnScreenOnly: String,
    val aiBusyTpl: String,
    val couldntSummarizeTpl: String,
    val refreshBeforeSummarizeTpl: String,
    val couldntAnswerTryAgain: String,
    val emailPasswordPinRequired: String,
    val emailPasswordRequired: String,
    val enterReceivedCode: String,
    val pinUpdatedTpl: String,
    val dataMayBeStale: String,
    val detailsDontMatch: String,
    val couldntAskPhoneLock: String,
    val setScreenLockMsg: String,
    val unlockBlooTitle: String,
    val confirmItsYouSubtitle: String,
    val signInAgainConfirmed: String,
    val aiToggleDesc: String,
    val summarizeOnOpenTitle: String,
    val summarizeOnOpenDesc: String,
    val shortcutsIntroCaption: String,
    val watchWaitingText: String,
    val watchCodeMatchQ: String,
    val watchAccountsEncrypted: String,
    val sendingSecurely: String,
    val watchSignedInText: String,
    val theyMatchButton: String,
    val setScreenLockStatus: String,
    val lockedStatusTpl: String,
    val notLockedStatus: String,
    val usesPhoneLockCaption: String,
    val signInAfterRestart: String,
    val signInAfterRestartDesc: String,
    val askPhoneLockLabel: String,
    val lockTimingOff: String,
    val lockTimingScreenOff: String,
    val lockTimingImmediate: String,
    val appBuildLabel: String,
    val buildNumberLabel: String,
    val buildTypeLabel: String,
    val deviceModelLabel: String,
    val manufacturerLabel: String,
    val osVersionLabel: String,
    val apiLevelLabel: String,
    val javaRuntimeLabel: String,
    val kotlinRuntimeLabel: String,
    val shareOnlyWhenAsked: String,
    val fontSystemDefault: String,
    val paletteBloo: String,
    val paletteViolet: String,
    val paletteTeal: String,
    val paletteForest: String,
    val paletteAmber: String,
    val paletteRose: String,
    val shareTakePhotoOrSettings: String,
    val signInFirstShare: String,
    val importSettingsTitle: String,
    val importSettingsBody: String,
    val importButton: String,
    val usePhotoForTitle: String,
    val pickCarForPhoto: String,
    val noMatchesTpl: String,
    val noMatchesHint: String,
    val fromYourCarsTpl: String,
    val fromYourCars: String,
    val installGuideTitle: String,
    val installGuideIntro: String,
    val installGuideStep1: String,
    val installGuideStep2: String,
    val installGuideStep3: String,
    val loginHeroSubtitle: String,
    val garageNotSignedInBody: String,
    val garageNoConnectionTitle: String,
    val garageNoConnectionBody: String,
    val garageLoadFailedTitle: String,
    val pullToRetryTpl: String,
    val garageNoCarsTitle: String,
    val garageNoCarsBody: String,
    val chargeHistoryFetchFailed: String,
    val paidSessionsMonthTpl: String,
    val noPaidSessions: String,
    val sessionsCountOneTpl: String,
    val sessionsCountManyTpl: String,
    val chargingSessionFallback: String,
    val remoteLockUnavailableCaption: String,
    val scheduledAtTpl: String,
    val scheduledLateSuffix: String,
    val widgetOpenToSignIn: String,
    val widgetRestartedDetail: String,
    val widgetNoCarYet: String,
    val widgetOpenToAddOne: String,
    val widgetDetailLimitTpl: String,
    val widgetDetailOdoTpl: String,
    val widgetDetailServiceTpl: String,
    val widgetUpdatedTpl: String,
    val openBlooWord: String,
    val chargeLeftTpl: String,
    val chargingTitleTpl: String,
    val toLimitTpl: String,
    val liveChargeChannelDesc: String,
    val mayBeRunningHint: String
)

// AutoLock setup and settings (split from SettingsStrings at the 255-argument limit).
data class AutoLockStrings(
    val autolockTitle: String,
    val autolockGroupDescTpl: String,
    val autolockFinishSteps: String,
    val stepBluetoothPermission: String,
    val grantedWord: String,
    val notGrantedWord: String,
    val bluetoothCaption: String,
    val allowBluetooth: String,
    val stepNotifications: String,
    val allowedWord: String,
    val notAllowedWord: String,
    val notificationsCaption: String,
    val allowNotifications: String,
    val stepBackgroundActivity: String,
    val unrestrictedWord: String,
    val restrictedWord: String,
    val backgroundCaption: String,
    val stepCarBluetooth: String,
    val notSetWord: String,
    val pickHeadUnitCaption: String,
    val chooseDevice: String,
    val changeDevice: String,
    val stepWatcherNotification: String,
    val hiddenWord: String,
    val showingWord: String,
    val watcherCaption: String,
    val chooseCarBluetoothTitle: String,
    val noPairedDevices: String,
    val detectionIdle: String,
    val detectionArmed: String,
    val detectionConfirming: String,
    val detectionGrace: String,
    val detectionVerifying: String,
    val detectionLocking: String,
    val detectionSkipped: String,
    val detectionCancelled: String,
    val detectionError: String,
    val besideCarTitle: String,
    val comingSoonWord: String,
    val besideCarCaptionTpl: String,
    val besideCarOnCaptionTpl: String,
    val besideCarOffCaptionTpl: String,
    val turnOnButton: String,
    val locationDisclosureTitle: String,
    val locationDisclosureBody1Tpl: String,
    val locationDisclosureBody2: String,
    val autolockForTpl: String,
    val autolockNotSetupDescTpl: String,
    val autolockOffUntilSetup: String,
    val autolockGroupCaptionTpl: String,
    val enabledWord: String,
    val autolockEnabledOnTpl: String,
    val autolockEnabledOffTpl: String,
    val carBluetoothDevice: String,
    val backgroundNeededCaption: String,
    val silentWithoutCaption: String,
    val androidConfirmsCaption: String,
    val gracePeriodLabel: String,
    val locksRightAfter: String,
    val thenWaitsTpl: String,
    val gen5wSlowCaption: String,
    val waitForWalkTitle: String,
    val waitForWalkOnDesc: String,
    val waitForWalkOffDesc: String,
    val dryRunTitle: String,
    val dryRunOnDesc: String,
    val dryRunOffDesc: String,
    val simulateLeaving: String,
    val searchPlaceholder: String,
    val clearDesc: String,
    val searchWord: String,
    val pinDropHint: String,
    val pinReleaseHint: String,
    val askAnything: String,
    val suggestionsActionsHeading: String,
    val suggestionsLookUpHeading: String,
    val suggestionsSettingsHeading: String,
    val suggestionBatteryLevel: String,
    val suggestionRange: String,
    val suggestionOdometer: String,
    val suggestionWhereIsMyCar: String,
    val dragToReorderDesc: String,
    val unnamedDevice: String,
    val primaryTag: String,
    val activeNow: String,
    val neverSyncedDevice: String,
    val staleSyncCaption: String,
    val removeFromSyncedTpl: String,
    val thisDeviceLower: String,
    val surroundNoPhotosStored: String,
    val surroundFetchFailed: String,
    val surroundDialogIntro: String,
    val askCarForPhotos: String,
    val askedCarForPhotos: String,
    val surroundRequestFailed: String,
    val surroundRefusedNoteTpl: String,
    val refreshButton: String,
    val surroundNoPhotosOnPhone: String,
    val couldntSavePhoto: String,
    val photosWord: String,
    val surroundPhotoDesc: String
)

// Account surfaces: synced devices, Backup & sync, Notifications, and sign-in OTP.
data class AccountStrings(
    val syncedDevicesGroup: String,
    val signWatchInTpl: String,
    val watchNameFallback: String,
    val watchSignedInTpl: String,
    val thisPhone: String,
    val phonesCountOne: String,
    val phonesCountMany: String,
    val isPrimaryTpl: String,
    val watchSignedInDetail: String,
    val watchConnectedDetail: String,
    val signWatchInButton: String,
    val signWatchInCaption: String,
    val connectsToTpl: String,
    val removeDeviceTpl: String,
    val thisWatch: String,
    val removedEverywhere: String,
    val removeButton: String,
    val keepButton: String,
    val renameDeviceTitle: String,
    val renameDeviceBody: String,
    val deviceNameLabel: String,
    val thisDevice: String,
    val backupSyncTitle: String,
    val syncNotSetUp: String,
    val syncFailed: String,
    val syncedAgoTpl: String,
    val syncActive: String,
    val driveSyncTitle: String,
    val driveSyncCaption: String,
    val setUpAutoSync: String,
    val syncNow: String,
    val driveFileGroup: String,
    val syncOverLabel: String,
    val wifiOnlyOption: String,
    val anyNetworkOption: String,
    val changeDriveFile: String,
    val tapAgainDisable: String,
    val disableSync: String,
    val hideDiagnostics: String,
    val lastSyncedRow: String,
    val neverSynced: String,
    val fileIdRow: String,
    val testSyncAction: String,
    val pullFromPrimary: String,
    val manualBackupGroup: String,
    val manualBackupDesc: String,
    val exportAction: String,
    val restoreAction: String,
    val alertsAllOff: String,
    val alertsOnTpl: String,
    val chargingGroup: String,
    val liveChargingDesc: String,
    val liveNotShowing: String,
    val chargeCompleteDesc: String,
    val battery12VLow: String,
    val battery12VLowDesc: String,
    val tyrePressureWarning: String,
    val tyrePressureDesc: String,
    val watchLowBatteryTitle: String,
    val watchLowBatteryDesc: String,
    val carAlertsGroup: String,
    val unlockedOverTpl: String,
    val minutesBeforeAlerting: String,
    val doorOpenOverTpl: String,
    val carLeftRunning: String,
    val runningOverTpl: String,
    val carStartedTitle: String,
    val carStartedDesc: String,
    val alertsCadenceNote: String,
    val serviceDueDesc: String,
    val autolockAlertsTitle: String,
    val autolockAlertsDesc: String,
    val watcherHideCaption: String,
    val hideWatcherNotification: String,
    val needsAttentionGroup: String,
    val attentionBackgroundTitle: String,
    val allowBackgroundActivity: String,
    val attentionActivityTitle: String,
    val allowPhysicalActivity: String,
    val attentionAlarmsTitle: String,
    val allowAlarmsReminders: String,
    val attentionChipTitle: String,
    val openSystemSettings: String,
    val liveUpdateNotShowing: String,
    val troubleshootIntro: String,
    val troubleshootStep1: String,
    val troubleshootStep1Samsung: String,
    val troubleshootStep2: String,
    val troubleshootStep3: String,
    val troubleshootStep4: String,
    val troubleshootStep5: String,
    val openDeveloperOptions: String,
    val doorsAndLock: String,
    val pebbleWord: String,
    val healthRow: String,
    val sectionRow: String,
    val posFrontLeft: String,
    val posFrontRight: String,
    val posRearLeft: String,
    val posRearRight: String,
    val doorTpl: String,
    val windowTpl: String,
    val trunkWord: String,
    val hoodWord: String,
    val allClosed: String,
    val showOnMap: String,
    val verifyItsYou: String,
    val enterYourCode: String,
    val kiaOtpWhere: String,
    val emailOption: String,
    val textMessageOption: String,
    val otpTexted: String,
    val otpEmailed: String,
    val otpCanadaEmailed: String,
    val otpCanadaEmailedToTpl: String,
    val codeLabel: String,
    val verifyButton: String,
    val updateOnPlay: String,
    val updateInstalling: String,
    val updateDownloadedReady: String,
    val updateDownloading: String,
    val updateReadyDownload: String,
    val updateOnGitHub: String,
    val updateButton: String,
    val installNowButton: String,
    val installButton: String,
    val downloadButton: String,
    val openReleasePage: String,
    val couldntOpenRelease: String,
    val laterButton: String,
    val releaseNotes: String,
    val hideDetails: String,
    val detailsButton: String,
    val checkAction: String,
    val releasesButton: String,
    val installHelpNoShizuku: String,
    val installHelpStep1Tap: String,
    val installHelpStep1Open: String,
    val installHelpStep2: String,
    val installSeamlesslyToggle: String
)

data class AccountExtraStrings(
    val skipsInstallerCaption: String,
    val getShizuku: String,
    val playReadyTitle: String,
    val playUpToDateTitle: String,
    val playHandlesUpdates: String,
    val updateInPlayButton: String,
    val joinTesting: String,
    val playStoreLink: String,
    val googlePlayWord: String,
    val remindMe: String,
    val notNow: String,
    val statusInstallingShizuku: String,
    val statusDownloading: String,
    val statusDownloadedShizuku: String,
    val statusDownloadedTapInstall: String,
    val statusSeamless: String,
    val statusReadyToDownload: String,
    val chargersFetchFailed: String,
    val chargersNearbyNoteTpl: String,
    val chargersEmptyTpl: String,
    val freeCountTpl: String,
    val upToKwTpl: String,
    val chargePriceFailed: String,
    val startPaidChargeTitle: String,
    val chargedToTpl: String,
    val spendsMoneyCaption: String,
    val startingLabel: String,
    val chargeDidntStart: String,
    val chargingAtTpl: String,
    val waitingFirstReading: String,
    val stoppingLabel: String,
    val stopChargeButton: String,
    val chargeDidntStop: String,
    val surround3dDownloadingModels: String,
    val surround3dBuildFailed: String,
    val surround3dOutOfMemory: String,
    val surround3dAskPhotosFirst: String,
    val surround3dModelsNoteTpl: String,
    val downloadAndBuild: String,
    val building3dView: String,
    val showSimpleView: String,
    val showPaintedView: String,
    val build3dView: String,
    val surround3dReadingPhotos: String,
    val surround3dMissingViews: String,
    val surround3dWrongSize: String,
    val surround3dPaintingFloor: String,
    val surround3dStitching: String,
    val shortcutShowThese: String,
    val shortcutSearchSettings: String,
    val shortcutRefreshCar: String,
    val shortcutNextCar: String,
    val shortcutPreviousCar: String,
    val shortcutGoToCar: String,
    val shortcutOpenSettings: String,
    val shortcutLockCar: String,
    val shortcutUnlockCar: String,
    val shortcutClimate: String,
    val shortcutGoBack: String,
    val keyboardShortcutsTitle: String,
    val showRecentActions: String,
    val hideRecentActions: String,
    val sendingLabel: String,
    val unknownState: String,
    val unlockAction: String,
    val lockAction: String,
    val flashLightsDesc: String,
    val hornLightsDesc: String,
    val tryAgainButton: String,
    val fullScreenDesc: String,
    val exitFullScreenDesc: String,
    val yearRow: String,
    val trimRow: String,
    val modelRow: String,
    val aiAnswerTitle: String,
    val aiThinking: String,
    val didYouMean: String,
    val aiCommandFallbackName: String,
    val aiWorking: String,
    val runItButton: String,
    val commandFailed: String,
    val locationDeniedMsg: String,
    val setSettingTextTpl: String,
    val turnSettingTpl: String,
    val setSettingToTpl: String,
    val alreadySetSuffix: String,
    val runButton: String,
    val applyButton: String,
    val openingAppTpl: String,
    val actionCardTitle: String,
    val whichCarExample: String,
    val whichCarTpl: String
)

// Onboarding setup, tips, restore, look, alerts, watch invite and demo pages.
data class OnboardingSetupStrings(
    val setupNotifTitle: String,
    val setupNotifBody: String,
    val setupNotifOpenSettings: String,
    val setupNotifTurnOn: String,
    val setupBioTitle: String,
    val setupBioBody: String,
    val setupBioTurnOn: String,
    val setupScreenLockTitle: String,
    val setupScreenLockBody: String,
    val setupSyncTitle: String,
    val setupSyncBodyOn: String,
    val setupSyncBodyOff: String,
    val setupSyncButton: String,
    val bioPromptTitle: String,
    val bioPromptSubtitle: String,
    val bioPromptOffTitle: String,
    val bioPromptOffSubtitle: String,
    val bioVerifyFailedStillOn: String,
    val bioVerifyFailedNotOn: String,
    val tipSwipeTitle: String,
    val tipSwipeDesc: String,
    val tipTapTitle: String,
    val tipTapDesc: String,
    val tipRefreshTitle: String,
    val tipRefreshDesc: String,
    val tipKeyboardTitle: String,
    val tipKeyboardDesc: String,
    val tipTuneTitle: String,
    val tipTuneDesc: String,
    val restoreTitle: String,
    val restoreBody: String,
    val restoreButton: String,
    val restoreNewHere: String,
    val lookBothInSettings: String,
    val alertsLiveTitle: String,
    val alertsLiveDesc: String,
    val alertsChargeComplete: String,
    val alertsLeftUnlocked: String,
    val alertsDoorOpen: String,
    val alertsServiceDue: String,
    val watchCaption: String,
    val watchButton: String,
    val watchNoWatch: String,
    val chipOn: String,
    val chipRequired: String,
    val demoChargeTitle: String,
    val featureAutolockDesc: String,
    val featureLiveDesc: String,
    val justAskTitle: String,
    val justAskDesc: String,
    val syncDriveTitle: String,
    val syncDriveDesc: String,
    val passwordStaysTitle: String,
    val passwordStaysDesc: String,
    val aiSummariesTitle: String,
    val aiSummariesDesc: String
)

// Onboarding deck card headers (car pages interpolate the car name before the suffix).
data class OnboardingDeckStrings(
    val restoreCardTitle: String,
    val restoreCardSummary: String,
    val setupCardTitle: String,
    val setupCardSummary: String,
    val lookCardTitle: String,
    val lookCardSummary: String,
    val alertsCardTitle: String,
    val alertsCardSummary: String,
    val watchCardTitle: String,
    val watchCardSummary: String,
    val yourCar: String,
    val powertrainSuffix: String,
    val powertrainSummaryNew: String,
    val powertrainSummary: String,
    val carStepSummary: String,
    val surroundSuffix: String,
    val surroundSummary: String,
    val climateSuffix: String,
    val climateSummary: String,
    val tipsCardTitle: String,
    val tipsCardSummary: String,
    val featuresCardTitle: String,
    val featuresCardSummary: String
)

// Drive-sync and watch-setup dialogs.
data class DialogStrings(
    val driveTitle: String,
    val driveBody: String,
    val driveOpenTitle: String,
    val driveOpenSubtitle: String,
    val driveWarnText: String,
    val driveStartNew: String,
    val driveReplaces: String,
    val driveSaveToDrive: String,
    val driveStartFresh: String,
    val cancel: String,
    val setupWatchTitle: String,
    val watchPlayBody: String,
    val watchPlayHowTo: String,
    val close: String,
    val yourWatch: String,
    val watchConnectedTpl: String,
    val watchSideloadIntroTpl: String,
    val watchStep1: String,
    val watchStep2: String,
    val watchStep3: String,
    val watchStep4: String,
    val watchTickAllThree: String,
    val watchCheckWifi: String,
    val watchCheckDebug: String,
    val watchCheckPair: String,
    val watchPairOpen: String,
    val watchFieldIp: String,
    val watchFieldPairingPort: String,
    val watchFieldPairingCode: String,
    val watchPairCodeHint: String,
    val watchInstallBackBody: String,
    val watchFieldConnectionPort: String,
    val watchDownloadFailedTpl: String,
    val watchFetching: String,
    val watchInstallKeepOpen: String,
    val watchDoneInstalledTpl: String,
    val watchDoneSecurityNote: String,
    val watchSendToWatch: String,
    val watchPairButton: String,
    val watchInstallButton: String,
    val watchStatusPairing: String,
    val watchStatusConnecting: String,
    val watchStatusInstalling: String,
    val watchStatusTurningOff: String,
    val somethingWrong: String,
    val crashTitle: String,
    val restartBloo: String,
    val updateGroupTitle: String,
    val playKeepsUpdatedText: String,
    val grabFreshBuildText: String,
    val checkingEllipsis: String,
    val crashAlreadyLatest: String,
    val couldNotCheckJustNow: String,
    val couldNotReachGitHubShort: String,
    val installingEllipsis: String,
    val installerOpenFailedLong: String,
    val openingInstallerEllipsis: String,
    val buildAvailableTpl: String,
    val downloadBuildTpl: String,
    val noDirectDownloadText: String,
    val openGitHubInstead: String,
    val crashReportGroup: String,
    val copyAndSendText: String,
    val copyWord: String,
    val downloadFailedMsg: String,
    val installedReopenMsg: String,
    val downloadingWord: String
)

// Garage pebble headers and the trips/info bodies. Lock-state words are localized at the phone UI layer;
// the shared helpers serving widget/watch keep canonical English.
data class PebbleCoreStrings(
    val pebbleAi: String,
    val pebbleClimate: String,
    val pebbleDiagnostics: String,
    val pebbleCharge: String,
    val pebbleFuel: String,
    val pebbleCarInfo: String,
    val pebbleLocation: String,
    val pebbleTrips: String,
    val loading: String,
    val noRecentTrips: String,
    val recentCountTpl: String,
    val fetchingHistory: String,
    val noTripData: String,
    val noRecentTripsBody: String,
    val statTime: String,
    val statIdle: String,
    val statAvg: String,
    val statMax: String,
    val statUsed: String,
    val statRegen: String,
    val on: String,
    val off: String,
    val open: String,
    val unlockedWhileParked: String,
    val statDoors: String,
    val statRange: String,
    val statOdometer: String,
    val sectionStatus: String,
    val rowEngine: String,
    val rowDoorsOpen: String,
    val rowWindowsOpen: String,
    val rowTrunk: String,
    val rowHood: String,
    val rowAccessoryPower: String,
    val rowRunning: String,
    val rowDefrost: String,
    val rowSetpoint: String,
    val rowSteeringWheelHeat: String,
    val rowMirrorHeat: String,
    val rowRearDefroster: String,
    val sectionBatteryCharging: String,
    val section12v: String,
    val rowTimeToFull: String,
    val rowCharger: String,
    val rowChargeLimit: String,
    val rowParkedAt: String,
    val rowLastRefreshed: String,
    val sectionServiceIdentity: String,
    val rowVin: String,
    val rowLicencePlate: String,
    val rowLastServiceAt: String,
    val rowNextServiceDue: String,
    val serviceToGoTpl: String,
    val serviceOverdueTpl: String,
    val serviceSetInSettings: String,
    val ownersSectionTpl: String,
    val locked: String,
    val unlocked: String,
    val openTpl: String,
    val windowsOpenTpl: String,
    val trunkOpen: String,
    val hoodOpen: String,
    val tirePressure: String,
    val warning: String,
    val ok: String,
    val tireFrontLeft: String,
    val tireFrontRight: String,
    val tireRearLeft: String,
    val tireRearRight: String,
    val driveBattery: String,
    val climateSetpoint: String,
    val lowFuel: String,
    val washerFluid: String,
    val low: String,
    val brakeFluid: String,
    val check: String,
    val keyFobBattery: String,
    val keyFob: String,
    val seatHeatVentActive: String,
    val plug: String,
    val lockRow: String,
    val carUnlockedParked: String,
    val noData: String,
    val allSystemsOk: String,
    val oneIssue: String,
    val issuesTpl: String,
    val diagWarningTitle: String,
    val noDiagnosticsYet: String,
    val issueTirePressure: String,
    val issueLowFuel: String,
    val issueWasherLow: String,
    val issueBrakeFluid: String,
    val issueKeyFobLow: String,
    val diagSectionTires: String,
    val diagSectionDoorsAlerts: String,
    val diagSectionFluidsKey: String,
    val diagSectionBatteryRange: String,
    val diagSectionClimateComfort: String,
    val fromTheCar: String,
    val yes: String,
    val no: String,
    val seatDriver: String,
    val seatPassenger: String,
    val seatRearLeft: String,
    val seatRearRight: String,
    val fetchingLiveStatus: String,
    val noStatusYet: String
)

// Pebble actions and remaining bodies: owner links, climate header, AI summary, energy, location.
data class PebbleActionsStrings(
    val ownersAppTpl: String,
    val ownersSite: String,
    val carStore: String,
    val chargingHistory: String,
    val chargersNearby: String,
    val planTrip: String,
    val chargeLimits: String,
    val openChargePort: String,
    val closeChargePort: String,
    val preconditionBattery: String,
    val stopPreconditioning: String,
    val surroundView: String,
    val surroundRefused: String,
    val surround3d: String,
    val scheduleService: String,
    val manuals: String,
    val findDealer: String,
    val findRetailer: String,
    val roadside: String,
    val digitalKey: String,
    val ownerGroupAppAccount: String,
    val ownerGroupService: String,
    val ownerGroupDigitalKey: String,
    val onRunning: String,
    val start: String,
    val stop: String,
    val climateEngineWarn: String,
    val aiSummarizing: String,
    val aiSummaryReady: String,
    val aiOnDemand: String,
    val summarize: String,
    val aiBody: String,
    val aiReflectsTpl: String,
    val charging: String,
    val pluggedIdle: String,
    val notPlugged: String,
    val unavailableRunning: String,
    val acHomeLimit: String,
    val dcFastLimit: String,
    val fuelLevel: String,
    val rangeDte: String,
    val noFuelData: String,
    val set: String,
    val chargeLimitDescTpl: String,
    val increaseBy10: String,
    val locate: String,
    val locationOffToast: String,
    val located: String,
    val notLocatedYet: String,
    val tapLocateTpl: String,
    val mapOfCarTpl: String,
    val expand: String,
    val openInMaps: String,
    val rowDistance: String,
    val atTheCar: String,
    val climateCantStartRunning: String,
    val climateOnAtCarReadOnly: String,
    val setTo: String,
    val driverSeat: String,
    val passengerSeat: String,
    val rearLeftSeat: String,
    val rearRightSeat: String,
    val smartClimate: String,
    val stopClimate: String,
    val outsideTpl: String,
    val startSmartClimate: String,
    val colder: String,
    val hotter: String,
    val startAtTpl: String,
    val whyBtn: String,
    val hideWhy: String,
    val nameLabel: String,
    val save: String,
    val presetWord: String,
    val runsFor: String,
    val minutesTpl: String,
    val steeringWheel: String,
    val rearLeft: String,
    val rearRight: String,
    val nothingElseOn: String,
    val seatHighCool: String,
    val seatMedCool: String,
    val seatLowCool: String,
    val seatLowHeat: String,
    val seatMedHeat: String,
    val seatHighHeat: String,
    val sliderCool: String,
    val sliderHeat: String,
    val temperature: String,
    val durationLabel: String,
    val seatTemperatures: String,
    val ventilatedSeatsAddCooling: String,
    val saveAsPreset: String,
    val presetsLabel: String,
    val editPreset: String,
    val editTpl: String,
    val deleteTpl: String,
    val confirmDeleteTpl: String,
    val lowerTpl: String,
    val raiseTpl: String,
    val valueWord: String,
    val wheelLow: String,
    val wheelHigh: String,
    val nextHours: String,
    val nowLabel: String,
    val amMarker: String,
    val pmMarker: String,
    val feelsLikeRow: String,
    val highLowRow: String,
    val humidityRow: String,
    val windRow: String,
    val thisWeek: String,
    val todayLabel: String,
    val hereAndAtTheCar: String,
    val carLocationSubtitle: String,
    val yourLocation: String,
    val dcFastChargeLabel: String,
    val acHomeChargeLabel: String,
    val setLimitsButton: String,
    val chargeLimitsSetOnlyNote: String,
    val carStoreNote: String,
    val carStoreOpenError: String,
    val unlockBlooSubtitle: String
)

data class BlooStrings(
    val core: CoreStrings,
    val onboardingSetup: OnboardingSetupStrings,
    val onboardingDeck: OnboardingDeckStrings,
    val dialogs: DialogStrings,
    val pebbleCore: PebbleCoreStrings,
    val pebbleActions: PebbleActionsStrings,
    val settings: SettingsStrings,
    val account: AccountStrings,
    val accountExtra: AccountExtraStrings,
    val autolock: AutoLockStrings,
    val panels: PanelsStrings,
    val panelsExtra: PanelsExtraStrings,
    val flow: FlowStrings
) {
    // Flat accessors: every string also reads as strings.<field> regardless of group.
    val welcomeTitle: String get() = core.welcomeTitle
    val welcomeSubtitle: String get() = core.welcomeSubtitle
    val tipLiveStatusTitle: String get() = core.tipLiveStatusTitle
    val tipLiveStatusDesc: String get() = core.tipLiveStatusDesc
    val tipClimateTitle: String get() = core.tipClimateTitle
    val tipClimateDesc: String get() = core.tipClimateDesc
    val tipLockTitle: String get() = core.tipLockTitle
    val tipLockDesc: String get() = core.tipLockDesc
    val tipFindTitle: String get() = core.tipFindTitle
    val tipFindDesc: String get() = core.tipFindDesc
    val tipWidgetsTitle: String get() = core.tipWidgetsTitle
    val tipWidgetsDesc: String get() = core.tipWidgetsDesc
    val tipCarsTitle: String get() = core.tipCarsTitle
    val tipCarsDesc: String get() = core.tipCarsDesc
    val nextDismiss: String get() = core.nextDismiss
    val nextDone: String get() = core.nextDone
    val nextEnter: String get() = core.nextEnter
    val nextGetStarted: String get() = core.nextGetStarted
    val nextNext: String get() = core.nextNext
    val languageTitle: String get() = core.languageTitle
    val languageSystem: String get() = core.languageSystem
    val noSavedSignIn: String get() = core.noSavedSignIn
    val bluelinkEmail: String get() = core.bluelinkEmail
    val genesisEmail: String get() = core.genesisEmail
    val kiaConnectEmail: String get() = core.kiaConnectEmail
    val regionUS: String get() = core.regionUS
    val regionCA: String get() = core.regionCA
    val regionEU: String get() = core.regionEU
    val unlockFingerprint: String get() = core.unlockFingerprint
    val passwordLabel: String get() = core.passwordLabel
    val servicePin: String get() = core.servicePin
    val servicePinOptional: String get() = core.servicePinOptional
    val servicePinCaption: String get() = core.servicePinCaption
    val signInToTpl: String get() = core.signInToTpl
    val forgotPassword: String get() = core.forgotPassword
    val savedSignIn: String get() = core.savedSignIn
    val copyLogs: String get() = core.copyLogs
    val blooReport: String get() = core.blooReport
    val logsCopied: String get() = core.logsCopied
    val logsCopiedShort: String get() = core.logsCopiedShort
    val checking: String get() = core.checking
    val updateAvailable: String get() = core.updateAvailable
    val checkForUpdates: String get() = core.checkForUpdates
    val privacyTitle: String get() = core.privacyTitle
    val privacyCaptionTpl: String get() = core.privacyCaptionTpl
    val yourManufacturer: String get() = core.yourManufacturer
    val readPrivacyPolicy: String get() = core.readPrivacyPolicy
    val openInBrowser: String get() = core.openInBrowser
    val privacyPolicyTitle: String get() = core.privacyPolicyTitle

    val reauthChannelName: String get() = core.reauthChannelName
    val reauthChannelDesc: String get() = core.reauthChannelDesc
    val reauthTitle: String get() = core.reauthTitle
    val reauthText: String get() = core.reauthText
    val backWord: String get() = core.backWord
    val layoutDirectionTitle: String get() = core.layoutDirectionTitle
    val layoutLtr: String get() = core.layoutLtr
    val layoutRtl: String get() = core.layoutRtl
    val layoutDirectionHint: String get() = core.layoutDirectionHint
    val tapToSelectCarTpl: String get() = core.tapToSelectCarTpl
    val whatsNewTitle: String get() = core.whatsNewTitle
    val showLess: String get() = core.showLess
    val showMoreTpl: String get() = core.showMoreTpl
    val hideThingTpl: String get() = core.hideThingTpl
    val showThingTpl: String get() = core.showThingTpl
    val clipboardDebugLabel: String get() = core.clipboardDebugLabel
    val clipboardCrashLabel: String get() = core.clipboardCrashLabel
    val powertrainGasWord: String get() = core.powertrainGasWord
    val powertrainHybridWord: String get() = core.powertrainHybridWord
    val powertrainPhevWord: String get() = core.powertrainPhevWord
    val powertrainEvWord: String get() = core.powertrainEvWord
    val updatedTpl: String get() = core.updatedTpl
    val visualsTitle: String get() = settings.visualsTitle
    val unitsAutoNote: String get() = settings.unitsAutoNote
    val sizeGroup: String get() = settings.sizeGroup
    val welcomeCardsGroup: String get() = settings.welcomeCardsGroup
    val showWelcomeCards: String get() = settings.showWelcomeCards
    val handGroup: String get() = settings.handGroup
    val handGroupDesc: String get() = settings.handGroupDesc
    val keyboardGroup: String get() = settings.keyboardGroup
    val keyboardGroupDesc: String get() = settings.keyboardGroupDesc
    val showKeyboardShortcuts: String get() = settings.showKeyboardShortcuts
    val themeSystem: String get() = settings.themeSystem
    val themeLight: String get() = settings.themeLight
    val themeDark: String get() = settings.themeDark
    val unitMetric: String get() = settings.unitMetric
    val unitImperial: String get() = settings.unitImperial
    val fontGroup: String get() = settings.fontGroup
    val classicHeadings: String get() = settings.classicHeadings
    val classicHeadingsDesc: String get() = settings.classicHeadingsDesc
    val soundsVibrationTitle: String get() = settings.soundsVibrationTitle
    val modeGroup: String get() = settings.modeGroup
    val dynamicColor: String get() = settings.dynamicColor
    val dynamicColorDesc: String get() = settings.dynamicColorDesc
    val styleGroup: String get() = settings.styleGroup
    val builtInPalettes: String get() = settings.builtInPalettes
    val customPalettes: String get() = settings.customPalettes
    val newCustomPalette: String get() = settings.newCustomPalette
    val newItem: String get() = settings.newItem
    val unitsLabel: String get() = settings.unitsLabel
    val phoneHandLabel: String get() = settings.phoneHandLabel
    val autoOption: String get() = settings.autoOption
    val handRight: String get() = settings.handRight
    val handLeft: String get() = settings.handLeft
    val distanceMileageLabel: String get() = settings.distanceMileageLabel
    val milesOption: String get() = settings.milesOption
    val kmOption: String get() = settings.kmOption
    val glassLabel: String get() = settings.glassLabel
    val glassUltraCaption: String get() = settings.glassUltraCaption
    val glassFrosted: String get() = settings.glassFrosted
    val glassMedium: String get() = settings.glassMedium
    val glassSoftClear: String get() = settings.glassSoftClear
    val glassClear: String get() = settings.glassClear
    val glassCrystal: String get() = settings.glassCrystal
    val glassUltra: String get() = settings.glassUltra
    val customPaletteName: String get() = settings.customPaletteName
    val newPaletteTitle: String get() = settings.newPaletteTitle
    val editPaletteTpl: String get() = settings.editPaletteTpl
    val primaryColour: String get() = settings.primaryColour
    val customSecondary: String get() = settings.customSecondary
    val secondaryColour: String get() = settings.secondaryColour
    val customTertiary: String get() = settings.customTertiary
    val tertiaryColour: String get() = settings.tertiaryColour
    val vibrancyLabel: String get() = settings.vibrancyLabel
    val vibrancyMuted: String get() = settings.vibrancyMuted
    val vibrancyNormal: String get() = settings.vibrancyNormal
    val vibrancyVivid: String get() = settings.vibrancyVivid
    val scaleLabel: String get() = settings.scaleLabel
    val textLayoutScale: String get() = settings.textLayoutScale
    val appearanceLabel: String get() = settings.appearanceLabel
    val powertrainGas: String get() = settings.powertrainGas
    val powertrainHybrid: String get() = settings.powertrainHybrid
    val powertrainPhev: String get() = settings.powertrainPhev
    val powertrainEv: String get() = settings.powertrainEv
    val surroundLimitedTrims: String get() = settings.surroundLimitedTrims
    val surroundAlways: String get() = settings.surroundAlways
    val photoGroup: String get() = settings.photoGroup
    val floatingPhoto: String get() = settings.floatingPhoto
    val floatingPhotoDesc: String get() = settings.floatingPhotoDesc
    val carGroup: String get() = settings.carGroup
    val powertrainLabel: String get() = settings.powertrainLabel
    val headUnitLabel: String get() = settings.headUnitLabel
    val headUnitReadCaption: String get() = settings.headUnitReadCaption
    val headUnitPickCaption: String get() = settings.headUnitPickCaption
    val surroundViewCaption: String get() = settings.surroundViewCaption
    val surroundNeedsCcNc: String get() = settings.surroundNeedsCcNc
    val surroundRefusedRetry: String get() = settings.surroundRefusedRetry
    val climateGroupDesc: String get() = settings.climateGroupDesc
    val heatedSteeringWheel: String get() = settings.heatedSteeringWheel
    val startRunsLabel: String get() = settings.startRunsLabel
    val smartOption: String get() = settings.smartOption
    val smartClimatePanel: String get() = settings.smartClimatePanel
    val serviceGroup: String get() = settings.serviceGroup
    val lastServiceMi: String get() = settings.lastServiceMi
    val intervalMi: String get() = settings.intervalMi
    val licencePlateLabel: String get() = settings.licencePlateLabel
    val frontPassenger: String get() = settings.frontPassenger
    val heatChip: String get() = settings.heatChip
    val coolChip: String get() = settings.coolChip
    val logsReportsTitle: String get() = settings.logsReportsTitle
    val loggingOffStatus: String get() = settings.loggingOffStatus
    val logLinesTpl: String get() = settings.logLinesTpl
    val loggingGroup: String get() = settings.loggingGroup
    val loggingGroupDesc: String get() = settings.loggingGroupDesc
    val logLevelSimple: String get() = settings.logLevelSimple
    val logLevelAdvanced: String get() = settings.logLevelAdvanced
    val seatConfigProbe: String get() = settings.seatConfigProbe
    val seatProbeCaption: String get() = settings.seatProbeCaption
    val sendReportGroup: String get() = settings.sendReportGroup
    val reportIncludesPrivate: String get() = settings.reportIncludesPrivate
    val reportStripsPrivate: String get() = settings.reportStripsPrivate
    val saveToDownloads: String get() = settings.saveToDownloads
    val savedToTpl: String get() = settings.savedToTpl
    val couldntSaveReport: String get() = settings.couldntSaveReport
    val copyActionReport: String get() = settings.copyActionReport
    val reportCopied: String get() = settings.reportCopied
    val reportCopiedShort: String get() = settings.reportCopiedShort
    val shareAction: String get() = settings.shareAction
    val sendTheReport: String get() = settings.sendTheReport
    val takePrivateOutAgain: String get() = settings.takePrivateOutAgain
    val includePrivateDetails: String get() = settings.includePrivateDetails
    val howToSendLogGroup: String get() = settings.howToSendLogGroup
    val logGuideStep1: String get() = settings.logGuideStep1
    val logGuideStep2: String get() = settings.logGuideStep2
    val logGuideStep3: String get() = settings.logGuideStep3
    val logGuideStep4: String get() = settings.logGuideStep4
    val openIssueWithLog: String get() = settings.openIssueWithLog
    val wholeReportCopiedMsg: String get() = settings.wholeReportCopiedMsg
    val openGithubIssue: String get() = settings.openGithubIssue
    val hideTools: String get() = settings.hideTools
    val moreTools: String get() = settings.moreTools
    val performanceGroup: String get() = settings.performanceGroup
    val performanceGroupDesc: String get() = settings.performanceGroupDesc
    val runEffectsBenchmark: String get() = settings.runEffectsBenchmark
    val benchmarkWaitingHint: String get() = settings.benchmarkWaitingHint
    val recordTrace10s: String get() = settings.recordTrace10s
    val resetTimings: String get() = settings.resetTimings
    val onDeviceAiLabel: String get() = settings.onDeviceAiLabel
    val checkAgainButton: String get() = settings.checkAgainButton
    val recentActivityGroup: String get() = settings.recentActivityGroup
    val recentActivityDesc: String get() = settings.recentActivityDesc
    val noActivityYet: String get() = settings.noActivityYet
    val clearLogButton: String get() = settings.clearLogButton
    val includePrivateTitle: String get() = settings.includePrivateTitle
    val includePrivateBody: String get() = settings.includePrivateBody
    val continueButton: String get() = settings.continueButton
    val areYouSureTitle: String get() = settings.areYouSureTitle
    val areYouSureBody: String get() = settings.areYouSureBody
    val includeThemButton: String get() = settings.includeThemButton
    val creditsTitle: String get() = settings.creditsTitle
    val creditCoilDesc: String get() = settings.creditCoilDesc
    val creditCarModelDesc: String get() = settings.creditCarModelDesc
    val creditFilamentDesc: String get() = settings.creditFilamentDesc
    val creditHazeDesc: String get() = settings.creditHazeDesc
    val creditAutoLockDesc: String get() = settings.creditAutoLockDesc
    val creditComposeDesc: String get() = settings.creditComposeDesc
    val creditKotlinDesc: String get() = settings.creditKotlinDesc
    val creditSerializationDesc: String get() = settings.creditSerializationDesc
    val creditOkHttpDesc: String get() = settings.creditOkHttpDesc
    val creditOnnxDesc: String get() = settings.creditOnnxDesc
    val creditOsmDesc: String get() = settings.creditOsmDesc
    val creditShizukuDesc: String get() = settings.creditShizukuDesc
    val openLinkDesc: String get() = settings.openLinkDesc
    val hexColourLabel: String get() = settings.hexColourLabel
    val hexColourInvalid: String get() = settings.hexColourInvalid
    val huePickerDesc: String get() = settings.huePickerDesc
    val saturationPickerDesc: String get() = settings.saturationPickerDesc

    val onLatestBuild: String get() = settings.onLatestBuild
    val installAllowAgain: String get() = settings.installAllowAgain
    val installerOpenFailed: String get() = settings.installerOpenFailed
    val simpleModeWord: String get() = settings.simpleModeWord
    val advancedModeWord: String get() = settings.advancedModeWord
    val noCarsYetHeader: String get() = settings.noCarsYetHeader
    val carCountTpl: String get() = settings.carCountTpl
    val noDeviceLocation: String get() = settings.noDeviceLocation
    val checkedWithGooglePlay: String get() = settings.checkedWithGooglePlay
    val updateAvailableTpl: String get() = settings.updateAvailableTpl
    val couldNotReachGitHub: String get() = settings.couldNotReachGitHub
    val useBrowserLinkToUpdate: String get() = settings.useBrowserLinkToUpdate
    val updateFileMissing: String get() = settings.updateFileMissing
    val grantShizukuAccess: String get() = settings.grantShizukuAccess
    val installingUpdate: String get() = settings.installingUpdate
    val shizukuDeniedFallback: String get() = settings.shizukuDeniedFallback
    val startShizukuFirst: String get() = settings.startShizukuFirst
    val phoneRestartedSignIn: String get() = settings.phoneRestartedSignIn
    val refreshFailed: String get() = settings.refreshFailed
    val couldNotLoadStatus: String get() = settings.couldNotLoadStatus
    val chargeRefreshFailed: String get() = settings.chargeRefreshFailed
    val accessibilityGroupTitle: String get() = settings.accessibilityGroupTitle
    val a11yScreenReaderOnText: String get() = settings.a11yScreenReaderOnText
    val a11yTalkbackHintText: String get() = settings.a11yTalkbackHintText
    val a11yReduceMotionLabel: String get() = settings.a11yReduceMotionLabel
    val a11yReduceMotionDesc: String get() = settings.a11yReduceMotionDesc
    val a11yKeyboardLabel: String get() = settings.a11yKeyboardLabel
    val a11yKeyboardDesc: String get() = settings.a11yKeyboardDesc
    val heldBatterySaverText: String get() = settings.heldBatterySaverText
    val heldSystemAnimText: String get() = settings.heldSystemAnimText
    val editPaletteDesc: String get() = settings.editPaletteDesc
    val carSettingsTitle: String get() = settings.carSettingsTitle
    val carOrderDragHint: String get() = settings.carOrderDragHint
    val accountsTitle: String get() = panels.accountsTitle
    val noAccountsStatus: String get() = panels.noAccountsStatus
    val oneAccountStatus: String get() = panels.oneAccountStatus
    val accountsCountTpl: String get() = panels.accountsCountTpl
    val notSignedIn: String get() = panels.notSignedIn
    val signInButton: String get() = panels.signInButton
    val wrongPinCaption: String get() = panels.wrongPinCaption
    val updatePinAction: String get() = panels.updatePinAction
    val tapAgainConfirm: String get() = panels.tapAgainConfirm
    val armedOkWord: String get() = panels.armedOkWord
    val widgetUnlockFirstNote: String get() = panels.widgetUnlockFirstNote
    val widgetNotSentNote: String get() = panels.widgetNotSentNote
    val signOutAction: String get() = panels.signOutAction
    val addAnotherAccount: String get() = panels.addAnotherAccount
    val deviceLocationStatus: String get() = panels.deviceLocationStatus
    val followsDeviceCaption: String get() = panels.followsDeviceCaption
    val weatherPlaceSubtitle: String get() = panels.weatherPlaceSubtitle
    val cityOrPlaceLabel: String get() = panels.cityOrPlaceLabel
    val setPlaceAction: String get() = panels.setPlaceAction
    val myLocationAction: String get() = panels.myLocationAction
    val pickCarPicture: String get() = panels.pickCarPicture
    val carPictureTitle: String get() = panels.carPictureTitle
    val noBundledPictures: String get() = panels.noBundledPictures
    val chooseModelPaint: String get() = panels.chooseModelPaint
    val pictureInColourTpl: String get() = panels.pictureInColourTpl
    val choosePhotoAction: String get() = panels.choosePhotoAction
    val changePhotoAction: String get() = panels.changePhotoAction
    val atPlaceTpl: String get() = panels.atPlaceTpl
    val drivingWord: String get() = panels.drivingWord
    val runningWord: String get() = panels.runningWord
    val parkedWord: String get() = panels.parkedWord
    val batteryWord: String get() = panels.batteryWord
    val chargeSpokenTpl: String get() = panels.chargeSpokenTpl
    val rangeSpokenTpl: String get() = panels.rangeSpokenTpl
    val fuelSpokenTpl: String get() = panels.fuelSpokenTpl
    val noPlaceFoundTpl: String get() = panels.noPlaceFoundTpl
    val noRouteToTpl: String get() = panels.noRouteToTpl
    val tripPlanFailed: String get() = panels.tripPlanFailed
    val tripPlannerIntro: String get() = panels.tripPlannerIntro
    val destinationLabel: String get() = panels.destinationLabel
    val searchingLabel: String get() = panels.searchingLabel
    val navigateGoogleMaps: String get() = panels.navigateGoogleMaps
    val chargingStopsOneTpl: String get() = panels.chargingStopsOneTpl
    val chargingStopsManyTpl: String get() = panels.chargingStopsManyTpl
    val routeUnreachableNote: String get() = panels.routeUnreachableNote
    val arriveWithTpl: String get() = panels.arriveWithTpl
    val arriveSocTpl: String get() = panels.arriveSocTpl
    val leaveSocTpl: String get() = panels.leaveSocTpl
    val aboutMinutesTpl: String get() = panels.aboutMinutesTpl
    val aiCardTitle: String get() = panels.aiCardTitle
    val appShortcutsTitle: String get() = panels.appShortcutsTitle
    val securityTitle: String get() = panels.securityTitle
    val appLockEntryTitle: String get() = panels.appLockEntryTitle
    val licencePlateForTpl: String get() = panels.licencePlateForTpl
    val vinForTpl: String get() = panels.vinForTpl
    val lastRefreshedForTpl: String get() = panels.lastRefreshedForTpl
    val powertrainForTpl: String get() = panels.powertrainForTpl
    val surroundForTpl: String get() = panels.surroundForTpl
    val lastServiceForTpl: String get() = panels.lastServiceForTpl
    val serviceIntervalForTpl: String get() = panels.serviceIntervalForTpl
    val autolockOnDescTpl: String get() = panels.autolockOnDescTpl
    val autolockSetupHintTpl: String get() = panels.autolockSetupHintTpl
    val autolockGraceForTpl: String get() = panels.autolockGraceForTpl
    val shortcutForTpl: String get() = panels.shortcutForTpl
    val dryRunForTpl: String get() = panels.dryRunForTpl
    val dryRunSearchTitle: String get() = panels.dryRunSearchTitle
    val dryRunSearchDescTpl: String get() = panels.dryRunSearchDescTpl
    val carOrderTitle: String get() = panels.carOrderTitle
    val weatherLocationTitle: String get() = panels.weatherLocationTitle
    val pinnedPebbleForTpl: String get() = panels.pinnedPebbleForTpl
    val pebbleOrderForTpl: String get() = panels.pebbleOrderForTpl
    val collapsedPebblesForTpl: String get() = panels.collapsedPebblesForTpl
    val carPhotoForTpl: String get() = panels.carPhotoForTpl
    val heroCardWord: String get() = panels.heroCardWord
    val controlsWord: String get() = panels.controlsWord
    val moveCarUpTpl: String get() = panels.moveCarUpTpl
    val moveCarDownTpl: String get() = panels.moveCarDownTpl
    val noCustomPalettesYet: String get() = panels.noCustomPalettesYet
    val builtinPaletteOption: String get() = panels.builtinPaletteOption
    val noneOption: String get() = panels.noneOption
    val resetDefaultOrder: String get() = panels.resetDefaultOrder
    val openPebblesRow: String get() = panels.openPebblesRow
    val openCountTpl: String get() = panels.openCountTpl
    val collapseAllButton: String get() = panels.collapseAllButton
    val expandAllButton: String get() = panels.expandAllButton
    val customPhotoSet: String get() = panels.customPhotoSet
    val usingDefaultPhoto: String get() = panels.usingDefaultPhoto
    val climatePresetDetail: String get() = panels.climatePresetDetail
    val pluggedInWord: String get() = panels.pluggedInWord
    val minutesToFullTpl: String get() = panels.minutesToFullTpl
    val limitPercentTpl: String get() = panels.limitPercentTpl
    val setToDetailTpl: String get() = panels.setToDetailTpl
    val followPhoneOption: String get() = panels.followPhoneOption
    val imperialUnitsOption: String get() = panels.imperialUnitsOption
    val metricUnitsOption: String get() = panels.metricUnitsOption
    val followUnitsOption: String get() = panels.followUnitsOption
    val fahrenheitOption: String get() = panels.fahrenheitOption
    val celsiusOption: String get() = panels.celsiusOption
    val kilometresOption: String get() = panels.kilometresOption
    val nothingPinnedOption: String get() = panels.nothingPinnedOption
    val carOrderFirstTitle: String get() = panels.carOrderFirstTitle
    val resetPebbleOrderForTpl: String get() = panels.resetPebbleOrderForTpl
    val collapsePebblesForTpl: String get() = panels.collapsePebblesForTpl
    val expandPebblesForTpl: String get() = panels.expandPebblesForTpl
    val chooseNewPhotoForTpl: String get() = panels.chooseNewPhotoForTpl
    val clearPhotoForTpl: String get() = panels.clearPhotoForTpl
    val useMyLocationWeather: String get() = panels.useMyLocationWeather
    val clearWeatherLocationAction: String get() = panels.clearWeatherLocationAction
    val installUpdatesSeamlessly: String get() = panels.installUpdatesSeamlessly
    val reduceMotionLabel: String get() = panels.reduceMotionLabel
    val seatHeatLabelTpl: String get() = panels.seatHeatLabelTpl
    val seatCoolLabelTpl: String get() = panels.seatCoolLabelTpl
    val seatHeatForTpl: String get() = panels.seatHeatForTpl
    val seatCoolForTpl: String get() = panels.seatCoolForTpl
    val heatedWheelForTpl: String get() = panels.heatedWheelForTpl
    val minutesUnlockedLabel: String get() = panels.minutesUnlockedLabel
    val minutesDoorLabel: String get() = panels.minutesDoorLabel
    val minutesRunningLabel: String get() = panels.minutesRunningLabel
    val serviceDueTitleTpl: String get() = panels.serviceDueTitleTpl
    val serviceDueTextTpl: String get() = panels.serviceDueTextTpl
    val doorOpenTitleTpl: String get() = panels.doorOpenTitleTpl
    val doorOpenTextTpl: String get() = panels.doorOpenTextTpl
    val unlockedTitleTpl: String get() = panels.unlockedTitleTpl
    val unlockedTextTpl: String get() = panels.unlockedTextTpl
    val runningTitleTpl: String get() = panels.runningTitleTpl
    val runningEvTextTpl: String get() = panels.runningEvTextTpl
    val runningIceTextTpl: String get() = panels.runningIceTextTpl
    val carStartedTitleTpl: String get() = panels.carStartedTitleTpl
    val carStartedEvText: String get() = panels.carStartedEvText
    val carStartedIceText: String get() = panels.carStartedIceText
    val chargeCompleteTitleTpl: String get() = panels.chargeCompleteTitleTpl
    val chargeStoppedTitleTpl: String get() = panels.chargeStoppedTitleTpl
    val chargeCompleteText: String get() = panels.chargeCompleteText
    val chargeStoppedShortTpl: String get() = panels.chargeStoppedShortTpl
    val low12vTitleTpl: String get() = panels.low12vTitleTpl
    val low12vTextTpl: String get() = panels.low12vTextTpl
    val tireTitleTpl: String get() = panels.tireTitleTpl
    val tireText: String get() = panels.tireText
    val turnOffWord: String get() = panels.turnOffWord
    val channelAlertsDesc: String get() = panels.channelAlertsDesc
    val channelEventsName: String get() = panels.channelEventsName
    val channelEventsDesc: String get() = panels.channelEventsDesc
    val channelAutolockProblemsName: String get() = panels.channelAutolockProblemsName
    val channelAutolockProblemsDesc: String get() = panelsExtra.channelAutolockProblemsDesc
    val channelUpdatesName: String get() = panelsExtra.channelUpdatesName
    val channelUpdatesDesc: String get() = panelsExtra.channelUpdatesDesc
    val autolockDidntLockTpl: String get() = panelsExtra.autolockDidntLockTpl
    val autolockCouldntLockCar: String get() = panelsExtra.autolockCouldntLockCar
    val autolockLimitTextTpl: String get() = panelsExtra.autolockLimitTextTpl
    val autolockFailedTextTpl: String get() = panelsExtra.autolockFailedTextTpl
    val autolockNoBluetoothTitle: String get() = panelsExtra.autolockNoBluetoothTitle
    val autolockNoBluetoothText: String get() = panelsExtra.autolockNoBluetoothText
    val carDidntLockTitleTpl: String get() = panelsExtra.carDidntLockTitleTpl
    val commandSentTitleTpl: String get() = panelsExtra.commandSentTitleTpl
    val commandFailedTitleTpl: String get() = panelsExtra.commandFailedTitleTpl
    val commandSentText: String get() = panelsExtra.commandSentText
    val couldntReachCarText: String get() = panelsExtra.couldntReachCarText
    val scheduledFailedTitleTpl: String get() = panelsExtra.scheduledFailedTitleTpl
    val scheduledFailedTextTpl: String get() = panelsExtra.scheduledFailedTextTpl
    val yourCarWord: String get() = panelsExtra.yourCarWord
    val updateAvailableTitle: String get() = panelsExtra.updateAvailableTitle
    val updateAvailableTextTpl: String get() = panelsExtra.updateAvailableTextTpl
    val buildFallbackTpl: String get() = panelsExtra.buildFallbackTpl
    val watcherChannelDesc: String get() = panelsExtra.watcherChannelDesc

    val autolockSealedTitle: String get() = panelsExtra.autolockSealedTitle
    val autolockSealedText: String get() = panelsExtra.autolockSealedText
    val autolockActivityOffText: String get() = panelsExtra.autolockActivityOffText
    val autolockNoWalkText: String get() = panelsExtra.autolockNoWalkText
    val autolockStillBesideText: String get() = panelsExtra.autolockStillBesideText
    val autolockEventsChannelName: String get() = panelsExtra.autolockEventsChannelName
    val autolockEventsChannelDesc: String get() = panelsExtra.autolockEventsChannelDesc
    val autolockLockedTitleTpl: String get() = panelsExtra.autolockLockedTitleTpl
    val autolockWouldLockTitleTpl: String get() = panelsExtra.autolockWouldLockTitleTpl
    val autolockLockedText: String get() = panelsExtra.autolockLockedText
    val autolockDryRunText: String get() = panelsExtra.autolockDryRunText
    val autolockOutcomeCantDetect: String get() = panelsExtra.autolockOutcomeCantDetect
    val autolockOutcomeSkippedNoWalk: String get() = panelsExtra.autolockOutcomeSkippedNoWalk
    val autolockOutcomeSkippedBeside: String get() = panelsExtra.autolockOutcomeSkippedBeside
    val autolockOutcomeSkippedAlreadyLocking: String get() = panelsExtra.autolockOutcomeSkippedAlreadyLocking
    val autolockOutcomeSkipPolicyTpl: String get() = panelsExtra.autolockOutcomeSkipPolicyTpl
    val autolockSkipReasonAlreadyLocked: String get() = panelsExtra.autolockSkipReasonAlreadyLocked
    val autolockSkipReasonEngineRunning: String get() = panelsExtra.autolockSkipReasonEngineRunning
    val autolockSkipReasonCarMoving: String get() = panelsExtra.autolockSkipReasonCarMoving
    val autolockOutcomeLocked: String get() = panelsExtra.autolockOutcomeLocked
    val autolockOutcomeDryRun: String get() = panelsExtra.autolockOutcomeDryRun
    val autolockOutcomeErrorNotFound: String get() = panelsExtra.autolockOutcomeErrorNotFound
    val autolockOutcomeErrorStatus: String get() = panelsExtra.autolockOutcomeErrorStatus
    val autolockOutcomeErrorStatusDetailTpl: String get() = panelsExtra.autolockOutcomeErrorStatusDetailTpl
    val autolockOutcomeErrorGenericTpl: String get() = panelsExtra.autolockOutcomeErrorGenericTpl
    val autolockOutcomeErrorLockFailedTpl: String get() = panelsExtra.autolockOutcomeErrorLockFailedTpl

    val openingAppForLabel: String get() = panelsExtra.openingAppForLabel
    val yourBlooWidget: String get() = panelsExtra.yourBlooWidget
    val widgetMakeItYours: String get() = panelsExtra.widgetMakeItYours
    val widgetPreviewWidth: String get() = panelsExtra.widgetPreviewWidth
    val widgetPreviewSize: String get() = panelsExtra.widgetPreviewSize
    val widgetSizeNarrow: String get() = panelsExtra.widgetSizeNarrow
    val widgetSizeMedium: String get() = panelsExtra.widgetSizeMedium
    val widgetSizeWide: String get() = panelsExtra.widgetSizeWide
    val widgetSizeSmall: String get() = panelsExtra.widgetSizeSmall
    val widgetSizeTall: String get() = panelsExtra.widgetSizeTall
    val widgetSizeLarge: String get() = panelsExtra.widgetSizeLarge
    val widgetSizeHuge: String get() = panelsExtra.widgetSizeHuge
    val widgetSignInToSeeCar: String get() = panelsExtra.widgetSignInToSeeCar
    val widgetNoCarsYet: String get() = panelsExtra.widgetNoCarsYet
    val widgetCarGroup: String get() = panelsExtra.widgetCarGroup
    val widgetShapeGroup: String get() = panelsExtra.widgetShapeGroup
    val widgetCornersLabel: String get() = panelsExtra.widgetCornersLabel
    val stripShapePill: String get() = panelsExtra.stripShapePill
    val stripShapeSquare: String get() = panelsExtra.stripShapeSquare
    val widgetBackgroundGroup: String get() = panelsExtra.widgetBackgroundGroup
    val widgetCarPhotoToggle: String get() = panelsExtra.widgetCarPhotoToggle
    val widgetAddPhotoTpl: String get() = panelsExtra.widgetAddPhotoTpl
    val widgetPhotoDesc: String get() = panelsExtra.widgetPhotoDesc
    val widgetControlsGroup: String get() = panelsExtra.widgetControlsGroup
    val widgetStripControlsHint: String get() = panelsExtra.widgetStripControlsHint
    val widgetControlsHint: String get() = panelsExtra.widgetControlsHint
    val widgetClimateWord: String get() = panelsExtra.widgetClimateWord
    val widgetChargeWord: String get() = panelsExtra.widgetChargeWord
    val widgetFlashWord: String get() = panelsExtra.widgetFlashWord
    val widgetRefreshWord: String get() = panelsExtra.widgetRefreshWord
    val widgetModuleCharge: String get() = panelsExtra.widgetModuleCharge
    val widgetModuleRange: String get() = panelsExtra.widgetModuleRange
    val widgetModuleLimit: String get() = panelsExtra.widgetModuleLimit
    val widgetModulesGroup: String get() = panelsExtra.widgetModulesGroup
    val widgetModulesHint: String get() = panelsExtra.widgetModulesHint
    val widgetOrderGroup: String get() = panelsExtra.widgetOrderGroup
    val widgetOrderHint: String get() = panelsExtra.widgetOrderHint
    val addWidgetButton: String get() = panelsExtra.addWidgetButton
    val doneWord: String get() = panelsExtra.doneWord
    val imageLoadFailed: String get() = panelsExtra.imageLoadFailed
    val usePhotoButton: String get() = panelsExtra.usePhotoButton

    val lockedMessage: String get() = panelsExtra.lockedMessage
    val backToSignIn: String get() = panelsExtra.backToSignIn

    val noRemoteActionsYet: String get() = panelsExtra.noRemoteActionsYet
    val moreInLastDaysTpl: String get() = panelsExtra.moreInLastDaysTpl

    val watchNotConnected: String get() = panelsExtra.watchNotConnected
    val watchDidNotAnswer: String get() = panelsExtra.watchDidNotAnswer
    val watchDidNotConfirm: String get() = panelsExtra.watchDidNotConfirm
    val watchUnreachable: String get() = panelsExtra.watchUnreachable
    val dataStaleTip: String get() = panelsExtra.dataStaleTip
    val carSetupTip: String get() = panelsExtra.carSetupTip
    val commandConfirmedTpl: String get() = panelsExtra.commandConfirmedTpl
    val commandNotDoneTpl: String get() = panelsExtra.commandNotDoneTpl
    val commandSentUnconfirmedTpl: String get() = panelsExtra.commandSentUnconfirmedTpl
    val commandNotDoneDetail: String get() = panelsExtra.commandNotDoneDetail
    val cmdAlreadySending: String get() = panelsExtra.cmdAlreadySending
    val cmdNoAnswer: String get() = panelsExtra.cmdNoAnswer
    val cmdCarNotFound: String get() = panelsExtra.cmdCarNotFound
    val cmdUnknownAction: String get() = panelsExtra.cmdUnknownAction
    val cmdCouldntRefresh: String get() = panelsExtra.cmdCouldntRefresh
    val closeDialogWord: String get() = panelsExtra.closeDialogWord
    val copyMessageWord: String get() = panelsExtra.copyMessageWord
    val copiedWord: String get() = panelsExtra.copiedWord
    val dismissWord: String get() = panelsExtra.dismissWord
    val mapCarTab: String get() = panelsExtra.mapCarTab
    val mapMeTab: String get() = panelsExtra.mapMeTab
    val mapRefreshTab: String get() = panelsExtra.mapRefreshTab
    val mapShareTab: String get() = panelsExtra.mapShareTab
    val mapHideCarDetails: String get() = panelsExtra.mapHideCarDetails
    val mapShowCarDetails: String get() = panelsExtra.mapShowCarDetails
    val openTheMapLabel: String get() = panelsExtra.openTheMapLabel
    val showTheseCarsLabel: String get() = panelsExtra.showTheseCarsLabel
    val onboardingNotifGateText: String get() = panelsExtra.onboardingNotifGateText
    val onboardingLockGateText: String get() = panelsExtra.onboardingLockGateText
    val openBrandAppTpl: String get() = panelsExtra.openBrandAppTpl
    val shortcutDoorsWord: String get() = panelsExtra.shortcutDoorsWord
    val shortcutLockUnlockTpl: String get() = panelsExtra.shortcutLockUnlockTpl
    val shortcutClimateWord: String get() = panelsExtra.shortcutClimateWord
    val shortcutClimateTpl: String get() = panelsExtra.shortcutClimateTpl
    val shortcutOpenTpl: String get() = panelsExtra.shortcutOpenTpl
    val climateOnWord: String get() = panelsExtra.climateOnWord
    val notChargingWord: String get() = panelsExtra.notChargingWord
    val widgetChargeLimitTpl: String get() = panelsExtra.widgetChargeLimitTpl
    val surround3dUnavailable: String get() = panelsExtra.surround3dUnavailable
    val clipLeftOutTpl: String get() = panelsExtra.clipLeftOutTpl
    val countdownChannelName: String get() = panelsExtra.countdownChannelName
    val countdownChannelDesc: String get() = panelsExtra.countdownChannelDesc
    val lockNowWord: String get() = panelsExtra.lockNowWord
    val watchingCarTpl: String get() = panelsExtra.watchingCarTpl
    val confirmingLeftText: String get() = panelsExtra.confirmingLeftText
    val lockingCarInTpl: String get() = panelsExtra.lockingCarInTpl
    val tapCancelComingBack: String get() = panelsExtra.tapCancelComingBack
    val waitingToLockTitleTpl: String get() = panelsExtra.waitingToLockTitleTpl
    val besideItText: String get() = panelsExtra.besideItText
    val lockingCarTitleTpl: String get() = panelsExtra.lockingCarTitleTpl
    val leftCarLocksNowText: String get() = panelsExtra.leftCarLocksNowText
    val checkingCarTpl: String get() = panelsExtra.checkingCarTpl
    val readingCarStatusText: String get() = panelsExtra.readingCarStatusText
    val sendingLockCommandText: String get() = panelsExtra.sendingLockCommandText
    val carLockedTitleTpl: String get() = panelsExtra.carLockedTitleTpl
    val autolockLockedYouText: String get() = panelsExtra.autolockLockedYouText
    val autolockSkippedTitleTpl: String get() = panelsExtra.autolockSkippedTitleTpl
    val autolockSkippedText: String get() = panelsExtra.autolockSkippedText
    val autolockCancelledTitle: String get() = panelsExtra.autolockCancelledTitle
    val carWasntTouchedTpl: String get() = panelsExtra.carWasntTouchedTpl
    val autolockErrorTitle: String get() = panelsExtra.autolockErrorTitle
    val autolockErrorTextTpl: String get() = panelsExtra.autolockErrorTextTpl
    val cmdStartCharging: String get() = flow.cmdStartCharging
    val cmdStopCharging: String get() = flow.cmdStopCharging
    val cmdStartClimate: String get() = flow.cmdStartClimate
    val cmdSetChargeLimit: String get() = flow.cmdSetChargeLimit
    val percentageArgLabel: String get() = flow.percentageArgLabel
    val cmdSoundHorn: String get() = flow.cmdSoundHorn
    val cmdStartEngine: String get() = flow.cmdStartEngine
    val cmdStopEngine: String get() = flow.cmdStopEngine
    val cmdOpenTrunk: String get() = flow.cmdOpenTrunk
    val cmdLockDesc: String get() = flow.cmdLockDesc
    val cmdUnlockDesc: String get() = flow.cmdUnlockDesc
    val cmdStartChargingDesc: String get() = flow.cmdStartChargingDesc
    val cmdStopChargingDesc: String get() = flow.cmdStopChargingDesc
    val cmdChargeLimitDesc: String get() = flow.cmdChargeLimitDesc
    val cmdStartClimateDesc: String get() = flow.cmdStartClimateDesc
    val cmdStopClimateDesc: String get() = flow.cmdStopClimateDesc
    val cmdSmartClimateDesc: String get() = flow.cmdSmartClimateDesc
    val cmdDefrostDesc: String get() = flow.cmdDefrostDesc
    val cmdFlashLightsDesc: String get() = flow.cmdFlashLightsDesc
    val cmdSoundHornDesc: String get() = flow.cmdSoundHornDesc
    val cmdStartEngineDesc: String get() = flow.cmdStartEngineDesc
    val cmdStopEngineDesc: String get() = flow.cmdStopEngineDesc
    val cmdOpenTrunkDesc: String get() = flow.cmdOpenTrunkDesc
    val climateOffWord: String get() = flow.climateOffWord
    val climateOnTpl: String get() = flow.climateOnTpl
    val lightsFlashing: String get() = flow.lightsFlashing
    val chargingStopped: String get() = flow.chargingStopped
    val chargeLimitsSetTpl: String get() = flow.chargeLimitsSetTpl
    val carDidntLock: String get() = flow.carDidntLock
    val carDidntUnlock: String get() = flow.carDidntUnlock
    val locationUpdated: String get() = flow.locationUpdated
    val showingLastKnownLocation: String get() = flow.showingLastKnownLocation
    val couldntGetLocation: String get() = flow.couldntGetLocation
    val smartClimateNeedsLocation: String get() = flow.smartClimateNeedsLocation
    val sentWord: String get() = flow.sentWord
    val successWord: String get() = flow.successWord
    val failedWord: String get() = flow.failedWord
    val noAnswerMinutesTpl: String get() = flow.noAnswerMinutesTpl
    val backupPrepareFailed: String get() = flow.backupPrepareFailed
    val blooSettingsBackupSubject: String get() = flow.blooSettingsBackupSubject
    val exportSettingsChooser: String get() = flow.exportSettingsChooser
    val shareSheetFailed: String get() = flow.shareSheetFailed
    val couldntReadFile: String get() = flow.couldntReadFile
    val settingsRestored: String get() = flow.settingsRestored
    val couldntKeepAccess: String get() = flow.couldntKeepAccess
    val autoSyncEnabledMsg: String get() = flow.autoSyncEnabledMsg
    val syncedWithDrive: String get() = flow.syncedWithDrive
    val syncFailedTpl: String get() = flow.syncFailedTpl
    val pulledLatestSettings: String get() = flow.pulledLatestSettings
    val couldntPullTpl: String get() = flow.couldntPullTpl
    val aiOnScreenOnly: String get() = flow.aiOnScreenOnly
    val aiBusyTpl: String get() = flow.aiBusyTpl
    val couldntSummarizeTpl: String get() = flow.couldntSummarizeTpl
    val refreshBeforeSummarizeTpl: String get() = flow.refreshBeforeSummarizeTpl
    val couldntAnswerTryAgain: String get() = flow.couldntAnswerTryAgain
    val emailPasswordPinRequired: String get() = flow.emailPasswordPinRequired
    val emailPasswordRequired: String get() = flow.emailPasswordRequired
    val enterReceivedCode: String get() = flow.enterReceivedCode
    val pinUpdatedTpl: String get() = flow.pinUpdatedTpl
    val dataMayBeStale: String get() = flow.dataMayBeStale
    val detailsDontMatch: String get() = flow.detailsDontMatch
    val couldntAskPhoneLock: String get() = flow.couldntAskPhoneLock
    val setScreenLockMsg: String get() = flow.setScreenLockMsg
    val unlockBlooTitle: String get() = flow.unlockBlooTitle
    val confirmItsYouSubtitle: String get() = flow.confirmItsYouSubtitle
    val signInAgainConfirmed: String get() = flow.signInAgainConfirmed
    val aiToggleDesc: String get() = flow.aiToggleDesc
    val summarizeOnOpenTitle: String get() = flow.summarizeOnOpenTitle
    val summarizeOnOpenDesc: String get() = flow.summarizeOnOpenDesc
    val shortcutsIntroCaption: String get() = flow.shortcutsIntroCaption
    val watchWaitingText: String get() = flow.watchWaitingText
    val watchCodeMatchQ: String get() = flow.watchCodeMatchQ
    val watchAccountsEncrypted: String get() = flow.watchAccountsEncrypted
    val sendingSecurely: String get() = flow.sendingSecurely
    val watchSignedInText: String get() = flow.watchSignedInText
    val theyMatchButton: String get() = flow.theyMatchButton
    val setScreenLockStatus: String get() = flow.setScreenLockStatus
    val lockedStatusTpl: String get() = flow.lockedStatusTpl
    val notLockedStatus: String get() = flow.notLockedStatus
    val usesPhoneLockCaption: String get() = flow.usesPhoneLockCaption
    val signInAfterRestart: String get() = flow.signInAfterRestart
    val signInAfterRestartDesc: String get() = flow.signInAfterRestartDesc
    val askPhoneLockLabel: String get() = flow.askPhoneLockLabel
    val lockTimingOff: String get() = flow.lockTimingOff
    val lockTimingScreenOff: String get() = flow.lockTimingScreenOff
    val lockTimingImmediate: String get() = flow.lockTimingImmediate
    val appBuildLabel: String get() = flow.appBuildLabel
    val buildNumberLabel: String get() = flow.buildNumberLabel
    val buildTypeLabel: String get() = flow.buildTypeLabel
    val deviceModelLabel: String get() = flow.deviceModelLabel
    val manufacturerLabel: String get() = flow.manufacturerLabel
    val osVersionLabel: String get() = flow.osVersionLabel
    val apiLevelLabel: String get() = flow.apiLevelLabel
    val javaRuntimeLabel: String get() = flow.javaRuntimeLabel
    val kotlinRuntimeLabel: String get() = flow.kotlinRuntimeLabel
    val shareOnlyWhenAsked: String get() = flow.shareOnlyWhenAsked
    val fontSystemDefault: String get() = flow.fontSystemDefault
    val paletteBloo: String get() = flow.paletteBloo
    val paletteViolet: String get() = flow.paletteViolet
    val paletteTeal: String get() = flow.paletteTeal
    val paletteForest: String get() = flow.paletteForest
    val paletteAmber: String get() = flow.paletteAmber
    val paletteRose: String get() = flow.paletteRose
    val shareTakePhotoOrSettings: String get() = flow.shareTakePhotoOrSettings
    val signInFirstShare: String get() = flow.signInFirstShare
    val importSettingsTitle: String get() = flow.importSettingsTitle
    val importSettingsBody: String get() = flow.importSettingsBody
    val importButton: String get() = flow.importButton
    val usePhotoForTitle: String get() = flow.usePhotoForTitle
    val pickCarForPhoto: String get() = flow.pickCarForPhoto
    val noMatchesTpl: String get() = flow.noMatchesTpl
    val noMatchesHint: String get() = flow.noMatchesHint
    val fromYourCarsTpl: String get() = flow.fromYourCarsTpl
    val fromYourCars: String get() = flow.fromYourCars
    val installGuideTitle: String get() = flow.installGuideTitle
    val installGuideIntro: String get() = flow.installGuideIntro
    val installGuideStep1: String get() = flow.installGuideStep1
    val installGuideStep2: String get() = flow.installGuideStep2
    val installGuideStep3: String get() = flow.installGuideStep3
    val loginHeroSubtitle: String get() = flow.loginHeroSubtitle
    val garageNotSignedInBody: String get() = flow.garageNotSignedInBody
    val garageNoConnectionTitle: String get() = flow.garageNoConnectionTitle
    val garageNoConnectionBody: String get() = flow.garageNoConnectionBody
    val garageLoadFailedTitle: String get() = flow.garageLoadFailedTitle
    val pullToRetryTpl: String get() = flow.pullToRetryTpl
    val garageNoCarsTitle: String get() = flow.garageNoCarsTitle
    val garageNoCarsBody: String get() = flow.garageNoCarsBody
    val chargeHistoryFetchFailed: String get() = flow.chargeHistoryFetchFailed
    val paidSessionsMonthTpl: String get() = flow.paidSessionsMonthTpl
    val noPaidSessions: String get() = flow.noPaidSessions
    val sessionsCountOneTpl: String get() = flow.sessionsCountOneTpl
    val sessionsCountManyTpl: String get() = flow.sessionsCountManyTpl
    val chargingSessionFallback: String get() = flow.chargingSessionFallback
    val remoteLockUnavailableCaption: String get() = flow.remoteLockUnavailableCaption
    val scheduledAtTpl: String get() = flow.scheduledAtTpl
    val scheduledLateSuffix: String get() = flow.scheduledLateSuffix
    val widgetOpenToSignIn: String get() = flow.widgetOpenToSignIn
    val widgetRestartedDetail: String get() = flow.widgetRestartedDetail
    val widgetNoCarYet: String get() = flow.widgetNoCarYet
    val widgetOpenToAddOne: String get() = flow.widgetOpenToAddOne
    val widgetDetailLimitTpl: String get() = flow.widgetDetailLimitTpl
    val widgetDetailOdoTpl: String get() = flow.widgetDetailOdoTpl
    val widgetDetailServiceTpl: String get() = flow.widgetDetailServiceTpl
    val widgetUpdatedTpl: String get() = flow.widgetUpdatedTpl
    val openBlooWord: String get() = flow.openBlooWord
    val chargeLeftTpl: String get() = flow.chargeLeftTpl
    val chargingTitleTpl: String get() = flow.chargingTitleTpl
    val toLimitTpl: String get() = flow.toLimitTpl
    val liveChargeChannelDesc: String get() = flow.liveChargeChannelDesc
    val mayBeRunningHint: String get() = flow.mayBeRunningHint
    val autolockTitle: String get() = autolock.autolockTitle
    val autolockGroupDescTpl: String get() = autolock.autolockGroupDescTpl
    val autolockFinishSteps: String get() = autolock.autolockFinishSteps
    val stepBluetoothPermission: String get() = autolock.stepBluetoothPermission
    val grantedWord: String get() = autolock.grantedWord
    val notGrantedWord: String get() = autolock.notGrantedWord
    val bluetoothCaption: String get() = autolock.bluetoothCaption
    val allowBluetooth: String get() = autolock.allowBluetooth
    val stepNotifications: String get() = autolock.stepNotifications
    val allowedWord: String get() = autolock.allowedWord
    val notAllowedWord: String get() = autolock.notAllowedWord
    val notificationsCaption: String get() = autolock.notificationsCaption
    val allowNotifications: String get() = autolock.allowNotifications
    val stepBackgroundActivity: String get() = autolock.stepBackgroundActivity
    val unrestrictedWord: String get() = autolock.unrestrictedWord
    val restrictedWord: String get() = autolock.restrictedWord
    val backgroundCaption: String get() = autolock.backgroundCaption
    val stepCarBluetooth: String get() = autolock.stepCarBluetooth
    val notSetWord: String get() = autolock.notSetWord
    val pickHeadUnitCaption: String get() = autolock.pickHeadUnitCaption
    val chooseDevice: String get() = autolock.chooseDevice
    val changeDevice: String get() = autolock.changeDevice
    val stepWatcherNotification: String get() = autolock.stepWatcherNotification
    val hiddenWord: String get() = autolock.hiddenWord
    val showingWord: String get() = autolock.showingWord
    val watcherCaption: String get() = autolock.watcherCaption
    val chooseCarBluetoothTitle: String get() = autolock.chooseCarBluetoothTitle
    val noPairedDevices: String get() = autolock.noPairedDevices
    val detectionIdle: String get() = autolock.detectionIdle
    val detectionArmed: String get() = autolock.detectionArmed
    val detectionConfirming: String get() = autolock.detectionConfirming
    val detectionGrace: String get() = autolock.detectionGrace
    val detectionVerifying: String get() = autolock.detectionVerifying
    val detectionLocking: String get() = autolock.detectionLocking
    val detectionSkipped: String get() = autolock.detectionSkipped
    val detectionCancelled: String get() = autolock.detectionCancelled
    val detectionError: String get() = autolock.detectionError
    val besideCarTitle: String get() = autolock.besideCarTitle
    val comingSoonWord: String get() = autolock.comingSoonWord
    val besideCarCaptionTpl: String get() = autolock.besideCarCaptionTpl
    val besideCarOnCaptionTpl: String get() = autolock.besideCarOnCaptionTpl
    val besideCarOffCaptionTpl: String get() = autolock.besideCarOffCaptionTpl
    val turnOnButton: String get() = autolock.turnOnButton
    val locationDisclosureTitle: String get() = autolock.locationDisclosureTitle
    val locationDisclosureBody1Tpl: String get() = autolock.locationDisclosureBody1Tpl
    val locationDisclosureBody2: String get() = autolock.locationDisclosureBody2
    val autolockForTpl: String get() = autolock.autolockForTpl
    val autolockNotSetupDescTpl: String get() = autolock.autolockNotSetupDescTpl
    val autolockOffUntilSetup: String get() = autolock.autolockOffUntilSetup
    val autolockGroupCaptionTpl: String get() = autolock.autolockGroupCaptionTpl
    val enabledWord: String get() = autolock.enabledWord
    val autolockEnabledOnTpl: String get() = autolock.autolockEnabledOnTpl
    val autolockEnabledOffTpl: String get() = autolock.autolockEnabledOffTpl
    val carBluetoothDevice: String get() = autolock.carBluetoothDevice
    val backgroundNeededCaption: String get() = autolock.backgroundNeededCaption
    val silentWithoutCaption: String get() = autolock.silentWithoutCaption
    val androidConfirmsCaption: String get() = autolock.androidConfirmsCaption
    val gracePeriodLabel: String get() = autolock.gracePeriodLabel
    val locksRightAfter: String get() = autolock.locksRightAfter
    val thenWaitsTpl: String get() = autolock.thenWaitsTpl
    val gen5wSlowCaption: String get() = autolock.gen5wSlowCaption
    val waitForWalkTitle: String get() = autolock.waitForWalkTitle
    val waitForWalkOnDesc: String get() = autolock.waitForWalkOnDesc
    val waitForWalkOffDesc: String get() = autolock.waitForWalkOffDesc
    val dryRunTitle: String get() = autolock.dryRunTitle
    val dryRunOnDesc: String get() = autolock.dryRunOnDesc
    val dryRunOffDesc: String get() = autolock.dryRunOffDesc
    val simulateLeaving: String get() = autolock.simulateLeaving
    val searchPlaceholder: String get() = autolock.searchPlaceholder
    val clearDesc: String get() = autolock.clearDesc
    val searchWord: String get() = autolock.searchWord
    val pinDropHint: String get() = autolock.pinDropHint
    val pinReleaseHint: String get() = autolock.pinReleaseHint
    val askAnything: String get() = autolock.askAnything
    val suggestionsActionsHeading: String get() = autolock.suggestionsActionsHeading
    val suggestionsLookUpHeading: String get() = autolock.suggestionsLookUpHeading
    val suggestionsSettingsHeading: String get() = autolock.suggestionsSettingsHeading
    val suggestionBatteryLevel: String get() = autolock.suggestionBatteryLevel
    val suggestionRange: String get() = autolock.suggestionRange
    val suggestionOdometer: String get() = autolock.suggestionOdometer
    val suggestionWhereIsMyCar: String get() = autolock.suggestionWhereIsMyCar
    val dragToReorderDesc: String get() = autolock.dragToReorderDesc
    val unnamedDevice: String get() = autolock.unnamedDevice
    val primaryTag: String get() = autolock.primaryTag
    val activeNow: String get() = autolock.activeNow
    val neverSyncedDevice: String get() = autolock.neverSyncedDevice
    val staleSyncCaption: String get() = autolock.staleSyncCaption
    val removeFromSyncedTpl: String get() = autolock.removeFromSyncedTpl
    val thisDeviceLower: String get() = autolock.thisDeviceLower
    val surroundNoPhotosStored: String get() = autolock.surroundNoPhotosStored
    val surroundFetchFailed: String get() = autolock.surroundFetchFailed
    val surroundDialogIntro: String get() = autolock.surroundDialogIntro
    val askCarForPhotos: String get() = autolock.askCarForPhotos
    val askedCarForPhotos: String get() = autolock.askedCarForPhotos
    val surroundRequestFailed: String get() = autolock.surroundRequestFailed
    val surroundRefusedNoteTpl: String get() = autolock.surroundRefusedNoteTpl
    val refreshButton: String get() = autolock.refreshButton
    val surroundNoPhotosOnPhone: String get() = autolock.surroundNoPhotosOnPhone
    val couldntSavePhoto: String get() = autolock.couldntSavePhoto
    val photosWord: String get() = autolock.photosWord
    val surroundPhotoDesc: String get() = autolock.surroundPhotoDesc
    val syncedDevicesGroup: String get() = account.syncedDevicesGroup
    val signWatchInTpl: String get() = account.signWatchInTpl
    val watchNameFallback: String get() = account.watchNameFallback
    val watchSignedInTpl: String get() = account.watchSignedInTpl
    val thisPhone: String get() = account.thisPhone
    val phonesCountOne: String get() = account.phonesCountOne
    val phonesCountMany: String get() = account.phonesCountMany
    val isPrimaryTpl: String get() = account.isPrimaryTpl
    val watchSignedInDetail: String get() = account.watchSignedInDetail
    val watchConnectedDetail: String get() = account.watchConnectedDetail
    val signWatchInButton: String get() = account.signWatchInButton
    val signWatchInCaption: String get() = account.signWatchInCaption
    val connectsToTpl: String get() = account.connectsToTpl
    val removeDeviceTpl: String get() = account.removeDeviceTpl
    val thisWatch: String get() = account.thisWatch
    val removedEverywhere: String get() = account.removedEverywhere
    val removeButton: String get() = account.removeButton
    val keepButton: String get() = account.keepButton
    val renameDeviceTitle: String get() = account.renameDeviceTitle
    val renameDeviceBody: String get() = account.renameDeviceBody
    val deviceNameLabel: String get() = account.deviceNameLabel
    val thisDevice: String get() = account.thisDevice
    val backupSyncTitle: String get() = account.backupSyncTitle
    val syncNotSetUp: String get() = account.syncNotSetUp
    val syncFailed: String get() = account.syncFailed
    val syncedAgoTpl: String get() = account.syncedAgoTpl
    val syncActive: String get() = account.syncActive
    val driveSyncTitle: String get() = account.driveSyncTitle
    val driveSyncCaption: String get() = account.driveSyncCaption
    val setUpAutoSync: String get() = account.setUpAutoSync
    val syncNow: String get() = account.syncNow
    val driveFileGroup: String get() = account.driveFileGroup
    val syncOverLabel: String get() = account.syncOverLabel
    val wifiOnlyOption: String get() = account.wifiOnlyOption
    val anyNetworkOption: String get() = account.anyNetworkOption
    val changeDriveFile: String get() = account.changeDriveFile
    val tapAgainDisable: String get() = account.tapAgainDisable
    val disableSync: String get() = account.disableSync
    val hideDiagnostics: String get() = account.hideDiagnostics
    val lastSyncedRow: String get() = account.lastSyncedRow
    val neverSynced: String get() = account.neverSynced
    val fileIdRow: String get() = account.fileIdRow
    val testSyncAction: String get() = account.testSyncAction
    val pullFromPrimary: String get() = account.pullFromPrimary
    val manualBackupGroup: String get() = account.manualBackupGroup
    val manualBackupDesc: String get() = account.manualBackupDesc
    val exportAction: String get() = account.exportAction
    val restoreAction: String get() = account.restoreAction
    val alertsAllOff: String get() = account.alertsAllOff
    val alertsOnTpl: String get() = account.alertsOnTpl
    val chargingGroup: String get() = account.chargingGroup
    val liveChargingDesc: String get() = account.liveChargingDesc
    val liveNotShowing: String get() = account.liveNotShowing
    val chargeCompleteDesc: String get() = account.chargeCompleteDesc
    val battery12VLow: String get() = account.battery12VLow
    val battery12VLowDesc: String get() = account.battery12VLowDesc
    val tyrePressureWarning: String get() = account.tyrePressureWarning
    val tyrePressureDesc: String get() = account.tyrePressureDesc
    val watchLowBatteryTitle: String get() = account.watchLowBatteryTitle
    val watchLowBatteryDesc: String get() = account.watchLowBatteryDesc
    val carAlertsGroup: String get() = account.carAlertsGroup
    val unlockedOverTpl: String get() = account.unlockedOverTpl
    val minutesBeforeAlerting: String get() = account.minutesBeforeAlerting
    val doorOpenOverTpl: String get() = account.doorOpenOverTpl
    val carLeftRunning: String get() = account.carLeftRunning
    val runningOverTpl: String get() = account.runningOverTpl
    val carStartedTitle: String get() = account.carStartedTitle
    val carStartedDesc: String get() = account.carStartedDesc
    val alertsCadenceNote: String get() = account.alertsCadenceNote
    val serviceDueDesc: String get() = account.serviceDueDesc
    val autolockAlertsTitle: String get() = account.autolockAlertsTitle
    val autolockAlertsDesc: String get() = account.autolockAlertsDesc
    val watcherHideCaption: String get() = account.watcherHideCaption
    val hideWatcherNotification: String get() = account.hideWatcherNotification
    val needsAttentionGroup: String get() = account.needsAttentionGroup
    val attentionBackgroundTitle: String get() = account.attentionBackgroundTitle
    val allowBackgroundActivity: String get() = account.allowBackgroundActivity
    val attentionActivityTitle: String get() = account.attentionActivityTitle
    val allowPhysicalActivity: String get() = account.allowPhysicalActivity
    val attentionAlarmsTitle: String get() = account.attentionAlarmsTitle
    val allowAlarmsReminders: String get() = account.allowAlarmsReminders
    val attentionChipTitle: String get() = account.attentionChipTitle
    val openSystemSettings: String get() = account.openSystemSettings
    val liveUpdateNotShowing: String get() = account.liveUpdateNotShowing
    val troubleshootIntro: String get() = account.troubleshootIntro
    val troubleshootStep1: String get() = account.troubleshootStep1
    val troubleshootStep1Samsung: String get() = account.troubleshootStep1Samsung
    val troubleshootStep2: String get() = account.troubleshootStep2
    val troubleshootStep3: String get() = account.troubleshootStep3
    val troubleshootStep4: String get() = account.troubleshootStep4
    val troubleshootStep5: String get() = account.troubleshootStep5
    val openDeveloperOptions: String get() = account.openDeveloperOptions
    val doorsAndLock: String get() = account.doorsAndLock
    val pebbleWord: String get() = account.pebbleWord
    val healthRow: String get() = account.healthRow
    val sectionRow: String get() = account.sectionRow
    val posFrontLeft: String get() = account.posFrontLeft
    val posFrontRight: String get() = account.posFrontRight
    val posRearLeft: String get() = account.posRearLeft
    val posRearRight: String get() = account.posRearRight
    val doorTpl: String get() = account.doorTpl
    val windowTpl: String get() = account.windowTpl
    val trunkWord: String get() = account.trunkWord
    val hoodWord: String get() = account.hoodWord
    val allClosed: String get() = account.allClosed
    val showOnMap: String get() = account.showOnMap
    val verifyItsYou: String get() = account.verifyItsYou
    val enterYourCode: String get() = account.enterYourCode
    val kiaOtpWhere: String get() = account.kiaOtpWhere
    val emailOption: String get() = account.emailOption
    val textMessageOption: String get() = account.textMessageOption
    val otpTexted: String get() = account.otpTexted
    val otpEmailed: String get() = account.otpEmailed
    val otpCanadaEmailed: String get() = account.otpCanadaEmailed
    val otpCanadaEmailedToTpl: String get() = account.otpCanadaEmailedToTpl
    val codeLabel: String get() = account.codeLabel
    val verifyButton: String get() = account.verifyButton
    val updateOnPlay: String get() = account.updateOnPlay
    val updateInstalling: String get() = account.updateInstalling
    val updateDownloadedReady: String get() = account.updateDownloadedReady
    val updateDownloading: String get() = account.updateDownloading
    val updateReadyDownload: String get() = account.updateReadyDownload
    val updateOnGitHub: String get() = account.updateOnGitHub
    val updateButton: String get() = account.updateButton
    val installNowButton: String get() = account.installNowButton
    val installButton: String get() = account.installButton
    val downloadButton: String get() = account.downloadButton
    val openReleasePage: String get() = account.openReleasePage
    val couldntOpenRelease: String get() = account.couldntOpenRelease
    val laterButton: String get() = account.laterButton
    val releaseNotes: String get() = account.releaseNotes
    val hideDetails: String get() = account.hideDetails
    val detailsButton: String get() = account.detailsButton
    val checkAction: String get() = account.checkAction
    val releasesButton: String get() = account.releasesButton
    val installHelpNoShizuku: String get() = account.installHelpNoShizuku
    val installHelpStep1Tap: String get() = account.installHelpStep1Tap
    val installHelpStep1Open: String get() = account.installHelpStep1Open
    val installHelpStep2: String get() = account.installHelpStep2
    val installSeamlesslyToggle: String get() = account.installSeamlesslyToggle
    val skipsInstallerCaption: String get() = accountExtra.skipsInstallerCaption
    val getShizuku: String get() = accountExtra.getShizuku
    val playReadyTitle: String get() = accountExtra.playReadyTitle
    val playUpToDateTitle: String get() = accountExtra.playUpToDateTitle
    val playHandlesUpdates: String get() = accountExtra.playHandlesUpdates
    val updateInPlayButton: String get() = accountExtra.updateInPlayButton
    val joinTesting: String get() = accountExtra.joinTesting
    val playStoreLink: String get() = accountExtra.playStoreLink
    val googlePlayWord: String get() = accountExtra.googlePlayWord
    val remindMe: String get() = accountExtra.remindMe
    val notNow: String get() = accountExtra.notNow
    val statusInstallingShizuku: String get() = accountExtra.statusInstallingShizuku
    val statusDownloading: String get() = accountExtra.statusDownloading
    val statusDownloadedShizuku: String get() = accountExtra.statusDownloadedShizuku
    val statusDownloadedTapInstall: String get() = accountExtra.statusDownloadedTapInstall
    val statusSeamless: String get() = accountExtra.statusSeamless
    val statusReadyToDownload: String get() = accountExtra.statusReadyToDownload
    val chargersFetchFailed: String get() = accountExtra.chargersFetchFailed
    val chargersNearbyNoteTpl: String get() = accountExtra.chargersNearbyNoteTpl
    val chargersEmptyTpl: String get() = accountExtra.chargersEmptyTpl
    val freeCountTpl: String get() = accountExtra.freeCountTpl
    val upToKwTpl: String get() = accountExtra.upToKwTpl
    val chargePriceFailed: String get() = accountExtra.chargePriceFailed
    val startPaidChargeTitle: String get() = accountExtra.startPaidChargeTitle
    val chargedToTpl: String get() = accountExtra.chargedToTpl
    val spendsMoneyCaption: String get() = accountExtra.spendsMoneyCaption
    val startingLabel: String get() = accountExtra.startingLabel
    val chargeDidntStart: String get() = accountExtra.chargeDidntStart
    val chargingAtTpl: String get() = accountExtra.chargingAtTpl
    val waitingFirstReading: String get() = accountExtra.waitingFirstReading
    val stoppingLabel: String get() = accountExtra.stoppingLabel
    val stopChargeButton: String get() = accountExtra.stopChargeButton
    val chargeDidntStop: String get() = accountExtra.chargeDidntStop
    val surround3dDownloadingModels: String get() = accountExtra.surround3dDownloadingModels
    val surround3dBuildFailed: String get() = accountExtra.surround3dBuildFailed
    val surround3dOutOfMemory: String get() = accountExtra.surround3dOutOfMemory
    val surround3dAskPhotosFirst: String get() = accountExtra.surround3dAskPhotosFirst
    val surround3dModelsNoteTpl: String get() = accountExtra.surround3dModelsNoteTpl
    val downloadAndBuild: String get() = accountExtra.downloadAndBuild
    val building3dView: String get() = accountExtra.building3dView
    val showSimpleView: String get() = accountExtra.showSimpleView
    val showPaintedView: String get() = accountExtra.showPaintedView
    val build3dView: String get() = accountExtra.build3dView
    val surround3dReadingPhotos: String get() = accountExtra.surround3dReadingPhotos
    val surround3dMissingViews: String get() = accountExtra.surround3dMissingViews
    val surround3dWrongSize: String get() = accountExtra.surround3dWrongSize
    val surround3dPaintingFloor: String get() = accountExtra.surround3dPaintingFloor
    val surround3dStitching: String get() = accountExtra.surround3dStitching
    val shortcutShowThese: String get() = accountExtra.shortcutShowThese
    val shortcutSearchSettings: String get() = accountExtra.shortcutSearchSettings
    val shortcutRefreshCar: String get() = accountExtra.shortcutRefreshCar
    val shortcutNextCar: String get() = accountExtra.shortcutNextCar
    val shortcutPreviousCar: String get() = accountExtra.shortcutPreviousCar
    val shortcutGoToCar: String get() = accountExtra.shortcutGoToCar
    val shortcutOpenSettings: String get() = accountExtra.shortcutOpenSettings
    val shortcutLockCar: String get() = accountExtra.shortcutLockCar
    val shortcutUnlockCar: String get() = accountExtra.shortcutUnlockCar
    val shortcutClimate: String get() = accountExtra.shortcutClimate
    val shortcutGoBack: String get() = accountExtra.shortcutGoBack
    val keyboardShortcutsTitle: String get() = accountExtra.keyboardShortcutsTitle
    val showRecentActions: String get() = accountExtra.showRecentActions
    val hideRecentActions: String get() = accountExtra.hideRecentActions
    val sendingLabel: String get() = accountExtra.sendingLabel
    val unknownState: String get() = accountExtra.unknownState
    val unlockAction: String get() = accountExtra.unlockAction
    val lockAction: String get() = accountExtra.lockAction
    val flashLightsDesc: String get() = accountExtra.flashLightsDesc
    val hornLightsDesc: String get() = accountExtra.hornLightsDesc
    val tryAgainButton: String get() = accountExtra.tryAgainButton
    val fullScreenDesc: String get() = accountExtra.fullScreenDesc
    val exitFullScreenDesc: String get() = accountExtra.exitFullScreenDesc
    val yearRow: String get() = accountExtra.yearRow
    val trimRow: String get() = accountExtra.trimRow
    val modelRow: String get() = accountExtra.modelRow
    val aiAnswerTitle: String get() = accountExtra.aiAnswerTitle
    val aiThinking: String get() = accountExtra.aiThinking
    val didYouMean: String get() = accountExtra.didYouMean
    val aiCommandFallbackName: String get() = accountExtra.aiCommandFallbackName
    val aiWorking: String get() = accountExtra.aiWorking
    val runItButton: String get() = accountExtra.runItButton
    val commandFailed: String get() = accountExtra.commandFailed
    val locationDeniedMsg: String get() = accountExtra.locationDeniedMsg
    val setSettingTextTpl: String get() = accountExtra.setSettingTextTpl
    val turnSettingTpl: String get() = accountExtra.turnSettingTpl
    val setSettingToTpl: String get() = accountExtra.setSettingToTpl
    val alreadySetSuffix: String get() = accountExtra.alreadySetSuffix
    val runButton: String get() = accountExtra.runButton
    val applyButton: String get() = accountExtra.applyButton
    val openingAppTpl: String get() = accountExtra.openingAppTpl
    val actionCardTitle: String get() = accountExtra.actionCardTitle
    val whichCarExample: String get() = accountExtra.whichCarExample
    val whichCarTpl: String get() = accountExtra.whichCarTpl
    val setupNotifTitle: String get() = onboardingSetup.setupNotifTitle
    val setupNotifBody: String get() = onboardingSetup.setupNotifBody
    val setupNotifOpenSettings: String get() = onboardingSetup.setupNotifOpenSettings
    val setupNotifTurnOn: String get() = onboardingSetup.setupNotifTurnOn
    val setupBioTitle: String get() = onboardingSetup.setupBioTitle
    val setupBioBody: String get() = onboardingSetup.setupBioBody
    val setupBioTurnOn: String get() = onboardingSetup.setupBioTurnOn
    val setupScreenLockTitle: String get() = onboardingSetup.setupScreenLockTitle
    val setupScreenLockBody: String get() = onboardingSetup.setupScreenLockBody
    val setupSyncTitle: String get() = onboardingSetup.setupSyncTitle
    val setupSyncBodyOn: String get() = onboardingSetup.setupSyncBodyOn
    val setupSyncBodyOff: String get() = onboardingSetup.setupSyncBodyOff
    val setupSyncButton: String get() = onboardingSetup.setupSyncButton
    val bioPromptTitle: String get() = onboardingSetup.bioPromptTitle
    val bioPromptSubtitle: String get() = onboardingSetup.bioPromptSubtitle
    val bioPromptOffTitle: String get() = onboardingSetup.bioPromptOffTitle
    val bioPromptOffSubtitle: String get() = onboardingSetup.bioPromptOffSubtitle
    val bioVerifyFailedStillOn: String get() = onboardingSetup.bioVerifyFailedStillOn
    val bioVerifyFailedNotOn: String get() = onboardingSetup.bioVerifyFailedNotOn
    val tipSwipeTitle: String get() = onboardingSetup.tipSwipeTitle
    val tipSwipeDesc: String get() = onboardingSetup.tipSwipeDesc
    val tipTapTitle: String get() = onboardingSetup.tipTapTitle
    val tipTapDesc: String get() = onboardingSetup.tipTapDesc
    val tipRefreshTitle: String get() = onboardingSetup.tipRefreshTitle
    val tipRefreshDesc: String get() = onboardingSetup.tipRefreshDesc
    val tipKeyboardTitle: String get() = onboardingSetup.tipKeyboardTitle
    val tipKeyboardDesc: String get() = onboardingSetup.tipKeyboardDesc
    val tipTuneTitle: String get() = onboardingSetup.tipTuneTitle
    val tipTuneDesc: String get() = onboardingSetup.tipTuneDesc
    val restoreTitle: String get() = onboardingSetup.restoreTitle
    val restoreBody: String get() = onboardingSetup.restoreBody
    val restoreButton: String get() = onboardingSetup.restoreButton
    val restoreNewHere: String get() = onboardingSetup.restoreNewHere
    val lookBothInSettings: String get() = onboardingSetup.lookBothInSettings
    val alertsLiveTitle: String get() = onboardingSetup.alertsLiveTitle
    val alertsLiveDesc: String get() = onboardingSetup.alertsLiveDesc
    val alertsChargeComplete: String get() = onboardingSetup.alertsChargeComplete
    val alertsLeftUnlocked: String get() = onboardingSetup.alertsLeftUnlocked
    val alertsDoorOpen: String get() = onboardingSetup.alertsDoorOpen
    val alertsServiceDue: String get() = onboardingSetup.alertsServiceDue
    val watchCaption: String get() = onboardingSetup.watchCaption
    val watchButton: String get() = onboardingSetup.watchButton
    val watchNoWatch: String get() = onboardingSetup.watchNoWatch
    val chipOn: String get() = onboardingSetup.chipOn
    val chipRequired: String get() = onboardingSetup.chipRequired
    val demoChargeTitle: String get() = onboardingSetup.demoChargeTitle
    val featureAutolockDesc: String get() = onboardingSetup.featureAutolockDesc
    val featureLiveDesc: String get() = onboardingSetup.featureLiveDesc
    val justAskTitle: String get() = onboardingSetup.justAskTitle
    val justAskDesc: String get() = onboardingSetup.justAskDesc
    val syncDriveTitle: String get() = onboardingSetup.syncDriveTitle
    val syncDriveDesc: String get() = onboardingSetup.syncDriveDesc
    val passwordStaysTitle: String get() = onboardingSetup.passwordStaysTitle
    val passwordStaysDesc: String get() = onboardingSetup.passwordStaysDesc
    val aiSummariesTitle: String get() = onboardingSetup.aiSummariesTitle
    val aiSummariesDesc: String get() = onboardingSetup.aiSummariesDesc
    val restoreCardTitle: String get() = onboardingDeck.restoreCardTitle
    val restoreCardSummary: String get() = onboardingDeck.restoreCardSummary
    val setupCardTitle: String get() = onboardingDeck.setupCardTitle
    val setupCardSummary: String get() = onboardingDeck.setupCardSummary
    val lookCardTitle: String get() = onboardingDeck.lookCardTitle
    val lookCardSummary: String get() = onboardingDeck.lookCardSummary
    val alertsCardTitle: String get() = onboardingDeck.alertsCardTitle
    val alertsCardSummary: String get() = onboardingDeck.alertsCardSummary
    val watchCardTitle: String get() = onboardingDeck.watchCardTitle
    val watchCardSummary: String get() = onboardingDeck.watchCardSummary
    val yourCar: String get() = onboardingDeck.yourCar
    val powertrainSuffix: String get() = onboardingDeck.powertrainSuffix
    val powertrainSummaryNew: String get() = onboardingDeck.powertrainSummaryNew
    val powertrainSummary: String get() = onboardingDeck.powertrainSummary
    val carStepSummary: String get() = onboardingDeck.carStepSummary
    val surroundSuffix: String get() = onboardingDeck.surroundSuffix
    val surroundSummary: String get() = onboardingDeck.surroundSummary
    val climateSuffix: String get() = onboardingDeck.climateSuffix
    val climateSummary: String get() = onboardingDeck.climateSummary
    val tipsCardTitle: String get() = onboardingDeck.tipsCardTitle
    val tipsCardSummary: String get() = onboardingDeck.tipsCardSummary
    val featuresCardTitle: String get() = onboardingDeck.featuresCardTitle
    val featuresCardSummary: String get() = onboardingDeck.featuresCardSummary
    val driveTitle: String get() = dialogs.driveTitle
    val driveBody: String get() = dialogs.driveBody
    val driveOpenTitle: String get() = dialogs.driveOpenTitle
    val driveOpenSubtitle: String get() = dialogs.driveOpenSubtitle
    val driveWarnText: String get() = dialogs.driveWarnText
    val driveStartNew: String get() = dialogs.driveStartNew
    val driveReplaces: String get() = dialogs.driveReplaces
    val driveSaveToDrive: String get() = dialogs.driveSaveToDrive
    val driveStartFresh: String get() = dialogs.driveStartFresh
    val cancel: String get() = dialogs.cancel
    val setupWatchTitle: String get() = dialogs.setupWatchTitle
    val watchPlayBody: String get() = dialogs.watchPlayBody
    val watchPlayHowTo: String get() = dialogs.watchPlayHowTo
    val close: String get() = dialogs.close
    val yourWatch: String get() = dialogs.yourWatch
    val watchConnectedTpl: String get() = dialogs.watchConnectedTpl
    val watchSideloadIntroTpl: String get() = dialogs.watchSideloadIntroTpl
    val watchStep1: String get() = dialogs.watchStep1
    val watchStep2: String get() = dialogs.watchStep2
    val watchStep3: String get() = dialogs.watchStep3
    val watchStep4: String get() = dialogs.watchStep4
    val watchTickAllThree: String get() = dialogs.watchTickAllThree
    val watchCheckWifi: String get() = dialogs.watchCheckWifi
    val watchCheckDebug: String get() = dialogs.watchCheckDebug
    val watchCheckPair: String get() = dialogs.watchCheckPair
    val watchPairOpen: String get() = dialogs.watchPairOpen
    val watchFieldIp: String get() = dialogs.watchFieldIp
    val watchFieldPairingPort: String get() = dialogs.watchFieldPairingPort
    val watchFieldPairingCode: String get() = dialogs.watchFieldPairingCode
    val watchPairCodeHint: String get() = dialogs.watchPairCodeHint
    val watchInstallBackBody: String get() = dialogs.watchInstallBackBody
    val watchFieldConnectionPort: String get() = dialogs.watchFieldConnectionPort
    val watchDownloadFailedTpl: String get() = dialogs.watchDownloadFailedTpl
    val watchFetching: String get() = dialogs.watchFetching
    val watchInstallKeepOpen: String get() = dialogs.watchInstallKeepOpen
    val watchDoneInstalledTpl: String get() = dialogs.watchDoneInstalledTpl
    val watchDoneSecurityNote: String get() = dialogs.watchDoneSecurityNote
    val watchSendToWatch: String get() = dialogs.watchSendToWatch
    val watchPairButton: String get() = dialogs.watchPairButton
    val watchInstallButton: String get() = dialogs.watchInstallButton
    val watchStatusPairing: String get() = dialogs.watchStatusPairing
    val watchStatusConnecting: String get() = dialogs.watchStatusConnecting
    val watchStatusInstalling: String get() = dialogs.watchStatusInstalling
    val watchStatusTurningOff: String get() = dialogs.watchStatusTurningOff
    val somethingWrong: String get() = dialogs.somethingWrong
    val crashTitle: String get() = dialogs.crashTitle
    val restartBloo: String get() = dialogs.restartBloo
    val updateGroupTitle: String get() = dialogs.updateGroupTitle
    val playKeepsUpdatedText: String get() = dialogs.playKeepsUpdatedText
    val grabFreshBuildText: String get() = dialogs.grabFreshBuildText
    val checkingEllipsis: String get() = dialogs.checkingEllipsis
    val crashAlreadyLatest: String get() = dialogs.crashAlreadyLatest
    val couldNotCheckJustNow: String get() = dialogs.couldNotCheckJustNow
    val couldNotReachGitHubShort: String get() = dialogs.couldNotReachGitHubShort
    val installingEllipsis: String get() = dialogs.installingEllipsis
    val installerOpenFailedLong: String get() = dialogs.installerOpenFailedLong
    val openingInstallerEllipsis: String get() = dialogs.openingInstallerEllipsis
    val buildAvailableTpl: String get() = dialogs.buildAvailableTpl
    val downloadBuildTpl: String get() = dialogs.downloadBuildTpl
    val noDirectDownloadText: String get() = dialogs.noDirectDownloadText
    val openGitHubInstead: String get() = dialogs.openGitHubInstead
    val crashReportGroup: String get() = dialogs.crashReportGroup
    val copyAndSendText: String get() = dialogs.copyAndSendText
    val copyWord: String get() = dialogs.copyWord
    val downloadFailedMsg: String get() = dialogs.downloadFailedMsg
    val installedReopenMsg: String get() = dialogs.installedReopenMsg
    val downloadingWord: String get() = dialogs.downloadingWord
    val pebbleAi: String get() = pebbleCore.pebbleAi
    val pebbleClimate: String get() = pebbleCore.pebbleClimate
    val pebbleDiagnostics: String get() = pebbleCore.pebbleDiagnostics
    val pebbleCharge: String get() = pebbleCore.pebbleCharge
    val pebbleFuel: String get() = pebbleCore.pebbleFuel
    val pebbleCarInfo: String get() = pebbleCore.pebbleCarInfo
    val pebbleLocation: String get() = pebbleCore.pebbleLocation
    val pebbleTrips: String get() = pebbleCore.pebbleTrips
    val loading: String get() = pebbleCore.loading
    val noRecentTrips: String get() = pebbleCore.noRecentTrips
    val recentCountTpl: String get() = pebbleCore.recentCountTpl
    val fetchingHistory: String get() = pebbleCore.fetchingHistory
    val noTripData: String get() = pebbleCore.noTripData
    val noRecentTripsBody: String get() = pebbleCore.noRecentTripsBody
    val statTime: String get() = pebbleCore.statTime
    val statIdle: String get() = pebbleCore.statIdle
    val statAvg: String get() = pebbleCore.statAvg
    val statMax: String get() = pebbleCore.statMax
    val statUsed: String get() = pebbleCore.statUsed
    val statRegen: String get() = pebbleCore.statRegen
    val on: String get() = pebbleCore.on
    val off: String get() = pebbleCore.off
    val open: String get() = pebbleCore.open
    val unlockedWhileParked: String get() = pebbleCore.unlockedWhileParked
    val statDoors: String get() = pebbleCore.statDoors
    val statRange: String get() = pebbleCore.statRange
    val statOdometer: String get() = pebbleCore.statOdometer
    val sectionStatus: String get() = pebbleCore.sectionStatus
    val rowEngine: String get() = pebbleCore.rowEngine
    val rowDoorsOpen: String get() = pebbleCore.rowDoorsOpen
    val rowWindowsOpen: String get() = pebbleCore.rowWindowsOpen
    val rowTrunk: String get() = pebbleCore.rowTrunk
    val rowHood: String get() = pebbleCore.rowHood
    val rowAccessoryPower: String get() = pebbleCore.rowAccessoryPower
    val rowRunning: String get() = pebbleCore.rowRunning
    val rowDefrost: String get() = pebbleCore.rowDefrost
    val rowSetpoint: String get() = pebbleCore.rowSetpoint
    val rowSteeringWheelHeat: String get() = pebbleCore.rowSteeringWheelHeat
    val rowMirrorHeat: String get() = pebbleCore.rowMirrorHeat
    val rowRearDefroster: String get() = pebbleCore.rowRearDefroster
    val sectionBatteryCharging: String get() = pebbleCore.sectionBatteryCharging
    val section12v: String get() = pebbleCore.section12v
    val rowTimeToFull: String get() = pebbleCore.rowTimeToFull
    val rowCharger: String get() = pebbleCore.rowCharger
    val rowChargeLimit: String get() = pebbleCore.rowChargeLimit
    val rowParkedAt: String get() = pebbleCore.rowParkedAt
    val rowLastRefreshed: String get() = pebbleCore.rowLastRefreshed
    val sectionServiceIdentity: String get() = pebbleCore.sectionServiceIdentity
    val rowVin: String get() = pebbleCore.rowVin
    val rowLicencePlate: String get() = pebbleCore.rowLicencePlate
    val rowLastServiceAt: String get() = pebbleCore.rowLastServiceAt
    val rowNextServiceDue: String get() = pebbleCore.rowNextServiceDue
    val serviceToGoTpl: String get() = pebbleCore.serviceToGoTpl
    val serviceOverdueTpl: String get() = pebbleCore.serviceOverdueTpl
    val serviceSetInSettings: String get() = pebbleCore.serviceSetInSettings
    val ownersSectionTpl: String get() = pebbleCore.ownersSectionTpl
    val locked: String get() = pebbleCore.locked
    val unlocked: String get() = pebbleCore.unlocked
    val openTpl: String get() = pebbleCore.openTpl
    val windowsOpenTpl: String get() = pebbleCore.windowsOpenTpl
    val trunkOpen: String get() = pebbleCore.trunkOpen
    val hoodOpen: String get() = pebbleCore.hoodOpen
    val tirePressure: String get() = pebbleCore.tirePressure
    val warning: String get() = pebbleCore.warning
    val ok: String get() = pebbleCore.ok
    val tireFrontLeft: String get() = pebbleCore.tireFrontLeft
    val tireFrontRight: String get() = pebbleCore.tireFrontRight
    val tireRearLeft: String get() = pebbleCore.tireRearLeft
    val tireRearRight: String get() = pebbleCore.tireRearRight
    val driveBattery: String get() = pebbleCore.driveBattery
    val climateSetpoint: String get() = pebbleCore.climateSetpoint
    val lowFuel: String get() = pebbleCore.lowFuel
    val washerFluid: String get() = pebbleCore.washerFluid
    val low: String get() = pebbleCore.low
    val brakeFluid: String get() = pebbleCore.brakeFluid
    val check: String get() = pebbleCore.check
    val keyFobBattery: String get() = pebbleCore.keyFobBattery
    val keyFob: String get() = pebbleCore.keyFob
    val seatHeatVentActive: String get() = pebbleCore.seatHeatVentActive
    val plug: String get() = pebbleCore.plug
    val lockRow: String get() = pebbleCore.lockRow
    val carUnlockedParked: String get() = pebbleCore.carUnlockedParked
    val noData: String get() = pebbleCore.noData
    val allSystemsOk: String get() = pebbleCore.allSystemsOk
    val oneIssue: String get() = pebbleCore.oneIssue
    val issuesTpl: String get() = pebbleCore.issuesTpl
    val diagWarningTitle: String get() = pebbleCore.diagWarningTitle
    val noDiagnosticsYet: String get() = pebbleCore.noDiagnosticsYet
    val issueTirePressure: String get() = pebbleCore.issueTirePressure
    val issueLowFuel: String get() = pebbleCore.issueLowFuel
    val issueWasherLow: String get() = pebbleCore.issueWasherLow
    val issueBrakeFluid: String get() = pebbleCore.issueBrakeFluid
    val issueKeyFobLow: String get() = pebbleCore.issueKeyFobLow
    val diagSectionTires: String get() = pebbleCore.diagSectionTires
    val diagSectionDoorsAlerts: String get() = pebbleCore.diagSectionDoorsAlerts
    val diagSectionFluidsKey: String get() = pebbleCore.diagSectionFluidsKey
    val diagSectionBatteryRange: String get() = pebbleCore.diagSectionBatteryRange
    val diagSectionClimateComfort: String get() = pebbleCore.diagSectionClimateComfort
    val fromTheCar: String get() = pebbleCore.fromTheCar
    val yes: String get() = pebbleCore.yes
    val no: String get() = pebbleCore.no
    val seatDriver: String get() = pebbleCore.seatDriver
    val seatPassenger: String get() = pebbleCore.seatPassenger
    val seatRearLeft: String get() = pebbleCore.seatRearLeft
    val seatRearRight: String get() = pebbleCore.seatRearRight

    val fetchingLiveStatus: String get() = pebbleCore.fetchingLiveStatus
    val noStatusYet: String get() = pebbleCore.noStatusYet
    val ownersAppTpl: String get() = pebbleActions.ownersAppTpl
    val ownersSite: String get() = pebbleActions.ownersSite
    val carStore: String get() = pebbleActions.carStore
    val chargingHistory: String get() = pebbleActions.chargingHistory
    val chargersNearby: String get() = pebbleActions.chargersNearby
    val planTrip: String get() = pebbleActions.planTrip
    val chargeLimits: String get() = pebbleActions.chargeLimits
    val openChargePort: String get() = pebbleActions.openChargePort
    val closeChargePort: String get() = pebbleActions.closeChargePort
    val preconditionBattery: String get() = pebbleActions.preconditionBattery
    val stopPreconditioning: String get() = pebbleActions.stopPreconditioning
    val surroundView: String get() = pebbleActions.surroundView
    val surroundRefused: String get() = pebbleActions.surroundRefused
    val surround3d: String get() = pebbleActions.surround3d
    val scheduleService: String get() = pebbleActions.scheduleService
    val manuals: String get() = pebbleActions.manuals
    val findDealer: String get() = pebbleActions.findDealer
    val findRetailer: String get() = pebbleActions.findRetailer
    val roadside: String get() = pebbleActions.roadside
    val digitalKey: String get() = pebbleActions.digitalKey
    val ownerGroupAppAccount: String get() = pebbleActions.ownerGroupAppAccount
    val ownerGroupService: String get() = pebbleActions.ownerGroupService
    val ownerGroupDigitalKey: String get() = pebbleActions.ownerGroupDigitalKey
    val onRunning: String get() = pebbleActions.onRunning
    val start: String get() = pebbleActions.start
    val stop: String get() = pebbleActions.stop
    val climateEngineWarn: String get() = pebbleActions.climateEngineWarn
    val aiSummarizing: String get() = pebbleActions.aiSummarizing
    val aiSummaryReady: String get() = pebbleActions.aiSummaryReady
    val aiOnDemand: String get() = pebbleActions.aiOnDemand
    val summarize: String get() = pebbleActions.summarize
    val aiBody: String get() = pebbleActions.aiBody
    val aiReflectsTpl: String get() = pebbleActions.aiReflectsTpl
    val charging: String get() = pebbleActions.charging
    val pluggedIdle: String get() = pebbleActions.pluggedIdle
    val notPlugged: String get() = pebbleActions.notPlugged
    val unavailableRunning: String get() = pebbleActions.unavailableRunning
    val acHomeLimit: String get() = pebbleActions.acHomeLimit
    val dcFastLimit: String get() = pebbleActions.dcFastLimit
    val fuelLevel: String get() = pebbleActions.fuelLevel
    val rangeDte: String get() = pebbleActions.rangeDte
    val noFuelData: String get() = pebbleActions.noFuelData
    val set: String get() = pebbleActions.set
    val chargeLimitDescTpl: String get() = pebbleActions.chargeLimitDescTpl
    val increaseBy10: String get() = pebbleActions.increaseBy10
    val locate: String get() = pebbleActions.locate
    val locationOffToast: String get() = pebbleActions.locationOffToast
    val located: String get() = pebbleActions.located
    val notLocatedYet: String get() = pebbleActions.notLocatedYet
    val tapLocateTpl: String get() = pebbleActions.tapLocateTpl
    val mapOfCarTpl: String get() = pebbleActions.mapOfCarTpl
    val expand: String get() = pebbleActions.expand
    val openInMaps: String get() = pebbleActions.openInMaps
    val rowDistance: String get() = pebbleActions.rowDistance
    val atTheCar: String get() = pebbleActions.atTheCar
    val climateCantStartRunning: String get() = pebbleActions.climateCantStartRunning
    val climateOnAtCarReadOnly: String get() = pebbleActions.climateOnAtCarReadOnly
    val setTo: String get() = pebbleActions.setTo
    val driverSeat: String get() = pebbleActions.driverSeat
    val passengerSeat: String get() = pebbleActions.passengerSeat
    val rearLeftSeat: String get() = pebbleActions.rearLeftSeat
    val rearRightSeat: String get() = pebbleActions.rearRightSeat
    val smartClimate: String get() = pebbleActions.smartClimate
    val stopClimate: String get() = pebbleActions.stopClimate
    val outsideTpl: String get() = pebbleActions.outsideTpl
    val startSmartClimate: String get() = pebbleActions.startSmartClimate
    val colder: String get() = pebbleActions.colder
    val hotter: String get() = pebbleActions.hotter
    val startAtTpl: String get() = pebbleActions.startAtTpl
    val whyBtn: String get() = pebbleActions.whyBtn
    val hideWhy: String get() = pebbleActions.hideWhy
    val nameLabel: String get() = pebbleActions.nameLabel
    val save: String get() = pebbleActions.save
    val presetWord: String get() = pebbleActions.presetWord
    val runsFor: String get() = pebbleActions.runsFor
    val minutesTpl: String get() = pebbleActions.minutesTpl
    val steeringWheel: String get() = pebbleActions.steeringWheel
    val rearLeft: String get() = pebbleActions.rearLeft
    val rearRight: String get() = pebbleActions.rearRight
    val nothingElseOn: String get() = pebbleActions.nothingElseOn
    val seatHighCool: String get() = pebbleActions.seatHighCool
    val seatMedCool: String get() = pebbleActions.seatMedCool
    val seatLowCool: String get() = pebbleActions.seatLowCool
    val seatLowHeat: String get() = pebbleActions.seatLowHeat
    val seatMedHeat: String get() = pebbleActions.seatMedHeat
    val seatHighHeat: String get() = pebbleActions.seatHighHeat
    val sliderCool: String get() = pebbleActions.sliderCool
    val sliderHeat: String get() = pebbleActions.sliderHeat
    val temperature: String get() = pebbleActions.temperature
    val durationLabel: String get() = pebbleActions.durationLabel
    val seatTemperatures: String get() = pebbleActions.seatTemperatures
    val ventilatedSeatsAddCooling: String get() = pebbleActions.ventilatedSeatsAddCooling
    val saveAsPreset: String get() = pebbleActions.saveAsPreset
    val presetsLabel: String get() = pebbleActions.presetsLabel
    val editPreset: String get() = pebbleActions.editPreset
    val editTpl: String get() = pebbleActions.editTpl
    val deleteTpl: String get() = pebbleActions.deleteTpl
    val confirmDeleteTpl: String get() = pebbleActions.confirmDeleteTpl
    val lowerTpl: String get() = pebbleActions.lowerTpl
    val raiseTpl: String get() = pebbleActions.raiseTpl
    val valueWord: String get() = pebbleActions.valueWord
    val wheelLow: String get() = pebbleActions.wheelLow
    val wheelHigh: String get() = pebbleActions.wheelHigh
    val nextHours: String get() = pebbleActions.nextHours
    val nowLabel: String get() = pebbleActions.nowLabel
    val amMarker: String get() = pebbleActions.amMarker
    val pmMarker: String get() = pebbleActions.pmMarker
    val feelsLikeRow: String get() = pebbleActions.feelsLikeRow
    val highLowRow: String get() = pebbleActions.highLowRow
    val humidityRow: String get() = pebbleActions.humidityRow
    val windRow: String get() = pebbleActions.windRow
    val thisWeek: String get() = pebbleActions.thisWeek
    val todayLabel: String get() = pebbleActions.todayLabel
    val hereAndAtTheCar: String get() = pebbleActions.hereAndAtTheCar
    val carLocationSubtitle: String get() = pebbleActions.carLocationSubtitle
    val yourLocation: String get() = pebbleActions.yourLocation
    val dcFastChargeLabel: String get() = pebbleActions.dcFastChargeLabel
    val acHomeChargeLabel: String get() = pebbleActions.acHomeChargeLabel
    val setLimitsButton: String get() = pebbleActions.setLimitsButton
    val chargeLimitsSetOnlyNote: String get() = pebbleActions.chargeLimitsSetOnlyNote
    val carStoreNote: String get() = pebbleActions.carStoreNote
    val carStoreOpenError: String get() = pebbleActions.carStoreOpenError
    val unlockBlooSubtitle: String get() = pebbleActions.unlockBlooSubtitle
}

// Flat accessors: every string also reads as `strings.<field>` regardless of its group.

/**
 * Every shipped language record, by language. Adding a language is: one new file (a translated
 * copy of StringsEn.kt), one [Language] case, and one entry here. SYSTEM has no record of its
 * own (resolveLanguage picks a concrete one first) and falls back to English.
 */
private val languageRecords: Map<Language, BlooStrings> = mapOf(
    Language.ENGLISH to StringsEn,
    Language.SPANISH to StringsEs,
    Language.FRENCH to StringsFr,
    Language.PORTUGUESE to StringsPt,
    Language.HINDI to StringsHi,
    Language.ARABIC to StringsAr,
    Language.CHINESE to StringsZh,
)

/** The strings for a resolved [language]. */
fun stringsFor(language: Language): BlooStrings = languageRecords[language] ?: StringsEn

/** The active language's strings, provided once at the app root. */
val LocalBlooStrings = androidx.compose.runtime.staticCompositionLocalOf { StringsEn }

/**
 * The shared command runner's canonical failure sentences (shared module, so they stay English
 * data), mapped to the active language for display. Unknown messages pass through unchanged.
 */
fun commandFailureText(message: String?, strings: BlooStrings): String? = when (commandFailureOf(message)) {
    CommandFailure.ALREADY_SENDING -> strings.cmdAlreadySending
    CommandFailure.NO_ANSWER -> strings.cmdNoAnswer
    CommandFailure.CAR_NOT_FOUND -> strings.cmdCarNotFound
    CommandFailure.UNKNOWN_ACTION -> strings.cmdUnknownAction
    CommandFailure.COULDNT_REFRESH -> strings.cmdCouldntRefresh
    null -> message
}
