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

/** The garage behind the screen: its aurora and the pager, under the touch that drives the aurora. Moved out of the screen body as it was. */
@Composable
internal fun GarageLayer(
    appearance: SettingsStore.Appearance,
    refreshing: Boolean,
    searchOpen: Boolean,
    locked: Boolean,
    unlockedThisSession: Boolean,
    stateHolder: State<UiState>,
    vm: AppViewModel,
    backdropHaze: HazeState,
    searchHazeState: HazeState,
) {
        StartupTrace.once("screen-garage", StartupLabels.SCREEN_GARAGE_COMPOSED)
        // Reuses the outer `appearance`.
        val auroraTouch = remember { AuroraTouch() }
        val auroraReactions = remember { AuroraReactions() }
        Box(
            Modifier.fillMaxSize().pointerInput(auroraTouch) {
                // Watches the finger for the aurora without taking it: the Initial pass sees every touch
                // first and nothing is consumed, so scrolling, swiping and taps behave exactly as before.
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.firstOrNull { it.pressed }
                        if (pressed != null) {
                            // Only a real move is published: every write restarts the glow's follow spring,
                            // and a panel delivers 120-240 move events a second.
                            val last = auroraTouch.pos.value
                            if (last == null || (pressed.position - last).getDistance() >= AuroraTouchStepPx) {
                                auroraTouch.pos.value = pressed.position
                            }
                        } else {
                            auroraTouch.pos.value = null
                        }
                    }
                }
            },
        ) {
            // paused = searchOpen: the search panel sits above, and the drift would keep redrawing the blurred backdrop
            // on the frames search is using. The aurora leans with the pager/scroll, read in its draw phase.
            CompositionLocalProvider(LocalAuroraReactions provides auroraReactions) {
            if (appearance.auroraBackground) CompositionLocalProvider(LocalAuroraTouch provides auroraTouch) {
                AuroraBackground(Modifier.matchParentSize().hazeSource(backdropHaze).hazeSource(searchHazeState, zIndex = -1f), appearance, refreshing = refreshing, paused = searchOpen)
            }
            // Cold-start lock: don't compose (and blur) the full garage behind a lock
            // the user hasn't passed; it composes once `locked` flips.
            if (!(locked && !unlockedThisSession)) GarageScreen(stateHolder, vm, hazeState = searchHazeState)
            }
        }
}

/**
 * The search bar's layer, above the pages: it rises with [searchRise] and is only shown where [searchable] (the garage). Its own notification
 * preferences come from the app state; [onSearchOpenChanged] tells the screen whether the search panel is open.
 */
@Composable
internal fun SearchRiseLayer(
    vm: AppViewModel,
    stateHolder: State<UiState>,
    appearance: SettingsStore.Appearance,
    inSettingsPage: Boolean,
    searchable: Boolean,
    searchRise: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    screenHeightPx: Float,
    searchHazeState: HazeState,
    onSearchOpenChanged: (Boolean) -> Unit,
) {
    val notifPrefs by vm.notifications.collectAsStateWithLifecycle()
    // On the Settings pager page search is always shown (how you find a setting); the screen tracks it and passes it in.
    // Hidden while the map overlay is expanded: its bottom action row occupies the same corner.
    if (searchable) {
        // No .padding(padding): SearchLayer reads WindowInsets itself. The rise is a layout offset, not a graphicsLayer
        // translation, because the glass samples its backdrop by layout position.
        Box(Modifier.fillMaxSize().offset { IntOffset(0, (searchRise.value * screenHeightPx).roundToInt()) }) {
            SearchLayer(
                vm = vm,
                state = stateHolder,
                appearance = appearance,
                notif = notifPrefs,
                onSettings = inSettingsPage,
                onOpenChanged = onSearchOpenChanged,
                hazeState = searchHazeState,
            )
        }
    }
}

/** The toasts, drawn from behind the search element. Their copy action is the caller's. */
@Composable
internal fun ToastLayer(toasts: ToastState, searchHazeState: HazeState, onCopy: (String) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        ToastHost(
            state = toasts,
            hazeState = searchHazeState,
            onCopy = onCopy,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/** While the app is busy, the loading sweep is felt every 560 ms, for as long as the screen is started. */
@Composable
internal fun LoadingSweepEffect(busy: Boolean, haptics: Haptics) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(busy) {
        if (!busy) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                haptics.loadingSweep()
                delay(560)
            }
        }
    }
}

/** Every message the ViewModels raise lands in the toast stack, with its own type; the message is cleared straight away to free the slot. */
@Composable
internal fun MessageToastEffect(message: String?, messageType: ToastKind, toasts: ToastState, haptics: Haptics, vm: AppViewModel) {
    LaunchedEffect(message) {
        message?.let { msg ->
            toasts.show(msg, messageType)
            // The one arrival haptic: every message the app raises is felt, at the lightest weight.
            haptics.arrive()
            vm.clearMessage()
        }
    }
}

/** The hardware-keyboard shortcuts the root owns: help toggles the sheet, back closes it or goes back. */
@Composable
internal fun ShortcutEffect(vm: AppViewModel, goBack: () -> Unit, showShortcuts: Boolean, setShowShortcuts: (Boolean) -> Unit) {
    LaunchedEffect(vm) {
        vm.shortcutEvents.collect { event ->
            when (event) {
                Shortcut.Help -> setShowShortcuts(!showShortcuts)
                Shortcut.Back -> if (showShortcuts) setShowShortcuts(false) else goBack()
                else -> Unit
            }
        }
    }
}

/**
 * Brings the search bar up from below the edge, and drops it out, as the lock or the full-screen map hides or shows it. The spec is built
 * in composition (the reduce-motion and battery flags are composition locals); the lock hides it at once, everything else animates it.
 */
@Composable
internal fun SearchRiseEffect(locked: Boolean, searchHidden: Boolean, searchRise: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>) {
val plainRise = LocalReduceMotion.current || LocalPowerPolicy.current.lean
val searchRiseSpec: androidx.compose.animation.core.AnimationSpec<Float> = if (plainRise) {
    androidx.compose.animation.core.tween(160)
} else {
    androidx.compose.animation.core.tween(durationMillis = 480, easing = androidx.compose.animation.core.CubicBezierEasing(0.32f, 0f, 0.2f, 1f))
}
LaunchedEffect(searchHidden) {
    // A lock hides the bar at once, under the blur. Everything else animates it.
    if (locked) {
        searchRise.snapTo(1f)
    } else {
        val target = if (searchHidden) 1f else 0f
        searchRise.animateTo(target, searchRiseSpec)
        // The spring stops a hair short of its target, and the offset below is that fraction of the whole screen: land on the
        // target exactly, so the bar rests where it belongs and not a pixel off it.
        searchRise.snapTo(target)
    }
}
}
