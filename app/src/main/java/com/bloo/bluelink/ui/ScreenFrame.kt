package com.bloo.bluelink.ui

import com.bloo.uicommon.softSpring
import com.bloo.uicommon.lowPowerAwareSpring
import androidx.compose.foundation.layout.offset
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.StartupLabels
import com.bloo.bluelink.data.StartupTrace
import android.content.ClipData
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import androidx.compose.ui.platform.Clipboard
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bloo.uicommon.lowPowerCalm
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.bloo.uicommon.LocalReduceMotion
import com.bloo.uicommon.LocalPowerPolicy
import com.bloo.uicommon.MotionShort
import com.bloo.uicommon.MotionMedium
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.FieldShape
import com.bloo.uicommon.Haptics
import com.bloo.uicommon.SoftDamping
import androidx.compose.animation.AnimatedVisibility
import androidx.lifecycle.Lifecycle
import com.bloo.bluelink.data.DeviceStatus
import com.bloo.bluelink.perf.PerfMonitor
import com.bloo.bluelink.perf.TrackRecompositions
import com.bloo.uicommon.reduceMotionCached
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * The slide between whole screens. A real spring (the app's own soft spring), not AnimatedContent's bare default, so a screen-sized slide
 * lands like the rest of the app's full-screen motion. The fade keeps its own fast defaults: only the slide, which travels screen-sized
 * distance, needs the softer landing.
 */
private fun AnimatedContentTransitionScope<Screen>.screenSwitchSpec(): ContentTransform {
    val slideSpec = softSpring<IntOffset>(Spring.StiffnessMediumLow)
    return (slideInHorizontally(slideSpec) { w -> -w } + fadeIn()) togetherWith
        (slideOutHorizontally(slideSpec) { w -> w } + fadeOut())
}

/** The sign-in page, under the scaffold's padding: the login form, and the one-time-code dialogs when the sign-in asks for one. */
@Composable
private fun LoginPage(
    vm: AppViewModel,
    stateHolder: State<UiState>,
    padding: PaddingValues,
    loading: Boolean,
    hasAccounts: Boolean,
) {
    val kiaOtp = stateHolder.value.kiaOtp
    val canadaOtp = stateHolder.value.canadaOtp
    Box(Modifier.padding(padding)) {
            StartupTrace.once("screen-login", StartupLabels.SCREEN_LOGIN_COMPOSED)
            val loginUpdateAvailable by remember { derivedStateOf { stateHolder.value.updateAvailable } }
            val loginUpdateChecking by remember { derivedStateOf { stateHolder.value.updateChecking } }
            val bootReauth by remember { derivedStateOf { stateHolder.value.bootReauth } }
            val loginContext = LocalContext.current
            val fingerprintOffered = BootReauthPolicy.offersFingerprint(vm.canUseBiometrics(), bootReauth)
            LaunchedEffect(fingerprintOffered, bootReauth) {
                DebugProbe.mark("login form: fingerprint offered=$fingerprintOffered bootReauth=$bootReauth")
            }
            LoginScreen(
                loading = loading,
                onLogin = if (bootReauth) ({ user, password, pin, brand ->
                    vm.reauthAfterRestart(user, password, pin, brand, loginContext.findFragmentActivity())
                }) else vm::login,
                onCancel = if (hasAccounts) ({ vm.cancelAddAccount() }) else null,
                // Logged-out users have no Settings, so Login offers its own forced update
                // check.
                onCheckForUpdates = { vm.checkForUpdate(force = true, surfaceResult = true) },
                updateChecking = loginUpdateChecking,
                updateAvailableUrl = loginUpdateAvailable?.run?.htmlUrl,
                // After a restart there is no biometric way in: the account details come first, and the one prompt follows them (see
                // reauthAfterRestart).
                onFingerprint = if (fingerprintOffered) ({ vm.promptBiometricUnlock(loginContext) }) else null,
            )
            kiaOtp?.let { otp -> KiaOtpDialog(otp, loading = loading, vm = vm) }
            canadaOtp?.let { otp -> CanadaOtpDialog(otp, loading = loading, vm = vm) }
    }
}

/**
 * The page-turn on a whole-screen change: the leaving screen leans away and dims, the arriving one leans back in. [turn] is read in the
 * draw phase, so the turn never recomposes the screen it is on.
 */
private fun Modifier.screenTurnLayer(turn: () -> Float): Modifier = graphicsLayer {
    val away = turn()
    rotationY = away * 14f
    val s = 1f - 0.05f * away
    scaleX = s
    scaleY = s
    alpha = 1f - 0.4f * away
    translationY = away * 8.dp.toPx()
    cameraDistance = 420.dp.toPx()
}

/** The page for one screen, under the scaffold's padding: each screen's own page, drawn by the screen switch. */
@Composable
private fun ScreenPage(
    screen: Screen,
    vm: AppViewModel,
    stateHolder: State<UiState>,
    padding: PaddingValues,
    loading: Boolean,
    hasAccounts: Boolean,
    appearance: SettingsStore.Appearance,
    refreshing: Boolean,
    searchOpen: Boolean,
    locked: Boolean,
    unlockedThisSession: Boolean,
    backdropHaze: HazeState,
    searchHazeState: HazeState,
) {
    when (screen) {
        // Bootstrapping placeholder (see Screen.Loading): same aurora + wordmark as Login,
        // nothing interactive.
        Screen.Loading -> {
            StartupTrace.once("screen-loading", StartupLabels.SCREEN_LOADING_COMPOSED)
            LoadingScreen(Modifier.padding(padding))
        }
        Screen.Login -> LoginPage(vm, stateHolder, padding, loading, hasAccounts)
        // One deck of cards for every setup flow: first run (restore, setup, look, cars),
        // and the cars detected later.
        Screen.Onboarding -> OnboardingScreen(vm)
        is Screen.CarSetup -> OnboardingScreen(vm, OnboardingMode.NewCars(screen.vins))
        Screen.Garage -> GarageLayer(appearance, refreshing, searchOpen, locked, unlockedThisSession, stateHolder, vm, backdropHaze, searchHazeState)
    }
}

/**
 * The scaffold of the app's screens: the screen switch between pages, the page turn, the toasts and the search bar. The app's
 * state is read by the caller and passed in, so this composable only lays the screens out.
 */
@Composable
internal fun ScreenScaffold(
    target: Screen,
    tilt: TiltState,
    vm: AppViewModel,
    stateHolder: State<UiState>,
    appearance: SettingsStore.Appearance,
    loading: Boolean,
    hasAccounts: Boolean,
    refreshing: Boolean,
    locked: Boolean,
    unlockedThisSession: Boolean,
    backdropHaze: HazeState,
    searchHazeState: HazeState,
    toasts: ToastState,
    scope: CoroutineScope,
    clipboard: Clipboard,
    inSettingsPage: Boolean,
    searchRise: Animatable<Float, AnimationVector1D>,
    screenHeightPx: Float,
) {
    Scaffold(
        containerColor = Color.Transparent,
        // Toasts render in ToastHost below, above search, not in the Scaffold's snackbar.
        snackbarHost = {},
    ) { padding ->
        // Hoisted above the screen switch: the aurora pauses while search is open.
        var searchOpen by remember { mutableStateOf(false) }
        // The search panel's IME animation freezes the tilt, sparing the redraws it would cause under the blur.
        SideEffect { tilt.paused = searchOpen }
        AnimatedContent(
            targetState = target,
            transitionSpec = { screenSwitchSpec() },
            label = "screen",
        ) { screen ->
            // The same page-turn, on whole-screen changes too: the leaving screen leans away and
            // dims, the arriving one leans back in. Read in the draw phase.
            val turn by transition.animateFloat(
                transitionSpec = { tween(MotionMedium) },
                label = "screenTurn",
            ) { state -> if (state == EnterExitState.Visible) 0f else 1f }
            Box(Modifier.fillMaxSize().screenTurnLayer { turn }) {
            // The garage draws full-bleed; other screens are inset by the Scaffold.
            ScreenPage(screen, vm, stateHolder, padding, loading, hasAccounts, appearance, refreshing, searchOpen, locked, unlockedThisSession, backdropHaze, searchHazeState)
            }
        }
        // Toasts pop up from BEHIND the search element, so they are drawn before it (and after the page).
        ToastLayer(toasts, searchHazeState) { text ->
            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("bloo", text))) }
        }
        // Search lives above the AnimatedContent so one element survives the transition (corner
        // bubble morphing into the settings pill). Only the garage is searchable.
        val searchable = target == Screen.Garage
        SearchRiseLayer(vm, stateHolder, appearance, inSettingsPage, searchable, searchRise, screenHeightPx, searchHazeState) { searchOpen = it }
    }
}

