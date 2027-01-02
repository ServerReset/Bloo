package com.bloo.bluelink.ui

import androidx.compose.foundation.background

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.Screen

import com.bloo.uicommon.LocalBackdropHaze
import com.bloo.uicommon.AppBackdrop

import com.bloo.uicommon.ToastState

import com.bloo.uicommon.ToastKind
import com.bloo.uicommon.LocalRefreshIndicator
import com.bloo.uicommon.DialogHost
import com.bloo.uicommon.LocalDialogHost
import com.bloo.uicommon.PullRefreshIndicatorHost
import com.bloo.uicommon.RefreshIndicatorState

import com.bloo.uicommon.rememberAccessibility

import com.bloo.uicommon.LocalAccessibility

import com.bloo.uicommon.LocalTilt
import com.bloo.uicommon.rememberTilt

import com.bloo.uicommon.SearchAnchor
import com.bloo.uicommon.LocalSearchAnchor

import com.bloo.uicommon.LocalAmbientActivity

import com.bloo.uicommon.observeUserActivity

import com.bloo.uicommon.AmbientActivity

import com.bloo.uicommon.lowPowerAwareSpring
import com.bloo.bluelink.data.StartupLabels
import com.bloo.bluelink.data.StartupTrace
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import com.bloo.uicommon.LocalReduceMotion
import com.bloo.uicommon.LocalPowerPolicy
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.NoTapHighlight
import com.bloo.uicommon.Haptics
import com.bloo.bluelink.data.DeviceStatus
import com.bloo.bluelink.perf.PerfMonitor
import com.bloo.bluelink.perf.TrackRecompositions
import com.bloo.uicommon.reduceMotionCached
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Root composable for the phone app: a gradient backdrop, a [Scaffold] that switches top-level
 * screens via [AnimatedContent], and a biometric [LockOverlay] drawn last. State lives in [vm].
 */
@Composable
fun BlooApp(vm: AppViewModel) {
    // The app's one map, referenced by every screen through LocalCentralMap; drawn once, by CentralMapHost, below.
    val centralMap = remember { CentralMap() }
    CompositionLocalProvider(LocalCentralMap provides centralMap) {
        BlooAppContent(vm, centralMap)
    }
    DebugAccountTestHost(vm)
    DebugSeatPreview()
}

