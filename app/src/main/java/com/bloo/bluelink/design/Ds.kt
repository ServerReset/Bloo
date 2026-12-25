package com.bloo.bluelink.design

import com.bloo.uicommon.Pebble

import com.bloo.bluelink.data.UiState
import com.bloo.bluelink.data.SETTINGS_CARD_VIN
import com.bloo.bluelink.data.SettingsPseudoVehicle

import com.bloo.uicommon.Pebble
import com.bloo.uicommon.PebbleHeaderAction
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.BoxScope
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.ui.AppViewModel
import com.bloo.bluelink.ui.togglePebble








/*
 * The app's standard component vocabulary.
 *
 * Screens are meant to read as declarations -- "a card, a caption, a toggle, a
 * button" -- and this package is the only place that decides what those look
 * like. Everything here wraps the existing primitives, so the look and feel is
 * exactly the app's current one; what changes is that a screen no longer picks
 * styles, gaps or colours itself.
 */

// --- Text -------------------------------------------------------------------

// --- Buttons ----------------------------------------------------------------

// --- Rows -------------------------------------------------------------------

// --- Containers -------------------------------------------------------------

/**
 * A titled, collapsible card.
 *
 * Stays in the app (unlike the rest of the vocabulary): it adapts the app's ViewModel-bound
 * SettingsCard, whose open/closed state persists per card through the settings store. A shared
 * version would take `(collapsed, onToggle)` and let the app supply them.
 */
@Composable
fun DsCard(
    title: String,
    icon: ImageVector? = null,
    vm: AppViewModel,
    status: String? = null,
    inlineSetting: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    // Inside a search result the pill is the container: just the controls.
    if (com.bloo.bluelink.ui.LocalBareSettingsCards.current) {
        androidx.compose.foundation.layout.Column { content() }
        return
    }
    // The one card implementation is shared; this adapter supplies the app's persisted
    // collapse state for it.
    val collapsedSet = vm.collapsedSections.collectAsStateWithLifecycle()
    val collapseKey = "$SETTINGS_CARD_VIN:$title"
    val collapsed by remember(collapseKey) { derivedStateOf { collapseKey in collapsedSet.value } }
    com.bloo.uicommon.DsCard(
        title = title, icon = icon, collapsed = collapsed,
        onToggle = { vm.togglePebble(SettingsPseudoVehicle, title) },
        status = status, inlineSetting = inlineSetting, content = content,
    )
}

/**
 * A pebble, declared. The one place a screen says "a standard pebble with this
 * title and icon"; the shell's own decisions stay in the shell.
 */
@Composable
internal fun DsPebble(
    v: Vehicle,
    section: String,
    title: String,
    icon: ImageVector,
    state: UiState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    containerColor: Color? = null,
    headerAction: PebbleHeaderAction? = null,
    background: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Pebble(
        v, section, title, icon, state, onToggle, modifier,
        traceExpand = { com.bloo.bluelink.perf.PerfMonitor.scope("pebble-$it", 900) },
        summary = summary,
        containerColor = containerColor ?: MaterialTheme.colorScheme.surfaceVariant,
        headerAction = headerAction,
        background = background,
        content = content,
    )
}
