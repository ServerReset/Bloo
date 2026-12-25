package com.bloo.bluelink.wear

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.bloo.bluelink.data.CarCommandRunner
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.WatchCommandResult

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
    val stale: Boolean,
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
