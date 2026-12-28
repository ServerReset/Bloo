package com.bloo.bluelink.ui

import com.bloo.uicommon.blooScrollbar
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import com.bloo.uicommon.safeBottomInsets
import com.bloo.uicommon.safeTopInsets
import com.bloo.uicommon.fadeBottomEdge
import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.LocalBackdropHaze



import com.bloo.uicommon.pageTurn
import com.bloo.uicommon.pageOffsetFraction

import com.bloo.bluelink.data.hasPermission
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.MotionShort
import com.bloo.uicommon.MotionLong
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapPage
import com.bloo.uicommon.LocalHaptics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.pager.HorizontalPager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bloo.uicommon.FireworksOverlay
import com.bloo.uicommon.Fireworks

/**
 * Every setup flow in the app: first run, newly detected cars, and the welcome cards summoned again
 * from Settings.
 *
 * One standard card at a time, swiped through the whole way (and driven by the liquid-glass bar
 * at the bottom for anyone who prefers buttons). Language comes first; everything after it is
 * optional to finish here, because every setup page also lives in Settings later.
 */
@Composable
internal fun OnboardingScreen(vm: AppViewModel, mode: OnboardingMode = OnboardingMode.FirstRun) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val state by vm.state.collectAsStateWithLifecycle()
    val canBio = remember { vm.canUseBiometrics() }
    val scheme = MaterialTheme.colorScheme
    val appearance by vm.appearance.collectAsStateWithLifecycle()
    val notif by vm.notifications.collectAsStateWithLifecycle()
    val firstRun = mode == OnboardingMode.FirstRun
    // Notifications are REQUIRED on the setup card (API 33+), so the Next gate must see the grant too.
    // Re-checked on resume so returning from the system permission screen updates it.
    var notifGranted by remember { mutableStateOf(com.bloo.bluelink.data.Notifications.hasPermission(context)) }
    val notifLifecycle = LocalLifecycleOwner.current
    DisposableEffect(notifLifecycle) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) notifGranted = com.bloo.bluelink.data.Notifications.hasPermission(context)
        }
        notifLifecycle.lifecycle.addObserver(obs)
        onDispose { notifLifecycle.lifecycle.removeObserver(obs) }
    }

    // Which step is showing. Advanced only by the bottom bar's Next / Back, never a swipe.
    var pageIndex by remember { mutableIntStateOf(0) }

    // Cars a restored backup already configured, frozen (latched) once past the setup card so
    // configuring a car can't shrink the deck under the visible card.
    var preConfiguredVins by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pastRestore by remember { mutableStateOf(false) }
    val steps = remember(mode, state.vehicles, preConfiguredVins) { buildOnboardingSteps(mode, state.vehicles, preConfiguredVins) }
    val restoreIndex = remember(steps) { steps.indexOfFirst { it.kind == OnboardingStepKind.RESTORE } }
    LaunchedEffect(state.powertrains.keys, pageIndex) {
        if (!firstRun) return@LaunchedEffect
        if (restoreIndex >= 0 && pageIndex > restoreIndex) pastRestore = true
        if (!pastRestore) preConfiguredVins = state.powertrains.keys.toSet()
    }
    // The list can shrink under the visible step (a restored backup configuring a car); keep the
    // index in range.
    LaunchedEffect(steps.size) { if (pageIndex > steps.lastIndex) pageIndex = steps.lastIndex.coerceAtLeast(0) }

    val lastIndex = steps.lastIndex
    val isLast = pageIndex == lastIndex


    // First run only: the setup card is BLOCKING. Notifications (API 33+) and a lock (biometrics
    // when the device has them enrolled) are both required before Next unlocks.
    val notificationsSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    // Per-car cards apply their answer the moment you pick it, so there is nothing to confirm: once
    // the card shows what is right, Next just works.
    val setupUnmetNow = firstRun &&
        setupIsBlocked(true, notificationsSupported, notifGranted, canBio, appearance.biometricLock)
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    fun blockReason(i: Int): String? {
        val step = steps.getOrNull(i) ?: return null
        return when {
            step.kind == OnboardingStepKind.SETUP && setupUnmetNow ->
                if (notifRequiredOnSetup(true, notificationsSupported, notifGranted)) strings.onboardingNotifGateText
                else strings.onboardingLockGateText
            else -> null
        }
    }
    val blockedHere = blockReason(pageIndex)

    fun finish() = when (mode) {
        OnboardingMode.FirstRun -> vm.finishOnboarding()
        is OnboardingMode.NewCars -> vm.finishCarSetup(mode.vins)
        OnboardingMode.Replay -> vm.dismissWelcomeCards()
    }
    // The exit: fanfare, then the whole deck eases away (shrinks toward the app, fades) before the
    // mode's finish runs, so ending never just snaps to the next screen.
    var leaving by remember { mutableStateOf(false) }
    // True when the deck is closed by the last swipe rather than the final button, so the hand-off
    // to the garage is quick instead of the button path's long firework finish.
    var swipeFinish by remember { mutableStateOf(false) }
    val exit by androidx.compose.animation.core.animateFloatAsState(
        if (leaving) 1f else 0f,
        androidx.compose.animation.core.tween(com.bloo.uicommon.MotionOnboardIn, delayMillis = com.bloo.uicommon.MotionOnboardDelay),
        label = "deckExit",
    )
    // The finish runs off a plain delay rather than the animation's end callback, so it fires even
    // if the animation is interrupted or the window is idle.
    LaunchedEffect(leaving) {
        if (leaving) {
            kotlinx.coroutines.delay(if (swipeFinish) 500 else 1100)
            finish()
        }
    }
    // The deck is one pager, swipeable the whole way (the bar's buttons drive it too). While the
    // setup gate is unmet the pager itself is locked, so a swipe cannot leave setup early either;
    // its final (hand-off) page lands on the garage.
    val deck = androidx.compose.foundation.pager.rememberPagerState(pageCount = { steps.size + 1 })
    val deckScope = rememberCoroutineScope()
    LaunchedEffect(deck) {
        snapshotFlow { deck.settledPage }.collect { p ->
            when {
                p >= steps.size ->
                    if (!leaving) { swipeFinish = true; leaving = true }
                pageIndex != p -> pageIndex = p
            }
        }
    }
    fun goTo(index: Int) {
        if (leaving) return
        val next = index.coerceIn(0, lastIndex)
        if (next == pageIndex) return
        haptics?.click()
        pageIndex = next
        deckScope.launch { deck.animateScrollToPage(next) }
    }
    fun goNext() {
        if (leaving || blockedHere != null) return
        if (!isLast) {
            goTo(pageIndex + 1)
        } else {
            leaving = true
            haptics?.fireworks()
            Fireworks.playSound(context)
        }
    }
    fun goBack() {
        if (pageIndex > 0) goTo(pageIndex - 1) else if (mode == OnboardingMode.Replay) vm.dismissWelcomeCards()
    }
    // Back steps back through the cards and never out of a setup the user still has to finish.
    BackHandler { goBack() }

    // --- Fun: a fireworks burst, a sound and a buzz for every little win -------------------
    // [burst] is re-keyed to replay the overlay; [bigBurst] picks the fanfare over the small ding.
    var burst by remember { mutableIntStateOf(0) }
    var burstBig by remember { mutableStateOf(false) }
    fun celebrate(big: Boolean) {
        burst++
        burstBig = big
        if (big) {
            Fireworks.playSound(context)
            haptics?.fireworks()
        } else {
            haptics?.heavy()
        }
    }
    // The finish: the closing card of a first run (and of a new car's setup) goes off like New
    // Year's.
    LaunchedEffect(isLast) {
        if (isLast && !replayMode(mode)) celebrate(big = true)
    }
    // A soft tick as each step lands, so moving through the deck has a feel.
    LaunchedEffect(pageIndex) {
        if (pageIndex > 0) haptics?.tick()
    }
    // Every setup item that flips to done: notifications, the lock, Drive sync.
    val setupDone = (if (notifGranted) 1 else 0) +
        (if (appearance.biometricLock) 1 else 0) +
        (if (state.syncUri != null) 1 else 0)
    var lastSetupDone by remember { mutableIntStateOf(-1) }
    LaunchedEffect(setupDone) {
        if (lastSetupDone >= 0 && setupDone > lastSetupDone) celebrate(big = false)
        lastSetupDone = setupDone
    }
    // Every car that gets its powertrain chosen.
    var lastCarsDone by remember { mutableIntStateOf(-1) }
    LaunchedEffect(state.powertrains.size) {
        if (lastCarsDone >= 0 && state.powertrains.size > lastCarsDone) celebrate(big = false)
        lastCarsDone = state.powertrains.size
    }

    // The glassy backdrop is a wash of the colour of the step you are on, easing from one accent to
    // the next. This whole layer is the Haze source the cards, the bottom bar and the status strip
    // blur - without the source attached they had nothing to refract and drew as flat tint.
    val backdropHaze = remember { HazeState() }
    Box(
        Modifier.fillMaxSize()
            // Opaque, and a pointer target of its own so touches never fall through to what the
            // deck sits over; it takes none of them, so the cards and buttons above get every one.
            .graphicsLayer {
                val e = exit
                alpha = 1f - e
                scaleX = 1f + 0.12f * e; scaleY = scaleX
            }
            .background(scheme.background)
            .hazeSource(backdropHaze)
            .pointerInput(Unit) {},
    ) {
        var bottomBarHeight by remember { mutableStateOf(com.bloo.uicommon.BlooSize.OnboardingBarGuessHeight) }
        val density = LocalDensity.current
        val accent by androidx.compose.animation.animateColorAsState(
            onboardingAccent(steps.getOrNull(pageIndex)?.kind ?: OnboardingStepKind.LANGUAGE),
            androidx.compose.animation.core.tween(MotionLong),
            label = "deckAccent",
        )
        Spacer(Modifier.matchParentSize().drawBehind { drawRect(accent.copy(alpha = com.bloo.uicommon.BlooAlpha.DeckAccentWash)) })
        if (burst > 0 || leaving) androidx.compose.runtime.key(burst, leaving) { FireworksOverlay(Modifier.fillMaxSize(), bursts = if (burstBig || leaving) 16 else 7) }

        CompositionLocalProvider(LocalBackdropHaze provides backdropHaze) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(safeTopInsets.only(androidx.compose.foundation.layout.WindowInsetsSides.Top)).windowInsetsPadding(safeBottomInsets.only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom))) {
                // One standard card at a time, in a pager the user swipes through the whole way.
                HorizontalPager(
                    state = deck,
                    userScrollEnabled = blockedHere == null,
                    modifier = Modifier.fillMaxSize().testTag(DECK_STEP_TAG),
                    key = { it },
                ) { idx ->
                    val step = steps.getOrNull(idx)
                    // Centred and width-capped so a wide screen doesn't stretch the card into a wall of text.
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    val cardScroll = androidx.compose.foundation.rememberScrollState()
                    Column(
                        Modifier.fillMaxSize().widthIn(max = com.bloo.uicommon.BlooSize.OnboardingCardMaxWidth)
                            // The viewport itself ends above the bottom bar: padding INSIDE the scroll left
                            // the last lines scrolling behind the bar, where they were clipped.
                            .padding(bottom = bottomBarHeight + GapGroup)
                            // What scrolls under the bar fades out, rather than stopping on a hard line just above it.
                            .fadeBottomEdge(com.bloo.uicommon.BlooSize.ScrollEdgeFade)
                            .blooScrollbar(cardScroll).verticalScroll(cardScroll)
                            .pageTurn(
                                offset = { pageOffsetFraction(deck.currentPage, idx, deck.currentPageOffsetFraction) },
                                strength = 0.7f,
                            )
                            .padding(start = GapPage, end = GapPage, top = GapGroup),
                    ) {
                        if (step != null) {
                            val vehicle = step.vin?.let { vin -> state.vehicles.firstOrNull { it.vin == vin } }
                            OnboardingStepCard(
                                spec = onboardingCardSpec(step.kind, vehicle?.name, newCar = mode is OnboardingMode.NewCars, strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
                                    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
                                    when (step.kind) {
                                        OnboardingStepKind.LANGUAGE -> OnboardingLanguagePage(vm)
                                        OnboardingStepKind.FEATURE_LIVE -> OnboardingFeaturePage(AppIcons.Bolt, chips = listOf(strings.demoChargeTitle, strings.statRange, strings.locked))
                                        OnboardingStepKind.FEATURE_CLIMATE -> OnboardingFeaturePage(Icons.Filled.Thermostat, chips = listOf(strings.smartClimate, strings.pebbleClimate, strings.climatePresetDetail))
                                        OnboardingStepKind.FEATURE_LOCK -> OnboardingFeaturePage(AppIcons.Lock, chips = listOf(strings.lockAction, strings.unlockAction, strings.doorsAndLock))
                                        OnboardingStepKind.FEATURE_FIND -> OnboardingFeaturePage(Icons.Filled.Map, chips = listOf(strings.carLocationSubtitle, strings.yourLocation, strings.showOnMap))
                                        OnboardingStepKind.FEATURE_WIDGETS -> OnboardingFeaturePage(Icons.Filled.Widgets, chips = listOf(strings.widgetChargeWord, strings.widgetClimateWord, strings.widgetRefreshWord))
                                        OnboardingStepKind.FEATURE_CARS -> OnboardingFeaturePage(Icons.Filled.SwapHoriz, chips = listOf(strings.yourCar, strings.heroCardWord, strings.controlsWord))
                                        OnboardingStepKind.RESTORE -> OnboardingRestorePage(vm)
                                        OnboardingStepKind.SETUP -> OnboardingSetupPage(vm, state, context, canBio, appearance.biometricLock, notifGranted) { notifGranted = it }
                                        OnboardingStepKind.LOOK -> OnboardingLookPage(appearance, vm)
                                        OnboardingStepKind.ALERTS -> OnboardingAlertsPage(notif, vm)
                                        OnboardingStepKind.WATCH -> OnboardingWatchPage()
                                        OnboardingStepKind.CAR_POWERTRAIN -> vehicle?.let { OnboardingPowertrainPage(it, state, vm) }
                                        OnboardingStepKind.CAR_SURROUND -> vehicle?.let { OnboardingSurroundPage(it, state, vm) }
                                        OnboardingStepKind.CAR_CLIMATE -> vehicle?.let { OnboardingClimatePage(it, state, vm) }
                                        OnboardingStepKind.AUTOLOCK -> vehicle?.let { AutoLockSettingsGroup(it, vm, state.isGen5WEffective(it)) }
                                        OnboardingStepKind.TIPS -> OnboardingTipsPage()
                                        OnboardingStepKind.FEATURES -> OnboardingFeaturesPage(state)
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                // The way forward, always on screen: progress and Back/Next on a glass bar,
                // alongside swiping (every page swipes; the buttons are for anyone who prefers them).
                OnboardingBottomBar(
                        modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { bottomBarHeight = with(density) { it.height.toDp() } },
                        onSegmentTap = { target -> if (segmentJumpAllowed(pageIndex, target, blockedHere != null)) goTo(target) },
                        segmentDescriptions = steps.map { step ->
                            onboardingCardSpec(
                                step.kind,
                                step.vin?.let { vin -> state.vehicles.firstOrNull { it.vin == vin }?.name },
                                newCar = mode is OnboardingMode.NewCars,
                                strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current,
                            ).title
                        },
                        current = pageIndex,
                        total = steps.size,
                        accent = accent,
                        onBack = if (pageIndex > 0 || mode == OnboardingMode.Replay) ({ goBack() }) else null,
                        onNext = { goNext() },
                        nextLabel = when {
                            isLast && mode == OnboardingMode.Replay -> com.bloo.bluelink.ui.strings.LocalBlooStrings.current.nextDismiss
                            isLast && mode is OnboardingMode.NewCars -> com.bloo.bluelink.ui.strings.LocalBlooStrings.current.nextDone
                            isLast -> com.bloo.bluelink.ui.strings.LocalBlooStrings.current.nextEnter
                            firstRun && pageIndex == 0 -> com.bloo.bluelink.ui.strings.LocalBlooStrings.current.nextGetStarted
                            else -> com.bloo.bluelink.ui.strings.LocalBlooStrings.current.nextNext
                        },
                        nextIcon = if (isLast) AppIcons.CheckCircle else AppIcons.Check,
                        nextEnabled = blockedHere == null,
                        hint = blockedHere,
                        hazeState = backdropHaze,
                )
            }
        }
    }
}

/** Lets a UI test find the deck's card area (the pager's page content). */
internal const val DECK_STEP_TAG = "onboardingDeckStep"

/**
 * How wide an onboarding card may grow; on wide displays the deck centres its cards and caps them here.
 */
