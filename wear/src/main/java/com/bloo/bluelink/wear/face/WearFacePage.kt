package com.bloo.bluelink.wear

import com.bloo.bluelink.data.rangeLabel
import com.bloo.bluelink.wear.WearPresets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.TimeText

/**
 * The car's face page: the charge ring and the four chosen controls ([WearCarFace]). Pressing the centre opens the face
 * editor. A control that opens the car is not sent from here: it goes to [onConfirm] so the page can ask first.
 */
@Composable
internal fun WearFacePage(
    ui: WearCarUi,
    slotKeys: List<String>,
    faceStatus: FaceStatus?,
    onConfirm: (String) -> Unit,
    /** A quarter that must be told which climate preset to use (none chosen, or the chosen one is gone): ask, for this quarter. */
    onChooseClimate: (slot: Int) -> Unit,
    onEditFace: () -> Unit,
) {
    val v = ui.car
    ScreenScaffold(timeText = { TimeText() }) {
        // Rebuilt only when what the quarters show changes; a tap reads the latest state when it happens, so nothing is stale.
        val latest by rememberUpdatedState(ui)
        val strings = LocalWearStrings.current
        val actions = remember(slotKeys, v, ui.pending, onChooseClimate, onConfirm, strings) {
            slotKeys.mapIndexed { slot, key ->
                val control = WearFaceControls.byKey(key, strings)?.takeIf { it.available(v) } ?: return@mapIndexed null
                WearQuickAction(
                    control.label(v, strings), control.icon(v),
                    active = control.active(v),
                    pending = ui.isPending(control.action),
                    detail = WearFaceControls.detail(key, v, strings),
                ) {
                    when {
                        control.needsChoice(v) -> onChooseClimate(slot)
                        control.confirm(v) -> onConfirm(control.action)
                        else -> latest.run(control)
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
            WearCarFace(
                modifier = Modifier.fillMaxSize(),
                value = v.localizedBigValue(strings),
                // The car's name is curved along the rim by the page (see WearNameOverlay); in the hub it was a second copy, clipped.
                caption = "",
                progress = v.percent?.let { it / 100f },
                limitPct = v.chargeLimitPct,
                tint = faceTint(v.percent, v.charging == true, MaterialTheme.colorScheme.onBackground),
                actions = actions,
                stale = ui.stale,
                status = faceStatus,
                // Unlocked is worth the hub's one line when no quarter is there to say it.
                carState = if (v.locked == false && slotKeys.none { it.startsWith("lock") || it.startsWith("unlock") }) strings.unlockedWord else v.localizedCarStateLine(strings),
                range = v.rangeLabel(WearPresets.metricDistance),
                onHubHold = onEditFace,
            )
        }
    }
}

