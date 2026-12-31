package com.bloo.bluelink.wear

import android.content.Context
import com.bloo.bluelink.data.CarCommand
import com.bloo.bluelink.data.CarCommandResult
import com.bloo.bluelink.data.CarCommandRunner
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.CommandFailure
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.commandShowsDone
import com.bloo.bluelink.data.WatchCommandRequest
import com.bloo.bluelink.data.WatchCommandResult
import com.bloo.bluelink.data.withClimate
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull

/** How long a command handed to the phone holds its button before it counts as unanswered. */
private const val PhoneAnswerTimeoutMs = 20_000L

/** How long after the car accepts a command the watch waits to see it in the car's own state, and how often it looks. */
private const val ConfirmTimeoutMs = 40_000L
private const val ConfirmStepMs = 4_000L

/** How one [WearCommandRunner.run] ended. DUPLICATE: the same command was already out, so nothing was sent. */
internal enum class CommandOutcome { CONFIRMED, FAILED, TIMED_OUT, DUPLICATE, UNVERIFIED }

/** The two ways a command leaves the watch; [watchLink] is the real one. */
internal interface CommandLink {
    /** Runs the command with the watch's own session; null when it has none, so the phone should run it. */
    suspend fun onWatch(vin: String, action: String, climate: ClimateRequest?): CarCommandResult?

    /** Hands [request] to the phone; false when it could not be sent. The answer comes back through [WearCommandRunner.receive]. */
    suspend fun toPhone(request: WatchCommandRequest): Boolean

    /** The car's state for [vin] as this watch has it stored (the phone keeps it current), or null when there is none. */
    suspend fun stateOf(vin: String): VehicleSnapshot? = null

    /** Reads the car again and returns what it reports now, or null where a fresh read cannot be made from here. */
    suspend fun rereadState(vin: String): VehicleSnapshot? = null
}

internal fun watchLink(context: Context): CommandLink = object : CommandLink {
    override suspend fun onWatch(vin: String, action: String, climate: ClimateRequest?) =
        WearCredentialSync.runLocally(context, vin, action, climate)

    override suspend fun toPhone(request: WatchCommandRequest) = WearDataLayerSync.sendCommand(context, request)

    override suspend fun stateOf(vin: String): VehicleSnapshot? =
        runCatching { SnapshotStore(context).current().vehicles.firstOrNull { it.vin == vin } }.getOrNull()

    override suspend fun rereadState(vin: String): VehicleSnapshot? {
        // Only a watch with its own session can ask the car; otherwise the phone's update to the stored state is what counts.
        if (WearCredentialSync.hasSession(context)) {
            runCatching { CarCommandRunner.refresh(context, vin, force = true) }
        }
        return stateOf(vin)
    }
}

/**
 * The watch's one command path, for the screens, the notification buttons and auto lock alike. A command is
 * [pending] (its button shows "Sending..." and ignores a second tap) until it is confirmed, failed or timed out,
 * and every ending but a duplicate is published in [lastResult], so nothing waits forever or ends in silence.
 */