/**
 * The layers drawn over the app: the photo picker, the share intake, the welcome cards, the install guide, the shortcuts sheet and
 * every open dialog. Each reads its own request from the app state, so the app's screen body does not carry them.
 */
@Composable
internal fun AppOverlays(
    vm: AppViewModel,
    stateHolder: State<UiState>,
    photoPickRequest: String?,
    welcomeCardsOpen: Boolean,
    showInstallGuide: Boolean,
    showShortcuts: Boolean,
    dialogHost: DialogHost,
    onShortcutsDismiss: () -> Unit,
) {
    // Choosing and cropping a car photo, for whichever page (or request) asked for one.
    CarPhotoPickerHost(vm, photoPickRequest)

    // A picture or a settings file shared into the app from the share sheet.
    ShareIntakeHost(vm, stateHolder)

    // The welcome cards, when summoned from Settings: over the app, dismissed back to it.
    androidx.compose.animation.AnimatedVisibility(
        visible = welcomeCardsOpen,
        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(MotionMedium)),
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(MotionShort)),
    ) {
        Box(Modifier.fillMaxSize()) { OnboardingScreen(vm, OnboardingMode.Replay) }
    }
    // The pre-install guide: shown before the system installer runs when Shizuku is off, so the
    // Play-Protect steps are seen before the sheet appears rather than after it looks broken.
    if (showInstallGuide) {
        UpdateInstallGuideDialog(
            onDismiss = { vm.dismissInstallGuide() },
            onContinue = { vm.confirmInstallUpdate() },
        )
    }
    if (showShortcuts) ShortcutsDialog(onDismiss = { onShortcutsDismiss() })
    // Every open dialog, above everything else.
    DialogLayer(dialogHost)
}
