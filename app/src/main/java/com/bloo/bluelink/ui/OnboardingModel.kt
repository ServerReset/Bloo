package com.bloo.bluelink.ui

import com.bloo.bluelink.data.Vehicle

import com.bloo.bluelink.data.brand

internal enum class OnboardingStepKind {
    /** First things first: the language the whole setup (and app) will speak. */
    LANGUAGE,
    /** One swipe per headline feature, taught before any setup is asked for. */
    FEATURE_LIVE, FEATURE_CLIMATE, FEATURE_LOCK, FEATURE_FIND, FEATURE_WIDGETS, FEATURE_CARS,
    RESTORE, SETUP, LOOK, ALERTS,
    /**
     * The per-car cards. Each applies its answer the moment it is picked, so swiping past one
     * simply leaves the inferred/default answer.
     */
    CAR_POWERTRAIN, CAR_SURROUND, CAR_CLIMATE, AUTOLOCK,
    WATCH, TIPS, FEATURES,
}

/**
 * Whether the watch app can be installed from Google Play (needs the Wear OS form factor configured in the
 * Play console). When false the watch step is not emitted; its card and dialog stay in place.
 */
internal const val WatchInstallableFromPlay = true

internal data class OnboardingStep(val kind: OnboardingStepKind, val vin: String? = null)

/** Which deck of cards is showing. One component runs all three. */
internal sealed interface OnboardingMode {
    /** A device's first run: everything, ending in the app. */
    data object FirstRun : OnboardingMode

    /** Cars detected after first run, each needing its own setup card; nothing else. */
    data class NewCars(val vins: List<String>) : OnboardingMode

    /** Summoned again from Settings: the general cards, minus restore and the per-car questions. */
    data object Replay : OnboardingMode
}

/**
 * Whether notifications block leaving the [OnboardingStepKind.SETUP] card: required on API 33+
 * (POST_NOTIFICATIONS exists) until the permission is granted. Pure so the gate can be pinned by a
 * plain JVM test without a running Activity or a permission dialog.
 */
internal fun notifRequiredOnSetup(
    onSetup: Boolean,
    notificationsSupported: Boolean,
    notifGranted: Boolean,
): Boolean = onSetup && notificationsSupported && !notifGranted

/**
 * Whether a lock blocks leaving the SETUP card. The lock is the phone's own lock, so it needs a
 * device that can authenticate (biometrics or a screen lock); without one there is nothing to turn
 * on, and the card says so instead of blocking. Pure, so the truth table is testable.
 */
internal fun lockRequiredOnSetup(
    onSetup: Boolean,
    canBio: Boolean,
    biometricLock: Boolean,
): Boolean = onSetup && canBio && !biometricLock

/**
 * Whether tapping progress segment [target] may jump there from [current]: backwards always,
 * forwards only while the setup gate is met - the same rule that locks the pager itself, so a
 * segment tap cannot leave setup early either.
 */
internal fun segmentJumpAllowed(current: Int, target: Int, blockedHere: Boolean): Boolean =
    target <= current || !blockedHere

/** The SETUP card blocks Next while [notifRequiredOnSetup] or [lockRequiredOnSetup] is true. */
internal fun setupIsBlocked(
    onSetup: Boolean,
    notificationsSupported: Boolean,
    notifGranted: Boolean,
    canBio: Boolean,
    biometricLock: Boolean,
): Boolean =
    notifRequiredOnSetup(onSetup, notificationsSupported, notifGranted) ||
        lockRequiredOnSetup(onSetup, canBio, biometricLock)

/**
 * The cards in a deck, in order. - First run: welcome, restore-from-sync, setup (notifications,
 * lock, Drive), look and feel, which alerts to get, then three cards for each car that isn't
 * already configured (powertrain, head unit where it applies, seats and steering wheel), the watch,
 * tips and the features card. - New cars: just those three cards for each car in
 * [OnboardingMode.NewCars.vins]. - Replay: welcome, setup, look, alerts, every car's cards
 * (ungated, to revisit answers), watch, tips, features. [preConfiguredVins] skips a car's card on
 * first run: a backup restored on the RESTORE card can bring in real powertrain/seat config for a
 * car already set up on another device.
 */
