package com.bloo.bluelink.wear

import com.bloo.uicommon.LocalReduceMotion
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.core.snap
import kotlinx.coroutines.flow.filter
import com.bloo.uicommon.AppIcons
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.pager.VerticalPager
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.VehicleSnapshot
import kotlinx.coroutines.delay
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
import com.bloo.uicommon.lowPowerCalm
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.MaterialTheme
import kotlin.math.abs

@Composable
internal fun WearCarPage(
    repo: WearSnapshotRepository,
    car: VehicleSnapshot,
    cars: List<VehicleSnapshot>,
    /** Whether this car's reading is old enough to doubt. */
    stale: Boolean,
    /** Whether this is the car on screen: only it moves the shared page, and the others follow it. */
    current: Boolean,
    actions: CarPageActions,
) {
    val (send, tileRequest, onTileRequestHandled) = actions
    val context = LocalContext.current
    val signedIn by WearCredentialSync.signedIn.collectAsStateWithLifecycle()
    val pending by WearCommands.pending.collectAsStateWithLifecycle()
    // This car's results only: another car's used to restart the effects below and leave its toast and hub line up.
    val results = remember(repo, car.vin) { repo.lastCommandResult.filter { it?.vin == car.vin } }
    val lastResult by results.collectAsStateWithLifecycle(initialValue = repo.lastCommandResult.value?.takeIf { it.vin == car.vin })
    // The phone refused a command as still pending: hold the buttons off so the wearer isn't sent into the same refusal.
    val busy by produceState(false, lastResult) {
        val r = lastResult
        val refused = r != null && !r.ok && r.message?.contains("previous request is pending", ignoreCase = true) == true
        value = refused
        if (refused) {
            WearLog.log("buttons held: the phone said a request is pending")
            delay(BusyHoldMs)
            value = false
        }
    }
    val refreshing by repo.refreshing.collectAsStateWithLifecycle(initialValue = false)
    val slotKeys by WearFacePrefs.flow(context).collectAsStateWithLifecycle()
    // Remembered on what it reads, so the pages and their children skip when none of it changed.
    val strings = LocalWearStrings.current
    val ui = remember(repo, car, cars, stale, signedIn, refreshing, pending, lastResult, send, busy) {
        WearCarUi(repo, car, cars, stale, signedIn, refreshing, pending, lastResult, send, busy)
    }

    // The command waiting on an "are you sure" (anything that opens the car), the quarter being chosen, and the editor.
    var confirmAction by remember { mutableStateOf<String?>(null) }
    var choosingSlot by remember { mutableStateOf<Int?>(null) }
    var editingFace by remember { mutableStateOf(false) }
    // The climate list, and what a pick from it means: put in a quarter (and, when that quarter was pressed, run too).
    var climateAsk by remember { mutableStateOf<ClimateAsk?>(null) }
    // A quarter now holds [key]: kept here, on the tile, and with the phone (and Drive), and the picker closes.
    fun setQuarter(slot: Int, key: String) {
        WearFacePrefs.save(context, slotKeys.toMutableList().also { it[slot] = key })
        WearSurfaces.refresh(context)
        WearLook.sendToPhone(context)
        choosingSlot = null
    }

    // A tile-chosen action runs exactly as a tap on the face would (same pending state and haptic).
    LaunchedEffect(tileRequest) {
        val key = tileRequest?.key ?: return@LaunchedEffect
        WearFaceControls.byKey(key, strings)?.takeIf { it.available(car) }?.let { control ->
            when {
                // A climate quarter whose preset has gone: ask which to use (for that quarter), as a press on the face does.
                control.needsChoice(car) -> climateAsk = ClimateAsk(tileRequest.slot.takeIf { it in 0..3 } ?: slotKeys.indexOf(key), run = true)
                control.confirm(car) -> confirmAction = control.action
                else -> ui.run(control)
            }
        }
        onTileRequestHandled()
    }
    ResultHaptics(lastResult, car.vin)
    // The outcome of a command, in a toast over the bottom third for a few seconds: the same words the face's hub uses.
    val toastBaseline = remember { lastResult }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(lastResult) {
        val r = lastResult ?: return@LaunchedEffect
        if (r === toastBaseline) return@LaunchedEffect
        WearLog.log("command ${r.action} ${if (r.ok) "ok" else "failed: ${r.message}"}")
        toast = if (r.ok) strings.doneWord else (wearCommandFailureText(r.message, strings) ?: strings.didntGoThrough)
        delay(ToastMs)
        toast = null
    }
    // Above the screens that replace the page, so opening one and coming back keeps the page, its hub line and its place.
    val faceStatus = rememberFaceStatus(ui)
    val update = rememberWearUpdateState()
    // The face, then the car's sections, swiped up and down. The page is one memory for every car, so swiping to
    // another car keeps the wearer on the same page.
    val wrap = rememberWearWrap(realCount = CarPageCount, initialRealIndex = WearPageMemory.page)
    // A pull down on the face refreshes the car once it is pulled past the threshold (see WearPullRefresh).
    val latestUi by rememberUpdatedState(ui)
    val editingNow by rememberUpdatedState(editingFace)
    val pullThreshold = with(LocalDensity.current) { com.bloo.uicommon.BlooSize.PullRefreshDistance.toPx() }
    val pullScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val reduceMotion by rememberUpdatedState(LocalReduceMotion.current)
    // The pages are the backdrop the floating glass blurs (see WearBackdrop).
    val backdrop = remember { HazeState() }
    val pull = remember(pullThreshold) {
        WearPullRefresh(
            scope = pullScope,
            thresholdPx = pullThreshold,
            // "At rest" tolerates the sliver a settle can leave, so the face still takes the pull just after a wrap from the last section.
            canPull = {
                wrap.wrap.real(wrap.pager.currentPage) == 0 && abs(wrap.pager.currentPageOffsetFraction) < RestFraction && !editingNow
            },
            // One detent as the pull passes the point where letting go refreshes.
            onArmed = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
            calm = { reduceMotion },
            onRefresh = {
                WearLog.log("pull: refresh ${car.name}")
                if (latestUi.signedIn) latestUi.repo.refresh()
            },
        )
    }
    val pagerState = wrap.pager
    val page = wrap.wrap.real(pagerState.currentPage)
    LaunchedEffect(page, current) {
        if (current) {
            WearPageMemory.page = page
            WearLog.log("page $page")
        }
    }
    // The other cars follow the shared page, so they are on it when a swipe brings them up.
    LaunchedEffect(WearPageMemory.page) {
        val step = WearPageMemory.page - page
        if (step != 0 && !current) pagerState.scrollToPage(pagerState.currentPage + wrapStep(step))
    }
    // Back from a section goes to the face (where the car opens), not out of the app.
    val pageScope = rememberCoroutineScope()
    BackHandler(enabled = current && page != 0) {
        pageScope.launch {
            val face = pagerState.currentPage - page
            if (reduceMotion) pagerState.scrollToPage(face) else pagerState.animateScrollToPage(face)
        }
    }

    confirmAction?.let { action ->
        WearBackable({ confirmAction = null }) { WearConfirmScreen(
            icon = AppIcons.LockOpen,
            title = strings.unlockConfirmTitleTpl.replace("%1\$s", car.name),
            detail = strings.unlockConfirmDetail,
            confirmLabel = strings.unlockWord,
            destructive = true,
            onConfirm = { confirmAction = null; val resolved = ui.resolved(action); send { repo.command(car.vin, resolved) } },
            onCancel = { confirmAction = null },
        ) }
        return
    }
    climateAsk?.let { ask ->
        WearClimateList(
            car = car,
            title = strings.whichClimateTitle,
            onPick = { key ->
                climateAsk = null
                // The quarter now holds this one; a press runs it right away.
                if (ask.slot in slotKeys.indices) setQuarter(ask.slot, key)
                if (ask.run) WearFaceControls.byKey(key, strings)?.let(ui::run)
            },
            onBack = { climateAsk = null },
        )
        return
    }
    choosingSlot?.let { slot ->
        WearControlPicker(
            position = quarterLabel(slot, strings),
            current = slotKeys[slot],
            car = car,
            onPick = { key ->
                if (key == WearFaceControls.CLIMATE_PICK) {
                    // "Climate preset…": the quarter holds whichever preset (or smart climate) is picked from the list.
                    climateAsk = ClimateAsk(slot, run = false)
                } else {
                    setQuarter(slot, key)
                }
            },
            onBack = { choosingSlot = null },
        )
        return
    }
    // Holding the face zooms it out and the quarters' editor zooms in from the same size, so it reads as the face opening up.
    // The pager is removed once faded, so it is not drawn or touched behind the editor.
    // Read in the layers only; composition sees just the two thresholds, so the zoom doesn't recompose the page every frame.
    val editT = animateFloatAsState(
        targetValue = if (editingFace) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else lowPowerCalm<Float>(Spring.StiffnessMediumLow),
        label = "faceEdit",
    )
    val editorShown by remember { derivedStateOf { editT.value > com.bloo.uicommon.MotionLiveEpsilon } }
    val pagerShown by remember { derivedStateOf { !editingFace || editT.value < com.bloo.uicommon.MotionEditNearEnd } }
    // The face unit is measured once for the whole screen, not per page: every page and the name share it.
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val faceUnit = minOf(maxWidth, maxHeight) / com.bloo.uicommon.BlooSize.WearReferenceFace
    Box(Modifier.fillMaxSize()) {
        if (editorShown) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                val t = editT.value
                val s = FaceEditFrom + (1f - FaceEditFrom) * t
                scaleX = s
                scaleY = s
                alpha = t
            }) {
                WearFaceEditor(car = car, slots = slotKeys, onPickSlot = { choosingSlot = it }, onDone = { editingFace = false })
            }
        }
        if (pagerShown) {
            // Page 0 is the face, full-bleed so its ring IS the display's edge; the rest are the car's sections, in CarSection order.
            Box(Modifier.fillMaxSize().graphicsLayer {
                val t = editT.value
                val s = 1f - (1f - FaceEditFrom) * t
                scaleX = s
                scaleY = s
                alpha = 1f - t
            }) {
                // The pull-to-refresh comes from the pager's own drags (see WearPullRefresh). The pages stretch under it; the
                // disc sits outside that stretch, so it stays down while the refresh runs.
                Box(
                    Modifier.fillMaxSize()
                        .nestedScroll(pull.connection)
                        // The face never moves under a pull: the refresh disc alone shows the pull (see WearPullRefresh).
                        .hazeSource(backdrop),
                ) {
                    CompositionLocalProvider(LocalFaceUnit provides faceUnit) {
                        VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { virtual ->
                            val real = wrap.wrap.real(virtual)
                            // Each page carries the car's name at the bottom, so the name travels with the pages as they swipe.
                            if (real == 0) {
                                WearFacePage(
                                    ui, slotKeys, faceStatus,
                                    onConfirm = { confirmAction = it },
                                    onChooseClimate = { climateAsk = ClimateAsk(it, run = true) },
                                    onEditFace = { editingFace = true },
                                )
                            } else {
                                WearCarSection(ui, update, CarSection.entries[real - 1])
                            }
                        }
                    }
                }
                WearPullDisc(pull, refreshing = ui.refreshing, backdrop = backdrop)
                if (current && page == 0) {
                    // The car's name floats over the face only: the section pages have their own headings, and a long
                    // section ran into the name at the bottom. Name only: "My Car · 72%" ran past the round display's curve.
                    WearNameOverlay(
                        name = car.name,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        backdrop = backdrop,
                        unit = faceUnit,
                    )
                }
                toast?.let { WearToast(it, backdrop) }
            }
        }
    }
    }
}