// The locale read below is safe unobserved: a locale change recreates the activity (fresh composition
// reads the new Configuration), and in-app language picks flow reactively through appearance state.
@android.annotation.SuppressLint("NonObservableLocale")
@Composable
private fun BlooAppContent(vm: AppViewModel, centralMap: CentralMap) {
    // Cold-start trace: first composition vs first produced frame separates slow compose from a late frame clock.
    StartupTrace.once("compose-root", StartupLabels.BLOO_APP_FIRST_COMPOSITION)
    LaunchedEffect(Unit) {
        withFrameNanos { }
        StartupTrace.once("compose-first-frame", StartupLabels.BLOO_APP_FIRST_FRAME_CALLBACK)
    }
    TrackRecompositions("BlooApp")
    val stateHolder = vm.state.collectAsStateWithLifecycle()
    val state by stateHolder
    val appearance by vm.appearance.collectAsStateWithLifecycle()
    val powerPolicy by DeviceStatus.policy.collectAsStateWithLifecycle()
    // Narrow derived reads, so unrelated UiState emissions don't recompose the whole root.
    val screen by remember { derivedStateOf { state.screen } }
    // Frames are filed under the screen that is showing, so a log says "Garage" or "Settings", not just "slow".
    LaunchedEffect(screen) { PerfMonitor.screen(screen::class.simpleName ?: screen.toString()) }
    val locked by vm.locked.collectAsStateWithLifecycle()
    // Latches once the app has been unlocked; only the cold-start lock defers composing the garage.
    var unlockedThisSession by remember { mutableStateOf(false) }
    // SideEffect, not a body write: state mutated during composition can be discarded. Latching here lets the
    // garage start building on the first unlocked frame.
    SideEffect { if (!locked) unlockedThisSession = true }
    val loading by vm.loading.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val messageState by vm.message.collectAsStateWithLifecycle()
    val message = messageState?.text
    val messageType = messageState?.kind ?: ToastKind.ERROR
    val addingAccount by remember { derivedStateOf { state.addingAccount } }
    // Adding an account shows the login form even while signed in. Above the Scaffold so the map overlay, drawn outside it, can read it too.
    val target = if (addingAccount) Screen.Login else screen
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val onSettingsPageSlot by vm.onSettingsPageSlot.collectAsStateWithLifecycle()
    val mapExpanded by remember { derivedStateOf { state.mapExpanded } }
    // The search bar rises from below the edge whenever nothing hides it and drops out when the lock or full-screen
    // map takes it away; it stays composed off screen so the rise never pays for composing it.
    // How a foldable is held: flex mode while half open, and a smaller car photo on a clamshell or cover screen.
    val fold = rememberFoldState()
    val windowPx = LocalWindowInfo.current.containerSize
    val photoCap = with(androidx.compose.ui.platform.LocalDensity.current) {
        heroPhotoCap(fold.flip, windowPx.width.toDp().value, windowPx.height.toDp().value, com.bloo.uicommon.BlooSize.MaxHeroPhotoHeight.value)
    }
    // Where Settings' column is on screen, for the bottom row to ride with through a swipe.
    val settingsTrack = remember { SettingsTrack() }
    val searchHidden = locked || mapExpanded
    val searchRise = remember { Animatable(if (searchHidden) 1f else 0f) }
    // Built in composition (lowPowerAwareSpring is @Composable). Same easing and length as ExpandableMap's
    // open/close, so the bar moves in step with the map.
    SearchRiseEffect(locked, searchHidden, searchRise)
    val screenHeightPx = LocalWindowInfo.current.containerSize.height.toFloat()
    // Derived too, so only a photo pick / welcome-card / install-guide change recomposes the root, not every emission.
    val photoPickRequest by remember { derivedStateOf { state.photoPickRequest } }
    val welcomeCardsOpen by remember { derivedStateOf { state.welcomeCardsOpen } }
    val showInstallGuide by remember { derivedStateOf { state.showInstallGuide } }
    // One blur source shared by GarageScreen, SettingsScreen and SearchLayer, which floats over
    // either.
    val searchHazeState = remember { HazeState() }
    val backdropHaze = remember { HazeState() }
    // The one "is the user touching anything" clock the aurora reads; observed at the root below.
    val ambientActivity = remember { AmbientActivity() }
    val toasts = remember { ToastState() }
    // The one pull-to-refresh indicator; every Refreshable feeds it.
    val refreshIndicator = remember { RefreshIndicatorState() }
    val scope = rememberCoroutineScope()
    // LocalClipboard's set is suspend, so copies hop through `scope`.
    val clipboard = LocalClipboard.current
    val context = LocalContext.current

    // The phone's tilt, read once for the aurora and the pebbles' glass edges. Silent under battery saver, with animations off in
    // Accessibility, or once the app has sat untouched (see rememberTilt).
    val tilt = rememberTilt(active = powerPolicy.ambientMotion && !reduceMotionCached(context), ambient = ambientActivity)

    // One haptics engine; written in a SideEffect because composition-time writes can be discarded.
    val haptics = remember { Haptics(context.applicationContext) }
    SideEffect { haptics.enabled = appearance.hapticsEnabled }

    // Loops a soft sweep while work is in flight; gated on STARTED so a backgrounded app stays
    // quiet.
    val pendingNow by vm.pending.collectAsStateWithLifecycle()
    val busy by remember { derivedStateOf { loading || pendingNow.isNotEmpty() } }
    // The compose-ui LocalLifecycleOwner is deprecated.
    LoadingSweepEffect(busy, haptics)

    // Every message the ViewModels raise lands in the toast stack, carrying its own type so a later
    // message can never repaint an earlier one. clearMessage() right after keeps the single UiState
    // slot free for the next one, which stacks below instead of queueing behind.
    MessageToastEffect(message, messageType, toasts, haptics, vm)

    // The one search anchor: the search element publishes its resting rect/dock here and the toasts
    // and page spacers read it. See SearchAnchor.kt.
    val searchAnchor = remember { SearchAnchor() }
    val dialogHost = remember { DialogHost(searchHazeState) }
    val appStrings = com.bloo.bluelink.ui.strings.stringsFor(
        com.bloo.bluelink.ui.strings.resolveLanguage(
            appearance.language,
            androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language ?: java.util.Locale.getDefault().language,
        ),
    )
    dialogHost.closeLabel = appStrings.closeDialogWord
    // Hardware-keyboard shortcuts (see KeyboardShortcuts.kt): the ones the root owns are heard here.
    var showShortcuts by remember { mutableStateOf(false) }
    val goBack = rememberBackAction()
    ShortcutEffect(vm, goBack, showShortcuts) { showShortcuts = it }
    // The accessibility suite, resolved once here; everything below reads LocalAccessibility, not the stored switches.
    val a11y = rememberAccessibility(appearance.reduceMotion, appearance.keyboardShortcuts, powerPolicy)
    // The one switch every spring and burst reads: mirrored here so code that cannot compose can see it too.
    androidx.compose.runtime.SideEffect { com.bloo.uicommon.reduceMotionNow = a11y.reduceMotion.value }
    // Read by the glass before any of it draws, so it is set in the composition itself.
    com.bloo.uicommon.reduceTransparencyNow = appearance.reduceTransparency
    // Light mode (Battery Saver, a hot phone or a mid-range phone) drops the costliest extras together; see PerfOverrides.light.
    androidx.compose.runtime.LaunchedEffect(powerPolicy.lean, powerPolicy.lowTier) {
        com.bloo.uicommon.PerfOverrides.light = powerPolicy.lean || powerPolicy.lowTier
    }
    CompositionLocalProvider(
        // Removes the default ripple app-wide (see NoTapHighlight). Material 3 components ignore
        // LocalIndication, so LocalRippleConfiguration = null turns off theirs.
        LocalIndication provides NoTapHighlight,
        LocalRippleConfiguration provides null,
        LocalSearchAnchor provides searchAnchor,
        LocalSettingsTrack provides settingsTrack,
        LocalHeroPhotoCap provides androidx.compose.ui.unit.Dp(photoCap),
        LocalDialogHost provides dialogHost,
        LocalToasts provides toasts,
        LocalRefreshIndicator provides refreshIndicator,
        LocalBackdropHaze provides backdropHaze,
        LocalAmbientActivity provides ambientActivity,
        LocalPowerPolicy provides powerPolicy,
        com.bloo.uicommon.LocalPowerLean provides powerPolicy.lean,
        LocalAccessibility provides a11y,
        LocalReduceMotion provides a11y.reduceMotion.value,
        LocalTilt provides tilt,
        LocalHaptics provides haptics,
        // Provided once so pebbles read LocalAppearance.current instead of each collecting.
        LocalAppearance provides appearance,
        // The active language's strings: resolved from the preference, else the Configuration locale
        // (which follows a per-app language pick; Locale.getDefault() stays at the device default).
        com.bloo.bluelink.ui.strings.LocalBlooStrings provides appStrings,
        // The shared components read the glass choices through this, not through LocalAppearance.
        com.bloo.uicommon.LocalGlassSettings provides com.bloo.uicommon.GlassSettings(
            appearance.ultraGlass, appearance.glassClarity,
        ),
        // In XR there is no app backdrop to blur: each floating panel draws its solid frosted fill.
        com.bloo.uicommon.LocalGlassNoBackdrop provides LocalXrSpatial.current,
        // In XR the system hosts dialogs spatially instead of the app drawing them in its window.
        com.bloo.uicommon.LocalSpatialDialogHost provides rememberSpatialDialogHost(),
    ) {
    // Biometric lock overlay: blur the whole app behind it and fade the blur away once unlocked.
    // Hoisted into their own small composables below so only those tiny scopes recompose per frame;
    // everything else just gets redrawn under the blurred/faded layer.
    Box(
        Modifier.fillMaxSize().observeUserActivity(ambientActivity).appShortcuts(enabled = !locked && a11y.keyboardShortcuts.value, onShortcut = vm::onShortcut)
            // A file dragged onto the window (ChromeOS, DeX, desktop) takes the share path.
            .shareDropTarget(vm),
    ) {
    // "Content settled": the garage's first composition has finished. Until then the lock screen draws
    // an opaque backdrop and the full-screen lock blur stays off, so cold start never pays for a
    // whole-screen blur on its first frames.
    var contentSettled by remember { mutableStateOf(screen == Screen.Garage) }
    LaunchedEffect(screen) {
        if (screen == Screen.Garage) {
            // Two frames, not a wall-clock delay: the garage has drawn, so the blur can come on.
            withFrameNanos { }
            withFrameNanos { }
            contentSettled = true
        }
    }
    LockBlurLayer(locked = locked && contentSettled) {
    // The whole app behind the open map is blurred, not just the garage: the blur wraps everything the map draws over.
    MapBlurLayer(centralMap) {
    Box(Modifier.fillMaxSize()) {
    // The app's backdrop: the Haze source every glass card blurs (a sibling under everything).
    // The spatial pane has NO background of its own: in XR each element carries its own surface
    // (see LocalGlassNoBackdrop) so the environment shows between them. Everywhere else the app's
    // backdrop is the background, so the difference is invisible there.
    if (!LocalXrSpatial.current) AppBackdrop(backdropHaze, Modifier.matchParentSize(), alsoInto = searchHazeState)
    ScreenScaffold(target, tilt, vm, stateHolder, appearance, loading, accounts.isNotEmpty(), refreshing, locked, unlockedThisSession,
        backdropHaze, searchHazeState, toasts, scope, clipboard, onSettingsPageSlot, searchRise, screenHeightPx)
    }
    }
    // The map is drawn OUTSIDE the blur layer above, so the open map itself is never blurred; only the app behind it is. It sits over
    // the app and under the status bar's blur, so the part of it that goes behind the status bar is blurred rather than cut off.
    if (target == Screen.Garage && !(locked && !unlockedThisSession)) CentralMapHost(stateHolder, vm, centralMap, searchHazeState)
    // A clamshell half open takes the whole screen for flex mode (garage only, never over the lock).
    androidx.compose.animation.AnimatedVisibility(
        visible = fold.tabletop && target == Screen.Garage && !locked && stateHolder.value.vehicles.isNotEmpty(),
        enter = androidx.compose.animation.fadeIn(com.bloo.uicommon.BlooMotion.current.appear()),
        exit = androidx.compose.animation.fadeOut(com.bloo.uicommon.BlooMotion.current.vanish()),
    ) {
        FlexMode(fold, stateHolder, vm)
    }
    // The status bar's own strip: a blur of what is behind it, strongest at the top and nearly gone
    // by the bottom of the strip. It is the ONLY edge treatment in the app.
    StatusBarScrim(searchHazeState, backdropHaze, mapOpen = centralMap.vin != null)
    // The app-wide pull-to-refresh disc, drawn above content; refracts searchHazeState. The lock overlay
    // and dialogs sit above it.
    PullRefreshIndicatorHost(state = refreshIndicator, hazeState = searchHazeState)
    }
        // Biometric lock overlay, drawn over the blurred app; fades out on unlock.
        LockAlphaOverlay(locked = locked, vm = vm, opaqueBackdrop = !contentSettled)

    AppOverlays(
        vm = vm,
        stateHolder = stateHolder,
        photoPickRequest = photoPickRequest,
        welcomeCardsOpen = welcomeCardsOpen,
        showInstallGuide = showInstallGuide,
        showShortcuts = showShortcuts,
        dialogHost = dialogHost,
        onShortcutsDismiss = { showShortcuts = false },
    )
    }
    }
}

