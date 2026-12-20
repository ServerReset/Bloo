package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsToggle
import com.bloo.uicommon.DsGroup
import com.bloo.uicommon.DsGap

import com.bloo.uicommon.PopVisible

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.bloo.bluelink.design.DsCard
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.aiEnabled
import com.bloo.bluelink.data.setAiEnabled
import com.bloo.uicommon.AppIcons
import com.bloo.bluelink.Shortcuts

/** The "AI" card: one switch, and what it does. */
@Composable
internal fun AiCardContent(state: UiState, vm: AppViewModel, advanced: Boolean = false) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    DsCard(strings.aiCardTitle, AppIcons.AutoAwesome, vm, status = if (state.aiEnabled) strings.on else strings.off) {
        DsToggle(
            strings.onDeviceAiLabel,
            state.aiEnabled,
            description = strings.aiToggleDesc,
        ) { vm.setAiEnabled(it) }
        // Only once the AI is on: the automatic run is an option OF it, and off until chosen.
        PopVisible(visible = state.aiEnabled && advanced) {
            DsToggle(
                strings.summarizeOnOpenTitle,
                state.aiAutoSummarize,
                description = strings.summarizeOnOpenDesc,
            ) { vm.setAiAutoSummarize(it) }
        }
    }
}

/**
 * The "App shortcuts" card: which actions each car offers from the launcher icon's long-press menu.
 */
@Composable
internal fun AppShortcutsCardContent(state: UiState, vm: AppViewModel) {
    val shortcutsNow by vm.shortcutSet.collectAsStateWithLifecycle()
    DsCard(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.appShortcutsTitle, AppIcons.Bolt, vm) {
        Column(verticalArrangement = Arrangement.spacedBy(DsGap)) {
            DsText(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.shortcutsIntroCaption, role = DsTextRole.Caption)
            state.vehicles.forEach { v ->
                DsGroup(v.name) {
                    Shortcuts.ACTIONS.forEach { cmd ->
                        DsToggle(
                            Shortcuts.actionLabel(cmd),
                            shortcutsNow.isShortcutEnabled(v.vin, cmd),
                        ) { vm.setShortcutEnabled(v.vin, cmd, it) }
                    }
                }
            }
        }
    }
}