internal fun buildOnboardingSteps(
    mode: OnboardingMode,
    vehicles: List<Vehicle>,
    preConfiguredVins: Set<String> = emptySet(),
): List<OnboardingStep> = buildList {
    fun carCards(v: Vehicle) {
        add(OnboardingStep(OnboardingStepKind.CAR_POWERTRAIN, v.vin))
        // Only brands with surround view get the card; the limited-trim default needs no answer, so the card does not block.
        if (v.brand.capabilities.surroundView) add(OnboardingStep(OnboardingStepKind.CAR_SURROUND, v.vin))
        add(OnboardingStep(OnboardingStepKind.CAR_CLIMATE, v.vin))
        // Optional to finish here: AutoLock's own permissions and device pick live on the card.
        add(OnboardingStep(OnboardingStepKind.AUTOLOCK, v.vin))
    }
    // Gated, not deleted: see WatchInstallableFromPlay. A Play copy has no watch app to offer yet, so
    // the card is not in any deck.
    fun watchCard() {
        if (WatchInstallableFromPlay) add(OnboardingStep(OnboardingStepKind.WATCH))
    }
    when (mode) {
        is OnboardingMode.NewCars -> vehicles.filter { it.vin in mode.vins }.forEach(::carCards)
        OnboardingMode.Replay -> {
            add(OnboardingStep(OnboardingStepKind.LANGUAGE))
            add(OnboardingStep(OnboardingStepKind.FEATURE_LIVE))
            add(OnboardingStep(OnboardingStepKind.FEATURE_CLIMATE))
            add(OnboardingStep(OnboardingStepKind.FEATURE_LOCK))
            add(OnboardingStep(OnboardingStepKind.FEATURE_FIND))
            add(OnboardingStep(OnboardingStepKind.FEATURE_WIDGETS))
            add(OnboardingStep(OnboardingStepKind.FEATURE_CARS))
            add(OnboardingStep(OnboardingStepKind.SETUP))
            add(OnboardingStep(OnboardingStepKind.LOOK))
            add(OnboardingStep(OnboardingStepKind.ALERTS))
            vehicles.forEach(::carCards)
            watchCard()
            add(OnboardingStep(OnboardingStepKind.TIPS))
            add(OnboardingStep(OnboardingStepKind.FEATURES))
        }
        OnboardingMode.FirstRun -> {
            add(OnboardingStep(OnboardingStepKind.LANGUAGE))
            add(OnboardingStep(OnboardingStepKind.FEATURE_LIVE))
            add(OnboardingStep(OnboardingStepKind.FEATURE_CLIMATE))
            add(OnboardingStep(OnboardingStepKind.FEATURE_LOCK))
            add(OnboardingStep(OnboardingStepKind.FEATURE_FIND))
            add(OnboardingStep(OnboardingStepKind.FEATURE_WIDGETS))
            add(OnboardingStep(OnboardingStepKind.FEATURE_CARS))
            add(OnboardingStep(OnboardingStepKind.SETUP))
            add(OnboardingStep(OnboardingStepKind.LOOK))
            add(OnboardingStep(OnboardingStepKind.ALERTS))
            add(OnboardingStep(OnboardingStepKind.RESTORE))
            vehicles.filter { it.vin !in preConfiguredVins }.forEach(::carCards)
            watchCard()
            add(OnboardingStep(OnboardingStepKind.TIPS))
            add(OnboardingStep(OnboardingStepKind.FEATURES))
        }
    }
}

internal fun replayMode(mode: OnboardingMode) = mode == OnboardingMode.Replay

