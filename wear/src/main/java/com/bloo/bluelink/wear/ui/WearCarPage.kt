package com.bloo.bluelink.wear
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment

import com.bloo.uicommon.AppIcons
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.pager.VerticalPager
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.CarCommandRunner
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.WatchCommandResult
import com.bloo.bluelink.data.isStale
import com.bloo.bluelink.data.updatedLabel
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
import androidx.compose.ui.graphics.TransformOrigin
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.MaterialTheme
import kotlin.math.abs

/**
 * What a car's pages need to show and do, in one place: the car, whether the watch has its own sign-in, what is in flight,
 * the last result, and [send] (runs a command as the wearer taps it).
 */
@Stable
internal class WearCarUi(
    val repo: WearSnapshotRepository,
    val car: VehicleSnapshot,
    /** Every car on the account, for the map. */
    val cars: List<VehicleSnapshot>,
    val signedIn: Boolean,
    val refreshing: Boolean,
    val pending: Set<String>,
    val lastResult: WatchCommandResult?,
    val send: (() -> Unit) -> Unit,
    /** The phone just refused a command as still pending: every command is held off until the hold lapses. */
    val busy: Boolean = false,
) {
    /**
     * Runs [control] for this car, carrying its climate settings. Both are decided at the press: a toggle
     * becomes the direction shown ([resolved]), so a stale screen can't turn "Lock" into an unconfirmed
     * unlock, and a preset's settings are read, so a deleted preset can't start climate on defaults.
     */
    fun run(control: FaceControl) {
        val action = resolved(control.action)
        val request = control.request?.invoke(car)
        send { repo.command(car.vin, action, request) }
    }

    /** [action], with a lock, climate or charge TOGGLE turned into the lock/unlock, on/off the car's state on screen calls for. */
    fun resolved(action: String): String =
        if (action in TOGGLES) CarCommandRunner.resolveToggle(car, action) else action

    fun isPending(action: String) = busy || WearCommands.key(car.vin, action) in pending
}

/**
 * One car: its face and, a swipe up, its details; over them the face editor and its control list. Unlock asks once
 * more first. Back or a swipe right peels one layer off.
 */
/**
 * What the app hands a car page: the command gate, a Tile request to act on, and the call marking it handled.
 */
internal data class CarPageActions(
    val send: (() -> Unit) -> Unit,
    val tileRequest: WearMainActivity.TileRequest?,
    val onTileRequestHandled: () -> Unit,
)

