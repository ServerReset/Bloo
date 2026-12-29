package com.bloo.bluelink.wear

import com.bloo.uicommon.fitRound
import com.bloo.uicommon.WearRoundButton
import com.bloo.uicommon.AppIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.TimeText
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.uicommon.RevealText
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider

/**
 * The face in miniature, opened by pressing the face's centre. Tap a quarter to choose its control ([onPickSlot]);
 * the centre tick, back or a swipe right returns to the face.
 */
@Composable
internal fun WearFaceEditor(car: VehicleSnapshot, slots: List<String>, onPickSlot: (Int) -> Unit, onDone: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    WearBackable(onDone) {
        ScreenScaffold(timeText = { TimeText() }) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                // The face, at most of the display; its fixed sizes scale with it as they do on the main screen. A large display
                // gives it more, so the names on the quarters read.
                val display = minOf(maxWidth, maxHeight)
                val face = display * if (display >= com.bloo.uicommon.BlooSize.WearLargeDisplay) 0.66f else 0.6f
                CompositionLocalProvider(LocalFaceUnit provides face / com.bloo.uicommon.BlooSize.FaceUnitDivisor) {
                    // Clear of the clock above, and of the bezel below at a large font setting.
                    Column(Modifier.padding(top = com.bloo.uicommon.BlooSize.MicroGap14), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(face)) {
                            val actions = (0 until 4).map { i ->
                                val control = slots.getOrNull(i)?.let { WearFaceControls.byKey(it, LocalWearStrings.current) }?.takeIf { it.available(car) }
                                WearQuickAction(
                                    label = control?.choice ?: LocalWearStrings.current.emptyQuarterLabel,
                                    icon = control?.icon?.invoke(car) ?: AppIcons.Add,
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    onPickSlot(i)
                                }
                            }
                            WearQuadrantGrid(actions, Modifier.fillMaxSize(), iconsInward = true)
                            WearRoundButton(
                                size = face * 0.27f,
                                description = LocalWearStrings.current.doneWord,
                                color = scheme.background,
                                modifier = Modifier.align(Alignment.Center),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onDone()
                                },
                            ) {
                                com.bloo.uicommon.BlooIcon(AppIcons.Check, size = face * 0.16f, tint = scheme.primary)
                            }
                        }
                        RevealText(
                            LocalWearStrings.current.tapQuarterHint,
                            modifier = Modifier.padding(top = com.bloo.uicommon.GapRow, start = com.bloo.uicommon.BlooSize.MicroGap28, end = com.bloo.uicommon.BlooSize.MicroGap28).fitRound(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
