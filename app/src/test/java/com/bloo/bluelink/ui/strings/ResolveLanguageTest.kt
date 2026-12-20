package com.bloo.bluelink.ui.strings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResolveLanguageTest {
    @Test
    fun explicitPreferenceWins() {
        assertEquals(Language.SPANISH, resolveLanguage("es", "en"))
        assertEquals(Language.ENGLISH, resolveLanguage("en", "es"))
        assertEquals(Language.FRENCH, resolveLanguage("fr", "en"))
        assertEquals(Language.PORTUGUESE, resolveLanguage("pt", "en"))
        assertEquals(Language.HINDI, resolveLanguage("hi", "en"))
        assertEquals(Language.ARABIC, resolveLanguage("ar", "en"))
        assertEquals(Language.CHINESE, resolveLanguage("zh", "en"))
    }

    @Test
    fun systemFollowsDeviceLocale() {
        assertEquals(Language.SPANISH, resolveLanguage("system", "es"))
        assertEquals(Language.SPANISH, resolveLanguage("system", "es-MX"))
        assertEquals(Language.FRENCH, resolveLanguage("system", "fr"))
        assertEquals(Language.FRENCH, resolveLanguage("system", "fr-CA"))
        assertEquals(Language.PORTUGUESE, resolveLanguage("system", "pt"))
        assertEquals(Language.PORTUGUESE, resolveLanguage("system", "pt-BR"))
        assertEquals(Language.HINDI, resolveLanguage("system", "hi"))
        assertEquals(Language.HINDI, resolveLanguage("system", "hi-IN"))
        assertEquals(Language.ARABIC, resolveLanguage("system", "ar"))
        assertEquals(Language.ARABIC, resolveLanguage("system", "ar-EG"))
        assertEquals(Language.CHINESE, resolveLanguage("system", "zh"))
        assertEquals(Language.CHINESE, resolveLanguage("system", "zh-CN"))
        assertEquals(Language.ENGLISH, resolveLanguage("system", "en"))
    }

    @Test
    fun everyLanguageHasItsOwnRegisteredRecord() {
        // stringsFor falls back to English for an unregistered language, so a forgotten
        // registry entry shows up here as a duplicated record instead of on screen.
        val records = Language.entries.filter { it != Language.SYSTEM }.map { stringsFor(it) }
        assertEquals(records.size, records.distinct().size, "each language must register its own record")
        assertTrue(StringsEn in records)
    }

    @Test
    fun unknownPreferenceFallsBackToSystem() {
        assertEquals(Language.SPANISH, resolveLanguage("xx", "es"))
        assertEquals(Language.ENGLISH, resolveLanguage("", "de"))
    }

    @Test
    fun spanishRecordIsComplete() {
        // Every field shipped non-blank: a missing translation must fail here, not on screen.
        fun fields(s: BlooStrings) = listOf(
            s.welcomeTitle, s.welcomeSubtitle,
            s.tipLiveStatusTitle, s.tipLiveStatusDesc, s.tipClimateTitle, s.tipClimateDesc,
            s.tipLockTitle, s.tipLockDesc, s.tipFindTitle, s.tipFindDesc,
            s.tipWidgetsTitle, s.tipWidgetsDesc, s.tipCarsTitle, s.tipCarsDesc,
            s.nextDismiss, s.nextDone, s.nextEnter, s.nextGetStarted, s.nextNext,
            s.setupNotifTitle, s.setupNotifBody, s.setupNotifOpenSettings, s.setupNotifTurnOn,
            s.setupBioTitle, s.setupBioBody, s.setupBioTurnOn,
            s.setupScreenLockTitle, s.setupScreenLockBody,
            s.setupSyncTitle, s.setupSyncBodyOn, s.setupSyncBodyOff, s.setupSyncButton,
            s.bioPromptTitle, s.bioPromptSubtitle, s.bioPromptOffTitle, s.bioPromptOffSubtitle,
            s.bioVerifyFailedStillOn, s.bioVerifyFailedNotOn,
            s.tipSwipeTitle, s.tipSwipeDesc, s.tipTapTitle, s.tipTapDesc,
            s.tipRefreshTitle, s.tipRefreshDesc, s.tipKeyboardTitle, s.tipKeyboardDesc,
            s.tipTuneTitle, s.tipTuneDesc,
            s.restoreTitle, s.restoreBody, s.restoreButton, s.restoreNewHere,
            s.lookBothInSettings,
            s.alertsLiveTitle, s.alertsLiveDesc, s.alertsChargeComplete, s.alertsLeftUnlocked,
            s.alertsDoorOpen, s.alertsServiceDue,
            s.watchCaption, s.watchButton, s.watchNoWatch,
            s.chipOn, s.chipRequired, s.demoChargeTitle,
            s.restoreCardTitle, s.restoreCardSummary, s.setupCardTitle, s.setupCardSummary,
            s.lookCardTitle, s.lookCardSummary, s.alertsCardTitle, s.alertsCardSummary,
            s.watchCardTitle, s.watchCardSummary, s.yourCar,
            s.powertrainSuffix, s.powertrainSummaryNew, s.powertrainSummary,
            s.surroundSuffix, s.surroundSummary, s.climateSuffix, s.climateSummary,
            s.tipsCardTitle, s.tipsCardSummary, s.featuresCardTitle, s.featuresCardSummary,
            s.driveTitle, s.driveBody, s.driveOpenTitle, s.driveOpenSubtitle, s.driveWarnText,
            s.driveStartNew, s.driveReplaces, s.driveSaveToDrive, s.driveStartFresh, s.cancel,
            s.setupWatchTitle, s.watchPlayBody, s.watchPlayHowTo, s.close, s.yourWatch,
            s.watchConnectedTpl, s.watchSideloadIntroTpl,
            s.watchStep1, s.watchStep2, s.watchStep3, s.watchStep4, s.watchTickAllThree,
            s.watchCheckWifi, s.watchCheckDebug, s.watchCheckPair,
            s.watchPairOpen, s.watchFieldIp, s.watchFieldPairingPort, s.watchFieldPairingCode,
            s.watchPairCodeHint, s.watchInstallBackBody, s.watchFieldConnectionPort,
            s.watchDownloadFailedTpl, s.watchFetching, s.watchInstallKeepOpen,
            s.watchDoneInstalledTpl, s.watchDoneSecurityNote,
            s.watchSendToWatch, s.watchPairButton, s.watchInstallButton,
            s.watchStatusPairing, s.watchStatusConnecting, s.watchStatusInstalling, s.watchStatusTurningOff,
            s.somethingWrong,
            s.pebbleAi, s.pebbleClimate, s.pebbleDiagnostics, s.pebbleCharge, s.pebbleFuel,
            s.pebbleCarInfo, s.pebbleLocation, s.pebbleTrips,
            s.loading, s.noRecentTrips, s.recentCountTpl, s.fetchingHistory, s.noTripData,
            s.noRecentTripsBody, s.statTime, s.statIdle, s.statAvg, s.statMax, s.statUsed, s.statRegen,
            s.on, s.off, s.open, s.unlockedWhileParked,
            s.statDoors, s.statRange, s.statOdometer, s.sectionStatus,
            s.rowEngine, s.rowDoorsOpen, s.rowWindowsOpen, s.rowTrunk, s.rowHood, s.rowAccessoryPower,
            s.rowRunning, s.rowDefrost, s.rowSetpoint, s.rowSteeringWheelHeat, s.rowMirrorHeat, s.rowRearDefroster,
            s.sectionBatteryCharging, s.section12v, s.rowTimeToFull, s.rowCharger, s.rowChargeLimit,
            s.rowParkedAt, s.rowLastRefreshed, s.sectionServiceIdentity, s.rowVin, s.rowLicencePlate,
            s.rowLastServiceAt, s.rowNextServiceDue, s.serviceToGoTpl, s.serviceOverdueTpl,
            s.serviceSetInSettings, s.ownersSectionTpl,
            s.locked, s.unlocked, s.openTpl, s.windowsOpenTpl, s.trunkOpen, s.hoodOpen,
            s.ownersAppTpl, s.ownersSite, s.carStore, s.chargingHistory, s.chargersNearby,
            s.planTrip, s.chargeLimits, s.openChargePort, s.closeChargePort,
            s.preconditionBattery, s.stopPreconditioning, s.surroundView, s.surroundRefused,
            s.surround3d, s.scheduleService, s.manuals, s.roadside, s.digitalKey,
            s.ownerGroupAppAccount, s.ownerGroupService, s.ownerGroupDigitalKey,
            s.onRunning, s.start, s.stop, s.climateEngineWarn,
            s.aiSummarizing, s.aiSummaryReady, s.aiOnDemand, s.summarize, s.aiBody, s.aiReflectsTpl,
            s.charging, s.pluggedIdle, s.notPlugged, s.unavailableRunning,
            s.acHomeLimit, s.dcFastLimit, s.fuelLevel, s.rangeDte, s.noFuelData,
            s.set, s.chargeLimitDescTpl, s.increaseBy10,
            s.locate, s.locationOffToast, s.located, s.notLocatedYet, s.tapLocateTpl,
            s.mapOfCarTpl, s.expand, s.openInMaps, s.rowDistance, s.atTheCar,
            s.tirePressure, s.warning, s.ok, s.tireFrontLeft, s.tireFrontRight, s.tireRearLeft, s.tireRearRight, s.driveBattery, s.climateSetpoint, s.lowFuel, s.washerFluid, s.low, s.brakeFluid, s.check, s.keyFobBattery, s.keyFob, s.seatHeatVentActive, s.plug, s.lockRow, s.carUnlockedParked, s.noData, s.allSystemsOk, s.oneIssue, s.issuesTpl, s.diagWarningTitle, s.noDiagnosticsYet, s.issueTirePressure, s.issueLowFuel, s.issueWasherLow, s.issueBrakeFluid, s.issueKeyFobLow, s.diagSectionTires, s.diagSectionDoorsAlerts, s.diagSectionFluidsKey, s.diagSectionBatteryRange, s.diagSectionClimateComfort, s.fromTheCar, s.yes, s.no, s.seatDriver, s.seatPassenger, s.seatRearLeft, s.seatRearRight,
            s.climateCantStartRunning, s.climateOnAtCarReadOnly, s.setTo, s.driverSeat, s.passengerSeat, s.rearLeftSeat, s.rearRightSeat, s.smartClimate, s.stopClimate, s.outsideTpl, s.startSmartClimate, s.colder, s.hotter, s.startAtTpl, s.whyBtn, s.hideWhy, s.nameLabel, s.save, s.presetWord, s.runsFor, s.minutesTpl, s.steeringWheel, s.rearLeft, s.rearRight, s.nothingElseOn, s.seatHighCool, s.seatMedCool, s.seatLowCool, s.seatLowHeat, s.seatMedHeat, s.seatHighHeat, s.sliderCool, s.sliderHeat,
            s.temperature, s.durationLabel, s.seatTemperatures, s.ventilatedSeatsAddCooling, s.saveAsPreset, s.presetsLabel, s.editPreset, s.editTpl, s.deleteTpl, s.wheelLow, s.wheelHigh,
            s.noSavedSignIn, s.bluelinkEmail, s.genesisEmail, s.kiaConnectEmail, s.regionUS, s.regionCA, s.regionEU, s.unlockFingerprint, s.passwordLabel, s.servicePin, s.servicePinOptional, s.servicePinCaption, s.signInToTpl, s.forgotPassword, s.savedSignIn, s.copyLogs, s.blooReport, s.logsCopied, s.logsCopiedShort, s.checking, s.updateAvailable, s.checkForUpdates, s.privacyTitle, s.privacyCaptionTpl, s.yourManufacturer, s.readPrivacyPolicy, s.openInBrowser, s.privacyPolicyTitle,
            s.visualsTitle, s.unitsAutoNote, s.sizeGroup, s.welcomeCardsGroup, s.showWelcomeCards, s.handGroup, s.handGroupDesc, s.keyboardGroup, s.keyboardGroupDesc, s.showKeyboardShortcuts, s.themeSystem, s.themeLight, s.themeDark, s.unitMetric, s.unitImperial, s.fontGroup, s.classicHeadings, s.classicHeadingsDesc, s.soundsVibrationTitle, s.modeGroup, s.dynamicColor, s.dynamicColorDesc, s.styleGroup, s.builtInPalettes, s.customPalettes, s.newCustomPalette, s.newItem,
            s.unitsLabel, s.phoneHandLabel, s.autoOption, s.handRight, s.handLeft, s.distanceMileageLabel, s.milesOption, s.kmOption, s.glassLabel, s.glassUltraCaption, s.glassFrosted, s.glassMedium, s.glassSoftClear, s.glassClear, s.glassCrystal, s.glassUltra, s.customPaletteName, s.newPaletteTitle, s.editPaletteTpl, s.primaryColour, s.customSecondary, s.secondaryColour, s.customTertiary, s.tertiaryColour, s.vibrancyLabel, s.vibrancyMuted, s.vibrancyNormal, s.vibrancyVivid, s.scaleLabel, s.textLayoutScale,
            s.appearanceLabel, s.powertrainGas, s.powertrainHybrid, s.powertrainPhev, s.powertrainEv, s.surroundLimitedTrims, s.surroundAlways,
            s.photoGroup, s.floatingPhoto, s.floatingPhotoDesc, s.carGroup, s.powertrainLabel, s.headUnitLabel, s.headUnitReadCaption, s.headUnitPickCaption, s.surroundViewCaption, s.surroundNeedsCcNc, s.surroundRefusedRetry, s.climateGroupDesc, s.heatedSteeringWheel, s.startRunsLabel, s.smartOption, s.smartClimatePanel, s.serviceGroup, s.lastServiceMi, s.intervalMi, s.licencePlateLabel, s.frontPassenger, s.heatChip, s.coolChip,
            s.syncedDevicesGroup, s.signWatchInTpl, s.watchNameFallback, s.watchSignedInTpl, s.thisPhone, s.phonesCountOne, s.phonesCountMany, s.isPrimaryTpl, s.watchSignedInDetail, s.watchConnectedDetail, s.signWatchInButton, s.signWatchInCaption, s.connectsToTpl, s.removeDeviceTpl, s.thisWatch, s.removedEverywhere, s.removeButton, s.keepButton, s.renameDeviceTitle, s.renameDeviceBody, s.deviceNameLabel, s.thisDevice,
            s.backupSyncTitle, s.syncNotSetUp, s.syncFailed, s.syncedAgoTpl, s.syncActive, s.driveSyncTitle, s.driveSyncCaption, s.setUpAutoSync, s.syncNow, s.driveFileGroup, s.syncOverLabel, s.wifiOnlyOption, s.anyNetworkOption, s.changeDriveFile, s.tapAgainDisable, s.disableSync, s.hideDiagnostics, s.lastSyncedRow, s.neverSynced, s.fileIdRow, s.testSyncAction, s.pullFromPrimary, s.manualBackupGroup, s.manualBackupDesc, s.exportAction, s.restoreAction,
            s.alertsAllOff, s.alertsOnTpl, s.chargingGroup, s.liveChargingDesc, s.liveNotShowing, s.chargeCompleteDesc, s.battery12VLow, s.battery12VLowDesc, s.tyrePressureWarning, s.tyrePressureDesc, s.watchLowBatteryTitle, s.watchLowBatteryDesc, s.carAlertsGroup, s.unlockedOverTpl, s.minutesBeforeAlerting, s.doorOpenOverTpl, s.carLeftRunning, s.runningOverTpl, s.carStartedTitle, s.carStartedDesc, s.alertsCadenceNote, s.serviceDueDesc, s.autolockAlertsTitle, s.autolockAlertsDesc, s.watcherHideCaption, s.hideWatcherNotification, s.needsAttentionGroup, s.attentionBackgroundTitle, s.allowBackgroundActivity, s.attentionActivityTitle, s.allowPhysicalActivity, s.attentionAlarmsTitle, s.allowAlarmsReminders, s.attentionChipTitle, s.openSystemSettings, s.liveUpdateNotShowing, s.troubleshootIntro, s.troubleshootStep1, s.troubleshootStep1Samsung, s.troubleshootStep2, s.troubleshootStep3, s.troubleshootStep4, s.troubleshootStep5, s.openDeveloperOptions,
            s.doorsAndLock, s.pebbleWord, s.healthRow, s.sectionRow, s.posFrontLeft, s.posFrontRight, s.posRearLeft, s.posRearRight, s.doorTpl, s.windowTpl, s.trunkWord, s.hoodWord, s.allClosed, s.showOnMap,
            s.verifyItsYou, s.enterYourCode, s.kiaOtpWhere, s.emailOption, s.textMessageOption, s.otpTexted, s.otpEmailed, s.otpCanadaEmailed, s.otpCanadaEmailedToTpl, s.codeLabel, s.verifyButton,
            s.nextHours, s.nowLabel, s.amMarker, s.pmMarker, s.feelsLikeRow, s.highLowRow, s.humidityRow, s.windRow, s.thisWeek, s.todayLabel, s.hereAndAtTheCar, s.carLocationSubtitle, s.yourLocation,
            s.updateOnPlay, s.updateInstalling, s.updateDownloadedReady, s.updateDownloading, s.updateReadyDownload, s.updateOnGitHub, s.updateButton, s.installNowButton, s.installButton, s.downloadButton, s.openReleasePage, s.couldntOpenRelease, s.laterButton, s.releaseNotes, s.hideDetails, s.detailsButton, s.checkAction, s.releasesButton, s.installHelpNoShizuku, s.installHelpStep1Tap, s.installHelpStep1Open, s.installHelpStep2, s.installSeamlesslyToggle, s.skipsInstallerCaption, s.getShizuku, s.playReadyTitle, s.playUpToDateTitle, s.playHandlesUpdates, s.updateInPlayButton, s.joinTesting, s.playStoreLink, s.googlePlayWord, s.remindMe, s.notNow, s.statusInstallingShizuku, s.statusDownloading, s.statusDownloadedShizuku, s.statusDownloadedTapInstall, s.statusSeamless, s.statusReadyToDownload,
            s.chargersFetchFailed, s.chargersNearbyNoteTpl, s.chargersEmptyTpl, s.freeCountTpl, s.upToKwTpl, s.chargePriceFailed, s.startPaidChargeTitle, s.chargedToTpl, s.spendsMoneyCaption, s.startingLabel, s.chargeDidntStart, s.chargingAtTpl, s.waitingFirstReading, s.stoppingLabel, s.stopChargeButton, s.chargeDidntStop,
            s.surround3dDownloadingModels, s.surround3dBuildFailed, s.surround3dOutOfMemory, s.surround3dAskPhotosFirst, s.surround3dModelsNoteTpl, s.downloadAndBuild, s.building3dView, s.showSimpleView, s.showPaintedView, s.build3dView, s.surround3dReadingPhotos, s.surround3dMissingViews, s.surround3dWrongSize, s.surround3dPaintingFloor, s.surround3dStitching,
            s.shortcutShowThese, s.shortcutSearchSettings, s.shortcutRefreshCar, s.shortcutNextCar, s.shortcutPreviousCar, s.shortcutGoToCar, s.shortcutOpenSettings, s.shortcutLockCar, s.shortcutUnlockCar, s.shortcutClimate, s.shortcutGoBack, s.keyboardShortcutsTitle,
            s.showRecentActions, s.hideRecentActions, s.sendingLabel, s.unknownState, s.unlockAction, s.lockAction, s.flashLightsDesc, s.hornLightsDesc, s.tryAgainButton, s.fullScreenDesc, s.exitFullScreenDesc, s.yearRow, s.trimRow, s.modelRow,
            s.aiAnswerTitle, s.aiThinking, s.didYouMean, s.aiCommandFallbackName, s.aiWorking, s.runItButton, s.commandFailed, s.locationDeniedMsg, s.setSettingTextTpl, s.turnSettingTpl, s.setSettingToTpl, s.alreadySetSuffix, s.runButton, s.applyButton, s.openingAppTpl, s.actionCardTitle, s.whichCarExample, s.whichCarTpl,
            s.logsReportsTitle, s.loggingOffStatus, s.logLinesTpl, s.loggingGroup, s.loggingGroupDesc, s.logLevelSimple, s.logLevelAdvanced, s.seatConfigProbe, s.seatProbeCaption, s.sendReportGroup, s.reportIncludesPrivate, s.reportStripsPrivate, s.saveToDownloads, s.savedToTpl, s.couldntSaveReport, s.copyActionReport, s.reportCopied, s.reportCopiedShort, s.shareAction, s.sendTheReport, s.takePrivateOutAgain, s.includePrivateDetails, s.howToSendLogGroup, s.logGuideStep1, s.logGuideStep2, s.logGuideStep3, s.logGuideStep4, s.openIssueWithLog, s.wholeReportCopiedMsg, s.openGithubIssue, s.hideTools, s.moreTools, s.performanceGroup, s.performanceGroupDesc, s.runEffectsBenchmark, s.benchmarkWaitingHint, s.recordTrace10s, s.resetTimings, s.onDeviceAiLabel, s.checkAgainButton, s.recentActivityGroup, s.recentActivityDesc, s.noActivityYet, s.clearLogButton, s.includePrivateTitle, s.includePrivateBody, s.continueButton, s.areYouSureTitle, s.areYouSureBody, s.includeThemButton, s.creditsTitle, s.creditCoilDesc, s.creditHazeDesc, s.creditAutoLockDesc, s.creditComposeDesc, s.creditKotlinDesc, s.creditSerializationDesc, s.creditOkHttpDesc, s.creditOsmDesc, s.creditShizukuDesc, s.openLinkDesc,
            s.autolockTitle, s.autolockGroupDescTpl, s.autolockFinishSteps, s.stepBluetoothPermission, s.grantedWord, s.notGrantedWord, s.bluetoothCaption, s.allowBluetooth, s.stepNotifications, s.allowedWord, s.notAllowedWord, s.notificationsCaption, s.allowNotifications, s.stepBackgroundActivity, s.unrestrictedWord, s.restrictedWord, s.backgroundCaption, s.stepCarBluetooth, s.notSetWord, s.pickHeadUnitCaption, s.chooseDevice, s.changeDevice, s.stepWatcherNotification, s.hiddenWord, s.showingWord, s.watcherCaption, s.chooseCarBluetoothTitle, s.noPairedDevices, s.detectionIdle, s.detectionArmed, s.detectionConfirming, s.detectionGrace, s.detectionVerifying, s.detectionLocking, s.detectionSkipped, s.detectionCancelled, s.detectionError, s.besideCarTitle, s.comingSoonWord, s.besideCarCaptionTpl, s.besideCarOnCaptionTpl, s.besideCarOffCaptionTpl, s.turnOnButton, s.locationDisclosureTitle, s.locationDisclosureBody1Tpl, s.locationDisclosureBody2,
            s.autolockForTpl, s.autolockNotSetupDescTpl, s.autolockOffUntilSetup, s.autolockGroupCaptionTpl, s.enabledWord, s.autolockEnabledOnTpl, s.autolockEnabledOffTpl, s.carBluetoothDevice, s.backgroundNeededCaption, s.silentWithoutCaption, s.androidConfirmsCaption, s.gracePeriodLabel, s.locksRightAfter, s.thenWaitsTpl, s.gen5wSlowCaption, s.waitForWalkTitle, s.waitForWalkOnDesc, s.waitForWalkOffDesc, s.dryRunTitle, s.dryRunOnDesc, s.dryRunOffDesc, s.simulateLeaving,
            s.searchPlaceholder, s.clearDesc, s.searchWord, s.askAnything, s.suggestionsActionsHeading, s.suggestionsLookUpHeading, s.suggestionsSettingsHeading, s.suggestionBatteryLevel, s.suggestionRange, s.suggestionOdometer, s.suggestionWhereIsMyCar,
            s.dragToReorderDesc, s.unnamedDevice, s.primaryTag, s.activeNow, s.neverSyncedDevice, s.staleSyncCaption, s.removeFromSyncedTpl, s.thisDeviceLower,
            s.surroundNoPhotosStored, s.surroundFetchFailed, s.surroundDialogIntro, s.askCarForPhotos, s.askedCarForPhotos, s.surroundRequestFailed, s.surroundRefusedNoteTpl, s.refreshButton, s.surroundNoPhotosOnPhone, s.couldntSavePhoto, s.photosWord, s.surroundPhotoDesc,
            s.accountsTitle, s.noAccountsStatus, s.oneAccountStatus, s.accountsCountTpl, s.notSignedIn, s.signInButton, s.wrongPinCaption, s.updatePinAction, s.tapAgainConfirm, s.signOutAction, s.addAnotherAccount,
            s.deviceLocationStatus, s.followsDeviceCaption, s.weatherPlaceSubtitle, s.cityOrPlaceLabel, s.setPlaceAction, s.myLocationAction,
            s.pickCarPicture, s.carPictureTitle, s.noBundledPictures, s.chooseModelPaint, s.pictureInColourTpl, s.choosePhotoAction, s.changePhotoAction,
            s.atPlaceTpl, s.drivingWord, s.runningWord, s.parkedWord, s.batteryWord, s.chargeSpokenTpl, s.rangeSpokenTpl, s.fuelSpokenTpl,
            s.noPlaceFoundTpl, s.noRouteToTpl, s.tripPlanFailed, s.tripPlannerIntro, s.destinationLabel, s.searchingLabel, s.navigateGoogleMaps, s.chargingStopsOneTpl, s.chargingStopsManyTpl, s.routeUnreachableNote, s.arriveWithTpl, s.arriveSocTpl, s.leaveSocTpl, s.aboutMinutesTpl,
            s.featureAutolockDesc, s.featureLiveDesc, s.justAskTitle, s.justAskDesc, s.syncDriveTitle, s.syncDriveDesc, s.passwordStaysTitle, s.passwordStaysDesc, s.aiSummariesTitle, s.aiSummariesDesc, s.aiCardTitle, s.appShortcutsTitle, s.securityTitle,
            s.appLockEntryTitle, s.licencePlateForTpl, s.vinForTpl, s.lastRefreshedForTpl, s.powertrainForTpl, s.surroundForTpl, s.lastServiceForTpl, s.serviceIntervalForTpl, s.autolockOnDescTpl, s.autolockSetupHintTpl, s.autolockGraceForTpl, s.shortcutForTpl, s.dryRunForTpl, s.dryRunSearchTitle, s.dryRunSearchDescTpl,
            s.carOrderTitle, s.weatherLocationTitle, s.pinnedPebbleForTpl, s.pebbleOrderForTpl, s.collapsedPebblesForTpl, s.carPhotoForTpl, s.heroCardWord, s.controlsWord, s.moveCarUpTpl, s.moveCarDownTpl, s.noCustomPalettesYet, s.builtinPaletteOption, s.noneOption, s.resetDefaultOrder, s.openPebblesRow, s.openCountTpl, s.collapseAllButton, s.expandAllButton, s.customPhotoSet, s.usingDefaultPhoto,
            s.climatePresetDetail, s.pluggedInWord, s.minutesToFullTpl, s.limitPercentTpl, s.setToDetailTpl,
            s.followPhoneOption, s.imperialUnitsOption, s.metricUnitsOption, s.followUnitsOption, s.fahrenheitOption, s.celsiusOption, s.kilometresOption, s.nothingPinnedOption, s.carOrderFirstTitle, s.resetPebbleOrderForTpl, s.collapsePebblesForTpl, s.expandPebblesForTpl, s.chooseNewPhotoForTpl, s.clearPhotoForTpl, s.useMyLocationWeather, s.clearWeatherLocationAction,
            s.installUpdatesSeamlessly, s.reduceMotionLabel, s.seatHeatLabelTpl, s.seatCoolLabelTpl, s.seatHeatForTpl, s.seatCoolForTpl, s.heatedWheelForTpl,
            s.minutesUnlockedLabel, s.minutesDoorLabel, s.minutesRunningLabel,
            s.cmdStartCharging, s.cmdStopCharging, s.cmdStartClimate, s.cmdSetChargeLimit, s.percentageArgLabel, s.cmdSoundHorn, s.cmdStartEngine, s.cmdStopEngine, s.cmdOpenTrunk, s.cmdLockDesc, s.cmdUnlockDesc, s.cmdStartChargingDesc, s.cmdStopChargingDesc, s.cmdChargeLimitDesc, s.cmdStartClimateDesc, s.cmdStopClimateDesc, s.cmdSmartClimateDesc, s.cmdDefrostDesc, s.cmdFlashLightsDesc, s.cmdSoundHornDesc, s.cmdStartEngineDesc, s.cmdStopEngineDesc, s.cmdOpenTrunkDesc,
            s.climateOffWord, s.climateOnTpl, s.lightsFlashing, s.chargingStopped, s.chargeLimitsSetTpl, s.carDidntLock, s.carDidntUnlock, s.locationUpdated, s.showingLastKnownLocation, s.couldntGetLocation, s.smartClimateNeedsLocation, s.sentWord, s.successWord, s.failedWord, s.noAnswerMinutesTpl,
            s.backupPrepareFailed, s.blooSettingsBackupSubject, s.exportSettingsChooser, s.shareSheetFailed, s.couldntReadFile, s.settingsRestored, s.couldntKeepAccess, s.autoSyncEnabledMsg, s.syncedWithDrive, s.syncFailedTpl, s.pulledLatestSettings, s.couldntPullTpl, s.aiOnScreenOnly, s.aiBusyTpl, s.couldntSummarizeTpl, s.refreshBeforeSummarizeTpl, s.couldntAnswerTryAgain, s.emailPasswordPinRequired, s.emailPasswordRequired, s.enterReceivedCode, s.pinUpdatedTpl, s.dataMayBeStale, s.detailsDontMatch, s.couldntAskPhoneLock, s.setScreenLockMsg, s.unlockBlooTitle, s.confirmItsYouSubtitle, s.signInAgainConfirmed,
            s.aiToggleDesc, s.summarizeOnOpenTitle, s.summarizeOnOpenDesc, s.shortcutsIntroCaption, s.watchWaitingText, s.watchCodeMatchQ, s.watchAccountsEncrypted, s.sendingSecurely, s.watchSignedInText, s.theyMatchButton, s.setScreenLockStatus, s.lockedStatusTpl, s.notLockedStatus, s.usesPhoneLockCaption, s.signInAfterRestart, s.signInAfterRestartDesc, s.askPhoneLockLabel, s.lockTimingOff, s.lockTimingScreenOff, s.lockTimingImmediate, s.appBuildLabel, s.buildNumberLabel, s.buildTypeLabel, s.deviceModelLabel, s.manufacturerLabel, s.osVersionLabel, s.apiLevelLabel, s.javaRuntimeLabel, s.kotlinRuntimeLabel, s.shareOnlyWhenAsked,
            s.fontSystemDefault, s.paletteBloo, s.paletteViolet, s.paletteTeal, s.paletteForest, s.paletteAmber, s.paletteRose, s.shareTakePhotoOrSettings, s.signInFirstShare, s.importSettingsTitle, s.importSettingsBody, s.importButton, s.usePhotoForTitle, s.pickCarForPhoto, s.noMatchesTpl, s.noMatchesHint, s.fromYourCarsTpl, s.fromYourCars,
            s.installGuideTitle, s.installGuideIntro, s.installGuideStep1, s.installGuideStep2, s.installGuideStep3,
            s.loginHeroSubtitle, s.garageNotSignedInBody, s.garageNoConnectionTitle, s.garageNoConnectionBody, s.garageLoadFailedTitle, s.pullToRetryTpl, s.garageNoCarsTitle, s.garageNoCarsBody, s.chargeHistoryFetchFailed, s.paidSessionsMonthTpl, s.noPaidSessions, s.sessionsCountOneTpl, s.sessionsCountManyTpl, s.chargingSessionFallback, s.remoteLockUnavailableCaption, s.scheduledAtTpl, s.scheduledLateSuffix,
            s.widgetOpenToSignIn, s.widgetRestartedDetail, s.widgetNoCarYet, s.widgetOpenToAddOne, s.widgetDetailLimitTpl, s.widgetDetailOdoTpl, s.widgetDetailServiceTpl, s.widgetUpdatedTpl, s.openBlooWord,
            s.chargeLeftTpl, s.mayBeRunningHint,
            s.chargingTitleTpl, s.toLimitTpl, s.liveChargeChannelDesc,
            s.serviceDueTitleTpl, s.serviceDueTextTpl, s.doorOpenTitleTpl, s.doorOpenTextTpl, s.unlockedTitleTpl, s.unlockedTextTpl, s.runningTitleTpl, s.runningEvTextTpl, s.runningIceTextTpl, s.carStartedTitleTpl, s.carStartedEvText, s.carStartedIceText, s.chargeCompleteTitleTpl, s.chargeStoppedTitleTpl, s.chargeCompleteText, s.chargeStoppedShortTpl, s.low12vTitleTpl, s.low12vTextTpl, s.tireTitleTpl, s.tireText, s.turnOffWord,
            s.channelAlertsDesc, s.channelEventsName, s.channelEventsDesc, s.channelAutolockProblemsName, s.channelAutolockProblemsDesc, s.channelUpdatesName, s.channelUpdatesDesc, s.autolockDidntLockTpl, s.autolockCouldntLockCar, s.autolockLimitTextTpl, s.autolockFailedTextTpl, s.autolockNoBluetoothTitle, s.autolockNoBluetoothText, s.carDidntLockTitleTpl, s.commandSentTitleTpl, s.commandFailedTitleTpl, s.commandSentText, s.couldntReachCarText, s.scheduledFailedTitleTpl, s.scheduledFailedTextTpl, s.yourCarWord, s.updateAvailableTitle, s.updateAvailableTextTpl, s.buildFallbackTpl,
            s.watcherChannelDesc, s.countdownChannelName, s.countdownChannelDesc, s.lockNowWord, s.watchingCarTpl, s.confirmingLeftText, s.lockingCarInTpl, s.tapCancelComingBack, s.waitingToLockTitleTpl, s.besideItText, s.lockingCarTitleTpl, s.leftCarLocksNowText, s.checkingCarTpl, s.readingCarStatusText, s.sendingLockCommandText, s.carLockedTitleTpl, s.autolockLockedYouText, s.autolockSkippedTitleTpl, s.autolockSkippedText, s.autolockCancelledTitle, s.carWasntTouchedTpl, s.autolockErrorTitle, s.autolockErrorTextTpl,
            s.languageTitle, s.languageSystem, s.backWord,
            s.layoutDirectionTitle, s.layoutLtr, s.layoutRtl, s.layoutDirectionHint, s.tapToSelectCarTpl,
            s.carSettingsTitle, s.carOrderDragHint,
        )
        assertTrue(fields(StringsEs).all { it.isNotBlank() })
        assertTrue(fields(StringsEn).all { it.isNotBlank() })
        assertTrue(fields(StringsFr).all { it.isNotBlank() })
        assertTrue(fields(StringsPt).all { it.isNotBlank() })
        assertTrue(fields(StringsHi).all { it.isNotBlank() })
        assertTrue(fields(StringsAr).all { it.isNotBlank() })
        assertTrue(fields(StringsZh).all { it.isNotBlank() })
    }
}
