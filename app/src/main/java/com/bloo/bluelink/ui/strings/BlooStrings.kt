package com.bloo.bluelink.ui.strings

/**
 * Every user-visible string lives in ONE [BlooStrings] record per language: English is the
 * default, Spanish ships alongside, and the setting picks which record the UI reads through
 * [LocalBlooStrings]. Adding a language is one more record plus one [Language] case; migrating
 * a screen is swapping its literals for the record's fields. The welcome flow and the language
 * selector itself are migrated; the rest of the app follows screen by screen.
 */

/** A language the app can speak. [SYSTEM] follows the device locale (Spanish devices get Spanish). */
enum class Language(val prefValue: String) {
    SYSTEM("system"),
    ENGLISH("en"),
    SPANISH("es");

    companion object {
        fun fromPref(value: String?): Language = entries.firstOrNull { it.prefValue == value } ?: SYSTEM
    }
}

/** Resolves a stored preference to the language to speak, given the device's language tag. */
fun resolveLanguage(preference: String, systemLanguage: String): Language = when (preference) {
    Language.ENGLISH.prefValue -> Language.ENGLISH
    Language.SPANISH.prefValue -> Language.SPANISH
    else -> if (systemLanguage.startsWith("es")) Language.SPANISH else Language.ENGLISH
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
    val reauthText: String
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
    val creditHazeDesc: String,
    val creditAutoLockDesc: String,
    val creditComposeDesc: String,
    val creditKotlinDesc: String,
    val creditSerializationDesc: String,
    val creditOkHttpDesc: String,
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
    val chargeRefreshFailed: String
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
    val cmdCouldntRefresh: String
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
    val liveChargeChannelDesc: String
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
    val somethingWrong: String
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
    val creditHazeDesc: String get() = settings.creditHazeDesc
    val creditAutoLockDesc: String get() = settings.creditAutoLockDesc
    val creditComposeDesc: String get() = settings.creditComposeDesc
    val creditKotlinDesc: String get() = settings.creditKotlinDesc
    val creditSerializationDesc: String get() = settings.creditSerializationDesc
    val creditOkHttpDesc: String get() = settings.creditOkHttpDesc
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
    val accountsTitle: String get() = panels.accountsTitle
    val noAccountsStatus: String get() = panels.noAccountsStatus
    val oneAccountStatus: String get() = panels.oneAccountStatus
    val accountsCountTpl: String get() = panels.accountsCountTpl
    val notSignedIn: String get() = panels.notSignedIn
    val signInButton: String get() = panels.signInButton
    val wrongPinCaption: String get() = panels.wrongPinCaption
    val updatePinAction: String get() = panels.updatePinAction
    val tapAgainConfirm: String get() = panels.tapAgainConfirm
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

val StringsEn = BlooStrings(
    core = CoreStrings(
        welcomeTitle = "Welcome to Bloo",
        welcomeSubtitle = "Lock, climate and charge for your car.",
        tipLiveStatusTitle = "Live status",
        tipLiveStatusDesc = "Charge, range, locks and trips, from the car.",
        tipClimateTitle = "Remote climate",
        tipClimateDesc = "Start climate with a preset or smart climate.",
        tipLockTitle = "Lock and unlock",
        tipLockDesc = "Lock, unlock and check doors from anywhere.",
        tipFindTitle = "Find your car",
        tipFindDesc = "A map with your car and your phone.",
        tipWidgetsTitle = "Widgets and a watch",
        tipWidgetsDesc = "Home-screen widgets and a Wear OS watch.",
        tipCarsTitle = "Several cars",
        tipCarsDesc = "Several accounts, every car in one place.",
        nextDismiss = "Dismiss",
        nextDone = "Done",
        nextEnter = "Enter Bloo",
        nextGetStarted = "Get started",
        nextNext = "Next",
        languageTitle = "Language",
        languageSystem = "System",
        noSavedSignIn = "No saved sign-in yet.",
        bluelinkEmail = "Bluelink email",
        genesisEmail = "Genesis account email",
        kiaConnectEmail = "Kia Connect email",
        regionUS = "United States",
        regionCA = "Canada",
        regionEU = "Europe",
        unlockFingerprint = "Unlock with fingerprint",
        passwordLabel = "Password",
        servicePin = "Service PIN",
        servicePinOptional = "Service PIN (optional)",
        servicePinCaption = "Only needed for remote commands. Leave blank if unsure.",
        signInToTpl = "Sign in to %1\$s",
        forgotPassword = "Forgot password?",
        savedSignIn = "Saved sign-in",
        copyLogs = "Copy logs",
        blooReport = "Bloo report",
        logsCopied = "Logs copied",
        logsCopiedShort = "Logs copied, shortened to fit",
        checking = "Checking…",
        updateAvailable = "Update available",
        checkForUpdates = "Check for updates",
        privacyTitle = "Your password never leaves this phone, except to sign in",
        privacyCaptionTpl = "Your password and service PIN are encrypted on this phone. Only %1\$s gets them, to sign in and send commands.",
        yourManufacturer = "your manufacturer",
        readPrivacyPolicy = "Read the privacy policy",
        openInBrowser = "Open in browser",
        privacyPolicyTitle = "Privacy policy",
        reauthChannelName = "Sign in after restart",
        reauthChannelDesc = "Asks you to sign in to Bloo after your phone restarts.",
        reauthTitle = "Sign in to Bloo",
        reauthText = "Your phone restarted. Open Bloo to sign in.",
    ),
    onboardingSetup = OnboardingSetupStrings(
        setupNotifTitle = "Notifications",
        setupNotifBody = "Charge status, car alerts and app updates need this.",
        setupNotifOpenSettings = "Open notification settings",
        setupNotifTurnOn = "Turn on notifications",
        setupBioTitle = "Biometric lock",
        setupBioBody = "Require your biometrics to open Bloo.",
        setupBioTurnOn = "Turn on biometric lock",
        setupScreenLockTitle = "Screen lock",
        setupScreenLockBody = "Set a screen lock on your phone. Bloo uses it.",
        setupSyncTitle = "Sync across devices",
        setupSyncBodyOn = "Settings and photos back up to Google Drive.",
        setupSyncBodyOff = "Keep settings and photos the same on every device.",
        setupSyncButton = "Set up Drive sync",
        bioPromptTitle = "Enable app lock",
        bioPromptSubtitle = "Confirm to require your phone's lock when opening Bloo",
        bioPromptOffTitle = "Turn off app lock",
        bioPromptOffSubtitle = "Confirm to stop requiring it",
        bioVerifyFailedStillOn = "Couldn't verify it's you. The lock is still on.",
        bioVerifyFailedNotOn = "Couldn't verify it's you. The lock wasn't turned on.",
        tipSwipeTitle = "Swipe between cars",
        tipSwipeDesc = "Swipe the top row or hero card to change cars.",
        tipTapTitle = "Tap to expand, hold to reorder",
        tipTapDesc = "Tap a pebble for details. Hold to rearrange.",
        tipRefreshTitle = "Hold to refresh",
        tipRefreshDesc = "Hold refresh to pull the latest status.",
        tipKeyboardTitle = "Keyboard shortcuts",
        tipKeyboardDesc = "Ctrl + / lists keyboard shortcuts.",
        tipTuneTitle = "Tune it anytime",
        tipTuneDesc = "Car setup is in Settings, per car.",
        restoreTitle = "Restore from sync",
        restoreBody = "From another device? Pick its sync file.",
        restoreButton = "Choose sync file",
        restoreNewHere = "New here? Tap Next to set up fresh.",
        lookBothInSettings = "Both live in Settings as well.",
        alertsLiveTitle = "Live charging updates",
        alertsLiveDesc = "Progress and a Stop button while a car charges.",
        alertsChargeComplete = "Charge complete",
        alertsLeftUnlocked = "Left unlocked",
        alertsDoorOpen = "Door left open",
        alertsServiceDue = "Service due",
        watchCaption = "Got a Wear OS watch? Bloo has a watch app with quick actions and a Tile.",
        watchButton = "Set up your watch",
        watchNoWatch = "No watch? Swipe on. Set one up later in Settings.",
        chipOn = "On",
        chipRequired = "Required",
        demoChargeTitle = "Charge",
        featureAutolockDesc = "Locks your car when you walk away. Per car in Settings.",
        featureLiveDesc = "Follow an EV's charge from the notification shade.",
        justAskTitle = "Just ask",
        justAskDesc = "Search \"lock my car\" or \"start climate at 70\" and run it from the bar",
        syncDriveTitle = "Sync through your Drive",
        syncDriveDesc = "Settings follow you to your phones, via Google Drive.",
        passwordStaysTitle = "Your password stays on the phone",
        passwordStaysDesc = "Encrypted on this phone. Bloo has no server.",
        aiSummariesTitle = "On-device AI summaries",
        aiSummariesDesc = "Status summaries, made on your phone.",
    ),
    onboardingDeck = OnboardingDeckStrings(
        restoreCardTitle = "Restore a setup",
        restoreCardSummary = "Bring in everything from another device, or skip it.",
        setupCardTitle = "Quick setup",
        setupCardSummary = "Notifications, and a lock on the app.",
        lookCardTitle = "Look and feel",
        lookCardSummary = "Theme, and the units distances use.",
        alertsCardTitle = "What to tell you",
        alertsCardSummary = "Which alerts reach you.",
        watchCardTitle = "Your watch",
        watchCardSummary = "Quick actions, a Tile and notifications on your wrist.",
        yourCar = "Your car",
        powertrainSuffix = ": what powers it",
        powertrainSummaryNew = "A new car. Gas, hybrid, plug-in or electric?",
        powertrainSummary = "Gas, hybrid, plug-in or electric?",
        surroundSuffix = ": surround view",
        surroundSummary = "Which cars show the 360 camera photos: limited trims, every car, or none.",
        climateSuffix = ": seats and climate",
        climateSummary = "Which seats heat or cool, and whether the wheel does.",
        tipsCardTitle = "Getting around",
        tipsCardSummary = "The gestures worth knowing.",
        featuresCardTitle = "More Bloo can do",
        featuresCardSummary = "Things Bloo can do that you have not met yet.",
    ),
    dialogs = DialogStrings(
        driveTitle = "Google Drive sync",
        driveBody = "Sync settings through one Drive file.",
        driveOpenTitle = "Open from Drive",
        driveOpenSubtitle = "Use the file another device already set up.",
        driveWarnText = "Other devices stop syncing with this one.",
        driveStartNew = "Start a new file",
        driveReplaces = "Replaces the shared file.",
        driveSaveToDrive = "Save to Drive",
        driveStartFresh = "Start fresh with this device's settings.",
        cancel = "Cancel",
        setupWatchTitle = "Set up watch",
        watchPlayBody = "Google Play installs Bloo on your watch.",
        watchPlayHowTo = "Pair the watch in the Wear OS app first, then install Bloo on it from the Play Store. On this phone it will appear under \"Apps on your devices\".",
        close = "Close",
        yourWatch = "Your watch",
        watchConnectedTpl = "%1\$s is already connected to %2\$s. Bloo can send the latest watch app straight to it.",
        watchSideloadIntroTpl = "On this copy, installed from a file, the watch app doesn't come from Google Play, so %1\$s installs it over the watch's own Wireless debugging. Do this on the watch:",
        watchStep1 = "1. Swipe down from the watch face → tap the gear (Settings).",
        watchStep2 = "2. Settings → System → About → tap \"Build number\" 7 times, until it says you're a developer.",
        watchStep3 = "3. Go back → Developer options → turn on \"Wireless debugging\".",
        watchStep4 = "4. Check the watch is on the same Wi-Fi as this phone (Settings → Connectivity → Wi-Fi).",
        watchTickAllThree = "Tick all three below when they're done:",
        watchCheckWifi = "Same Wi-Fi as the phone",
        watchCheckDebug = "Developer options are on",
        watchCheckPair = "Wireless debugging is on",
        watchPairOpen = "Open \"Pair new device\" on the watch and type in what it shows.",
        watchFieldIp = "Watch IP address",
        watchFieldPairingPort = "Pairing port",
        watchFieldPairingCode = "Wi-Fi pairing code",
        watchPairCodeHint = "That code is six digits. The pairing port is the one next to it, not the port on the Wireless debugging screen behind it.",
        watchInstallBackBody = "Back on the watch's main Wireless debugging screen, type the port shown under the IP address (not the pairing port).",
        watchFieldConnectionPort = "Connection port",
        watchDownloadFailedTpl = "Couldn't fetch the watch app: %1\$s",
        watchFetching = "Fetching the watch app…",
        watchInstallKeepOpen = "Keep the watch's Wireless debugging screen open the whole time (the port changes when you leave it), and stay on the same Wi-Fi.",
        watchDoneInstalledTpl = "Bloo is installed on the watch. Open it there and it will connect to %1\$s.",
        watchDoneSecurityNote = "Wireless debugging was turned off on the watch. If it still shows as on, turn it off yourself (Developer options) so its debug port is not left open.",
        watchSendToWatch = "Send to watch",
        watchPairButton = "Pair",
        watchInstallButton = "Install Bloo",
        watchStatusPairing = "Pairing…",
        watchStatusConnecting = "Connecting…",
        watchStatusInstalling = "Installing on the watch…",
        watchStatusTurningOff = "Turning Wireless debugging off…",
        somethingWrong = "Something went wrong",
    ),
    pebbleCore = PebbleCoreStrings(
        pebbleAi = "AI summary",
        pebbleClimate = "Climate",
        pebbleDiagnostics = "Diagnostics",
        pebbleCharge = "Charge",
        pebbleFuel = "Fuel",
        pebbleCarInfo = "Car info",
        pebbleLocation = "Location",
        pebbleTrips = "Trips",
        loading = "Loading…",
        noRecentTrips = "No recent trips",
        recentCountTpl = "%1\$s recent",
        fetchingHistory = "Fetching trip history…",
        noTripData = "No trip data yet.",
        noRecentTripsBody = "No recent trips reported by this car.",
        statTime = "Time",
        statIdle = "Idle",
        statAvg = "Avg",
        statMax = "Max",
        statUsed = "Used",
        statRegen = "Regen",
        on = "On",
        off = "Off",
        open = "Open",
        unlockedWhileParked = "unlocked while parked",
        statDoors = "Doors",
        statRange = "Range",
        statOdometer = "Odometer",
        sectionStatus = "Status",
        rowEngine = "Engine",
        rowDoorsOpen = "Doors open",
        rowWindowsOpen = "Windows open",
        rowTrunk = "Trunk",
        rowHood = "Hood",
        rowAccessoryPower = "Accessory power",
        rowRunning = "Running",
        rowDefrost = "Defrost",
        rowSetpoint = "Setpoint",
        rowSteeringWheelHeat = "Steering wheel heat",
        rowMirrorHeat = "Mirror heat",
        rowRearDefroster = "Rear defroster",
        sectionBatteryCharging = "Battery & charging",
        section12v = "12V battery",
        rowTimeToFull = "Time to full",
        rowCharger = "Charger",
        rowChargeLimit = "Charge limit",
        rowParkedAt = "Parked at",
        rowLastRefreshed = "Last refreshed",
        sectionServiceIdentity = "Service & identity",
        rowVin = "VIN",
        rowLicencePlate = "Licence plate",
        rowLastServiceAt = "Last service at",
        rowNextServiceDue = "Next service due",
        serviceToGoTpl = " · %1\$s to go",
        serviceOverdueTpl = " · overdue %1\$s",
        serviceSetInSettings = "Set service mileage in Settings.",
        ownersSectionTpl = "%1\$s owners",
        locked = "Locked",
        unlocked = "Unlocked",
        openTpl = "%1\$s open",
        windowsOpenTpl = "windows open: %1\$s",
        trunkOpen = "trunk open",
        hoodOpen = "hood open",
        tirePressure = "Tire pressure",
        warning = "Warning",
        ok = "OK",
        tireFrontLeft = "Front left",
        tireFrontRight = "Front right",
        tireRearLeft = "Rear left",
        tireRearRight = "Rear right",
        driveBattery = "Drive battery",
        climateSetpoint = "Climate setpoint",
        lowFuel = "Low fuel",
        washerFluid = "Washer fluid",
        low = "Low",
        brakeFluid = "Brake fluid",
        check = "Check",
        keyFobBattery = "Key fob battery",
        keyFob = "Key fob",
        seatHeatVentActive = "Seat heat/vent active",
        plug = "Plug",
        lockRow = "Lock",
        carUnlockedParked = "Car is unlocked while parked",
        noData = "No data",
        allSystemsOk = "All systems OK",
        oneIssue = "1 issue",
        issuesTpl = "%1\$s issues",
        diagWarningTitle = "Diagnostics warning",
        noDiagnosticsYet = "No diagnostics yet.",
        issueTirePressure = "tire pressure warning",
        issueLowFuel = "low fuel",
        issueWasherLow = "washer fluid low",
        issueBrakeFluid = "check brake fluid",
        issueKeyFobLow = "key fob battery low",
        diagSectionTires = "Tires",
        diagSectionDoorsAlerts = "Doors & alerts",
        diagSectionFluidsKey = "Fluids & key",
        diagSectionBatteryRange = "Battery & range",
        diagSectionClimateComfort = "Climate & comfort",
        fromTheCar = "From the car",
        yes = "Yes",
        no = "No",
        seatDriver = "Driver",
        seatPassenger = "Passenger",
        seatRearLeft = "Rear-left",
        seatRearRight = "Rear-right",
        fetchingLiveStatus = "Fetching live status…",
        noStatusYet = "No status yet.",
    ),
    pebbleActions = PebbleActionsStrings(
        ownersAppTpl = "%1\$s app",
        ownersSite = "Owners site",
        carStore = "Car store",
        chargingHistory = "Charging history",
        chargersNearby = "Chargers nearby",
        planTrip = "Plan a trip",
        chargeLimits = "Charge limits",
        openChargePort = "Open charge port",
        closeChargePort = "Close charge port",
        preconditionBattery = "Precondition battery",
        stopPreconditioning = "Stop preconditioning",
        surroundView = "Surround view",
        surroundRefused = "Bluelink refused this car's photos on this account",
        surround3d = "3D surroundings",
        scheduleService = "Schedule service",
        manuals = "Manuals",
        roadside = "Roadside",
        digitalKey = "Digital Key",
        ownerGroupAppAccount = "App & account",
        ownerGroupService = "Service",
        ownerGroupDigitalKey = "Digital Car Key",
        onRunning = "On · running",
        start = "Start",
        stop = "Stop",
        climateEngineWarn = "Changes may be rejected while the car runs.",
        aiSummarizing = "Summarizing…",
        aiSummaryReady = "Summary ready",
        aiOnDemand = "On demand",
        summarize = "Summarize",
        aiBody = "Summarizes this car's latest status, on your device.",
        aiReflectsTpl = "Reflects the last refresh. Tap %1\$s to update.",
        charging = "Charging",
        pluggedIdle = "Plugged in · idle",
        notPlugged = "Not plugged in",
        unavailableRunning = "Unavailable while the car is running.",
        acHomeLimit = "AC (home) limit",
        dcFastLimit = "DC (fast) limit",
        fuelLevel = "Fuel level",
        rangeDte = "Range (distance to empty)",
        noFuelData = "No fuel data reported.",
        set = "Set",
        chargeLimitDescTpl = "%1\$s, %2\$s percent",
        increaseBy10 = "Increase by 10 percent",
        locate = "Locate",
        locationOffToast = "Location is off. Turn it on in Settings.",
        located = "Located",
        notLocatedYet = "Not located yet",
        tapLocateTpl = "Tap %1\$s to query the car's current position.",
        mapOfCarTpl = "Map showing where %1\$s is",
        expand = "Expand",
        openInMaps = "Open in Maps",
        rowDistance = "Distance",
        atTheCar = "At the car",
        climateCantStartRunning = "Climate can't be started while the car is running.",
        climateOnAtCarReadOnly = "On at the car. Read-only while the car is running.",
        setTo = "Set to",
        driverSeat = "Driver seat",
        passengerSeat = "Passenger seat",
        rearLeftSeat = "Rear left seat",
        rearRightSeat = "Rear right seat",
        smartClimate = "Smart climate",
        stopClimate = "Stop climate",
        outsideTpl = "%1\$s outside",
        startSmartClimate = "Start smart climate",
        colder = "Colder",
        hotter = "Hotter",
        startAtTpl = "Start at %1\$s",
        whyBtn = "Why?",
        hideWhy = "Hide why",
        nameLabel = "Name",
        save = "Save",
        presetWord = "Preset",
        runsFor = "Runs for",
        minutesTpl = "%1\$s min",
        steeringWheel = "Steering wheel",
        rearLeft = "Rear left",
        rearRight = "Rear right",
        nothingElseOn = "Nothing else is on.",
        seatHighCool = "High cool",
        seatMedCool = "Med cool",
        seatLowCool = "Low cool",
        seatLowHeat = "Low heat",
        seatMedHeat = "Med heat",
        seatHighHeat = "High heat",
        sliderCool = "Cool",
        sliderHeat = "Heat",
        temperature = "Temperature",
        durationLabel = "Duration",
        seatTemperatures = "Seat temperatures",
        ventilatedSeatsAddCooling = "Ventilated seats? Add cooling",
        saveAsPreset = "Save as preset",
        presetsLabel = "Presets",
        editPreset = "Edit preset",
        editTpl = "Edit %1\$s",
        deleteTpl = "Delete %1\$s",
        wheelLow = "Low",
        wheelHigh = "High",
        nextHours = "Next hours",
        nowLabel = "Now",
        amMarker = "AM",
        pmMarker = "PM",
        feelsLikeRow = "Feels like",
        highLowRow = "High / low",
        humidityRow = "Humidity",
        windRow = "Wind",
        thisWeek = "This week",
        todayLabel = "Today",
        hereAndAtTheCar = "Here & at the car",
        carLocationSubtitle = "Car location",
        yourLocation = "Your location",
        dcFastChargeLabel = "DC fast charge",
        acHomeChargeLabel = "AC (home or work)",
        setLimitsButton = "Set limits",
        chargeLimitsSetOnlyNote = "The car's current limits are not shown for Canadian cars. Set the ones you want.",
        carStoreNote = "Features on demand from Hyundai. What you can buy is up to Hyundai.",
        carStoreOpenError = "Bluelink wouldn't open the store for this car.",
        unlockBlooSubtitle = "Confirm it's you to access your cars",
    ),
    settings = SettingsStrings(
        visualsTitle = "Visuals",
        unitsAutoNote = "Auto follows the system default. Units mix freely.",
        sizeGroup = "Size",
        welcomeCardsGroup = "Welcome cards",
        showWelcomeCards = "Show welcome cards",
        handGroup = "Hand",
        handGroupDesc = "Right puts the main controls on the right; Left mirrors the whole app for one-handed use. Auto follows the language direction.",
        keyboardGroup = "Keyboard",
        keyboardGroupDesc = "Keyboard shortcuts. Press F1 to see them.",
        showKeyboardShortcuts = "Show keyboard shortcuts",
        themeSystem = "System",
        themeLight = "Light",
        themeDark = "Dark",
        unitMetric = "Metric",
        unitImperial = "Imperial",
        fontGroup = "Font",
        classicHeadings = "Classic headings",
        classicHeadingsDesc = "Serif titles and headings.",
        soundsVibrationTitle = "Sounds & vibration",
        modeGroup = "Mode",
        dynamicColor = "Dynamic colour (Material You)",
        dynamicColorDesc = "Bloo uses your wallpaper's palette (Android 12+).",
        styleGroup = "Style",
        builtInPalettes = "Built-in palettes",
        customPalettes = "Custom palettes",
        newCustomPalette = "New custom palette",
        newItem = "New",
        unitsLabel = "Units",
        phoneHandLabel = "Phone hand",
        autoOption = "Auto",
        handRight = "Right",
        handLeft = "Left",
        distanceMileageLabel = "Distance and mileage",
        milesOption = "Miles",
        kmOption = "Km",
        glassLabel = "Glass",
        glassUltraCaption = "Ultra puts glass on every card. Heavy on older phones.",
        glassFrosted = "Frosted",
        glassMedium = "Medium",
        glassSoftClear = "Soft clear",
        glassClear = "Clear",
        glassCrystal = "Crystal",
        glassUltra = "Ultra",
        customPaletteName = "Custom",
        newPaletteTitle = "New palette",
        editPaletteTpl = "Edit \"%1\$s\"",
        primaryColour = "Primary colour",
        customSecondary = "Custom secondary",
        secondaryColour = "Secondary colour",
        customTertiary = "Custom tertiary",
        tertiaryColour = "Tertiary colour",
        vibrancyLabel = "Vibrancy",
        vibrancyMuted = "Muted",
        vibrancyNormal = "Normal",
        vibrancyVivid = "Vivid",
        scaleLabel = "Scale",
        textLayoutScale = "Text & layout scale",
        appearanceLabel = "Appearance",
        powertrainGas = "Gas",
        powertrainHybrid = "Hybrid",
        powertrainPhev = "PHEV",
        powertrainEv = "EV",
        surroundLimitedTrims = "Limited trims",
        surroundAlways = "Always",
        photoGroup = "Photo",
        floatingPhoto = "Floating photo",
        floatingPhotoDesc = "Name and charge sit around the photo, not over it.",
        carGroup = "Car",
        powertrainLabel = "Powertrain",
        headUnitLabel = "Head unit",
        headUnitReadCaption = "Read from your car's account. Change it if that's wrong.",
        headUnitPickCaption = "Your car's account doesn't report it. Pick yours.",
        surroundViewCaption = "Limited: ccNC limited trims. Always: every ccNC car. Off: hidden.",
        surroundNeedsCcNc = "Needs a ccNC head unit. This car is Gen5W, so it stays hidden.",
        surroundRefusedRetry = "Bluelink refused this car's photo request, so it is hidden. Choose a setting to try again.",
        climateGroupDesc = "Which seats heat or cool.",
        heatedSteeringWheel = "Heated steering wheel",
        startRunsLabel = "Start runs",
        smartOption = "Smart",
        smartClimatePanel = "Smart climate panel",
        serviceGroup = "Service",
        lastServiceMi = "Last service (mi)",
        intervalMi = "Interval (mi)",
        licencePlateLabel = "Licence plate",
        frontPassenger = "Front passenger",
        heatChip = "Heat",
        coolChip = "Cool",
        logsReportsTitle = "Logs & reports",
        loggingOffStatus = "Logging off",
        logLinesTpl = "%1\$s log lines",
        loggingGroup = "Logging",
        loggingGroupDesc = "Simple logs what the app does. Advanced also times every frame (a little slower). Off logs nothing.",
        logLevelSimple = "Simple",
        logLevelAdvanced = "Advanced",
        seatConfigProbe = "Seat config probe",
        seatProbeCaption = "Asks Kia for each seat's heat/cool configuration and logs it. Only for a report about seats.",
        sendReportGroup = "Send a report",
        reportIncludesPrivate = "The next report includes your VINs, car names, email and places.",
        reportStripsPrivate = "One file with everything needed. VINs, names, emails, places and tokens are taken out.",
        saveToDownloads = "Save to Downloads",
        savedToTpl = "Saved to %1\$s",
        couldntSaveReport = "Couldn't save the report",
        copyActionReport = "Copy",
        reportCopied = "Report copied",
        reportCopiedShort = "Report copied, shortened: Save to Downloads has all of it",
        shareAction = "Share",
        sendTheReport = "Send the report",
        takePrivateOutAgain = "Take private details out again",
        includePrivateDetails = "Include private details…",
        howToSendLogGroup = "How to send a log on GitHub",
        logGuideStep1 = "Turn logging on above: Simple for a problem, Advanced for slowness.",
        logGuideStep2 = "Make it happen again. For slowness, use the app for a minute or run the benchmark under More tools.",
        logGuideStep3 = "Tap Open issue with log: it opens filled in with your build, phone and the newest log lines, private details removed. The whole report is copied too, to paste if needed.",
        logGuideStep4 = "Say what you did and what happened, and submit. Or Save to Downloads above and attach the file.",
        openIssueWithLog = "Open issue with log",
        wholeReportCopiedMsg = "The whole report is copied too: paste it into the issue if more is needed",
        openGithubIssue = "Open a GitHub issue",
        hideTools = "Hide tools",
        moreTools = "More tools",
        performanceGroup = "Performance",
        performanceGroupDesc = "The benchmark scrolls and swipes by itself with each effect on and off (about two minutes: don't touch the phone). Its report saves to Downloads. A trace records every thread for ten seconds.",
        runEffectsBenchmark = "Run effects benchmark",
        benchmarkWaitingHint = "Go back to a car's page: the benchmark starts there",
        recordTrace10s = "Record 10 s trace",
        resetTimings = "Reset timings",
        onDeviceAiLabel = "On-device AI (Gemini Nano)",
        checkAgainButton = "Check again",
        recentActivityGroup = "Recent activity",
        recentActivityDesc = "The newest lines. The full report has every line, private details removed.",
        noActivityYet = "No activity yet.",
        clearLogButton = "Clear the log",
        includePrivateTitle = "Include private details?",
        includePrivateBody = "The next report would include your cars' VINs and names, your email address and where your cars have been. Only do this if the person fixing the problem asks for it.",
        continueButton = "Continue",
        areYouSureTitle = "Are you sure?",
        areYouSureBody = "Anyone who sees the report can read these details (on GitHub, everyone). Next report only.",
        includeThemButton = "Include them",
        creditsTitle = "Credits",
        creditCoilDesc = "Image loading throughout the app: car photos, map tiles, everything.",
        creditHazeDesc = "Real backdrop blur behind the status bar and the full-screen map sheet.",
        creditAutoLockDesc = "AutoLock ported from Vel-San's original reference implementation.",
        creditComposeDesc = "The Compose toolkit the whole app is built with.",
        creditKotlinDesc = "The language everything here, front to back, is written in.",
        creditSerializationDesc = "Every persisted setting and cached response.",
        creditOkHttpDesc = "Every network request this app makes.",
        creditOsmDesc = "Map tiles: © OpenStreetMap contributors.",
        creditShizukuDesc = "Optional silent-install path for updates, skipping the manual \"Install anyway\" prompt.",
        openLinkDesc = "Open link",
        hexColourLabel = "Hex colour",
        hexColourInvalid = "Not a valid colour",
        huePickerDesc = "Hue picker. Use the hex field below for exact values.",
        saturationPickerDesc = "Saturation and brightness. Or type a hex below.",
        onLatestBuild = "You're on the latest build.",
        installAllowAgain = "Allow installs for Bloo, then tap Install again.",
        installerOpenFailed = "Couldn't open the installer. Find Bloo.apk in Downloads.",
        simpleModeWord = "Simple",
        advancedModeWord = "Advanced",
        noCarsYetHeader = "No cars yet",
        carCountTpl = "%1\$s car%2\$s",
        noDeviceLocation = "No device location. Set a place instead.",
        checkedWithGooglePlay = "Checked with Google Play.",
        updateAvailableTpl = "Update available: %1\$s",
        couldNotReachGitHub = "Couldn't reach GitHub to check for updates.",
        useBrowserLinkToUpdate = "Use the browser link to update.",
        updateFileMissing = "Update file missing. Tap Update to fetch it again.",
        grantShizukuAccess = "Grant Shizuku access to install updates silently.",
        installingUpdate = "Installing update…",
        shizukuDeniedFallback = "Shizuku denied. Using the normal installer.",
        startShizukuFirst = "Start Shizuku, then Bloo can install updates silently.",
        phoneRestartedSignIn = "Your phone restarted. Sign in again to continue.",
        refreshFailed = "Refresh failed",
        couldNotLoadStatus = "Couldn't load status",
        chargeRefreshFailed = "Charge refresh failed",
    ),
    account = AccountStrings(
        syncedDevicesGroup = "Synced devices",
        signWatchInTpl = "Sign %1\$s in",
        watchNameFallback = "watch",
        watchSignedInTpl = "%1\$s is connected and signed in",
        thisPhone = "this phone",
        phonesCountOne = "%1\$s phone",
        phonesCountMany = "%1\$s phones",
        isPrimaryTpl = " · %1\$s is primary",
        watchSignedInDetail = "Signed in · runs your car on its own",
        watchConnectedDetail = "Connected · not signed in yet",
        signWatchInButton = "Sign watch in",
        signWatchInCaption = "Lets it run your car without this phone",
        connectsToTpl = "Connects to %1\$s",
        removeDeviceTpl = "Remove %1\$s?",
        thisWatch = "this watch",
        removedEverywhere = "Removed everywhere. It returns if it syncs again.",
        removeButton = "Remove",
        keepButton = "Keep",
        renameDeviceTitle = "Rename this device",
        renameDeviceBody = "Shown in the devices list on all your synced devices.",
        deviceNameLabel = "Device name",
        thisDevice = "This device",
        backupSyncTitle = "Backup & sync",
        syncNotSetUp = "Not set up",
        syncFailed = "Sync failed",
        syncedAgoTpl = "Synced %1\$s",
        syncActive = "Active",
        driveSyncTitle = "Drive sync",
        driveSyncCaption = "One file in your Google Drive, shared by every device.",
        setUpAutoSync = "Set up auto-sync",
        syncNow = "Sync now",
        driveFileGroup = "Drive file",
        syncOverLabel = "Sync over",
        wifiOnlyOption = "Wi-Fi only",
        anyNetworkOption = "Any network",
        changeDriveFile = "Change Drive file",
        tapAgainDisable = "Tap again to disable",
        disableSync = "Disable",
        hideDiagnostics = "Hide diagnostics",
        lastSyncedRow = "Last synced",
        neverSynced = "Never",
        fileIdRow = "File ID",
        testSyncAction = "Test sync",
        pullFromPrimary = "Pull from primary",
        manualBackupGroup = "Manual backup",
        manualBackupDesc = "A one-time snapshot file. Credentials are never included.",
        exportAction = "Export",
        restoreAction = "Restore",
        alertsAllOff = "All off",
        alertsOnTpl = "%1\$s of %2\$s on",
        chargingGroup = "Charging",
        liveChargingDesc = "Progress, the charge limit and a Stop button.",
        liveNotShowing = "Live notification not showing?",
        chargeCompleteDesc = "When a charge session finishes.",
        battery12VLow = "12V battery low",
        battery12VLowDesc = "When the car's 12V battery drops under 30%.",
        tyrePressureWarning = "Tyre pressure warning",
        tyrePressureDesc = "When the car shows a tyre-pressure warning.",
        watchLowBatteryTitle = "Low battery on watch",
        watchLowBatteryDesc = "Your watch warns you under 20%, not charging.",
        carAlertsGroup = "Car alerts",
        unlockedOverTpl = "Unlocked for over %1\$s min.",
        minutesBeforeAlerting = "Minutes before alerting",
        doorOpenOverTpl = "Open for over %1\$s min.",
        carLeftRunning = "Car left running",
        runningOverTpl = "Running for over %1\$s min.",
        carStartedTitle = "Car started",
        carStartedDesc = "Each time the engine starts.",
        alertsCadenceNote = "About every 30 minutes, and never while a car is driving.",
        serviceDueDesc = "When the odometer passes the service interval.",
        autolockAlertsTitle = "AutoLock alerts",
        autolockAlertsDesc = "When AutoLock locks the car, or would have.",
        watcherHideCaption = "AutoLock's watcher notification can be hidden in Android's settings.",
        hideWatcherNotification = "Hide watcher notification",
        needsAttentionGroup = "Needs attention",
        attentionBackgroundTitle = "Alerts may not arrive with the app closed",
        allowBackgroundActivity = "Allow background activity",
        attentionActivityTitle = "AutoLock can't tell you've walked away",
        allowPhysicalActivity = "Allow physical activity",
        attentionAlarmsTitle = "AutoLock may lock late",
        allowAlarmsReminders = "Allow alarms & reminders",
        attentionChipTitle = "Charging bar isn't reaching the status bar",
        openSystemSettings = "Open system settings",
        liveUpdateNotShowing = "Live update not showing?",
        troubleshootIntro = "A few things to check, in order:",
        troubleshootStep1 = "Not reliable after charging starts? Tap \"Tap to fix\" above.",
        troubleshootStep1Samsung = " Samsung: also allow Bloo under Settings → Battery.",
        troubleshootStep2 = "Check \"Live charging updates\" is on and the car is charging.",
        troubleshootStep3 = "Below Android 16 only the shade progress bar shows.",
        troubleshootStep4 = "On Android 16+, tap \"Tap to fix\" above to allow Live Updates.",
        troubleshootStep5 = "Samsung also has a separate \"Live notifications\" switch in Settings → Developer options.",
        openDeveloperOptions = "Open Developer options",
        doorsAndLock = "Doors & lock",
        pebbleWord = "Pebble",
        healthRow = "Health",
        sectionRow = "Section",
        posFrontLeft = "front-left",
        posFrontRight = "front-right",
        posRearLeft = "rear-left",
        posRearRight = "rear-right",
        doorTpl = "%1\$s door",
        windowTpl = "%1\$s window",
        trunkWord = "trunk",
        hoodWord = "hood",
        allClosed = "All closed",
        showOnMap = "Show on map",
        verifyItsYou = "Verify it's you",
        enterYourCode = "Enter your code",
        kiaOtpWhere = "Kia needs a one-time code. Where should it go?",
        emailOption = "Email",
        textMessageOption = "Text message",
        otpTexted = "We texted you a one-time code.",
        otpEmailed = "We emailed you a one-time code.",
        otpCanadaEmailed = "We emailed a one-time code to verify this sign-in.",
        otpCanadaEmailedToTpl = "We emailed a one-time code to %1\$s to verify this sign-in.",
        codeLabel = "Code",
        verifyButton = "Verify",
        updateOnPlay = "A newer version is on Google Play.",
        updateInstalling = "Installing…",
        updateDownloadedReady = "Downloaded. Ready to install.",
        updateDownloading = "Downloading…",
        updateReadyDownload = "A newer version is ready to download.",
        updateOnGitHub = "A newer version is on GitHub.",
        updateButton = "Update",
        installNowButton = "Install now",
        installButton = "Install",
        downloadButton = "Download",
        openReleasePage = "Open release page",
        couldntOpenRelease = "Couldn't open the release page.",
        laterButton = "Later",
        releaseNotes = "Release notes",
        hideDetails = "Hide details",
        detailsButton = "Details",
        checkAction = "Check",
        releasesButton = "Releases",
        installHelpNoShizuku = "Without Shizuku, tap \"More details\", then \"Install anyway\".",
        installHelpStep1Tap = "1. Tap \"Update\", then \"Install\" once it downloads",
        installHelpStep1Open = "1. Download the APK, then open it",
        installHelpStep2 = "2. If you see \"Blocked by Play Protect\", tap \"More details\" → \"Install anyway\"",
        installSeamlesslyToggle = "Install seamlessly (Shizuku)",
        ),
        accountExtra = AccountExtraStrings(
        skipsInstallerCaption = "Skips Android's installer. No root.",
        getShizuku = "Get Shizuku",
        playReadyTitle = "Ready in Google Play",
        playUpToDateTitle = "Up to date on Google Play",
        playHandlesUpdates = "Google Play handles updates.",
        updateInPlayButton = "Update in Google Play",
        joinTesting = "Join testing",
        playStoreLink = "Play Store",
        googlePlayWord = "Google Play",
        remindMe = "Remind me",
        notNow = "Not now",
        statusInstallingShizuku = "Installing silently via Shizuku…",
        statusDownloading = "Downloading",
        statusDownloadedShizuku = "Downloaded · installs via Shizuku",
        statusDownloadedTapInstall = "Downloaded · tap Install",
        statusSeamless = "Installs via Shizuku, no prompts",
        statusReadyToDownload = "Ready to download",
        chargersFetchFailed = "Bluelink wouldn't give the chargers near this car.",
        chargersNearbyNoteTpl = "Public chargers within %1\$s km of the car, nearest first. Tap one to start a paid charge.",
        chargersEmptyTpl = "No public chargers within %1\$s km.",
        freeCountTpl = "%1\$s of %2\$s free",
        upToKwTpl = "up to %1\$s kW",
        chargePriceFailed = "Bluelink wouldn't give the price for this charger.",
        startPaidChargeTitle = "Start a paid charge?",
        chargedToTpl = "Charged to %1\$s",
        spendsMoneyCaption = "This spends money on your Bluelink account. Nothing starts until you tap Start.",
        startingLabel = "Starting…",
        chargeDidntStart = "The charge didn't start.",
        chargingAtTpl = "Charging at %1\$s",
        waitingFirstReading = "Waiting for the first reading…",
        stoppingLabel = "Stopping…",
        stopChargeButton = "Stop charge",
        chargeDidntStop = "The charge didn't stop. Try again.",
        surround3dDownloadingModels = "Downloading the models",
        surround3dBuildFailed = "Couldn't build the 3D view.",
        surround3dOutOfMemory = "The phone ran out of memory building the 3D view.",
        surround3dAskPhotosFirst = "Ask the car for surround-view photos first, then come back here.",
        surround3dModelsNoteTpl = "The 3D view needs three models, about %1\$s MB, downloaded once from their makers' GitHub pages. Best on Wi-Fi.",
        downloadAndBuild = "Download and build",
        building3dView = "Building the 3D view",
        showSimpleView = "Show the simple view",
        showPaintedView = "Show the painted view",
        build3dView = "Build the 3D view",
        surround3dReadingPhotos = "Reading the photos",
        surround3dMissingViews = "These photos don't have all four camera views.",
        surround3dWrongSize = "These photos are a different size from the ones the cameras were calibrated with.",
        surround3dPaintingFloor = "Painting in the floor the cameras couldn't see",
        surround3dStitching = "Stitching the far surroundings",
        shortcutShowThese = "Show these shortcuts",
        shortcutSearchSettings = "Search settings",
        shortcutRefreshCar = "Refresh the car",
        shortcutNextCar = "Next car",
        shortcutPreviousCar = "Previous car",
        shortcutGoToCar = "Go to that car",
        shortcutOpenSettings = "Open settings",
        shortcutLockCar = "Lock the car",
        shortcutUnlockCar = "Unlock the car",
        shortcutClimate = "Start or stop the climate",
        shortcutGoBack = "Go back or close",
        keyboardShortcutsTitle = "Keyboard shortcuts",
        showRecentActions = "Show recent remote actions",
        hideRecentActions = "Hide recent remote actions",
        sendingLabel = "Sending…",
        unknownState = "Unknown",
        unlockAction = "Unlock",
        lockAction = "Lock",
        flashLightsDesc = "Flash lights",
        hornLightsDesc = "Horn & lights",
        tryAgainButton = "Try again",
        fullScreenDesc = "Full screen",
        exitFullScreenDesc = "Exit full screen",
        yearRow = "Year",
        trimRow = "Trim",
        modelRow = "Model",
        aiAnswerTitle = "AI answer",
        aiThinking = "Thinking…",
        didYouMean = "Did you mean?",
        aiCommandFallbackName = "your car",
        aiWorking = "Working…",
        runItButton = "Run it",
        commandFailed = "Command failed",
        locationDeniedMsg = "Location permission denied. Type a place instead.",
        setSettingTextTpl = "Set %1\$s to \"%2\$s\"",
        turnSettingTpl = "Turn %1\$s %2\$s",
        setSettingToTpl = "Set %1\$s to %2\$s",
        alreadySetSuffix = " (already set)",
        runButton = "Run",
        applyButton = "Apply",
        openingAppTpl = "Opening %1\$s",
        actionCardTitle = "Action",
        whichCarExample = "car",
        whichCarTpl = "Which car? Mention its name, e.g. \"%1\$s my %2\$s\".",
        ),
    autolock = AutoLockStrings(
        autolockTitle = "AutoLock",
        autolockGroupDescTpl = "Locks %1\$s when you walk away.",
        autolockFinishSteps = "Finish these four steps to turn it on.",
        stepBluetoothPermission = "1. Bluetooth permission",
        grantedWord = "Granted",
        notGrantedWord = "Not granted",
        bluetoothCaption = "Lets Bloo see the car disconnect.",
        allowBluetooth = "Allow Bluetooth",
        stepNotifications = "2. Notifications",
        allowedWord = "Allowed",
        notAllowedWord = "Not allowed",
        notificationsCaption = "Shows progress. Optional.",
        allowNotifications = "Allow notifications",
        stepBackgroundActivity = "3. Background activity",
        unrestrictedWord = "Unrestricted",
        restrictedWord = "Restricted",
        backgroundCaption = "Stops Android pausing AutoLock.",
        stepCarBluetooth = "4. Car Bluetooth device",
        notSetWord = "Not set",
        pickHeadUnitCaption = "Pick the car's head unit, not your phone.",
        chooseDevice = "Choose device",
        changeDevice = "Change device",
        stepWatcherNotification = "Watcher notification",
        hiddenWord = "Hidden",
        showingWord = "Showing",
        watcherCaption = "A quiet notification while AutoLock runs.",
        chooseCarBluetoothTitle = "Choose the car's Bluetooth device",
        noPairedDevices = "No paired Bluetooth devices. Pair your car first.",
        detectionIdle = "Idle",
        detectionArmed = "Watching for you to leave",
        detectionConfirming = "Confirming you left",
        detectionGrace = "Locking soon",
        detectionVerifying = "Checking the car",
        detectionLocking = "Locking",
        detectionSkipped = "Skipped",
        detectionCancelled = "Cancelled",
        detectionError = "Error",
        besideCarTitle = "Stay unlocked while you're beside it",
        comingSoonWord = "Coming soon",
        besideCarCaptionTpl = "Will hold the lock while you're still next to %1\$s. Not in this version yet.",
        besideCarOnCaptionTpl = "If you're still next to %1\$s when the countdown ends, it waits until you step away.",
        besideCarOffCaptionTpl = "Needs your location all the time, so AutoLock can tell you're still next to %1\$s (unloading, children getting out).",
        turnOnButton = "Turn on",
        locationDisclosureTitle = "Use your location for AutoLock?",
        locationDisclosureBody1Tpl = "Bloo collects your phone's location to hold AutoLock back while you're still beside %1\$s, even when Bloo is closed or not in use.",
        locationDisclosureBody2 = "It reads it once, only after you've walked away from the car, compares it with where the car is, and keeps nothing. It is never shared or sent anywhere. Android will ask you to allow location \"all the time\".",
        autolockForTpl = "AutoLock for %1\$s",
        autolockNotSetupDescTpl = "On, but not fully set up. Turn it off and it never locks %1\$s by itself.",
        autolockOffUntilSetup = "Off until you set it up below.",
        autolockGroupCaptionTpl = "Locks %1\$s when you walk away, using the car's Bluetooth to tell you've left.",
        enabledWord = "Enabled",
        autolockEnabledOnTpl = "On: locks %1\$s when you walk away.",
        autolockEnabledOffTpl = "Off: never locks %1\$s by itself.",
        carBluetoothDevice = "Car Bluetooth device",
        backgroundNeededCaption = "Needed so it can lock after you walk away.",
        silentWithoutCaption = "Without it, locking happens silently.",
        androidConfirmsCaption = "Android confirms you've left first: usually 10 to 15 seconds.",
        gracePeriodLabel = "Grace period",
        locksRightAfter = "Locks right after that.",
        thenWaitsTpl = "Then it waits %1\$ss more.",
        gen5wSlowCaption = "Gen 5W head units are slow to lock, so most of the delay is theirs. Lower the grace period to lock sooner.",
        waitForWalkTitle = "Wait for a walk",
        waitForWalkOnDesc = "On: locks only once your phone senses you walking away.",
        waitForWalkOffDesc = "Off: locks when the car's Bluetooth disconnects, after the countdown.",
        dryRunTitle = "Dry run (testing mode)",
        dryRunOnDesc = "On: runs everything, never locks.",
        dryRunOffDesc = "Off: locks for real.",
        simulateLeaving = "Simulate leaving",
        searchPlaceholder = "Search settings, commands & data",
        clearDesc = "Clear",
        searchWord = "Search",
        askAnything = "Ask for anything",
        suggestionsActionsHeading = "Actions",
        suggestionsLookUpHeading = "Look up",
        suggestionsSettingsHeading = "Settings",
        suggestionBatteryLevel = "Battery level",
        suggestionRange = "Range",
        suggestionOdometer = "Odometer",
        suggestionWhereIsMyCar = "Where is my car",
        dragToReorderDesc = "Drag to reorder",
        unnamedDevice = "Unnamed device",
        primaryTag = "Primary",
        activeNow = "Active now",
        neverSyncedDevice = "Never synced",
        staleSyncCaption = "Hasn't synced in a while.",
        removeFromSyncedTpl = "Remove %1\$s from synced devices",
        thisDeviceLower = "this device",
        surroundNoPhotosStored = "No photos stored for this car yet.",
        surroundFetchFailed = "Bluelink wouldn't give the photos.",
        surroundDialogIntro = "Photos the car took of its surroundings. Asking takes a little while; Refresh reads what Bluelink has stored.",
        askCarForPhotos = "Ask the car for photos",
        askedCarForPhotos = "Asked the car for new photos. Tap Refresh in a minute or two.",
        surroundRequestFailed = "Bluelink didn't take the request.",
        surroundRefusedNoteTpl = "This car doesn't take surround-view photos, so Bloo hides the feature for it. Details: %1\$s",
        refreshButton = "Refresh",
        surroundNoPhotosOnPhone = "No photos on this phone yet. Ask the car for photos, then tap Refresh in a minute or two.",
        couldntSavePhoto = "Couldn't save that photo.",
        photosWord = "Photos",
        surroundPhotoDesc = "Surround-view photo",
    ),
    panels = PanelsStrings(
        accountsTitle = "Accounts",
        noAccountsStatus = "No accounts",
        oneAccountStatus = "1 account",
        accountsCountTpl = "%1\$s accounts",
        notSignedIn = "Not signed in",
        signInButton = "Sign in",
        wrongPinCaption = "Wrong-PIN attempts lock it for a few minutes.",
        updatePinAction = "Update PIN",
        tapAgainConfirm = "Tap again to confirm",
        signOutAction = "Sign out",
        addAnotherAccount = "Add another account",
        deviceLocationStatus = "Device location",
        followsDeviceCaption = "Follows your device until you set a place below.",
        weatherPlaceSubtitle = "Weather and the map use this place",
        cityOrPlaceLabel = "City or place",
        setPlaceAction = "Set place",
        myLocationAction = "My location",
        pickCarPicture = "Pick a Bloo car picture",
        carPictureTitle = "Car picture",
        noBundledPictures = "No pictures are bundled with this build.",
        chooseModelPaint = "Choose your model, then your paint colour.",
        pictureInColourTpl = "%1\$s in %2\$s",
        choosePhotoAction = "Choose photo",
        changePhotoAction = "Change photo",
        atPlaceTpl = " at %1\$s",
        drivingWord = "Driving",
        runningWord = "Running",
        parkedWord = "Parked",
        batteryWord = "Battery",
        chargeSpokenTpl = "%1\$s charge",
        rangeSpokenTpl = "%1\$s range",
        fuelSpokenTpl = "%1\$s fuel",
        noPlaceFoundTpl = "No place found for \"%1\$s\".",
        noRouteToTpl = "Bluelink found no route to %1\$s.",
        tripPlanFailed = "Bluelink wouldn't plan the trip.",
        tripPlannerIntro = "From the car's last position. The stops are where it charges on the way.",
        destinationLabel = "Destination",
        searchingLabel = "Searching…",
        navigateGoogleMaps = "Navigate in Google Maps",
        chargingStopsOneTpl = "%1\$s charging stop",
        chargingStopsManyTpl = "%1\$s charging stops",
        routeUnreachableNote = "Bluelink says this route can't be reached on the charge.",
        arriveWithTpl = "Arrive with about %1\$s%",
        arriveSocTpl = "arrive %1\$s%",
        leaveSocTpl = "leave %1\$s%",
        aboutMinutesTpl = "about %1\$s",
        aiCardTitle = "AI",
        appShortcutsTitle = "App shortcuts",
        securityTitle = "Security",
        appLockEntryTitle = "App lock",
        licencePlateForTpl = "Licence plate · %1\$s",
        vinForTpl = "VIN · %1\$s",
        lastRefreshedForTpl = "Last refreshed · %1\$s",
        powertrainForTpl = "Powertrain · %1\$s",
        surroundForTpl = "Surround view · %1\$s",
        lastServiceForTpl = "Last service · %1\$s",
        serviceIntervalForTpl = "Service interval · %1\$s",
        autolockOnDescTpl = "On: locks %1\$s when you walk away from it. Off: never locks it by itself.",
        autolockSetupHintTpl = "Off: never locks %1\$s by itself. Set it up in Settings, under %1\$s, to use it.",
        autolockGraceForTpl = "AutoLock grace period · %1\$s",
        shortcutForTpl = "Shortcut: %1\$s · %2\$s",
        dryRunForTpl = "AutoLock dry run · %1\$s",
        dryRunSearchTitle = "Dry run (testing)",
        dryRunSearchDescTpl = "For trying AutoLock out: it goes through everything and tells you when it would have locked %1\$s, but never sends the lock. Only matters while AutoLock is on.",
        carOrderTitle = "Car order",
        weatherLocationTitle = "Weather location",
        pinnedPebbleForTpl = "Pinned pebble · %1\$s",
        pebbleOrderForTpl = "Pebble order · %1\$s",
        collapsedPebblesForTpl = "Collapsed pebbles · %1\$s",
        carPhotoForTpl = "Car photo · %1\$s",
        heroCardWord = "Hero card",
        controlsWord = "Controls",
        moveCarUpTpl = "Move %1\$s up",
        moveCarDownTpl = "Move %1\$s down",
        noCustomPalettesYet = "No custom palettes yet.",
        builtinPaletteOption = "Built-in palette",
        noneOption = "None",
        resetDefaultOrder = "Reset to default order",
        openPebblesRow = "Open pebbles",
        openCountTpl = "%1\$s of %2\$s",
        collapseAllButton = "Collapse all",
        expandAllButton = "Expand all",
        customPhotoSet = "Custom photo set",
        usingDefaultPhoto = "Using the default",
        climatePresetDetail = "Climate preset",
        pluggedInWord = "Plugged in",
        minutesToFullTpl = "%1\$s to full",
        limitPercentTpl = "limit %1\$s%",
        setToDetailTpl = "set to %1\$s",
        followPhoneOption = "Follow the phone",
        imperialUnitsOption = "Imperial (miles, °F)",
        metricUnitsOption = "Metric (km, °C)",
        followUnitsOption = "Follow units",
        fahrenheitOption = "Fahrenheit",
        celsiusOption = "Celsius",
        kilometresOption = "Kilometres",
        nothingPinnedOption = "Nothing pinned",
        carOrderFirstTitle = "Car order: put this car first",
        resetPebbleOrderForTpl = "Reset pebble order · %1\$s",
        collapsePebblesForTpl = "Collapse all pebbles · %1\$s",
        expandPebblesForTpl = "Expand all pebbles · %1\$s",
        chooseNewPhotoForTpl = "Choose a new photo · %1\$s",
        clearPhotoForTpl = "Clear photo · %1\$s",
        useMyLocationWeather = "Use my location for weather",
        clearWeatherLocationAction = "Clear weather location",
        installUpdatesSeamlessly = "Install updates seamlessly (Shizuku)",
        reduceMotionLabel = "Reduce motion",
        seatHeatLabelTpl = "%1\$s seat heat",
        seatCoolLabelTpl = "%1\$s seat cool",
        seatHeatForTpl = "%1\$s seat heat · %2\$s",
        seatCoolForTpl = "%1\$s seat cool · %2\$s",
        heatedWheelForTpl = "Heated steering wheel · %1\$s",
        minutesUnlockedLabel = "Left unlocked: minutes before alerting",
        minutesDoorLabel = "Door left open: minutes before alerting",
        minutesRunningLabel = "Car left running: minutes before alerting",
        serviceDueTitleTpl = "%1\$s is due for service",
        serviceDueTextTpl = "Odometer %1\$s is past the %2\$s service interval.",
        doorOpenTitleTpl = "%1\$s door is open",
        doorOpenTextTpl = "A door/trunk/hood has been open for over %1\$s min.",
        unlockedTitleTpl = "%1\$s is unlocked",
        unlockedTextTpl = "It's been left unlocked for over %1\$s min.",
        runningTitleTpl = "%1\$s is running",
        runningEvTextTpl = "The climate has been running for over %1\$s min.",
        runningIceTextTpl = "The engine/climate has been running for over %1\$s min.",
        carStartedTitleTpl = "%1\$s has been started",
        carStartedEvText = "Your car is now on.",
        carStartedIceText = "Your car's engine is now running.",
        chargeCompleteTitleTpl = "%1\$s charging is complete",
        chargeStoppedTitleTpl = "%1\$s stopped charging",
        chargeCompleteText = "Your car has finished charging.",
        chargeStoppedShortTpl = "Charging stopped at %1\$s%%, short of its %2\$s%% limit.",
        low12vTitleTpl = "%1\$s: 12V battery is low",
        low12vTextTpl = "The car's 12V battery is at %1\$s%%. Start the car or charge it before it goes flat.",
        tireTitleTpl = "%1\$s: tyre pressure warning",
        tireText = "The car is showing a tyre pressure warning. Check the tyres when you can.",
        turnOffWord = "Turn off",
        channelAlertsDesc = "Service-due, door-open and car-running alerts",
        channelEventsName = "Car events",
        channelEventsDesc = "Your car was started, or a charge session finished",
        channelAutolockProblemsName = "AutoLock problems",
        ),
        panelsExtra = PanelsExtraStrings(
        channelAutolockProblemsDesc = "AutoLock couldn't lock your car, or couldn't run",
        channelUpdatesName = "App updates",
        channelUpdatesDesc = "A newer Bloo build is available or was downloaded",
        autolockDidntLockTpl = "AutoLock didn't lock %1\$s",
        autolockCouldntLockCar = "AutoLock couldn't lock your car",
        autolockLimitTextTpl = "%1\$s may be over today's command limit. Lock it manually.",
        autolockFailedTextTpl = "AutoLock couldn't lock %1\$s%2\$s. Lock it manually if needed.",
        autolockNoBluetoothTitle = "AutoLock can't see your car's Bluetooth",
        autolockNoBluetoothText = "Bloo needs the Nearby devices permission to notice when you leave the car. Grant it in Settings.",
        carDidntLockTitleTpl = "%1\$s didn't lock",
        commandSentTitleTpl = "%1\$s sent",
        commandFailedTitleTpl = "%1\$s failed",
        commandSentText = "Bloo sent the command to your car.",
        couldntReachCarText = "Couldn't reach the car. Try again from the app.",
        scheduledFailedTitleTpl = "Scheduled %1\$s for %2\$s didn't run",
        scheduledFailedTextTpl = "%1\$s. Open Bloo to do it now.",
        yourCarWord = "your car",
        updateAvailableTitle = "Bloo update available",
        updateAvailableTextTpl = "%1\$s. Open Bloo to download and install.",
        buildFallbackTpl = "Build #%1\$s",
        watcherChannelDesc = "Shows while AutoLock is deciding whether to lock your car",
        autolockSealedTitle = "AutoLock didn't run",
        autolockSealedText = "Your car left, but Bloo has been waiting for you to unlock it since the phone restarted. Open Bloo and unlock it to turn AutoLock back on.",
        autolockActivityOffText = "Activity Recognition is off, so AutoLock can't tell that you walked away. Turn it on in Settings.",
        autolockNoWalkText = "No walk was detected after you left the car, so it was not locked. Lock it from here, or turn off Wait for a walk in AutoLock settings to lock on the disconnect alone.",
        autolockStillBesideText = "You were still beside it, so AutoLock didn't lock it. Lock it yourself when you leave.",
        autolockEventsChannelName = "AutoLock events",
        autolockEventsChannelDesc = "Your car was locked automatically (or, in testing mode, would have been)",
        autolockLockedTitleTpl = "Locked %1\$s",
        autolockWouldLockTitleTpl = "Would have locked %1\$s",
        autolockLockedText = "AutoLock sent the lock command after you walked away.",
        autolockDryRunText = "Testing mode: AutoLock would have sent the lock command, but nothing was sent.",
        autolockOutcomeCantDetect = "Can't detect walking. Turn on Activity Recognition for this app.",
        autolockOutcomeSkippedNoWalk = "Skipped. No walk was detected, so the car was not locked.",
        autolockOutcomeSkippedBeside = "Skipped. You were still beside the car.",
        autolockOutcomeSkippedAlreadyLocking = "Skipped. The car is already being locked.",
        autolockOutcomeSkipPolicyTpl = "Skipped. %1\$s.",
        autolockSkipReasonAlreadyLocked = "Already locked",
        autolockSkipReasonEngineRunning = "Engine running",
        autolockSkipReasonCarMoving = "Car is moving",
        autolockOutcomeLocked = "Locked automatically.",
        autolockOutcomeDryRun = "Would have locked (dry run).",
        autolockOutcomeErrorNotFound = "Car no longer found.",
        autolockOutcomeErrorStatus = "Could not read the car's status.",
        autolockOutcomeErrorStatusDetailTpl = "Could not read the car's status: %1\$s",
        autolockOutcomeErrorGenericTpl = "AutoLock hit an error: %1\$s",
        autolockOutcomeErrorLockFailedTpl = "AutoLock: lock command failed after %1\$s attempts%2\$s",
        openingAppForLabel = "Opening the app for",
        yourBlooWidget = "Your Bloo widget",
        widgetMakeItYours = "Make it yours. You can change all of this later.",
        widgetPreviewWidth = "Preview width",
        widgetPreviewSize = "Preview size",
        widgetSizeNarrow = "Narrow",
        widgetSizeMedium = "Medium",
        widgetSizeWide = "Wide",
        widgetSizeSmall = "Small",
        widgetSizeTall = "Tall",
        widgetSizeLarge = "Large",
        widgetSizeHuge = "Huge",
        widgetSignInToSeeCar = "Sign in to see your car.",
        widgetNoCarsYet = "No cars yet. Add one in Bloo.",
        widgetCarGroup = "Car",
        widgetShapeGroup = "Shape",
        widgetCornersLabel = "Corners",
        stripShapePill = "Pill",
        stripShapeSquare = "Rounded square",
        widgetBackgroundGroup = "Background",
        widgetCarPhotoToggle = "Car photo",
        widgetAddPhotoTpl = "Add a photo of %1\$s in Bloo to use it here",
        widgetPhotoDesc = "Your car's photo, softly blurred behind the widget",
        widgetControlsGroup = "Controls",
        widgetStripControlsHint = "Tap to add or remove. Unlock asks twice.",
        widgetControlsHint = "Lock is always there. Tap to add the others; Unlock asks twice.",
        widgetClimateWord = "Climate",
        widgetChargeWord = "Charge",
        widgetFlashWord = "Flash",
        widgetRefreshWord = "Refresh",
        addWidgetButton = "Add widget",
        doneWord = "Done",
        imageLoadFailed = "Couldn't load that image",
        usePhotoButton = "Use photo",
        lockedMessage = "Bloo is locked. Use your fingerprint, face or screen lock to open it.",
        backToSignIn = "Back to sign in",
        noRemoteActionsYet = "No remote actions yet",
        moreInLastDaysTpl = "+%1\$s more in the last %2\$s days",
        watchNotConnected = "No watch is connected",
        watchDidNotAnswer = "The watch didn't answer. Try again.",
        watchDidNotConfirm = "The watch didn't confirm",
        watchUnreachable = "Couldn't reach the watch",
        dataStaleTip = "Data is over 15 min old. Pull down to refresh.",
        carSetupTip = "Tip: each car's setup is in Settings.",
        commandConfirmedTpl = "%1\$s, confirmed by the car",
        commandNotDoneTpl = "%1\$s. The server took the request, but the car never did it.",
        commandSentUnconfirmedTpl = "%1\$s was sent. The car hasn't confirmed yet.",
        commandNotDoneDetail = "The server took it, but the car never did it",
        cmdAlreadySending = "Already sending that",
        cmdNoAnswer = "No answer from the car. It may still have done it; refresh to check.",
        cmdCarNotFound = "Car not found",
        cmdUnknownAction = "Unknown action",
        cmdCouldntRefresh = "Couldn't refresh",
        countdownChannelName = "AutoLock countdown",
        countdownChannelDesc = "The few seconds before AutoLock locks your car, so you can cancel",
        lockNowWord = "Lock now",
        watchingCarTpl = "Watching %1\$s",
        confirmingLeftText = "Confirming you've left before locking…",
        lockingCarInTpl = "Locking %1\$s in %2\$ss",
        tapCancelComingBack = "Tap Cancel if you're coming right back.",
        waitingToLockTitleTpl = "Waiting to lock %1\$s",
        besideItText = "You're still beside it. It locks once you step away.",
        lockingCarTitleTpl = "Locking %1\$s",
        leftCarLocksNowText = "You've left the car, so it locks now.",
        checkingCarTpl = "Checking %1\$s",
        readingCarStatusText = "Reading the car's status…",
        sendingLockCommandText = "Sending the lock command…",
        carLockedTitleTpl = "%1\$s locked",
        autolockLockedYouText = "AutoLock locked it for you.",
        autolockSkippedTitleTpl = "AutoLock skipped %1\$s",
        autolockSkippedText = "Nothing to do — see the activity log for why.",
        autolockCancelledTitle = "AutoLock cancelled",
        carWasntTouchedTpl = "%1\$s wasn't touched.",
        autolockErrorTitle = "AutoLock error",
        autolockErrorTextTpl = "Couldn't finish evaluating %1\$s.",
        ),
    flow = FlowStrings(
        cmdStartCharging = "Start charging",
        cmdStopCharging = "Stop charging",
        cmdStartClimate = "Start climate",
        cmdSetChargeLimit = "Set charge limit",
        percentageArgLabel = "percentage (20-100)",
        cmdSoundHorn = "Sound horn",
        cmdStartEngine = "Start engine",
        cmdStopEngine = "Stop engine",
        cmdOpenTrunk = "Open trunk",
        cmdLockDesc = "Lock the car doors",
        cmdUnlockDesc = "Unlock the car doors",
        cmdStartChargingDesc = "Begin charging the battery",
        cmdStopChargingDesc = "Stop the battery charging",
        cmdChargeLimitDesc = "Set the target charge percentage",
        cmdStartClimateDesc = "Start the climate control system",
        cmdStopClimateDesc = "Stop the climate control",
        cmdSmartClimateDesc = "Start climate based on current weather",
        cmdDefrostDesc = "Clear windows and defrost the windscreen",
        cmdFlashLightsDesc = "Flash the headlights",
        cmdSoundHornDesc = "Sound the car horn and flash lights",
        cmdStartEngineDesc = "Remote start the engine",
        cmdStopEngineDesc = "Stop the running engine",
        cmdOpenTrunkDesc = "Open the trunk/boot",
        climateOffWord = "Climate off",
        climateOnTpl = "Climate on (%1\$s)",
        lightsFlashing = "Lights flashing",
        chargingStopped = "Charging stopped",
        chargeLimitsSetTpl = "Charge limits set (AC %1\$s%% / DC %2\$s%%)",
        carDidntLock = "The car didn't lock",
        carDidntUnlock = "The car didn't unlock",
        locationUpdated = "Location updated",
        showingLastKnownLocation = "Showing last known location.",
        couldntGetLocation = "Couldn't get the car's location.",
        smartClimateNeedsLocation = "Smart climate needs the car's location.",
        sentWord = "Sent",
        successWord = "Success",
        failedWord = "Failed",
        noAnswerMinutesTpl = "No answer from the car after %1\$s minutes. It may still have done it; refresh to check.",
        backupPrepareFailed = "Couldn't prepare the backup file.",
        blooSettingsBackupSubject = "Bloo settings backup",
        exportSettingsChooser = "Export settings",
        shareSheetFailed = "Couldn't open the share sheet.",
        couldntReadFile = "Couldn't read that file.",
        settingsRestored = "Settings restored",
        couldntKeepAccess = "Couldn't keep access. Pick the file again.",
        autoSyncEnabledMsg = "Auto-sync enabled.",
        syncedWithDrive = "Synced with Drive",
        syncFailedTpl = "Sync failed: %1\$s",
        pulledLatestSettings = "Pulled the latest settings",
        couldntPullTpl = "Couldn't pull: %1\$s",
        aiOnScreenOnly = "The AI runs only while Bloo is on screen.",
        aiBusyTpl = "The AI is busy. Try %1\$s again in a minute.",
        couldntSummarizeTpl = "Couldn't summarize %1\$s right now.",
        refreshBeforeSummarizeTpl = "Refresh %1\$s first, then summarize.",
        couldntAnswerTryAgain = "Couldn't answer that. Try again.",
        emailPasswordPinRequired = "Email, password and PIN are all required",
        emailPasswordRequired = "Email and password are required",
        enterReceivedCode = "Enter the code you received.",
        pinUpdatedTpl = "PIN updated for %1\$s.",
        dataMayBeStale = "Data may be stale, pull down to refresh",
        detailsDontMatch = "Those details don't match.",
        couldntAskPhoneLock = "Couldn't ask for your phone's lock. Try again.",
        setScreenLockMsg = "Set a screen lock to sign in.",
        unlockBlooTitle = "Unlock Bloo",
        confirmItsYouSubtitle = "Confirm it's you to finish signing in",
        signInAgainConfirmed = "Sign in again once your phone's lock is confirmed.",
        aiToggleDesc = "adds an AI summary and plain-language search. Runs privately on your device.",
        summarizeOnOpenTitle = "Summarize when I open the app",
        summarizeOnOpenDesc = "writes a fresh summary for each car when the app opens or refreshes.",
        shortcutsIntroCaption = "Quick actions on the launcher icon. Pick what each car offers.",
        watchWaitingText = "Waiting for the watch. Keep Bloo open on it.",
        watchCodeMatchQ = "Does the watch show this code?",
        watchAccountsEncrypted = "Accounts are encrypted for that watch only. It then works without this phone.",
        sendingSecurely = "Sending securely…",
        watchSignedInText = "The watch is signed in.",
        theyMatchButton = "They match",
        setScreenLockStatus = "Set a screen lock to lock Bloo",
        lockedStatusTpl = "Locked · %1\$s",
        notLockedStatus = "Not locked",
        usesPhoneLockCaption = "Bloo uses your phone's lock. Set one to turn this on.",
        signInAfterRestart = "Sign in after a restart",
        signInAfterRestartDesc = "After a restart, Bloo waits for sign-in. Alerts and AutoLock pause until then.",
        askPhoneLockLabel = "Ask for your phone's lock",
        lockTimingOff = "Off",
        lockTimingScreenOff = "Screen off",
        lockTimingImmediate = "Immediate",
        appBuildLabel = "App build",
        buildNumberLabel = "Build Number",
        buildTypeLabel = "Build Type",
        deviceModelLabel = "Device Model",
        manufacturerLabel = "Manufacturer",
        osVersionLabel = "OS version",
        apiLevelLabel = "API level",
        javaRuntimeLabel = "Java Runtime",
        kotlinRuntimeLabel = "Kotlin Runtime",
        shareOnlyWhenAsked = "Share only when support asks.",
        fontSystemDefault = "System default",
        paletteBloo = "Bloo",
        paletteViolet = "Violet",
        paletteTeal = "Teal",
        paletteForest = "Forest",
        paletteAmber = "Amber",
        paletteRose = "Rose",
        shareTakePhotoOrSettings = "Bloo can take a photo or a settings file (.json).",
        signInFirstShare = "Sign in to a car first, then share the photo again.",
        importSettingsTitle = "Import these settings?",
        importSettingsBody = "This replaces the matching settings on this phone with the ones in the file. Your car sign-in is never in a settings file, so it stays as it is.",
        importButton = "Import",
        usePhotoForTitle = "Use this photo for",
        pickCarForPhoto = "Pick the car for this photo.",
        noMatchesTpl = "No matches for \"%1\$s\"",
        noMatchesHint = "Try a car name, a setting, or a command like \"lock my car\".",
        fromYourCarsTpl = "From your cars · %1\$s",
        fromYourCars = "From your cars",
        installGuideTitle = "Install the update",
        installGuideIntro = "Android opens its installer.",
        installGuideStep1 = "1. Tap \"Install\" on the system sheet.",
        installGuideStep2 = "2. If Play Protect blocks it, tap \"More details\", then \"Install anyway\".",
        installGuideStep3 = "3. Confirm with your PIN, password or biometrics.",
        loginHeroSubtitle = "Your Hyundai, Genesis or Kia, from your phone. Sign in with the account you use in your car brand's own app.",
        garageNotSignedInBody = "Sign in to your Hyundai, Kia or Genesis account.",
        garageNoConnectionTitle = "No connection",
        garageNoConnectionBody = "No internet. You're still signed in.",
        garageLoadFailedTitle = "Couldn't load your cars",
        pullToRetryTpl = "%1\$s\n\nPull down to try again.",
        garageNoCarsTitle = "No cars found",
        garageNoCarsBody = "No cars found on this account.\n\nRegister your car in the BlueLink / UVO app, then pull to reload.",
        chargeHistoryFetchFailed = "Bluelink wouldn't give the charging history for this car.",
        paidSessionsMonthTpl = "Paid sessions this month (%1\$s %2\$s).",
        noPaidSessions = "No paid charging sessions this month.",
        sessionsCountOneTpl = "%1\$s session",
        sessionsCountManyTpl = "%1\$s sessions",
        chargingSessionFallback = "Charging session",
        remoteLockUnavailableCaption = "Remote lock isn't available on this account: the car took no lock or unlock commands. The account owner may need remote access or a subscription.",
        scheduledAtTpl = "%1\$s %2\$s at %3\$s",
        scheduledLateSuffix = " (may run a few minutes late: allow exact alarms for Bloo in system settings)",
        widgetOpenToSignIn = "Open Bloo to sign in",
        widgetRestartedDetail = "Your phone restarted",
        widgetNoCarYet = "No car yet",
        widgetOpenToAddOne = "Open Bloo to add one",
        widgetDetailLimitTpl = "Limit %1\$s%",
        widgetDetailOdoTpl = "Odo %1\$s",
        widgetDetailServiceTpl = "Service %1\$s",
        widgetUpdatedTpl = "Updated %1\$s",
        openBlooWord = "Open Bloo",
        chargeLeftTpl = "%1\$s left",
        chargingTitleTpl = "%1\$s is charging",
        toLimitTpl = "to %1\$s%%",
        liveChargeChannelDesc = "Live progress while your car is charging",
    )
)

val StringsEs = BlooStrings(
    core = CoreStrings(
        welcomeTitle = "Te damos la bienvenida a Bloo",
        welcomeSubtitle = "Bloqueo, climatización y carga para tu vehículo.",
        tipLiveStatusTitle = "Estado en vivo",
        tipLiveStatusDesc = "Carga, autonomía, bloqueos y viajes, desde el vehículo.",
        tipClimateTitle = "Climatización remota",
        tipClimateDesc = "Arranca la climatización con un preajuste o con la climatización inteligente.",
        tipLockTitle = "Bloquear y desbloquear",
        tipLockDesc = "Bloquea, desbloquea y revisa las puertas desde cualquier lugar.",
        tipFindTitle = "Encuentra tu vehículo",
        tipFindDesc = "Un mapa con tu vehículo y tu teléfono.",
        tipWidgetsTitle = "Widgets y un reloj",
        tipWidgetsDesc = "Widgets para la pantalla de inicio y un reloj Wear OS.",
        tipCarsTitle = "Varios vehículos",
        tipCarsDesc = "Varias cuentas, todos tus vehículos en un solo lugar.",
        nextDismiss = "Descartar",
        nextDone = "Listo",
        nextEnter = "Entrar a Bloo",
        nextGetStarted = "Comenzar",
        nextNext = "Siguiente",
        languageTitle = "Idioma",
        languageSystem = "Sistema",
        noSavedSignIn = "Aún no hay un inicio guardado.",
        bluelinkEmail = "Correo de Bluelink",
        genesisEmail = "Correo de la cuenta Genesis",
        kiaConnectEmail = "Correo de Kia Connect",
        regionUS = "Estados Unidos",
        regionCA = "Canadá",
        regionEU = "Europa",
        unlockFingerprint = "Desbloquear con huella",
        passwordLabel = "Contraseña",
        servicePin = "PIN de servicio",
        servicePinOptional = "PIN de servicio (opcional)",
        servicePinCaption = "Solo se necesita para comandos remotos. Déjalo en blanco si no estás seguro.",
        signInToTpl = "Iniciar sesión en %1\$s",
        forgotPassword = "¿Olvidaste tu contraseña?",
        savedSignIn = "Inicio guardado",
        copyLogs = "Copiar registros",
        blooReport = "Informe de Bloo",
        logsCopied = "Registros copiados",
        logsCopiedShort = "Registros copiados, acortados para caber",
        checking = "Comprobando…",
        updateAvailable = "Actualización disponible",
        checkForUpdates = "Buscar actualizaciones",
        privacyTitle = "Tu contraseña nunca sale de este teléfono, excepto para iniciar sesión",
        privacyCaptionTpl = "Tu contraseña y tu PIN de servicio están cifrados en este teléfono. Solo %1\$s los recibe, para iniciar sesión y enviar comandos.",
        yourManufacturer = "tu fabricante",
        readPrivacyPolicy = "Leer la política de privacidad",
        openInBrowser = "Abrir en el navegador",
        privacyPolicyTitle = "Política de privacidad",
        reauthChannelName = "Inicia sesión tras reiniciar",
        reauthChannelDesc = "Te pide iniciar sesión en Bloo después de que el teléfono se reinicia.",
        reauthTitle = "Inicia sesión en Bloo",
        reauthText = "Tu teléfono se reinició. Abre Bloo para iniciar sesión.",
    ),
    onboardingSetup = OnboardingSetupStrings(
        setupNotifTitle = "Notificaciones",
        setupNotifBody = "La carga, las alertas del vehículo y las actualizaciones de la app lo necesitan.",
        setupNotifOpenSettings = "Abrir ajustes de notificaciones",
        setupNotifTurnOn = "Activar notificaciones",
        setupBioTitle = "Bloqueo biométrico",
        setupBioBody = "Exige tus datos biométricos para abrir Bloo.",
        setupBioTurnOn = "Activar bloqueo biométrico",
        setupScreenLockTitle = "Bloqueo de pantalla",
        setupScreenLockBody = "Configura un bloqueo de pantalla en tu teléfono. Bloo lo usa.",
        setupSyncTitle = "Sincronizar entre dispositivos",
        setupSyncBodyOn = "Los ajustes y las fotos se respaldan en Google Drive.",
        setupSyncBodyOff = "Mantén los ajustes y las fotos iguales en todos tus dispositivos.",
        setupSyncButton = "Configurar sincronización con Drive",
        bioPromptTitle = "Activar bloqueo de la app",
        bioPromptSubtitle = "Confirma para exigir el bloqueo del teléfono al abrir Bloo",
        bioPromptOffTitle = "Desactivar bloqueo de la app",
        bioPromptOffSubtitle = "Confirma para dejar de exigirlo",
        bioVerifyFailedStillOn = "No se pudo verificar tu identidad. El bloqueo sigue activado.",
        bioVerifyFailedNotOn = "No se pudo verificar tu identidad. El bloqueo no se activó.",
        tipSwipeTitle = "Desliza entre vehículos",
        tipSwipeDesc = "Desliza la fila superior o la tarjeta principal para cambiar de vehículo.",
        tipTapTitle = "Toca para expandir, mantén para reordenar",
        tipTapDesc = "Toca una tarjeta para ver detalles. Mantén para reordenar.",
        tipRefreshTitle = "Mantén para actualizar",
        tipRefreshDesc = "Mantén para actualizar y obtener el último estado.",
        tipKeyboardTitle = "Atajos de teclado",
        tipKeyboardDesc = "Ctrl + / muestra los atajos de teclado.",
        tipTuneTitle = "Ajústalo cuando quieras",
        tipTuneDesc = "La configuración del vehículo está en Ajustes, por vehículo.",
        restoreTitle = "Restaurar desde sincronización",
        restoreBody = "¿Vienes de otro dispositivo? Elige su archivo de sincronización.",
        restoreButton = "Elegir archivo de sincronización",
        restoreNewHere = "¿Eres nuevo? Toca Siguiente para empezar de cero.",
        lookBothInSettings = "Ambos también están en Ajustes.",
        alertsLiveTitle = "Actualizaciones de carga en vivo",
        alertsLiveDesc = "Progreso y un botón Detener mientras un vehículo carga.",
        alertsChargeComplete = "Carga completada",
        alertsLeftUnlocked = "Sin bloquear",
        alertsDoorOpen = "Puerta abierta",
        alertsServiceDue = "Servicio vencido",
        watchCaption = "¿Tienes un reloj Wear OS? Bloo tiene una app para reloj con acciones rápidas y un Tile.",
        watchButton = "Configurar tu reloj",
        watchNoWatch = "¿Sin reloj? Sigue deslizando. Configúralo después en Ajustes.",
        chipOn = "Activado",
        chipRequired = "Obligatorio",
        demoChargeTitle = "Carga",
        featureAutolockDesc = "Bloquea tu vehículo cuando te alejas. Por vehículo en Ajustes.",
        featureLiveDesc = "Sigue la carga de un eléctrico desde la bandeja de notificaciones.",
        justAskTitle = "Solo pregunta",
        justAskDesc = "Busca «lock my car» o «start climate at 70» y ejecútalo desde la barra",
        syncDriveTitle = "Sincronízate con tu Drive",
        syncDriveDesc = "Los ajustes te siguen a tus teléfonos, vía Google Drive.",
        passwordStaysTitle = "Tu contraseña se queda en el teléfono",
        passwordStaysDesc = "Cifrada en este teléfono. Bloo no tiene servidor.",
        aiSummariesTitle = "Resúmenes de IA en el dispositivo",
        aiSummariesDesc = "Resúmenes de estado, hechos en tu teléfono.",
    ),
    onboardingDeck = OnboardingDeckStrings(
        restoreCardTitle = "Restaurar una configuración",
        restoreCardSummary = "Trae todo desde otro dispositivo, o sáltalo.",
        setupCardTitle = "Configuración rápida",
        setupCardSummary = "Notificaciones y un bloqueo para la app.",
        lookCardTitle = "Aspecto",
        lookCardSummary = "El tema y las unidades de distancia.",
        alertsCardTitle = "Qué avisarte",
        alertsCardSummary = "Qué alertas recibes.",
        watchCardTitle = "Tu reloj",
        watchCardSummary = "Acciones rápidas, un Tile y notificaciones en tu muñeca.",
        yourCar = "Tu vehículo",
        powertrainSuffix = ": qué lo impulsa",
        powertrainSummaryNew = "Un vehículo nuevo. ¿Gasolina, híbrido, enchufable o eléctrico?",
        powertrainSummary = "¿Gasolina, híbrido, enchufable o eléctrico?",
        surroundSuffix = ": vista envolvente 360°",
        surroundSummary = "Qué vehículos muestran las fotos de la cámara 360: modelos limitados, todos, o ninguno.",
        climateSuffix = ": asientos y climatización",
        climateSummary = "Qué asientos calientan o enfrían, y si el volante también.",
        tipsCardTitle = "Cómo moverte",
        tipsCardSummary = "Los gestos que vale la pena conocer.",
        featuresCardTitle = "Más cosas que Bloo puede hacer",
        featuresCardSummary = "Cosas que Bloo puede hacer que aún no conoces.",
    ),
    dialogs = DialogStrings(
        driveTitle = "Sincronización con Google Drive",
        driveBody = "Sincroniza los ajustes mediante un solo archivo de Drive.",
        driveOpenTitle = "Abrir desde Drive",
        driveOpenSubtitle = "Usa el archivo que otro dispositivo ya configuró.",
        driveWarnText = "Los demás dispositivos dejarán de sincronizarse con este.",
        driveStartNew = "Crear un archivo nuevo",
        driveReplaces = "Reemplaza el archivo compartido.",
        driveSaveToDrive = "Guardar en Drive",
        driveStartFresh = "Empieza de cero con los ajustes de este dispositivo.",
        cancel = "Cancelar",
        setupWatchTitle = "Configurar reloj",
        watchPlayBody = "Google Play instala Bloo en tu reloj.",
        watchPlayHowTo = "Primero empareja el reloj en la app Wear OS y luego instala Bloo desde Play Store. En este teléfono aparecerá en \"Apps en tus dispositivos\".",
        close = "Cerrar",
        yourWatch = "Tu reloj",
        watchConnectedTpl = "%1\$s ya está conectado a %2\$s. Bloo puede enviarle directamente la última versión de la app para reloj.",
        watchSideloadIntroTpl = "En esta copia, instalada desde un archivo, la app para reloj no viene de Google Play, así que %1\$s la instala mediante la depuración inalámbrica del propio reloj. Haz esto en el reloj:",
        watchStep1 = "1. Desliza hacia abajo desde la esfera del reloj → toca el engranaje (Ajustes).",
        watchStep2 = "2. Ajustes → Sistema → Acerca de → toca \"Número de compilación\" 7 veces, hasta que diga que eres desarrollador.",
        watchStep3 = "3. Vuelve atrás → Opciones para desarrolladores → activa \"Depuración inalámbrica\".",
        watchStep4 = "4. Comprueba que el reloj esté en el mismo Wi-Fi que este teléfono (Ajustes → Conectividad → Wi-Fi).",
        watchTickAllThree = "Marca las tres opciones siguientes cuando estén listas:",
        watchCheckWifi = "Mismo Wi-Fi que el teléfono",
        watchCheckDebug = "Opciones para desarrolladores activadas",
        watchCheckPair = "Depuración inalámbrica activada",
        watchPairOpen = "Abre \"Emparejar dispositivo nuevo\" en el reloj y escribe lo que muestra.",
        watchFieldIp = "Dirección IP del reloj",
        watchFieldPairingPort = "Puerto de emparejamiento",
        watchFieldPairingCode = "Código de emparejamiento Wi-Fi",
        watchPairCodeHint = "Ese código tiene seis dígitos. El puerto de emparejamiento es el que está junto a él, no el de la pantalla de depuración inalámbrica detrás.",
        watchInstallBackBody = "De vuelta en la pantalla principal de depuración inalámbrica del reloj, escribe el puerto que se muestra bajo la dirección IP (no el puerto de emparejamiento).",
        watchFieldConnectionPort = "Puerto de conexión",
        watchDownloadFailedTpl = "No se pudo descargar la app para reloj: %1\$s",
        watchFetching = "Descargando la app para reloj…",
        watchInstallKeepOpen = "Mantén abierta la pantalla de depuración inalámbrica del reloj todo el tiempo (el puerto cambia al salir), y permanece en el mismo Wi-Fi.",
        watchDoneInstalledTpl = "Bloo está instalado en el reloj. Ábrelo allí y se conectará a %1\$s.",
        watchDoneSecurityNote = "La depuración inalámbrica se desactivó en el reloj. Si sigue apareciendo activada, desactívala tú mismo (Opciones para desarrolladores) para que su puerto de depuración no quede abierto.",
        watchSendToWatch = "Enviar al reloj",
        watchPairButton = "Emparejar",
        watchInstallButton = "Instalar Bloo",
        watchStatusPairing = "Emparejando…",
        watchStatusConnecting = "Conectando…",
        watchStatusInstalling = "Instalando en el reloj…",
        watchStatusTurningOff = "Desactivando la depuración inalámbrica…",
        somethingWrong = "Algo salió mal",
    ),
    pebbleCore = PebbleCoreStrings(
        pebbleAi = "Resumen IA",
        pebbleClimate = "Climatización",
        pebbleDiagnostics = "Diagnósticos",
        pebbleCharge = "Carga",
        pebbleFuel = "Combustible",
        pebbleCarInfo = "Info. del vehículo",
        pebbleLocation = "Ubicación",
        pebbleTrips = "Viajes",
        loading = "Cargando…",
        noRecentTrips = "Sin viajes recientes",
        recentCountTpl = "%1\$s recientes",
        fetchingHistory = "Obteniendo historial de viajes…",
        noTripData = "Aún sin datos de viajes.",
        noRecentTripsBody = "Este vehículo no reporta viajes recientes.",
        statTime = "Tiempo",
        statIdle = "En reposo",
        statAvg = "Prom.",
        statMax = "Máx.",
        statUsed = "Usado",
        statRegen = "Regeneración",
        on = "Activado",
        off = "Desactivado",
        open = "Abierto",
        unlockedWhileParked = "desbloqueado estando estacionado",
        statDoors = "Puertas",
        statRange = "Autonomía",
        statOdometer = "Odómetro",
        sectionStatus = "Estado",
        rowEngine = "Motor",
        rowDoorsOpen = "Puertas abiertas",
        rowWindowsOpen = "Ventanas abiertas",
        rowTrunk = "Maletero",
        rowHood = "Capó",
        rowAccessoryPower = "Alimentación de accesorios",
        rowRunning = "En marcha",
        rowDefrost = "Desempañado",
        rowSetpoint = "Temperatura ajustada",
        rowSteeringWheelHeat = "Calefacción del volante",
        rowMirrorHeat = "Espejos térmicos",
        rowRearDefroster = "Desempañador trasero",
        sectionBatteryCharging = "Batería y carga",
        section12v = "Batería 12V",
        rowTimeToFull = "Tiempo de carga",
        rowCharger = "Cargador",
        rowChargeLimit = "Límite de carga",
        rowParkedAt = "Estacionado en",
        rowLastRefreshed = "Última actualización",
        sectionServiceIdentity = "Servicio e identidad",
        rowVin = "VIN",
        rowLicencePlate = "Placa",
        rowLastServiceAt = "Último servicio a los",
        rowNextServiceDue = "Próximo servicio a los",
        serviceToGoTpl = " · faltan %1\$s",
        serviceOverdueTpl = " · vencido hace %1\$s",
        serviceSetInSettings = "Configura el kilometraje de servicio en Ajustes.",
        ownersSectionTpl = "Propietarios de %1\$s",
        locked = "Bloqueado",
        unlocked = "Desbloqueado",
        openTpl = "Abierto: %1\$s",
        windowsOpenTpl = "ventanas abiertas: %1\$s",
        trunkOpen = "maletero abierto",
        hoodOpen = "capó abierto",
        tirePressure = "Presión de neumáticos",
        warning = "Advertencia",
        ok = "OK",
        tireFrontLeft = "Delantero izquierdo",
        tireFrontRight = "Delantero derecho",
        tireRearLeft = "Trasero izquierdo",
        tireRearRight = "Trasero derecho",
        driveBattery = "Batería de tracción",
        climateSetpoint = "Temperatura de climatización",
        lowFuel = "Combustible bajo",
        washerFluid = "Líquido limpiaparabrisas",
        low = "Bajo",
        brakeFluid = "Líquido de frenos",
        check = "Revisar",
        keyFobBattery = "Batería del mando",
        keyFob = "Mando",
        seatHeatVentActive = "Asiento con calor/ventilación activo",
        plug = "Conector",
        lockRow = "Bloqueo",
        carUnlockedParked = "El vehículo está desbloqueado y estacionado",
        noData = "Sin datos",
        allSystemsOk = "Todo correcto",
        oneIssue = "1 problema",
        issuesTpl = "%1\$s problemas",
        diagWarningTitle = "Advertencia de diagnósticos",
        noDiagnosticsYet = "Aún no hay diagnósticos.",
        issueTirePressure = "advertencia de presión de neumáticos",
        issueLowFuel = "combustible bajo",
        issueWasherLow = "líquido limpiaparabrisas bajo",
        issueBrakeFluid = "revisar líquido de frenos",
        issueKeyFobLow = "batería del mando baja",
        diagSectionTires = "Neumáticos",
        diagSectionDoorsAlerts = "Puertas y alertas",
        diagSectionFluidsKey = "Fluidos y mando",
        diagSectionBatteryRange = "Batería y autonomía",
        diagSectionClimateComfort = "Clima y confort",
        fromTheCar = "Del vehículo",
        yes = "Sí",
        no = "No",
        seatDriver = "Conductor",
        seatPassenger = "Pasajero",
        seatRearLeft = "Trasero izquierdo",
        seatRearRight = "Trasero derecho",
        fetchingLiveStatus = "Obteniendo el estado en vivo…",
        noStatusYet = "Aún no hay estado.",
    ),
    pebbleActions = PebbleActionsStrings(
        ownersAppTpl = "App de %1\$s",
        ownersSite = "Sitio de propietarios",
        carStore = "Tienda del vehículo",
        chargingHistory = "Historial de carga",
        chargersNearby = "Cargadores cercanos",
        planTrip = "Planificar un viaje",
        chargeLimits = "Límites de carga",
        openChargePort = "Abrir puerto de carga",
        closeChargePort = "Cerrar puerto de carga",
        preconditionBattery = "Preacondicionar batería",
        stopPreconditioning = "Detener preacondicionamiento",
        surroundView = "Vista envolvente",
        surroundRefused = "Bluelink rechazó las fotos de este vehículo en esta cuenta",
        surround3d = "Alrededores 3D",
        scheduleService = "Programar servicio",
        manuals = "Manuales",
        roadside = "Asistencia en carretera",
        digitalKey = "Llave digital",
        ownerGroupAppAccount = "App y cuenta",
        ownerGroupService = "Servicio",
        ownerGroupDigitalKey = "Llave digital del vehículo",
        onRunning = "Activado · en marcha",
        start = "Iniciar",
        stop = "Detener",
        climateEngineWarn = "Los cambios pueden rechazarse mientras el vehículo está en marcha.",
        aiSummarizing = "Resumiendo…",
        aiSummaryReady = "Resumen listo",
        aiOnDemand = "Bajo demanda",
        summarize = "Resumir",
        aiBody = "Resume el último estado de tu vehículo, en tu dispositivo.",
        aiReflectsTpl = "Refleja la última actualización. Toca %1\$s para actualizar.",
        charging = "Cargando",
        pluggedIdle = "Conectado · en reposo",
        notPlugged = "No conectado",
        unavailableRunning = "No disponible mientras el vehículo está en marcha.",
        acHomeLimit = "Límite de CA (casa)",
        dcFastLimit = "Límite de CC (rápida)",
        fuelLevel = "Nivel de combustible",
        rangeDte = "Autonomía (distancia hasta vacío)",
        noFuelData = "No se reportan datos de combustible.",
        set = "Aplicar",
        chargeLimitDescTpl = "%1\$s, %2\$s por ciento",
        increaseBy10 = "Aumentar un 10 por ciento",
        locate = "Localizar",
        locationOffToast = "La ubicación está desactivada. Actívala en Ajustes.",
        located = "Localizado",
        notLocatedYet = "Aún no localizado",
        tapLocateTpl = "Toca %1\$s para consultar la posición actual del vehículo.",
        mapOfCarTpl = "Mapa que muestra dónde está %1\$s",
        expand = "Expandir",
        openInMaps = "Abrir en Mapas",
        rowDistance = "Distancia",
        atTheCar = "En el vehículo",
        climateCantStartRunning = "La climatización no puede iniciarse mientras el vehículo está en marcha.",
        climateOnAtCarReadOnly = "Activada en el vehículo. Solo lectura mientras está en marcha.",
        setTo = "Ajustada a",
        driverSeat = "Asiento del conductor",
        passengerSeat = "Asiento del pasajero",
        rearLeftSeat = "Asiento trasero izquierdo",
        rearRightSeat = "Asiento trasero derecho",
        smartClimate = "Climatización inteligente",
        stopClimate = "Detener climatización",
        outsideTpl = "%1\$s fuera",
        startSmartClimate = "Iniciar climatización inteligente",
        colder = "Más frío",
        hotter = "Más caliente",
        startAtTpl = "Iniciar a %1\$s",
        whyBtn = "¿Por qué?",
        hideWhy = "Ocultar motivo",
        nameLabel = "Nombre",
        save = "Guardar",
        presetWord = "Preajuste",
        runsFor = "Funciona durante",
        minutesTpl = "%1\$s min",
        steeringWheel = "Volante",
        rearLeft = "Trasero izquierdo",
        rearRight = "Trasero derecho",
        nothingElseOn = "No hay nada más activado.",
        seatHighCool = "Ventilación alta",
        seatMedCool = "Ventilación media",
        seatLowCool = "Ventilación baja",
        seatLowHeat = "Calefacción baja",
        seatMedHeat = "Calefacción media",
        seatHighHeat = "Calefacción alta",
        sliderCool = "Frío",
        sliderHeat = "Calor",
        temperature = "Temperatura",
        durationLabel = "Duración",
        seatTemperatures = "Temperatura de los asientos",
        ventilatedSeatsAddCooling = "¿Asientos ventilados? Añade refrigeración",
        saveAsPreset = "Guardar como preajuste",
        presetsLabel = "Preajustes",
        editPreset = "Editar preajuste",
        editTpl = "Editar %1\$s",
        deleteTpl = "Eliminar %1\$s",
        wheelLow = "Bajo",
        wheelHigh = "Alto",
        nextHours = "Próximas horas",
        nowLabel = "Ahora",
        amMarker = "a. m.",
        pmMarker = "p. m.",
        feelsLikeRow = "Sensación térmica",
        highLowRow = "Máx. / mín.",
        humidityRow = "Humedad",
        windRow = "Viento",
        thisWeek = "Esta semana",
        todayLabel = "Hoy",
        hereAndAtTheCar = "Aquí y en el vehículo",
        carLocationSubtitle = "Ubicación del vehículo",
        yourLocation = "Tu ubicación",
        dcFastChargeLabel = "Carga rápida de CC",
        acHomeChargeLabel = "CA (casa o trabajo)",
        setLimitsButton = "Establecer límites",
        chargeLimitsSetOnlyNote = "Los límites actuales del vehículo no se muestran para los vehículos canadienses. Establece los que quieras.",
        carStoreNote = "Funciones bajo demanda de Hyundai. Lo que puedes comprar lo decide Hyundai.",
        carStoreOpenError = "Bluelink no pudo abrir la tienda para este vehículo.",
        unlockBlooSubtitle = "Confirma que eres tú para acceder a tus vehículos",
    ),
    settings = SettingsStrings(
        visualsTitle = "Visual",
        unitsAutoNote = "Automático sigue el valor del sistema. Las unidades se combinan libremente.",
        sizeGroup = "Tamaño",
        welcomeCardsGroup = "Tarjetas de bienvenida",
        showWelcomeCards = "Mostrar tarjetas de bienvenida",
        handGroup = "Mano",
        handGroupDesc = "Derecha pone los controles principales a la derecha; Izquierda refleja toda la app para usarla con una mano. Automático sigue la dirección del idioma.",
        keyboardGroup = "Teclado",
        keyboardGroupDesc = "Atajos de teclado. Pulsa F1 para verlos.",
        showKeyboardShortcuts = "Mostrar atajos de teclado",
        themeSystem = "Sistema",
        themeLight = "Claro",
        themeDark = "Oscuro",
        unitMetric = "Métrico",
        unitImperial = "Imperial",
        fontGroup = "Fuente",
        classicHeadings = "Títulos clásicos",
        classicHeadingsDesc = "Títulos y encabezados con serif.",
        soundsVibrationTitle = "Sonidos y vibración",
        modeGroup = "Modo",
        dynamicColor = "Color dinámico (Material You)",
        dynamicColorDesc = "Bloo usa la paleta de tu fondo de pantalla (Android 12+).",
        styleGroup = "Estilo",
        builtInPalettes = "Paletas integradas",
        customPalettes = "Paletas personalizadas",
        newCustomPalette = "Nueva paleta personalizada",
        newItem = "Nueva",
        unitsLabel = "Unidades",
        phoneHandLabel = "Mano del teléfono",
        autoOption = "Automático",
        handRight = "Derecha",
        handLeft = "Izquierda",
        distanceMileageLabel = "Distancia y kilometraje",
        milesOption = "Millas",
        kmOption = "Km",
        glassLabel = "Cristal",
        glassUltraCaption = "Ultra pone cristal en cada tarjeta. Pesado en teléfonos antiguos.",
        glassFrosted = "Esmerilado",
        glassMedium = "Medio",
        glassSoftClear = "Suave transparente",
        glassClear = "Transparente",
        glassCrystal = "Cristal",
        glassUltra = "Ultra",
        customPaletteName = "Personalizada",
        newPaletteTitle = "Nueva paleta",
        editPaletteTpl = "Editar \"%1\$s\"",
        primaryColour = "Color primario",
        customSecondary = "Secundario personalizado",
        secondaryColour = "Color secundario",
        customTertiary = "Terciario personalizado",
        tertiaryColour = "Color terciario",
        vibrancyLabel = "Vibración",
        vibrancyMuted = "Atenuado",
        vibrancyNormal = "Normal",
        vibrancyVivid = "Vívido",
        scaleLabel = "Escala",
        textLayoutScale = "Escala de texto y diseño",
        appearanceLabel = "Apariencia",
        powertrainGas = "Gasolina",
        powertrainHybrid = "Híbrido",
        powertrainPhev = "PHEV",
        powertrainEv = "EV",
        surroundLimitedTrims = "Modelos limitados",
        surroundAlways = "Siempre",
        photoGroup = "Foto",
        floatingPhoto = "Foto flotante",
        floatingPhotoDesc = "El nombre y la carga rodean la foto, no van sobre ella.",
        carGroup = "Vehículo",
        powertrainLabel = "Tren motriz",
        headUnitLabel = "Unidad principal",
        headUnitReadCaption = "Leído de la cuenta de tu vehículo. Cámbialo si está mal.",
        headUnitPickCaption = "La cuenta de tu vehículo no lo indica. Elige la tuya.",
        surroundViewCaption = "Limitado: modelos ccNC limitados. Siempre: todos los vehículos ccNC. Desactivado: oculto.",
        surroundNeedsCcNc = "Necesita una unidad ccNC. Este vehículo es Gen5W, así que permanece oculta.",
        surroundRefusedRetry = "Bluelink rechazó la solicitud de fotos de este vehículo, así que está oculta. Elige un ajuste para intentarlo de nuevo.",
        climateGroupDesc = "Qué asientos calientan o enfrían.",
        heatedSteeringWheel = "Volante calefactado",
        startRunsLabel = "El inicio ejecuta",
        smartOption = "Inteligente",
        smartClimatePanel = "Panel de climatización inteligente",
        serviceGroup = "Servicio",
        lastServiceMi = "Último servicio (mi)",
        intervalMi = "Intervalo (mi)",
        licencePlateLabel = "Placa",
        frontPassenger = "Pasajero delantero",
        heatChip = "Calor",
        coolChip = "Frío",
        logsReportsTitle = "Registros e informes",
        loggingOffStatus = "Registro desactivado",
        logLinesTpl = "%1\$s líneas de registro",
        loggingGroup = "Registro",
        loggingGroupDesc = "Simple registra lo que hace la app. Avanzado también mide cada fotograma (un poco más lento). Desactivado no registra nada.",
        logLevelSimple = "Simple",
        logLevelAdvanced = "Avanzado",
        seatConfigProbe = "Sonda de configuración de asientos",
        seatProbeCaption = "Pregunta a Kia la configuración de calor/frío de cada asiento y la registra. Solo para informes sobre asientos.",
        sendReportGroup = "Enviar un informe",
        reportIncludesPrivate = "El próximo informe incluye tus VIN, nombres de vehículos, correo y lugares.",
        reportStripsPrivate = "Un archivo con todo lo necesario. Se eliminan VIN, nombres, correos, lugares y tokens.",
        saveToDownloads = "Guardar en Descargas",
        savedToTpl = "Guardado en %1\$s",
        couldntSaveReport = "No se pudo guardar el informe",
        copyActionReport = "Copiar",
        reportCopied = "Informe copiado",
        reportCopiedShort = "Informe copiado, acortado: Guardar en Descargas lo tiene completo",
        shareAction = "Compartir",
        sendTheReport = "Enviar el informe",
        takePrivateOutAgain = "Quitar los datos privados otra vez",
        includePrivateDetails = "Incluir datos privados…",
        howToSendLogGroup = "Cómo enviar un registro en GitHub",
        logGuideStep1 = "Activa el registro arriba: Simple para un problema, Avanzado para lentitud.",
        logGuideStep2 = "Haz que ocurra de nuevo. Para lentitud, usa la app un minuto o ejecuta la referencia en Más herramientas.",
        logGuideStep3 = "Toca «Abrir incidencia con registro»: se abre con tu compilación, teléfono y las líneas más recientes, sin datos privados. También se copia el informe completo, por si necesitas pegarlo.",
        logGuideStep4 = "Di qué hiciste y qué pasó, y envíalo. O guarda en Descargas arriba y adjunta el archivo.",
        openIssueWithLog = "Abrir incidencia con registro",
        wholeReportCopiedMsg = "El informe completo también se copió: pégalo en la incidencia si hace falta más",
        openGithubIssue = "Abrir una incidencia en GitHub",
        hideTools = "Ocultar herramientas",
        moreTools = "Más herramientas",
        performanceGroup = "Rendimiento",
        performanceGroupDesc = "La referencia se desplaza y desliza sola con cada efecto activado y desactivado (unos dos minutos: no toques el teléfono). Su informe se guarda en Descargas. Un rastreo registra todos los hilos durante diez segundos.",
        runEffectsBenchmark = "Ejecutar referencia de efectos",
        benchmarkWaitingHint = "Vuelve a la página de un vehículo: la referencia inicia ahí",
        recordTrace10s = "Grabar rastreo de 10 s",
        resetTimings = "Restablecer tiempos",
        onDeviceAiLabel = "IA en el dispositivo (Gemini Nano)",
        checkAgainButton = "Comprobar de nuevo",
        recentActivityGroup = "Actividad reciente",
        recentActivityDesc = "Las líneas más recientes. El informe completo tiene todas, sin datos privados.",
        noActivityYet = "Aún no hay actividad.",
        clearLogButton = "Borrar el registro",
        includePrivateTitle = "¿Incluir datos privados?",
        includePrivateBody = "El próximo informe incluiría los VIN y nombres de tus vehículos, tu correo y dónde han estado. Hazlo solo si quien arregla el problema lo pide.",
        continueButton = "Continuar",
        areYouSureTitle = "¿Estás seguro?",
        areYouSureBody = "Cualquiera que vea el informe puede leer estos datos (en GitHub, todos). Solo el próximo informe.",
        includeThemButton = "Incluirlos",
        creditsTitle = "Créditos",
        creditCoilDesc = "Carga de imágenes en toda la app: fotos de vehículos, mosaicos de mapas, todo.",
        creditHazeDesc = "Desenfoque real del fondo tras la barra de estado y la hoja del mapa a pantalla completa.",
        creditAutoLockDesc = "AutoLock portado desde la implementación original de referencia de Vel-San.",
        creditComposeDesc = "El kit de Compose con el que está creada toda la app.",
        creditKotlinDesc = "El lenguaje en el que está escrito todo esto, de principio a fin.",
        creditSerializationDesc = "Cada ajuste guardado y respuesta en caché.",
        creditOkHttpDesc = "Cada solicitud de red que hace esta app.",
        creditOsmDesc = "Mosaicos del mapa: © colaboradores de OpenStreetMap.",
        creditShizukuDesc = "Ruta opcional de instalación silenciosa para actualizaciones, sin el aviso manual de «Instalar de todos modos».",
        openLinkDesc = "Abrir enlace",
        hexColourLabel = "Color hexadecimal",
        hexColourInvalid = "Color no válido",
        huePickerDesc = "Selector de tono. Usa el campo hexadecimal para valores exactos.",
        saturationPickerDesc = "Saturación y brillo. O escribe un hexadecimal abajo.",
        onLatestBuild = "Ya tienes la última versión.",
        installAllowAgain = "Permite instalaciones para Bloo y luego toca Instalar otra vez.",
        installerOpenFailed = "No se pudo abrir el instalador. Busca Bloo.apk en Descargas.",
        simpleModeWord = "Simple",
        advancedModeWord = "Avanzado",
        noCarsYetHeader = "Aún no hay vehículos",
        carCountTpl = "%1\$s vehículo%2\$s",
        noDeviceLocation = "Sin ubicación del dispositivo. Elige un lugar.",
        checkedWithGooglePlay = "Verificado con Google Play.",
        updateAvailableTpl = "Actualización disponible: %1\$s",
        couldNotReachGitHub = "No se pudo contactar GitHub para buscar actualizaciones.",
        useBrowserLinkToUpdate = "Usa el enlace del navegador para actualizar.",
        updateFileMissing = "Falta el archivo de actualización. Toca Actualizar para descargarlo de nuevo.",
        grantShizukuAccess = "Concede acceso a Shizuku para instalar actualizaciones en segundo plano.",
        installingUpdate = "Instalando actualización…",
        shizukuDeniedFallback = "Shizuku denegado. Usando el instalador normal.",
        startShizukuFirst = "Inicia Shizuku y Bloo podrá instalar actualizaciones en segundo plano.",
        phoneRestartedSignIn = "Tu teléfono se reinició. Inicia sesión otra vez para continuar.",
        refreshFailed = "Error al actualizar",
        couldNotLoadStatus = "No se pudo cargar el estado",
        chargeRefreshFailed = "Error al actualizar la carga",
    ),
    account = AccountStrings(
        syncedDevicesGroup = "Dispositivos sincronizados",
        signWatchInTpl = "Iniciar sesión en %1\$s",
        watchNameFallback = "reloj",
        watchSignedInTpl = "%1\$s está conectado e inició sesión",
        thisPhone = "este teléfono",
        phonesCountOne = "%1\$s teléfono",
        phonesCountMany = "%1\$s teléfonos",
        isPrimaryTpl = " · %1\$s es el principal",
        watchSignedInDetail = "Sesión iniciada · controla tu vehículo por sí solo",
        watchConnectedDetail = "Conectado · aún sin sesión iniciada",
        signWatchInButton = "Iniciar sesión del reloj",
        signWatchInCaption = "Le permite controlar tu vehículo sin este teléfono",
        connectsToTpl = "Se conecta a %1\$s",
        removeDeviceTpl = "¿Eliminar %1\$s?",
        thisWatch = "este reloj",
        removedEverywhere = "Eliminado en todas partes. Volverá si se vuelve a sincronizar.",
        removeButton = "Eliminar",
        keepButton = "Mantener",
        renameDeviceTitle = "Renombrar este dispositivo",
        renameDeviceBody = "Se muestra en la lista de dispositivos en todos tus dispositivos sincronizados.",
        deviceNameLabel = "Nombre del dispositivo",
        thisDevice = "Este dispositivo",
        backupSyncTitle = "Respaldo y sincronización",
        syncNotSetUp = "Sin configurar",
        syncFailed = "Error de sincronización",
        syncedAgoTpl = "Sincronizado %1\$s",
        syncActive = "Activo",
        driveSyncTitle = "Sincronización con Drive",
        driveSyncCaption = "Un solo archivo en tu Google Drive, compartido por todos los dispositivos.",
        setUpAutoSync = "Configurar sincronización automática",
        syncNow = "Sincronizar ahora",
        driveFileGroup = "Archivo de Drive",
        syncOverLabel = "Sincronizar por",
        wifiOnlyOption = "Solo Wi-Fi",
        anyNetworkOption = "Cualquier red",
        changeDriveFile = "Cambiar archivo de Drive",
        tapAgainDisable = "Toca de nuevo para desactivar",
        disableSync = "Desactivar",
        hideDiagnostics = "Ocultar diagnósticos",
        lastSyncedRow = "Última sincronización",
        neverSynced = "Nunca",
        fileIdRow = "ID del archivo",
        testSyncAction = "Probar sincronización",
        pullFromPrimary = "Tomar del dispositivo principal",
        manualBackupGroup = "Respaldo manual",
        manualBackupDesc = "Un archivo de respaldo único. Nunca incluye credenciales.",
        exportAction = "Exportar",
        restoreAction = "Restaurar",
        alertsAllOff = "Todo desactivado",
        alertsOnTpl = "%1\$s de %2\$s activadas",
        chargingGroup = "Carga",
        liveChargingDesc = "Progreso, el límite de carga y un botón Detener.",
        liveNotShowing = "¿No aparece la notificación en vivo?",
        chargeCompleteDesc = "Cuando termina una sesión de carga.",
        battery12VLow = "Batería de 12V baja",
        battery12VLowDesc = "Cuando la batería de 12V del vehículo baja del 30%.",
        tyrePressureWarning = "Advertencia de presión de neumáticos",
        tyrePressureDesc = "Cuando el vehículo muestra una advertencia de presión de neumáticos.",
        watchLowBatteryTitle = "Batería baja en el reloj",
        watchLowBatteryDesc = "Tu reloj avisa por debajo del 20%, sin cargar.",
        carAlertsGroup = "Alertas del vehículo",
        unlockedOverTpl = "Desbloqueado por más de %1\$s min.",
        minutesBeforeAlerting = "Minutos antes de alertar",
        doorOpenOverTpl = "Abierta por más de %1\$s min.",
        carLeftRunning = "Vehículo en marcha",
        runningOverTpl = "En marcha por más de %1\$s min.",
        carStartedTitle = "Vehículo encendido",
        carStartedDesc = "Cada vez que arranca el motor.",
        alertsCadenceNote = "Aproximadamente cada 30 minutos, y nunca mientras un vehículo conduce.",
        serviceDueDesc = "Cuando el odómetro supera el intervalo de servicio.",
        autolockAlertsTitle = "Alertas de AutoLock",
        autolockAlertsDesc = "Cuando AutoLock bloquea el vehículo, o lo haría.",
        watcherHideCaption = "La notificación de vigilancia de AutoLock puede ocultarse en los ajustes de Android.",
        hideWatcherNotification = "Ocultar notificación de vigilancia",
        needsAttentionGroup = "Requiere atención",
        attentionBackgroundTitle = "Las alertas pueden no llegar con la app cerrada",
        allowBackgroundActivity = "Permitir actividad en segundo plano",
        attentionActivityTitle = "AutoLock no puede saber que te alejaste",
        allowPhysicalActivity = "Permitir actividad física",
        attentionAlarmsTitle = "AutoLock puede bloquear tarde",
        allowAlarmsReminders = "Permitir alarmas y recordatorios",
        attentionChipTitle = "La barra de carga no llega a la barra de estado",
        openSystemSettings = "Abrir ajustes del sistema",
        liveUpdateNotShowing = "¿No aparece la actualización en vivo?",
        troubleshootIntro = "Algunas cosas para revisar, en orden:",
        troubleshootStep1 = "¿No es confiable tras iniciar la carga? Toca «Toca para corregir» arriba.",
        troubleshootStep1Samsung = " Samsung: permite también Bloo en Ajustes → Batería.",
        troubleshootStep2 = "Comprueba que «Actualizaciones de carga en vivo» esté activado y que el vehículo esté cargando.",
        troubleshootStep3 = "En Android 16 e inferior solo se muestra la barra de progreso en la bandeja.",
        troubleshootStep4 = "En Android 16+, toca «Toca para corregir» arriba para permitir las actualizaciones en vivo.",
        troubleshootStep5 = "Samsung también tiene un interruptor aparte de «Notificaciones en vivo» en Ajustes → Opciones para desarrolladores.",
        openDeveloperOptions = "Abrir opciones para desarrolladores",
        doorsAndLock = "Puertas y bloqueo",
        pebbleWord = "Tarjeta",
        healthRow = "Estado",
        sectionRow = "Sección",
        posFrontLeft = "delantera izquierda",
        posFrontRight = "delantera derecha",
        posRearLeft = "trasera izquierda",
        posRearRight = "trasera derecha",
        doorTpl = "puerta %1\$s",
        windowTpl = "ventana %1\$s",
        trunkWord = "maletero",
        hoodWord = "capó",
        allClosed = "Todo cerrado",
        showOnMap = "Mostrar en el mapa",
        verifyItsYou = "Verifica tu identidad",
        enterYourCode = "Ingresa tu código",
        kiaOtpWhere = "Kia necesita un código único. ¿A dónde debe enviarse?",
        emailOption = "Correo",
        textMessageOption = "Mensaje de texto",
        otpTexted = "Te enviamos un código único por mensaje de texto.",
        otpEmailed = "Te enviamos un código único por correo.",
        otpCanadaEmailed = "Enviamos un código único por correo para verificar este inicio de sesión.",
        otpCanadaEmailedToTpl = "Enviamos un código único por correo a %1\$s para verificar este inicio de sesión.",
        codeLabel = "Código",
        verifyButton = "Verificar",
        updateOnPlay = "Hay una versión más reciente en Google Play.",
        updateInstalling = "Instalando…",
        updateDownloadedReady = "Descargado. Listo para instalar.",
        updateDownloading = "Descargando…",
        updateReadyDownload = "Una versión más reciente está lista para descargar.",
        updateOnGitHub = "Hay una versión más reciente en GitHub.",
        updateButton = "Actualizar",
        installNowButton = "Instalar ahora",
        installButton = "Instalar",
        downloadButton = "Descargar",
        openReleasePage = "Abrir página de la versión",
        couldntOpenRelease = "No se pudo abrir la página de la versión.",
        laterButton = "Más tarde",
        releaseNotes = "Notas de la versión",
        hideDetails = "Ocultar detalles",
        detailsButton = "Detalles",
        checkAction = "Buscar",
        releasesButton = "Versiones",
        installHelpNoShizuku = "Sin Shizuku, toca «Más detalles» y luego «Instalar de todos modos».",
        installHelpStep1Tap = "1. Toca «Actualizar» y luego «Instalar» cuando se descargue",
        installHelpStep1Open = "1. Descarga el APK y luego ábrelo",
        installHelpStep2 = "2. Si ves «Bloqueado por Play Protect», toca «Más detalles» → «Instalar de todos modos»",
        installSeamlesslyToggle = "Instalar sin interrupciones (Shizuku)",
        ),
        accountExtra = AccountExtraStrings(
        skipsInstallerCaption = "Salta el instalador de Android. Sin root.",
        getShizuku = "Obtener Shizuku",
        playReadyTitle = "Listo en Google Play",
        playUpToDateTitle = "Actualizado en Google Play",
        playHandlesUpdates = "Google Play se encarga de las actualizaciones.",
        updateInPlayButton = "Actualizar en Google Play",
        joinTesting = "Unirme a las pruebas",
        playStoreLink = "Play Store",
        googlePlayWord = "Google Play",
        remindMe = "Recuérdame",
        notNow = "Ahora no",
        statusInstallingShizuku = "Instalando silenciosamente vía Shizuku…",
        statusDownloading = "Descargando",
        statusDownloadedShizuku = "Descargado · se instala vía Shizuku",
        statusDownloadedTapInstall = "Descargado · toca Instalar",
        statusSeamless = "Se instala vía Shizuku, sin avisos",
        statusReadyToDownload = "Listo para descargar",
        chargersFetchFailed = "Bluelink no entregó los cargadores cercanos a este vehículo.",
        chargersNearbyNoteTpl = "Cargadores públicos a menos de %1\$s km del vehículo, el más cercano primero. Toca uno para iniciar una carga paga.",
        chargersEmptyTpl = "No hay cargadores públicos a menos de %1\$s km.",
        freeCountTpl = "%1\$s de %2\$s libres",
        upToKwTpl = "hasta %1\$s kW",
        chargePriceFailed = "Bluelink no entregó el precio de este cargador.",
        startPaidChargeTitle = "¿Iniciar una carga paga?",
        chargedToTpl = "Cargo a %1\$s",
        spendsMoneyCaption = "Esto gasta dinero de tu cuenta Bluelink. Nada inicia hasta que tocas Iniciar.",
        startingLabel = "Iniciando…",
        chargeDidntStart = "La carga no inició.",
        chargingAtTpl = "Cargando en %1\$s",
        waitingFirstReading = "Esperando la primera lectura…",
        stoppingLabel = "Deteniendo…",
        stopChargeButton = "Detener carga",
        chargeDidntStop = "La carga no se detuvo. Inténtalo de nuevo.",
        surround3dDownloadingModels = "Descargando los modelos",
        surround3dBuildFailed = "No se pudo construir la vista 3D.",
        surround3dOutOfMemory = "El teléfono se quedó sin memoria al construir la vista 3D.",
        surround3dAskPhotosFirst = "Pide primero las fotos envolventes al vehículo y vuelve aquí.",
        surround3dModelsNoteTpl = "La vista 3D necesita tres modelos, unos %1\$s MB, descargados una sola vez desde las páginas de GitHub de sus creadores. Mejor con Wi-Fi.",
        downloadAndBuild = "Descargar y construir",
        building3dView = "Construyendo la vista 3D",
        showSimpleView = "Mostrar la vista simple",
        showPaintedView = "Mostrar la vista pintada",
        build3dView = "Construir la vista 3D",
        surround3dReadingPhotos = "Leyendo las fotos",
        surround3dMissingViews = "Estas fotos no tienen las cuatro vistas de cámara.",
        surround3dWrongSize = "Estas fotos tienen un tamaño distinto al de calibración de las cámaras.",
        surround3dPaintingFloor = "Pintando el suelo que las cámaras no vieron",
        surround3dStitching = "Uniendo los alrededores lejanos",
        shortcutShowThese = "Mostrar estos atajos",
        shortcutSearchSettings = "Buscar en ajustes",
        shortcutRefreshCar = "Actualizar el vehículo",
        shortcutNextCar = "Vehículo siguiente",
        shortcutPreviousCar = "Vehículo anterior",
        shortcutGoToCar = "Ir a ese vehículo",
        shortcutOpenSettings = "Abrir ajustes",
        shortcutLockCar = "Bloquear el vehículo",
        shortcutUnlockCar = "Desbloquear el vehículo",
        shortcutClimate = "Iniciar o detener la climatización",
        shortcutGoBack = "Volver o cerrar",
        keyboardShortcutsTitle = "Atajos de teclado",
        showRecentActions = "Mostrar acciones remotas recientes",
        hideRecentActions = "Ocultar acciones remotas recientes",
        sendingLabel = "Enviando…",
        unknownState = "Desconocido",
        unlockAction = "Desbloquear",
        lockAction = "Bloquear",
        flashLightsDesc = "Destellar luces",
        hornLightsDesc = "Bocina y luces",
        tryAgainButton = "Reintentar",
        fullScreenDesc = "Pantalla completa",
        exitFullScreenDesc = "Salir de pantalla completa",
        yearRow = "Año",
        trimRow = "Versión",
        modelRow = "Modelo",
        aiAnswerTitle = "Respuesta de la IA",
        aiThinking = "Pensando…",
        didYouMean = "¿Quisiste decir?",
        aiCommandFallbackName = "tu vehículo",
        aiWorking = "Trabajando…",
        runItButton = "Ejecutar",
        commandFailed = "El comando falló",
        locationDeniedMsg = "Permiso de ubicación denegado. Escribe un lugar.",
        setSettingTextTpl = "Ajustar %1\$s a «%2\$s»",
        turnSettingTpl = "Cambiar %1\$s a %2\$s",
        setSettingToTpl = "Ajustar %1\$s a %2\$s",
        alreadySetSuffix = " (ya ajustado)",
        runButton = "Ejecutar",
        applyButton = "Aplicar",
        openingAppTpl = "Abriendo %1\$s",
        actionCardTitle = "Acción",
        whichCarExample = "vehículo",
        whichCarTpl = "¿Qué vehículo? Menciona su nombre, p. ej. «%1\$s my %2\$s».",
        ),
    autolock = AutoLockStrings(
        autolockTitle = "AutoLock",
        autolockGroupDescTpl = "Bloquea %1\$s cuando te alejas.",
        autolockFinishSteps = "Completa estos cuatro pasos para activarlo.",
        stepBluetoothPermission = "1. Permiso de Bluetooth",
        grantedWord = "Concedido",
        notGrantedWord = "No concedido",
        bluetoothCaption = "Permite que Bloo detecte la desconexión del vehículo.",
        allowBluetooth = "Permitir Bluetooth",
        stepNotifications = "2. Notificaciones",
        allowedWord = "Permitido",
        notAllowedWord = "No permitido",
        notificationsCaption = "Muestra el progreso. Opcional.",
        allowNotifications = "Permitir notificaciones",
        stepBackgroundActivity = "3. Actividad en segundo plano",
        unrestrictedWord = "Sin restricciones",
        restrictedWord = "Restringido",
        backgroundCaption = "Evita que Android pause AutoLock.",
        stepCarBluetooth = "4. Dispositivo Bluetooth del vehículo",
        notSetWord = "Sin configurar",
        pickHeadUnitCaption = "Elige la unidad principal del vehículo, no tu teléfono.",
        chooseDevice = "Elegir dispositivo",
        changeDevice = "Cambiar dispositivo",
        stepWatcherNotification = "Notificación de vigilancia",
        hiddenWord = "Oculta",
        showingWord = "Visible",
        watcherCaption = "Una notificación discreta mientras AutoLock funciona.",
        chooseCarBluetoothTitle = "Elige el dispositivo Bluetooth del vehículo",
        noPairedDevices = "No hay dispositivos Bluetooth emparejados. Empareja primero tu vehículo.",
        detectionIdle = "En reposo",
        detectionArmed = "Vigilando tu salida",
        detectionConfirming = "Confirmando tu salida",
        detectionGrace = "Bloqueando pronto",
        detectionVerifying = "Comprobando el vehículo",
        detectionLocking = "Bloqueando",
        detectionSkipped = "Omitido",
        detectionCancelled = "Cancelado",
        detectionError = "Error",
        besideCarTitle = "Seguir desbloqueado junto al vehículo",
        comingSoonWord = "Próximamente",
        besideCarCaptionTpl = "Retendrá el bloqueo mientras sigas junto a %1\$s. Aún no en esta versión.",
        besideCarOnCaptionTpl = "Si sigues junto a %1\$s al terminar la cuenta atrás, espera hasta que te alejes.",
        besideCarOffCaptionTpl = "Necesita tu ubicación todo el tiempo, para que AutoLock sepa que sigues junto a %1\$s (descargando, niños bajando).",
        turnOnButton = "Activar",
        locationDisclosureTitle = "¿Usar tu ubicación para AutoLock?",
        locationDisclosureBody1Tpl = "Bloo recoge la ubicación de tu teléfono para retener AutoLock mientras sigues junto a %1\$s, incluso con Bloo cerrado o sin usar.",
        locationDisclosureBody2 = "La lee una sola vez, solo después de que te hayas alejado del vehículo, la compara con la posición del vehículo y no guarda nada. Nunca se comparte ni se envía a ningún sitio. Android te pedirá permitir la ubicación «todo el tiempo».",
        autolockForTpl = "AutoLock para %1\$s",
        autolockNotSetupDescTpl = "Activado, pero sin terminar de configurar. Si lo desactivas, nunca bloqueará %1\$s por sí solo.",
        autolockOffUntilSetup = "Desactivado hasta que lo configures abajo.",
        autolockGroupCaptionTpl = "Bloquea %1\$s cuando te alejas, usando el Bluetooth del vehículo para saber que te fuiste.",
        enabledWord = "Activado",
        autolockEnabledOnTpl = "Activado: bloquea %1\$s cuando te alejas.",
        autolockEnabledOffTpl = "Desactivado: nunca bloquea %1\$s por sí solo.",
        carBluetoothDevice = "Dispositivo Bluetooth del vehículo",
        backgroundNeededCaption = "Necesario para que pueda bloquear cuando te alejas.",
        silentWithoutCaption = "Sin esto, el bloqueo ocurre en silencio.",
        androidConfirmsCaption = "Android confirma primero que te fuiste: normalmente de 10 a 15 segundos.",
        gracePeriodLabel = "Periodo de gracia",
        locksRightAfter = "Bloquea justo después.",
        thenWaitsTpl = "Luego espera %1\$ss más.",
        gen5wSlowCaption = "Las unidades Gen 5W tardan en bloquear, así que la mayor parte del retraso es suya. Reduce el periodo de gracia para bloquear antes.",
        waitForWalkTitle = "Esperar a que camines",
        waitForWalkOnDesc = "Activado: bloquea solo cuando tu teléfono detecta que caminas alejándote.",
        waitForWalkOffDesc = "Desactivado: bloquea cuando el Bluetooth del vehículo se desconecta, tras la cuenta atrás.",
        dryRunTitle = "Simulacro (modo de prueba)",
        dryRunOnDesc = "Activado: ejecuta todo, nunca bloquea.",
        dryRunOffDesc = "Desactivado: bloquea de verdad.",
        simulateLeaving = "Simular salida",
        searchPlaceholder = "Buscar ajustes, comandos y datos",
        clearDesc = "Borrar",
        searchWord = "Buscar",
        askAnything = "Pregunta lo que sea",
        suggestionsActionsHeading = "Acciones",
        suggestionsLookUpHeading = "Consultar",
        suggestionsSettingsHeading = "Ajustes",
        suggestionBatteryLevel = "Nivel de batería",
        suggestionRange = "Autonomía",
        suggestionOdometer = "Odómetro",
        suggestionWhereIsMyCar = "¿Dónde está mi vehículo?",
        dragToReorderDesc = "Arrastrar para reordenar",
        unnamedDevice = "Dispositivo sin nombre",
        primaryTag = "Principal",
        activeNow = "Activo ahora",
        neverSyncedDevice = "Nunca sincronizado",
        staleSyncCaption = "No se ha sincronizado en un tiempo.",
        removeFromSyncedTpl = "Eliminar %1\$s de los dispositivos sincronizados",
        thisDeviceLower = "este dispositivo",
        surroundNoPhotosStored = "Aún no hay fotos guardadas de este vehículo.",
        surroundFetchFailed = "Bluelink no entregó las fotos.",
        surroundDialogIntro = "Fotos que el vehículo tomó de sus alrededores. Pedirlas toma un tiempo; Actualizar lee lo que Bluelink tiene guardado.",
        askCarForPhotos = "Pedir fotos al vehículo",
        askedCarForPhotos = "Se pidieron fotos nuevas al vehículo. Toca Actualizar en un minuto o dos.",
        surroundRequestFailed = "Bluelink no aceptó la solicitud.",
        surroundRefusedNoteTpl = "Este vehículo no toma fotos envolventes, así que Bloo oculta la función para él. Detalles: %1\$s",
        refreshButton = "Actualizar",
        surroundNoPhotosOnPhone = "Aún no hay fotos en este teléfono. Pide fotos al vehículo y luego toca Actualizar en un minuto o dos.",
        couldntSavePhoto = "No se pudo guardar esa foto.",
        photosWord = "Fotos",
        surroundPhotoDesc = "Foto envolvente",
    ),
    panels = PanelsStrings(
        accountsTitle = "Cuentas",
        noAccountsStatus = "Sin cuentas",
        oneAccountStatus = "1 cuenta",
        accountsCountTpl = "%1\$s cuentas",
        notSignedIn = "Sin sesión iniciada",
        signInButton = "Iniciar sesión",
        wrongPinCaption = "Los intentos con PIN incorrecto lo bloquean por unos minutos.",
        updatePinAction = "Actualizar PIN",
        tapAgainConfirm = "Toca de nuevo para confirmar",
        signOutAction = "Cerrar sesión",
        addAnotherAccount = "Añadir otra cuenta",
        deviceLocationStatus = "Ubicación del dispositivo",
        followsDeviceCaption = "Sigue a tu dispositivo hasta que configures un lugar abajo.",
        weatherPlaceSubtitle = "El clima y el mapa usan este lugar",
        cityOrPlaceLabel = "Ciudad o lugar",
        setPlaceAction = "Fijar lugar",
        myLocationAction = "Mi ubicación",
        pickCarPicture = "Elegir una foto de vehículo Bloo",
        carPictureTitle = "Foto del vehículo",
        noBundledPictures = "Esta compilación no incluye fotos.",
        chooseModelPaint = "Elige tu modelo y luego el color de la pintura.",
        pictureInColourTpl = "%1\$s en %2\$s",
        choosePhotoAction = "Elegir foto",
        changePhotoAction = "Cambiar foto",
        atPlaceTpl = " en %1\$s",
        drivingWord = "Conduciendo",
        runningWord = "En marcha",
        parkedWord = "Estacionado",
        batteryWord = "Batería",
        chargeSpokenTpl = "carga: %1\$s",
        rangeSpokenTpl = "autonomía: %1\$s",
        fuelSpokenTpl = "combustible: %1\$s",
        noPlaceFoundTpl = "No se encontró ningún lugar para «%1\$s».",
        noRouteToTpl = "Bluelink no encontró una ruta hacia %1\$s.",
        tripPlanFailed = "Bluelink no pudo planificar el viaje.",
        tripPlannerIntro = "Desde la última posición del vehículo. Las paradas son donde carga en el camino.",
        destinationLabel = "Destino",
        searchingLabel = "Buscando…",
        navigateGoogleMaps = "Navegar en Google Maps",
        chargingStopsOneTpl = "%1\$s parada de carga",
        chargingStopsManyTpl = "%1\$s paradas de carga",
        routeUnreachableNote = "Bluelink dice que esta ruta no es alcanzable con la carga.",
        arriveWithTpl = "Llegarás con alrededor del %1\$s%",
        arriveSocTpl = "llegada %1\$s%",
        leaveSocTpl = "salida %1\$s%",
        aboutMinutesTpl = "unos %1\$s",
        aiCardTitle = "IA",
        appShortcutsTitle = "Accesos directos",
        securityTitle = "Seguridad",
        appLockEntryTitle = "Bloqueo de la app",
        licencePlateForTpl = "Placa · %1\$s",
        vinForTpl = "VIN · %1\$s",
        lastRefreshedForTpl = "Actualizado · %1\$s",
        powertrainForTpl = "Tren motriz · %1\$s",
        surroundForTpl = "Vista envolvente · %1\$s",
        lastServiceForTpl = "Último servicio · %1\$s",
        serviceIntervalForTpl = "Intervalo de servicio · %1\$s",
        autolockOnDescTpl = "Activado: bloquea %1\$s cuando te alejas. Desactivado: nunca lo bloquea por sí solo.",
        autolockSetupHintTpl = "Desactivado: nunca bloquea %1\$s por sí solo. Configúralo en Ajustes, en %1\$s, para usarlo.",
        autolockGraceForTpl = "Periodo de gracia de AutoLock · %1\$s",
        shortcutForTpl = "Acceso directo: %1\$s · %2\$s",
        dryRunForTpl = "Simulacro de AutoLock · %1\$s",
        dryRunSearchTitle = "Simulacro (prueba)",
        dryRunSearchDescTpl = "Para probar AutoLock: ejecuta todo y te dice cuándo habría bloqueado %1\$s, pero nunca envía el bloqueo. Solo importa con AutoLock activado.",
        carOrderTitle = "Orden de vehículos",
        weatherLocationTitle = "Ubicación del clima",
        pinnedPebbleForTpl = "Tarjeta fijada · %1\$s",
        pebbleOrderForTpl = "Orden de tarjetas · %1\$s",
        collapsedPebblesForTpl = "Tarjetas contraídas · %1\$s",
        carPhotoForTpl = "Foto del vehículo · %1\$s",
        heroCardWord = "Tarjeta principal",
        controlsWord = "Controles",
        moveCarUpTpl = "Subir %1\$s",
        moveCarDownTpl = "Bajar %1\$s",
        noCustomPalettesYet = "Aún no hay paletas personalizadas.",
        builtinPaletteOption = "Paleta integrada",
        noneOption = "Ninguna",
        resetDefaultOrder = "Restablecer orden predeterminado",
        openPebblesRow = "Tarjetas abiertas",
        openCountTpl = "%1\$s de %2\$s",
        collapseAllButton = "Contraer todas",
        expandAllButton = "Expandir todas",
        customPhotoSet = "Foto personalizada",
        usingDefaultPhoto = "Usando la predeterminada",
        climatePresetDetail = "Preajuste de clima",
        pluggedInWord = "Conectado",
        minutesToFullTpl = "%1\$s para completar",
        limitPercentTpl = "límite %1\$s%",
        setToDetailTpl = "ajustada a %1\$s",
        followPhoneOption = "Seguir el teléfono",
        imperialUnitsOption = "Imperial (millas, °F)",
        metricUnitsOption = "Métrico (km, °C)",
        followUnitsOption = "Seguir unidades",
        fahrenheitOption = "Fahrenheit",
        celsiusOption = "Celsius",
        kilometresOption = "Kilómetros",
        nothingPinnedOption = "Nada fijado",
        carOrderFirstTitle = "Orden de vehículos: poner este vehículo primero",
        resetPebbleOrderForTpl = "Restablecer orden de tarjetas · %1\$s",
        collapsePebblesForTpl = "Contraer todas las tarjetas · %1\$s",
        expandPebblesForTpl = "Expandir todas las tarjetas · %1\$s",
        chooseNewPhotoForTpl = "Elegir una foto nueva · %1\$s",
        clearPhotoForTpl = "Borrar foto · %1\$s",
        useMyLocationWeather = "Usar mi ubicación para el clima",
        clearWeatherLocationAction = "Borrar ubicación del clima",
        installUpdatesSeamlessly = "Instalar actualizaciones sin interrupciones (Shizuku)",
        reduceMotionLabel = "Reducir movimiento",
        seatHeatLabelTpl = "Calefacción (%1\$s)",
        seatCoolLabelTpl = "Refrigeración (%1\$s)",
        seatHeatForTpl = "Calefacción (%1\$s) · %2\$s",
        seatCoolForTpl = "Refrigeración (%1\$s) · %2\$s",
        heatedWheelForTpl = "Volante calefactado · %1\$s",
        minutesUnlockedLabel = "Sin bloquear: minutos antes de alertar",
        minutesDoorLabel = "Puerta abierta: minutos antes de alertar",
        minutesRunningLabel = "Vehículo en marcha: minutos antes de alertar",
        serviceDueTitleTpl = "%1\$s necesita servicio",
        serviceDueTextTpl = "El odómetro %1\$s supera el intervalo de servicio de %2\$s.",
        doorOpenTitleTpl = "%1\$s tiene una puerta abierta",
        doorOpenTextTpl = "Una puerta/maletero/capó lleva abierto más de %1\$s min.",
        unlockedTitleTpl = "%1\$s está desbloqueado",
        unlockedTextTpl = "Lleva desbloqueado más de %1\$s min.",
        runningTitleTpl = "%1\$s está en marcha",
        runningEvTextTpl = "La climatización lleva en marcha más de %1\$s min.",
        runningIceTextTpl = "El motor/clima lleva en marcha más de %1\$s min.",
        carStartedTitleTpl = "%1\$s se ha encendido",
        carStartedEvText = "Tu vehículo ya está encendido.",
        carStartedIceText = "El motor de tu vehículo ya está en marcha.",
        chargeCompleteTitleTpl = "%1\$s terminó de cargar",
        chargeStoppedTitleTpl = "%1\$s dejó de cargar",
        chargeCompleteText = "Tu vehículo terminó de cargar.",
        chargeStoppedShortTpl = "La carga se detuvo al %1\$s%, por debajo de su límite del %2\$s%.",
        low12vTitleTpl = "%1\$s: batería de 12V baja",
        low12vTextTpl = "La batería de 12V del vehículo está al %1\$s%. Enciende el vehículo o cárgalo antes de que se descargue.",
        tireTitleTpl = "%1\$s: advertencia de presión de neumáticos",
        tireText = "El vehículo muestra una advertencia de presión de neumáticos. Revisa las llantas cuando puedas.",
        turnOffWord = "Apagar",
        channelAlertsDesc = "Alertas de servicio vencido, puerta abierta y vehículo en marcha",
        channelEventsName = "Eventos del vehículo",
        channelEventsDesc = "Tu vehículo se encendió o terminó una carga",
        channelAutolockProblemsName = "Problemas de AutoLock",
        ),
        panelsExtra = PanelsExtraStrings(
        channelAutolockProblemsDesc = "AutoLock no pudo bloquear tu vehículo o no pudo ejecutarse",
        channelUpdatesName = "Actualizaciones de la app",
        channelUpdatesDesc = "Hay una versión más reciente de Bloo disponible o descargada",
        autolockDidntLockTpl = "AutoLock no bloqueó %1\$s",
        autolockCouldntLockCar = "AutoLock no pudo bloquear tu vehículo",
        autolockLimitTextTpl = "%1\$s podría haber alcanzado el límite diario de comandos. Bloquéalo manualmente.",
        autolockFailedTextTpl = "AutoLock no pudo bloquear %1\$s%2\$s. Bloquéalo manualmente si hace falta.",
        autolockNoBluetoothTitle = "AutoLock no puede ver el Bluetooth de tu vehículo",
        autolockNoBluetoothText = "Bloo necesita el permiso de dispositivos cercanos para notar cuando te alejas del vehículo. Concédele en Ajustes.",
        carDidntLockTitleTpl = "%1\$s no se bloqueó",
        commandSentTitleTpl = "%1\$s enviado",
        commandFailedTitleTpl = "%1\$s falló",
        commandSentText = "Bloo envió el comando a tu vehículo.",
        couldntReachCarText = "No se pudo contactar el vehículo. Inténtalo de nuevo desde la app.",
        scheduledFailedTitleTpl = "%1\$s programado para %2\$s no se ejecutó",
        scheduledFailedTextTpl = "%1\$s. Abre Bloo para hacerlo ahora.",
        yourCarWord = "tu vehículo",
        updateAvailableTitle = "Actualización de Bloo disponible",
        updateAvailableTextTpl = "%1\$s. Abre Bloo para descargar e instalar.",
        buildFallbackTpl = "Compilación #%1\$s",
        watcherChannelDesc = "Se muestra mientras AutoLock decide si bloquear tu vehículo",
        autolockSealedTitle = "AutoLock no se ejecutó",
        autolockSealedText = "Tu vehículo se fue, pero Bloo ha estado esperando que lo desbloquees desde el reinicio del teléfono. Abre Bloo y desbloquéalo para volver a activar AutoLock.",
        autolockActivityOffText = "La detección de actividad está desactivada, así que AutoLock no puede saber que te alejaste. Actívala en Ajustes.",
        autolockNoWalkText = "No se detectó que caminaras después de salir del vehículo, así que no se bloqueó. Bloquéalo desde aquí o desactiva Esperar a que camine en los ajustes de AutoLock para bloquear solo con la desconexión.",
        autolockStillBesideText = "Seguías junto al vehículo, así que AutoLock no lo bloqueó. Bloquéalo tú mismo cuando te vayas.",
        autolockEventsChannelName = "Eventos de AutoLock",
        autolockEventsChannelDesc = "Tu vehículo se bloqueó automáticamente (o, en modo de prueba, se habría bloqueado)",
        autolockLockedTitleTpl = "%1\$s se bloqueó",
        autolockWouldLockTitleTpl = "%1\$s se habría bloqueado",
        autolockLockedText = "AutoLock envió el comando de bloqueo después de que te alejaste.",
        autolockDryRunText = "Modo de prueba: AutoLock habría enviado el comando de bloqueo, pero no se envió nada.",
        autolockOutcomeCantDetect = "No se puede detectar que caminas. Activa la detección de actividad para esta app.",
        autolockOutcomeSkippedNoWalk = "Omitido. No se detectó que caminaras, así que el vehículo no se bloqueó.",
        autolockOutcomeSkippedBeside = "Omitido. Seguías junto al vehículo.",
        autolockOutcomeSkippedAlreadyLocking = "Omitido. El vehículo ya se está bloqueando.",
        autolockOutcomeSkipPolicyTpl = "Omitido. %1\$s.",
        autolockSkipReasonAlreadyLocked = "Ya bloqueado",
        autolockSkipReasonEngineRunning = "Motor en marcha",
        autolockSkipReasonCarMoving = "El vehículo está en movimiento",
        autolockOutcomeLocked = "Bloqueado automáticamente.",
        autolockOutcomeDryRun = "Se habría bloqueado (modo de prueba).",
        autolockOutcomeErrorNotFound = "Vehículo no encontrado.",
        autolockOutcomeErrorStatus = "No se pudo leer el estado del vehículo.",
        autolockOutcomeErrorStatusDetailTpl = "No se pudo leer el estado del vehículo: %1\$s",
        autolockOutcomeErrorGenericTpl = "AutoLock tuvo un error: %1\$s",
        autolockOutcomeErrorLockFailedTpl = "AutoLock: el comando de bloqueo falló tras %1\$s intentos%2\$s",
        openingAppForLabel = "Abriendo la app para",
        yourBlooWidget = "Tu widget de Bloo",
        widgetMakeItYours = "Hazlo tuyo. Puedes cambiar todo esto después.",
        widgetPreviewWidth = "Ancho de vista previa",
        widgetPreviewSize = "Tamaño de vista previa",
        widgetSizeNarrow = "Estrecho",
        widgetSizeMedium = "Mediano",
        widgetSizeWide = "Ancho",
        widgetSizeSmall = "Pequeño",
        widgetSizeTall = "Alto",
        widgetSizeLarge = "Grande",
        widgetSizeHuge = "Enorme",
        widgetSignInToSeeCar = "Inicia sesión para ver tu vehículo.",
        widgetNoCarsYet = "Aún no hay vehículos. Agrega uno en Bloo.",
        widgetCarGroup = "Vehículo",
        widgetShapeGroup = "Forma",
        widgetCornersLabel = "Esquinas",
        stripShapePill = "Píldora",
        stripShapeSquare = "Cuadrado redondeado",
        widgetBackgroundGroup = "Fondo",
        widgetCarPhotoToggle = "Foto del vehículo",
        widgetAddPhotoTpl = "Agrega una foto de %1\$s en Bloo para usarla aquí",
        widgetPhotoDesc = "La foto de tu vehículo, difuminada suavemente detrás del widget",
        widgetControlsGroup = "Controles",
        widgetStripControlsHint = "Toca para agregar o quitar. Desbloquear pregunta dos veces.",
        widgetControlsHint = "Bloquear siempre está ahí. Toca para agregar los demás; Desbloquear pregunta dos veces.",
        widgetClimateWord = "Climatización",
        widgetChargeWord = "Cargar",
        widgetFlashWord = "Destellar",
        widgetRefreshWord = "Actualizar",
        addWidgetButton = "Agregar widget",
        doneWord = "Listo",
        imageLoadFailed = "No se pudo cargar esa imagen",
        usePhotoButton = "Usar foto",
        lockedMessage = "Bloo está bloqueado. Usa tu huella, rostro o bloqueo de pantalla para abrirlo.",
        backToSignIn = "Volver a iniciar sesión",
        noRemoteActionsYet = "Aún no hay acciones remotas",
        moreInLastDaysTpl = "+%1\$s más en los últimos %2\$s días",
        watchNotConnected = "No hay un reloj conectado",
        watchDidNotAnswer = "El reloj no respondió. Inténtalo de nuevo.",
        watchDidNotConfirm = "El reloj no confirmó",
        watchUnreachable = "No se pudo contactar el reloj",
        dataStaleTip = "Los datos tienen más de 15 min. Desliza hacia abajo para actualizar.",
        carSetupTip = "Consejo: la configuración de cada vehículo está en Ajustes.",
        commandConfirmedTpl = "%1\$s, confirmado por el vehículo",
        commandNotDoneTpl = "%1\$s. El servidor recibió la solicitud, pero el vehículo no la ejecutó.",
        commandSentUnconfirmedTpl = "%1\$s se envió. El vehículo aún no lo confirmó.",
        commandNotDoneDetail = "El servidor lo recibió, pero el vehículo no lo ejecutó.",
        cmdAlreadySending = "Ya se está enviando eso",
        cmdNoAnswer = "Sin respuesta del vehículo. Puede que lo haya hecho; actualiza para comprobarlo.",
        cmdCarNotFound = "Vehículo no encontrado",
        cmdUnknownAction = "Acción desconocida",
        cmdCouldntRefresh = "No se pudo actualizar",
        countdownChannelName = "Cuenta atrás de AutoLock",
        countdownChannelDesc = "Los segundos antes de que AutoLock bloquee tu vehículo, para que puedas cancelar",
        lockNowWord = "Bloquear ahora",
        watchingCarTpl = "Vigilando %1\$s",
        confirmingLeftText = "Confirmando que te fuiste antes de bloquear…",
        lockingCarInTpl = "Bloqueando %1\$s en %2\$ss",
        tapCancelComingBack = "Toca Cancelar si vas a volver enseguida.",
        waitingToLockTitleTpl = "Esperando para bloquear %1\$s",
        besideItText = "Sigues junto a él. Se bloqueará cuando te alejes.",
        lockingCarTitleTpl = "Bloqueando %1\$s",
        leftCarLocksNowText = "Ya te alejaste del vehículo, así que se bloquea ahora.",
        checkingCarTpl = "Comprobando %1\$s",
        readingCarStatusText = "Leyendo el estado del vehículo…",
        sendingLockCommandText = "Enviando el comando de bloqueo…",
        carLockedTitleTpl = "%1\$s bloqueado",
        autolockLockedYouText = "AutoLock lo bloqueó por ti.",
        autolockSkippedTitleTpl = "AutoLock omitió %1\$s",
        autolockSkippedText = "Nada que hacer: mira el registro de actividad para ver por qué.",
        autolockCancelledTitle = "AutoLock cancelado",
        carWasntTouchedTpl = "%1\$s no fue tocado.",
        autolockErrorTitle = "Error de AutoLock",
        autolockErrorTextTpl = "No se pudo terminar de evaluar %1\$s.",
        ),
    flow = FlowStrings(
        cmdStartCharging = "Iniciar carga",
        cmdStopCharging = "Detener carga",
        cmdStartClimate = "Iniciar climatización",
        cmdSetChargeLimit = "Fijar límite de carga",
        percentageArgLabel = "porcentaje (20-100)",
        cmdSoundHorn = "Tocar la bocina",
        cmdStartEngine = "Encender el motor",
        cmdStopEngine = "Apagar el motor",
        cmdOpenTrunk = "Abrir el maletero",
        cmdLockDesc = "Bloquear las puertas del vehículo",
        cmdUnlockDesc = "Desbloquear las puertas del vehículo",
        cmdStartChargingDesc = "Iniciar la carga de la batería",
        cmdStopChargingDesc = "Detener la carga de la batería",
        cmdChargeLimitDesc = "Fijar el porcentaje de carga objetivo",
        cmdStartClimateDesc = "Iniciar el sistema de climatización",
        cmdStopClimateDesc = "Detener la climatización",
        cmdSmartClimateDesc = "Iniciar la climatización según el clima actual",
        cmdDefrostDesc = "Desempañar los cristales y el parabrisas",
        cmdFlashLightsDesc = "Destellar los faros",
        cmdSoundHornDesc = "Tocar la bocina y destellar las luces",
        cmdStartEngineDesc = "Encender el motor a distancia",
        cmdStopEngineDesc = "Apagar el motor en marcha",
        cmdOpenTrunkDesc = "Abrir el maletero",
        climateOffWord = "Climatización desactivada",
        climateOnTpl = "Climatización activada (%1\$s)",
        lightsFlashing = "Luces destellando",
        chargingStopped = "Carga detenida",
        chargeLimitsSetTpl = "Límites de carga fijados (CA %1\$s% / CC %2\$s%)",
        carDidntLock = "El vehículo no se bloqueó",
        carDidntUnlock = "El vehículo no se desbloqueó",
        locationUpdated = "Ubicación actualizada",
        showingLastKnownLocation = "Mostrando la última ubicación conocida.",
        couldntGetLocation = "No se pudo obtener la ubicación del vehículo.",
        smartClimateNeedsLocation = "La climatización inteligente necesita la ubicación del vehículo.",
        sentWord = "Enviado",
        successWord = "Correcto",
        failedWord = "Falló",
        noAnswerMinutesTpl = "Sin respuesta del vehículo tras %1\$s minutos. Puede que lo haya hecho; actualiza para comprobar.",
        backupPrepareFailed = "No se pudo preparar el archivo de respaldo.",
        blooSettingsBackupSubject = "Respaldo de ajustes de Bloo",
        exportSettingsChooser = "Exportar ajustes",
        shareSheetFailed = "No se pudo abrir la hoja para compartir.",
        couldntReadFile = "No se pudo leer ese archivo.",
        settingsRestored = "Ajustes restaurados",
        couldntKeepAccess = "No se pudo mantener el acceso. Elige el archivo de nuevo.",
        autoSyncEnabledMsg = "Sincronización automática activada.",
        syncedWithDrive = "Sincronizado con Drive",
        syncFailedTpl = "Error de sincronización: %1\$s",
        pulledLatestSettings = "Ajustes más recientes obtenidos",
        couldntPullTpl = "No se pudo obtener: %1\$s",
        aiOnScreenOnly = "La IA solo funciona mientras Bloo está en pantalla.",
        aiBusyTpl = "La IA está ocupada. Intenta con %1\$s de nuevo en un minuto.",
        couldntSummarizeTpl = "No se pudo resumir %1\$s ahora.",
        refreshBeforeSummarizeTpl = "Actualiza %1\$s primero y luego resume.",
        couldntAnswerTryAgain = "No se pudo responder eso. Inténtalo de nuevo.",
        emailPasswordPinRequired = "Se requieren correo, contraseña y PIN",
        emailPasswordRequired = "Se requieren correo y contraseña",
        enterReceivedCode = "Ingresa el código que recibiste.",
        pinUpdatedTpl = "PIN actualizado para %1\$s.",
        dataMayBeStale = "Los datos pueden estar desactualizados; desliza para actualizar",
        detailsDontMatch = "Esos datos no coinciden.",
        couldntAskPhoneLock = "No se pudo pedir el bloqueo de tu teléfono. Inténtalo de nuevo.",
        setScreenLockMsg = "Configura un bloqueo de pantalla para iniciar sesión.",
        unlockBlooTitle = "Desbloquear Bloo",
        confirmItsYouSubtitle = "Confirma tu identidad para terminar de iniciar sesión",
        signInAgainConfirmed = "Inicia sesión de nuevo cuando se confirme el bloqueo de tu teléfono.",
        aiToggleDesc = "añade un resumen de IA y búsqueda en lenguaje natural. Funciona en privado en tu dispositivo.",
        summarizeOnOpenTitle = "Resumir al abrir la app",
        summarizeOnOpenDesc = "escribe un resumen nuevo de cada vehículo al abrir o actualizar la app.",
        shortcutsIntroCaption = "Acciones rápidas en el icono de la app. Elige lo que ofrece cada vehículo.",
        watchWaitingText = "Esperando el reloj. Mantenlo abierto en Bloo.",
        watchCodeMatchQ = "¿El reloj muestra este código?",
        watchAccountsEncrypted = "Las cuentas se cifran solo para ese reloj. Luego funcionará sin este teléfono.",
        sendingSecurely = "Enviando de forma segura…",
        watchSignedInText = "El reloj inició sesión.",
        theyMatchButton = "Coinciden",
        setScreenLockStatus = "Configura un bloqueo de pantalla para Bloo",
        lockedStatusTpl = "Bloqueado · %1\$s",
        notLockedStatus = "Sin bloqueo",
        usesPhoneLockCaption = "Bloo usa el bloqueo de tu teléfono. Configura uno para activarlo.",
        signInAfterRestart = "Iniciar sesión tras reiniciar",
        signInAfterRestartDesc = "Tras reiniciar, Bloo espera el inicio de sesión. Las alertas y AutoLock se pausan hasta entonces.",
        askPhoneLockLabel = "Pedir el bloqueo de tu teléfono",
        lockTimingOff = "Desactivado",
        lockTimingScreenOff = "Al apagar la pantalla",
        lockTimingImmediate = "Inmediato",
        appBuildLabel = "Compilación de la app",
        buildNumberLabel = "Número de compilación",
        buildTypeLabel = "Tipo de compilación",
        deviceModelLabel = "Modelo del dispositivo",
        manufacturerLabel = "Fabricante",
        osVersionLabel = "Versión del SO",
        apiLevelLabel = "Nivel de API",
        javaRuntimeLabel = "Entorno Java",
        kotlinRuntimeLabel = "Entorno Kotlin",
        shareOnlyWhenAsked = "Comparte solo cuando lo pida soporte.",
        fontSystemDefault = "Predeterminado del sistema",
        paletteBloo = "Bloo",
        paletteViolet = "Violeta",
        paletteTeal = "Verde azulado",
        paletteForest = "Bosque",
        paletteAmber = "Ámbar",
        paletteRose = "Rosa",
        shareTakePhotoOrSettings = "Bloo puede recibir una foto o un archivo de ajustes (.json).",
        signInFirstShare = "Inicia sesión en un vehículo primero y luego comparte la foto de nuevo.",
        importSettingsTitle = "¿Importar estos ajustes?",
        importSettingsBody = "Esto reemplaza los ajustes coincidentes de este teléfono por los del archivo. Tu sesión del vehículo nunca está en un archivo de ajustes, así que se mantiene.",
        importButton = "Importar",
        usePhotoForTitle = "Usar esta foto para",
        pickCarForPhoto = "Elige el vehículo para esta foto.",
        noMatchesTpl = "Sin resultados para «%1\$s»",
        noMatchesHint = "Prueba un nombre de vehículo, un ajuste o un comando como «lock my car».",
        fromYourCarsTpl = "De tus vehículos · %1\$s",
        fromYourCars = "De tus vehículos",
        installGuideTitle = "Instalar la actualización",
        installGuideIntro = "Android abre su instalador.",
        installGuideStep1 = "1. Toca «Instalar» en la hoja del sistema.",
        installGuideStep2 = "2. Si Play Protect lo bloquea, toca «Más detalles» y luego «Instalar de todos modos».",
        installGuideStep3 = "3. Confirma con tu PIN, contraseña o datos biométricos.",
        loginHeroSubtitle = "Tu Hyundai, Genesis o Kia, desde tu teléfono. Inicia sesión con la cuenta que usas en la app de tu marca.",
        garageNotSignedInBody = "Inicia sesión en tu cuenta Hyundai, Kia o Genesis.",
        garageNoConnectionTitle = "Sin conexión",
        garageNoConnectionBody = "Sin internet. Sigues con sesión iniciada.",
        garageLoadFailedTitle = "No se pudieron cargar tus vehículos",
        pullToRetryTpl = "%1\$s\n\nDesliza para intentarlo de nuevo.",
        garageNoCarsTitle = "Sin vehículos",
        garageNoCarsBody = "No se encontraron vehículos en esta cuenta.\n\nRegistra tu vehículo en la app BlueLink / UVO y luego desliza para recargar.",
        chargeHistoryFetchFailed = "Bluelink no entregó el historial de carga de este vehículo.",
        paidSessionsMonthTpl = "Sesiones pagadas este mes (%1\$s %2\$s).",
        noPaidSessions = "No hay sesiones de carga pagadas este mes.",
        sessionsCountOneTpl = "%1\$s sesión",
        sessionsCountManyTpl = "%1\$s sesiones",
        chargingSessionFallback = "Sesión de carga",
        remoteLockUnavailableCaption = "El bloqueo remoto no está disponible en esta cuenta: el vehículo no aceptó comandos de bloqueo. El propietario puede necesitar acceso remoto o una suscripción.",
        scheduledAtTpl = "%1\$s %2\$s a las %3\$s",
        scheduledLateSuffix = " (puede ejecutarse unos minutos tarde: permite alarmas exactas para Bloo en los ajustes del sistema)",
        widgetOpenToSignIn = "Abre Bloo para iniciar sesión",
        widgetRestartedDetail = "Tu teléfono se reinició",
        widgetNoCarYet = "Aún no hay vehículos",
        widgetOpenToAddOne = "Abre Bloo para añadir uno",
        widgetDetailLimitTpl = "Límite %1\$s%",
        widgetDetailOdoTpl = "Odómetro %1\$s",
        widgetDetailServiceTpl = "Servicio %1\$s",
        widgetUpdatedTpl = "Actualizado %1\$s",
        openBlooWord = "Abrir Bloo",
        chargeLeftTpl = "quedan %1\$s",
        chargingTitleTpl = "%1\$s está cargando",
        toLimitTpl = "hasta %1\$s%%",
        liveChargeChannelDesc = "Progreso en vivo mientras tu vehículo carga",
    )
)


/** The strings for a resolved [language]. */
fun stringsFor(language: Language): BlooStrings = when (language) {
    Language.SPANISH -> StringsEs
    Language.ENGLISH, Language.SYSTEM -> StringsEn
}

/** The active language's strings, provided once at the app root. */
val LocalBlooStrings = androidx.compose.runtime.staticCompositionLocalOf { StringsEn }

/**
 * The shared command runner's canonical failure sentences (shared module, so they stay English
 * data), mapped to the active language for display. Unknown messages pass through unchanged.
 */
fun commandFailureText(message: String?, strings: BlooStrings): String? = when (message) {
    "Already sending that" -> strings.cmdAlreadySending
    "No answer from the car. It may still have done it; refresh to check." -> strings.cmdNoAnswer
    "Car not found" -> strings.cmdCarNotFound
    "Unknown action" -> strings.cmdUnknownAction
    "Couldn't refresh" -> strings.cmdCouldntRefresh
    else -> message
}