// Owns the lock-blur animation in its own small recompose scope so animating it doesn't invalidate
// all of BlooApp (see BlooApp's call site comment).

// Owns the lock-overlay fade animation in its own small recompose scope, for the same reason as
// [LockBlurLayer].

// --- Garage (main) --------------------------------------------------------

/** Window width from which a car switches to its OWN two columns (hero + pebbles side by side). */
internal const val TWO_COLUMN_MIN_DP = 600

/** From here three cars share a window, each at least 360 dp (an ordinary phone); narrower, their labels wrapped to three lines. */
internal const val THREE_COLUMN_MIN_DP = 1080

/** Window width from which the garage shows four car columns side by side: a desktop or ChromeOS window, an unfolded tablet in landscape. */
internal const val FOUR_COLUMN_MIN_DP = 1500

/**
 * How many car columns a window [widthDp] wide gets side by side: 1 on a phone, 2 on a foldable or
 * tablet, 3 on a wide tablet or desktop. This is the GRID -- multiple cars visible at once.
 * Separately, each car splits into its own two columns when its column is wide enough
 * (GarageScreen's `twoColumn`).
 */

internal fun carColumnsFor(widthDp: Float, xr: Boolean = false): Int {
    val columns = when {
        widthDp >= FOUR_COLUMN_MIN_DP -> 4
        widthDp >= THREE_COLUMN_MIN_DP -> 3
        widthDp >= TWO_COLUMN_MIN_DP -> 2
        else -> 1
    }
    // In a headset the panel floats at a comfortable size: two cars read well, a third only once the
    // panel is genuinely wide (it can be resized).
    return if (xr && widthDp < XR_WIDE_MIN_DP) columns.coerceAtMost(2) else columns
}

