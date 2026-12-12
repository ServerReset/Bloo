package com.bloo.bluelink.ui

import com.bloo.uicommon.DsCaption

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.BodySmallText

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.bloo.uicommon.ReorderableRows
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.LocalHaptics

/** "Cars" section content -- see the call site in [SettingsScreen] for context. */
@Composable
internal fun CarsCardContent(state: UiState, vm: AppViewModel, pick: (String) -> Unit) {
    var expandedCar by remember { mutableStateOf<String?>(null) }
    val haptics = LocalHaptics.current
    if (state.vehicles.size == 1) {
        // With one car, the car card IS the section -- forceExpanded gives it the same always-open,
        // no-chevron header every other top-level Settings card has.
        val v = state.vehicles[0]
        Box(Modifier.settingsCardSlot()) {
            CarSettingsCard(
                v = v, state = state, vm = vm,
                expanded = true, dragging = false, modifier = Modifier,
                collapsible = false,
                onToggle = {}, onPickPhoto = { pick(v.vin) },
            )
        }
    } else {
        // Each car is its own top-level pebble (one tap to its settings, no pebble-in-a-pebble); the column reorders by drag.
        androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(GapRow)) {
        // The reorder gesture is a long-press, so say so (TalkBack users get Move up / Move down).
        DsCaption("Hold a car and drag to change their order.")
        ReorderableRows(
            items = state.vehicles,
            keyOf = { it.vin },
            onReorder = { vm.reorderVehicles(it) },
            // The same gap the list puts between every other card, so cars sit exactly as far apart
            // as the rest of Settings -- the slots carry no padding of their own.
            spacing = GapGroup,
            onPickUp = { haptics?.click() },
            onSwap = { haptics?.tick() },
            onLanded = { haptics?.tick() },
        ) { v, itemDragHandle, dragging ->
            Box(Modifier.settingsCardSlot()) {
                CarSettingsCard(
                    v = v, state = state, vm = vm,
                    expanded = expandedCar == v.vin, dragging = dragging, modifier = itemDragHandle,
                    onToggle = { expandedCar = if (expandedCar == v.vin) null else v.vin },
                    onPickPhoto = { pick(v.vin) },
                )
            }
        }
        }
    }
}
