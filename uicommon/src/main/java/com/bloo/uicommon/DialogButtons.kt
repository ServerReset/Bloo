package com.bloo.uicommon

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** One full-width button in a dialog's button stack: every dialog's buttons are these, one under the next. */
@Composable
fun DialogButton(
    label: String,
    onClick: () -> Unit,
    emphasis: ButtonEmphasis = ButtonEmphasis.Tonal,
    enabled: Boolean = true,
) {
    MorphTextButton(label, onClick = onClick, enabled = enabled, emphasis = emphasis, modifier = Modifier.fillMaxWidth())
}

/** The dialog's usual two buttons, stacked: the action (a Confirm button unless [confirmEmphasis] says otherwise) over its way out. */
@Composable
fun ConfirmCancelButtons(
    confirm: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    enabled: Boolean = true,
    confirmEmphasis: ButtonEmphasis = ButtonEmphasis.Confirm,
    cancel: String = "Cancel",
) {
    DialogButton(confirm, onConfirm, confirmEmphasis, enabled)
    DialogButton(cancel, onCancel)
}

