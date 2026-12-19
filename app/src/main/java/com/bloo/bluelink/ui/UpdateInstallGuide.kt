package com.bloo.bluelink.ui

import com.bloo.uicommon.DsActionList

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole



import com.bloo.uicommon.RevealMutedText

import com.bloo.uicommon.ActionButtons
import com.bloo.uicommon.UiAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.MorphActionButton
import com.bloo.uicommon.SecondaryTextStyle

/**
 * Shown before the system installer runs when Shizuku (seamless install) is off.
 *
 * Without Shizuku the OS installer gets in the way every time, and its "Blocked by Play Protect"
 * sheet is folded shut by default, so a normal update can look like it failed. Laying the steps out
 * first, before the sheet appears, turns that into an expected tap. Built on the app's standard
 * [GlassAlertDialog].
 */
@Composable
internal fun UpdateInstallGuideDialog(onDismiss: () -> Unit, onContinue: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = strings.installGuideTitle,
        icon = Icons.Filled.SystemUpdate,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
                DsText(strings.installGuideIntro, role = DsTextRole.Secondary)
                DsText(strings.installGuideStep1, role = DsTextRole.Muted, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DsText(strings.installGuideStep2, role = DsTextRole.Muted, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DsText(strings.installGuideStep3, role = DsTextRole.Muted, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        buttons = {
            DsActionList(actions = 
                listOf(
                    UiAction(strings.cancel, onClick = onDismiss),
                    UiAction(strings.continueButton, AppIcons.Check, ButtonEmphasis.Confirm, onClick = onContinue),
                ),
            )
        },
    )
}
