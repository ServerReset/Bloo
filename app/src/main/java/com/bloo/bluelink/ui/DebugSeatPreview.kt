package com.bloo.bluelink.ui

import com.bloo.uicommon.DsButton


import com.bloo.uicommon.ExpandVisibility

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.BuildConfig
import com.bloo.bluelink.data.SeatLevel
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton

/**
 * Debug builds only: the seat sliders in each state on one screen (`--es cmd seats`, `--es cmd noseats`), for the screenshot run,
 * which cannot reach the seat panel inside the Climate card. Its own state only: nothing here touches a car's settings.
 */
internal object DebugSeatPreviewState {
    var shown by mutableStateOf(false)

    /** Whether the front seats can cool yet: off shows the "Add cooling" button, as a car without cooling does. */
    var cooling by mutableStateOf(false)
}

@Composable
internal fun DebugSeatPreview() {
    if (!BuildConfig.DEBUG || !DebugSeatPreviewState.shown) return
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    var driver by remember { mutableStateOf(SeatLevel.OFF) }
    var passenger by remember { mutableStateOf(SeatLevel.MED_COOL) }
    var rearLeft by remember { mutableStateOf(SeatLevel.HIGH_HEAT) }
    var rearRight by remember { mutableStateOf(SeatLevel.LOW_HEAT) }
    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // The panel as a car without cooling shows it, with the button that adds cooling; then, once added, every state.
        SeatSliders(
            listOf(
                SeatSlider(strings.seatDriver, driver, heatSteps = SeatScale.MAX, coolSteps = if (DebugSeatPreviewState.cooling) SeatScale.MAX else 0) { driver = it },
                SeatSlider(strings.seatPassenger, passenger, heatSteps = SeatScale.MAX, coolSteps = if (DebugSeatPreviewState.cooling) SeatScale.MAX else 0) { passenger = it },
                SeatSlider(strings.seatRearLeft, rearLeft, heatSteps = 1, coolSteps = 0) { rearLeft = it },
                SeatSlider(strings.seatRearRight, rearRight, heatSteps = 1, coolSteps = 0) { rearRight = it },
            ),
        )
        // As the Climate card does it: the button folds away once cooling is added.
        ExpandVisibility(!DebugSeatPreviewState.cooling) {
            DsButton(
                label = strings.ventilatedSeatsAddCooling,
                onClick = { DebugSeatPreviewState.cooling = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
