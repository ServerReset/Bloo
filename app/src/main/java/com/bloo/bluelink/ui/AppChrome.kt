package com.bloo.bluelink.ui

import com.bloo.uicommon.GlassSurface
import com.bloo.uicommon.DialogEntry
import com.bloo.uicommon.LocalDialogHost


import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.max
import com.bloo.uicommon.DsDialogCard
import com.bloo.uicommon.GapGroup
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
            modifier = Modifier.padding(horizontal = GapGroup).widthIn(max = com.bloo.uicommon.BlooSize.SearchBarMaxWidth).fillMaxWidth(),
            tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = com.bloo.uicommon.BlooGlass.TabTint),
        ) { card() }
    }
}

/**
 * How far the lean must move before it is written: it is read in the draw phase, so each write repaints the backdrop.
 * This step is invisible but cuts ~120 repaints per swipe to ~20.
 */

/** How long with no touch before the ambient drift stops, sparing the idle phone the redraw. */