/** How far past a threshold, in dp, a window has to shrink before the layout steps back, so a drag resting on an edge does not flicker. */
internal const val LAYOUT_HYSTERESIS_DP = 24

/** What the garage is laid out as: [cars] side by side, and whether each splits into two columns of its own ([split]). */
internal data class GarageLayout(val cars: Int, val split: Boolean)

/**
 * The layout for a window [widthDp] wide showing up to [slots] cars, coming from [previous]: growing happens at each threshold,
 * stepping back only [LAYOUT_HYSTERESIS_DP] below it. Between changes the layout follows the window's width as it is dragged.
 */
internal fun garageLayout(widthDp: Float, slots: Int, xr: Boolean, previous: GarageLayout?): GarageLayout {
    val grown = carColumnsFor(widthDp, xr).coerceIn(1, slots)
    val kept = carColumnsFor(widthDp + LAYOUT_HYSTERESIS_DP, xr).coerceIn(1, slots)
    val cars = previous?.cars?.coerceIn(grown, maxOf(grown, kept)) ?: grown
    val held = if (previous?.split == true && previous.cars == cars) LAYOUT_HYSTERESIS_DP else 0
    return GarageLayout(cars, split = widthDp / cars >= TWO_COLUMN_MIN_DP - held)
}

/** In XR, wider than this gets the normal column count back (the panel is user-resizable). */
internal const val XR_WIDE_MIN_DP = 1200f

