package com.bloo.bluelink.wear

import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.PageDots
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.Text
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.uicommon.RevealText

/**
 * The watch app: a sign-in code check, then a page per car, swiped left and right. Each car's page is [WearCarPage].
 *
 * Every command goes through [send], so the face, the details page, the tile and a notification all run the same path.
 */
@Composable
fun WearApp(
    repo: WearSnapshotRepository,
    modifier: Modifier = Modifier,
    /** An action chosen on the watch's Tile, to run as a tap on the face would. */
    tileRequest: WearMainActivity.TileRequest? = null,
    /** Called once that action has been run, so the activity stops holding it. */
    onTileRequestHandled: () -> Unit = {},
    /** Debug builds only: show a dummy car, so the car pages can be exercised on an emulator with no phone paired. */
    demoCar: Boolean = false,
) {
    val strings = LocalWearStrings.current
    val state by repo.ui.collectAsStateWithLifecycle(initialValue = remember(repo) { repo.currentUi() })
    val vehicles = state.cars
    // Debug builds only: the dummy car stands in for the phone's push, and never exists in a release build.
    val shown = remember(demoCar, vehicles) { if (demoCar && BuildConfig.DEBUG && vehicles.isEmpty()) listOf(WearDemoCar) else vehicles }
    val signInCode by WearCredentialSync.signInCode.collectAsStateWithLifecycle()
    // The watch's own device lock is the only gate in front of the app, so a command runs as it is tapped.
    val send: (() -> Unit) -> Unit = { command -> command() }

    AppScaffold(modifier = modifier) {
        when {
            signInCode != null -> SignInCode(signInCode.orEmpty())
            shown.isEmpty() -> WearMessageScreen(
                icon = if (state.connected) AppIcons.DirectionsCar else AppIcons.PhoneAndroid,
                title = if (state.connected) strings.noCarsYet else strings.waitingForPhone,
                detail = if (state.connected) strings.addCarOnPhone else strings.openBlooOnPhone,
            )
            else -> Cars(repo, shown, state, CarPageActions(send, tileRequest, onTileRequestHandled))
        }
    }
}

/** What the debug demo car reports: a plausible EV mid-drive, so every page has something real to lay out. */
private val WearDemoCar = VehicleSnapshot(
    vin = "DEMOWATCH0000001",
    name = "Ioniq 5",
    model = "IONIQ 5",
    isEv = true,
    percent = 72,
    rangeMi = 181,
    locked = true,
    charging = false,
    climateOn = false,
    engineOn = false,
    fetchedAt = System.currentTimeMillis(),
    odometer = "12,480 mi",
    licensePlate = "DEMO EV",
)

/** The phone is signing this watch in: the code to match, and the way out (the ✕ beside it) if the phone's end is gone. */
@Composable
private fun SignInCode(code: String) {
    WearMessageScreen(icon = AppIcons.Watch, title = LocalWearStrings.current.signInFromPhoneTitle, detail = LocalWearStrings.current.checkCodeMatches) {
        RevealText(
            code,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = { WearCredentialSync.cancel() },
            label = { Text(LocalWearStrings.current.cancelWord) },
            icon = { Icon(AppIcons.Close, contentDescription = null) },
        )
    }
}

/** One page per car, swiped left and right. Opens on the car last shown, which is the car the tile shows, so a tile button acts on its own car. */
@Composable
private fun Cars(
    repo: WearSnapshotRepository,
    vehicles: List<VehicleSnapshot>,
    state: WearUiState,
    actions: CarPageActions,
) {
    val (send, tileRequest, onTileRequestHandled) = actions
    val context = LocalContext.current
    val phoneVin = state.selectedVin
    val startPage = remember {
        WearTileCar.saved(context)?.let { vin -> vehicles.indexOfFirst { it.vin == vin } }?.coerceAtLeast(0) ?: 0
    }
    // The cars wrap: swiping on from the last car brings up the first, and the other way round.
    val wrap = rememberWearWrap(realCount = vehicles.size, initialRealIndex = startPage)
    val pagerState = wrap.pager
    // The cars can arrive after the first frame (a cold start reads them from the phone push). Once they
    // do, open on the car the phone is showing: pick up on the watch where the phone left off.
    var openedOnPhoneCar by remember { mutableStateOf(false) }
    val openedOnPage = remember { pagerState.currentPage }
    LaunchedEffect(vehicles, phoneVin) {
        // Stored cars show before the phone's push does, so wait for the push to say which car it is on.
        if (openedOnPhoneCar || vehicles.isEmpty() || phoneVin == null) return@LaunchedEffect
        openedOnPhoneCar = true
        // A wearer who has already swiped keeps the car they chose.
        if (pagerState.currentPage != openedOnPage) return@LaunchedEffect
        val target = startCarIndex(vehicles, WearTileCar.saved(context), phoneVin)
        if (target != wrap.wrap.real(pagerState.currentPage)) wrap.wrap.snapToReal(target)
    }
    // The tile follows the car on screen: it shows this car, with this car's actions, as the face does.
    LaunchedEffect(pagerState.currentPage, vehicles) {
        vehicles.getOrNull(wrap.wrap.real(pagerState.currentPage))?.vin?.let { vin ->
            if (WearTileCar.save(context, vin)) WearSurfaces.refresh(context)
        }
    }
    // The first frame composes only the car on screen; the neighbours (each a whole car page) follow it.
    var drawn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        drawn = true
    }
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            // Keep the neighbour cars composed, as the phone pager does: a swipe then lands on a
            // built page instead of composing and tearing one down mid-gesture.
            beyondViewportPageCount = if (drawn) 1 else 0,
            gestureInclusion = rememberEdgeDismissInclusion(),
        ) { page ->
            vehicles.getOrNull(wrap.wrap.real(page))?.let { car ->
                WearCarPage(
                    repo = repo,
                    car = car,
                    cars = vehicles,
                    stale = car.vin in state.staleVins,
                    current = page == pagerState.currentPage,
                    // A tile action belongs to the car the tile showed, so only the page on screen takes it: the pager
                    // composes its neighbours, and they would run it too.
                    actions = CarPageActions(
                        send = send,
                        tileRequest = tileRequest?.takeIf { page == pagerState.currentPage },
                        onTileRequestHandled = onTileRequestHandled,
                    ),
                )
            }
        }
        if (vehicles.size > 1) PageDots(count = vehicles.size, current = wrap.wrap.real(pagerState.currentPage))
    }
}

/**
 * The car the watch opens on: the tile's car (its buttons act on that one), else the car selected on the
 * phone (continuity), else the first. Pure, so the rule is unit-tested.
 */
internal fun startCarIndex(vehicles: List<VehicleSnapshot>, tileVin: String?, phoneVin: String?): Int {
    val tile = tileVin?.let { vin -> vehicles.indexOfFirst { it.vin == vin } } ?: -1
    if (tile >= 0) return tile
    val phone = phoneVin?.let { vin -> vehicles.indexOfFirst { it.vin == vin } } ?: -1
    return phone.coerceAtLeast(0)
}