/** How long a refused command holds the car's buttons off, and how long a result toast stays up. */
private const val BusyHoldMs = 12_000L

private const val ToastMs = 3_000L

/** How far the face must be pulled down to refresh the car. */

/** How close to a whole page the pager must be for the face to count as at rest: a settle can leave a sliver short of exact. */
private const val RestFraction = 0.001f

/** How small the face gets when its quarters are opened: the editor starts from this size and the face shrinks to it. */
private const val FaceEditFrom = 0.6f

/** A car's sections after its face, in the order a left swipe reaches them. */
internal enum class CarSection { CLIMATE, STATUS, CARE, SETTINGS }

/** The face plus every section. */
internal val CarPageCount get() = CarSection.entries.size + 1

/**
 * The page the wearer is on, shared by every car while the app runs, so a sideways swipe keeps the same page.
 */
internal object WearPageMemory {
    var page by mutableIntStateOf(0)
}

internal val TOGGLES = setOf(CarAction.TOGGLE_LOCK, CarAction.TOGGLE_CLIMATE, CarAction.TOGGLE_CHARGE)

/** Why the climate list is open: to pick a preset for face quarter [slot] (and run it too, when that quarter was pressed). */
private class ClimateAsk(val slot: Int, val run: Boolean)


/** A face quarter's heading in [strings] (the stored position names stay canonical). */
internal fun quarterLabel(slot: Int, strings: WearStrings): String = when (slot) {
    0 -> strings.posTopLeft
    1 -> strings.posTopRight
    2 -> strings.posBottomLeft
    else -> strings.posBottomRight
}