internal class WearCommandRunner(
    /** How long the car gets to show a command in its state, and how often it is read. Tests shorten both. */
    private val confirmTimeoutMs: Long = ConfirmTimeoutMs,
    private val confirmStepMs: Long = ConfirmStepMs,
) {
    private val _pending = MutableStateFlow<Set<String>>(emptySet())
    val pending: StateFlow<Set<String>> = _pending

    private val _lastResult = MutableStateFlow<WatchCommandResult?>(null)

    /** The latest car command's outcome, wherever it ran. */
    val lastResult: StateFlow<WatchCommandResult?> = _lastResult

    /** Commands handed to the phone, by request id: only its own answer resolves one. */
    private val waiting = ConcurrentHashMap<String, CompletableDeferred<WatchCommandResult>>()

    fun key(vin: String, action: String) = "$vin:$action"

    /** A result to show, and the answer to whichever command is waiting for it (a late one is still shown). */
    fun receive(result: WatchCommandResult) {
        // A refresh is not a car command: nothing announces it, so it only releases its wait.
        if (result.action != com.bloo.bluelink.data.CarAction.REFRESH) _lastResult.value = result
        waiting[result.requestId]?.complete(result)
    }

    /** Sends [action] for [vin]; [onSent] is called once it is in the phone's hands, before the answer. */
    suspend fun run(
        vin: String,
        action: String,
        link: CommandLink,
        climate: ClimateRequest? = null,
        timeoutMs: Long = PhoneAnswerTimeoutMs,
        onSent: () -> Unit = {},
    ): CommandOutcome {
        val k = key(vin, action)
        // Test and mark in one step: a tap and a notification button can arrive on two threads.
        if (k in _pending.getAndUpdate { it + k }) return CommandOutcome.DUPLICATE
        val id = UUID.randomUUID().toString()
        fun end(ok: Boolean, message: String?) =
            receive(WatchCommandResult(requestId = id, vin = vin, action = action, ok = ok, message = message))
        try {
            val before = link.stateOf(vin)
            link.onWatch(vin, action, climate)?.let { local ->
                if (local.refused) return CommandOutcome.DUPLICATE
                return settle(link, vin, action, before, local.ok, local.message, ::end, confirmTimeoutMs, confirmStepMs)
            }
            val answer = CompletableDeferred<WatchCommandResult>()
            waiting[id] = answer
            if (!link.toPhone(WatchCommandRequest(id, CarCommand(vin, action).withClimate(climate)))) {
                end(ok = false, message = null)
                return CommandOutcome.FAILED
            }
            onSent()
            val result = withTimeoutOrNull(timeoutMs) { answer.await() }
            if (result == null) {
                // The car may still do it (the phone's own cap is longer), so say exactly that.
                end(ok = false, message = CommandFailure.NO_ANSWER.sentence)
                return CommandOutcome.TIMED_OUT
            }
            return settle(link, vin, action, before, result.ok, result.message, ::end, confirmTimeoutMs, confirmStepMs)
        } finally {
            waiting.remove(id)
            _pending.update { it - k }
        }
    }
}

/**
 * The car accepting a command is not the car doing it. A success is only shown once the car's own state agrees, and until then the
 * command stays pending (its button stays "Sending"). A command with no state to read back is not claimed as done.
 */
private suspend fun settle(
    link: CommandLink,
    vin: String,
    action: String,
    before: VehicleSnapshot?,
    accepted: Boolean,
    message: String?,
    end: (Boolean, String?) -> Unit,
    timeoutMs: Long,
    stepMs: Long,
): CommandOutcome {
    if (!accepted) {
        end(false, message)
        return CommandOutcome.FAILED
    }
    return when (shownInCar(link, vin, action, before, timeoutMs, stepMs)) {
        true -> {
            end(true, message)
            CommandOutcome.CONFIRMED
        }
        false -> {
            end(false, "Sent, but the car still shows it as it was.")
            CommandOutcome.FAILED
        }
        null -> {
            end(false, "Sent. Bloo can't confirm this one from the car.")
            CommandOutcome.UNVERIFIED
        }
    }
}

/** Looks at the car's state until it shows [action] done, the action has nothing to read back (null), or the wait runs out (false). */
private suspend fun shownInCar(link: CommandLink, vin: String, action: String, before: VehicleSnapshot?, timeoutMs: Long, stepMs: Long): Boolean? {
    var waited = 0L
    while (true) {
        val shown = commandShowsDone(action, before, link.rereadState(vin))
        if (shown != false) return shown
        if (waited >= timeoutMs) return false
        delay(stepMs)
        waited += stepMs
    }
}

/** The process's runner: every screen and worker shares its pending set. */
internal val WearCommands = WearCommandRunner()
