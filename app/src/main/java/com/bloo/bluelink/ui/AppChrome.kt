package com.bloo.bluelink.ui

import com.bloo.uicommon.GlassSurface

import com.bloo.uicommon.GentleDamping

import com.bloo.uicommon.IconBadge
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.PrimaryTextStyle
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.max
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.DsDialogCard
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.GapBlock
import com.bloo.uicommon.content

/** Shared app-wide chrome: the glass dialog shell and the animated aurora background. */

/**
 * The shared dialog shell: one elevated card per the M3 basic-dialog layout, not AlertDialog's slots, which render as
 * disconnected clipped boxes.
 */
@Composable
internal fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: @Composable ColumnScope.() -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
    // Optional leading icon in a 48dp primaryContainer circle; omitted entirely when null.
    icon: ImageVector? = null,
    // Optional trailing action in the title row (e.g. a delete button).
    titleTrailing: (@Composable () -> Unit)? = null,
) {
    val host = LocalDialogHost.current
    val card: @Composable () -> Unit = { DsDialogCard(icon, title, titleTrailing, text, buttons) }
    if (host != null) {
        // Drawn by the app's dialog layer (DialogMotion.kt): glass over the live app.
        val entry = remember { DialogEntry() }
        SideEffect {
            entry.onDismiss = onDismissRequest
            entry.content = card
        }
        DisposableEffect(entry) {
            host.entries.add(entry)
            onDispose { entry.leaving = true }
        }
        return
    }
    // No layer to draw into (a preview, a secondary window): an ordinary platform dialog.
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassSurface(
            shape = ExtraLargeShape,
            // Fills the screen: a small inset on a phone, a wider card on a tablet.
            modifier = Modifier.padding(horizontal = GapGroup).widthIn(max = 640.dp).fillMaxWidth(),
            tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = com.bloo.uicommon.BlooGlass.TabTint),
        ) { card() }
    }
}

/** One full-width button in a dialog's button stack: every dialog's buttons are these, one under the next. */
@Composable
internal fun DialogButton(
    label: String,
    onClick: () -> Unit,
    emphasis: ButtonEmphasis = ButtonEmphasis.Tonal,
    enabled: Boolean = true,
) {
    MorphTextButton(label, onClick = onClick, enabled = enabled, emphasis = emphasis, modifier = Modifier.fillMaxWidth())
}

/** The dialog's usual two buttons, stacked: the action (a Confirm button unless [confirmEmphasis] says otherwise) over its way out. */
@Composable
internal fun ConfirmCancelButtons(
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

/**
 * How far the lean must move before it is written: it is read in the draw phase, so each write repaints the backdrop.
 * This step is invisible but cuts ~120 repaints per swipe to ~20.
 */

/** How long with no touch before the ambient drift stops, sparing the idle phone the redraw. */
