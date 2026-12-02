package com.bloo.bluelink.wear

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
