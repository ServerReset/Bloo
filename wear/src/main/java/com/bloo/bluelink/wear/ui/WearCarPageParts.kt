package com.bloo.bluelink.wear


import com.bloo.bluelink.data.CommandFailure
import com.bloo.bluelink.data.commandFailureOf
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.bloo.bluelink.data.WatchCommandResult
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.updatedLabel
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.style.TextAlign
import androidx.wear.compose.material3.Text

/**
 * A toast over the bottom third of the round display, on a translucent dark panel (the watch has no backdrop blur).
 */
@Composable
internal fun WearToast(text: String, backdrop: HazeState) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .padding(bottom = com.bloo.uicommon.BlooSize.WearListBottomPad)
                .fillMaxWidth(0.78f)
                .clip(RoundedCornerShape(com.bloo.uicommon.BlooShape.WatchCaption))
                .wearBlur(backdrop)
                .background(Color.Black.copy(alpha = com.bloo.uicommon.BlooGlass.Watch.PhotoScrim))
                .padding(horizontal = com.bloo.uicommon.BlooSize.MicroGap14, vertical = com.bloo.uicommon.BlooSize.MicroGap9),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The smallest step, forwards or back, that moves a wrapping pager of [CarPageCount] pages by [step]. */
internal fun wrapStep(step: Int): Int {
    val n = CarPageCount
    val forwards = ((step % n) + n) % n
    return if (forwards > n / 2) forwards - n else forwards
}

/** A buzz when a command comes back (a confirm for success, a reject for a failure): a wrist is often felt, not looked at. */
@Composable
internal fun ResultHaptics(result: WatchCommandResult?, vin: String) {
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
internal fun rememberFaceStatus(ui: WearCarUi): FaceStatus? {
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
    return faceStatusOf(ui.pending, shown, ui.car, ui.stale, LocalWearStrings.current)
}

/**
 * The hub's moment line: "Sending…" while a command is out, its result briefly after, else a stale-reading warning.
 * Pure, so what a wearer sees in each case is testable.
 */
internal fun faceStatusOf(pending: Set<String>, result: WatchCommandResult?, car: VehicleSnapshot, stale: Boolean, strings: WearStrings): FaceStatus? = when {
    pending.any { it.startsWith("${car.vin}:") } -> FaceStatus(strings.sendingWord)
    result != null -> when {
        result.ok -> FaceStatus(strings.doneWord)
        // Unanswered is not refused: the car may have done it.
        commandFailureOf(result.message) == CommandFailure.NO_ANSWER -> FaceStatus(strings.noAnswerWord, error = true)
        else -> FaceStatus(strings.didntGoThrough, error = true)
    }
    stale -> car.updatedLabel()?.let { FaceStatus(strings.updatedAgoTpl.replace("%1\$s", it), error = true) }
    else -> null
}

/** How long a command's result stays in the face's hub. */
private const val FaceResultMs = 4_000L
