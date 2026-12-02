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
 * A toast over the bottom third of the round display, on a translucent dark panel (the watch has no backdrop blur).
 */
@Composable
internal fun WearToast(text: String, backdrop: HazeState) {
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
    return when {
        ui.pending.any { it.startsWith("$vin:") } -> FaceStatus("Sending…")
        shown != null -> if (shown.ok) FaceStatus("Done") else FaceStatus("Didn't go through", error = true)
        ui.car.isStale() -> ui.car.updatedLabel()?.let { FaceStatus("Updated $it", error = true) }
        else -> null
    }
}

/** How long a command's result stays in the face's hub. */
private const val FaceResultMs = 4_000L