@Composable
internal fun WearCarPage(
    repo: WearSnapshotRepository,
    car: VehicleSnapshot,
    cars: List<VehicleSnapshot>,
    /** Whether this is the car on screen: only it moves the shared page, and the others follow it. */
    current: Boolean,
    actions: CarPageActions,
) {
    val (send, tileRequest, onTileRequestHandled) = actions
    val context = LocalContext.current
    val signedIn by WearCredentialSync.signedIn.collectAsStateWithLifecycle()
    val pending by WearCommands.pending.collectAsStateWithLifecycle()
    val lastResult by repo.lastCommandResult.collectAsStateWithLifecycle(initialValue = null)
    // The phone refused a command as still pending: hold the buttons off so the wearer isn't sent into the same refusal.
    val busy by produceState(false, lastResult, car.vin) {
        val r = lastResult
        val refused = r != null && r.vin == car.vin && !r.ok && r.message?.contains("previous request is pending", ignoreCase = true) == true
        value = refused
        if (refused) {
            WearLog.log("buttons held: the phone said a request is pending")
            delay(BusyHoldMs)
            value = false
        }
    }
    val refreshing by repo.refreshing.collectAsStateWithLifecycle(initialValue = false)
    val slotKeys by WearFacePrefs.flow(context).collectAsStateWithLifecycle()
    val ui = WearCarUi(repo, car, cars, signedIn, refreshing, pending, lastResult, send, busy)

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
        WearFaceControls.byKey(key)?.takeIf { it.available(car) }?.let { control ->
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
        if (r === toastBaseline || r.vin != car.vin) return@LaunchedEffect
        WearLog.log("command ${r.action} ${if (r.ok) "ok" else "failed: ${r.message}"}")
        toast = if (r.ok) "Done" else (r.message ?: "Didn't go through")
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
    val pullThreshold = with(LocalDensity.current) { PullRefreshDistance.toPx() }
    val pullScope = rememberCoroutineScope()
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
    if (com.bloo.bluelink.wear.BuildConfig.DEBUG) {
        // Debug: how far a swipe moves the pager, in tenths of a page (the screenshot runs read it).
        LaunchedEffect(pagerState) {
            snapshotFlow { (pagerState.currentPageOffsetFraction * 10).toInt() to pagerState.isScrollInProgress }
                .distinctUntilChanged().collect { (tenths, moving) -> WearLog.log("pager offset ${tenths}/10 moving=$moving") }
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
        pageScope.launch { pagerState.animateScrollToPage(pagerState.currentPage - page) }
    }

    confirmAction?.let { action ->
        WearConfirmScreen(
            icon = AppIcons.LockOpen,
            title = "Unlock ${car.name}?",
            detail = "The doors open for anyone nearby.",
            confirmLabel = "Unlock",
            destructive = true,
            onConfirm = { confirmAction = null; val resolved = ui.resolved(action); send { repo.command(car.vin, resolved) } },
            onCancel = { confirmAction = null },
        )
        return
    }
    climateAsk?.let { ask ->
        WearClimateList(
            car = car,
            title = "Which climate?",
            onPick = { key ->
                climateAsk = null
                // The quarter now holds this one; a press runs it right away.
                if (ask.slot in slotKeys.indices) setQuarter(ask.slot, key)
                if (ask.run) WearFaceControls.byKey(key)?.let(ui::run)
            },
            onBack = { climateAsk = null },
        )
        return
    }
    choosingSlot?.let { slot ->
        WearControlPicker(
            position = WearFacePrefs.positions[slot],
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
    val editT by animateFloatAsState(
        targetValue = if (editingFace) 1f else 0f,
        animationSpec = lowPowerCalm<Float>(Spring.StiffnessMediumLow),
        label = "faceEdit",
    )
    Box(Modifier.fillMaxSize()) {
        if (editT > 0.001f) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                val s = FaceEditFrom + (1f - FaceEditFrom) * editT
                scaleX = s
                scaleY = s
                alpha = editT
            }) {
                WearFaceEditor(car = car, slots = slotKeys, onPickSlot = { choosingSlot = it }, onDone = { editingFace = false })
            }
        }
        if (!editingFace || editT < 0.999f) {
            // Page 0 is the face, full-bleed so its ring IS the display's edge; the rest are the car's sections, in CarSection order.
            Box(Modifier.fillMaxSize().graphicsLayer {
                val s = 1f - (1f - FaceEditFrom) * editT
                scaleX = s
                scaleY = s
                alpha = 1f - editT
            }) {
                // The pull-to-refresh comes from the pager's own drags (see WearPullRefresh). The pages stretch under it; the
                // disc sits outside that stretch, so it stays down while the refresh runs.
                Box(
                    Modifier.fillMaxSize()
                        .nestedScroll(pull.connection)
                        // The face never moves under a pull: the refresh disc alone shows the pull (see WearPullRefresh).
                        .hazeSource(backdrop),
                ) {
                    VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { virtual ->
                        val real = wrap.wrap.real(virtual)
                        // Each page carries the car's name at the bottom, so the name travels with the pages as they swipe.
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            CompositionLocalProvider(LocalFaceUnit provides minOf(maxWidth, maxHeight) / ReferenceFace) {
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
                }
                WearPullDisc(pull, refreshing = ui.refreshing, backdrop = backdrop)
                if (current) {
                    // The car's name floats over every page as one element. Name only: "My Car · 72%" ran past the round
                    // display's curve.
                    WearNameOverlay(
                    name = car.name,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    backdrop = backdrop,
                )
                }
                toast?.let { WearToast(it, backdrop) }
            }
        }
    }
}

/** How long a refused command holds the car's buttons off, and how long a result toast stays up. */
private const val BusyHoldMs = 12_000L
private const val ToastMs = 3_000L

/**
 * A toast over the bottom third of the round display, on a translucent dark panel (the watch has no backdrop blur).
 */
@Composable
private fun WearToast(text: String, backdrop: HazeState) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .padding(bottom = 22.dp)
                .fillMaxWidth(0.78f)
                .clip(RoundedCornerShape(18.dp))
                .wearBlur(backdrop)
                .background(Color.Black.copy(alpha = 0.35f))
                .padding(horizontal = 14.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            WearCenteredText(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

/** How far the face must be pulled down to refresh the car. */
private val PullRefreshDistance = 56.dp

/** How close to a whole page the pager must be for the face to count as at rest: a settle can leave a sliver short of exact. */
private const val RestFraction = 0.001f

/** How small the face gets when its quarters are opened: the editor starts from this size and the face shrinks to it. */
private const val FaceEditFrom = 0.6f

/** The smallest step, forwards or back, that moves a wrapping pager of [CarPageCount] pages by [step]. */
private fun wrapStep(step: Int): Int {
    val n = CarPageCount
    val forwards = ((step % n) + n) % n
    return if (forwards > n / 2) forwards - n else forwards
}

/** A car's sections after its face, in the order a left swipe reaches them. */
internal enum class CarSection { CLIMATE, STATUS, CARE, SETTINGS }

/** The face plus every section. */
private val CarPageCount get() = CarSection.entries.size + 1

/**
 * The page the wearer is on, shared by every car while the app runs, so a sideways swipe keeps the same page.
 */
internal object WearPageMemory {
    var page by mutableIntStateOf(0)
}

private val TOGGLES = setOf(CarAction.TOGGLE_LOCK, CarAction.TOGGLE_CLIMATE, CarAction.TOGGLE_CHARGE)

/** Why the climate list is open: to pick a preset for face quarter [slot] (and run it too, when that quarter was pressed). */
private class ClimateAsk(val slot: Int, val run: Boolean)

/** A buzz when a command comes back (a confirm for success, a reject for a failure): a wrist is often felt, not looked at. */
@Composable
private fun ResultHaptics(result: WatchCommandResult?, vin: String) {
    val haptics = LocalHapticFeedback.current
    // The result already there when this page appeared belongs to an earlier moment: only a NEW one buzzes.
    val baseline = remember { result }
    LaunchedEffect(result) {
        if (result === baseline) return@LaunchedEffect
        result?.takeIf { it.vin == vin }?.let {
            haptics.performHapticFeedback(if (it.ok) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
        }
    }
}

/**
 * The hub's moment line: "Sending…" while a command is out, its result briefly after, else a stale-reading warning.
 */
@Composable
private fun rememberFaceStatus(ui: WearCarUi): FaceStatus? {
    val vin = ui.car.vin
    var recent by remember { mutableStateOf<WatchCommandResult?>(null) }
    val baseline = remember { ui.lastResult }
    LaunchedEffect(ui.lastResult) {
        if (ui.lastResult === baseline) return@LaunchedEffect
        val r = ui.lastResult?.takeIf { it.vin == vin } ?: return@LaunchedEffect
        recent = r
        delay(FaceResultMs)
        if (recent == r) recent = null
    }
    val shown = recent
    return when {
        ui.pending.any { it.startsWith("$vin:") } -> FaceStatus("Sending…")
        shown != null -> if (shown.ok) FaceStatus("Done") else FaceStatus("Didn't go through", error = true)
        ui.car.isStale() -> ui.car.updatedLabel()?.let { FaceStatus("Updated $it", error = true) }
        else -> null
    }
}

/** How long a command's result stays in the face's hub. */
private const val FaceResultMs = 4_000L
