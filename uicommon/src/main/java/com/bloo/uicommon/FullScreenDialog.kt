package com.bloo.uicommon





import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * The shared full-screen dialog frame (title, Close, [content] below) for every full-screen sheet. [edgeToEdge] lets
 * the body run to the screen edges (a web page); the title row keeps its margins. It arrives and leaves on the app's
 * dialog layer, like every other dialog; a window with no layer gets a platform dialog.
 */
@Composable
fun FullScreenDialog(
    title: String,
    onDismiss: () -> Unit,
    closeLabel: String,
    edgeToEdge: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheet: @Composable () -> Unit = { FullScreenSheet(title, onDismiss, closeLabel, edgeToEdge, content) }
    val host = LocalDialogHost.current
    if (host != null) {
        HostedDialog(host, onDismiss, fullScreen = true, content = sheet)
        return
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { sheet() }
    }
}

/** The least height a sheet's body is laid out in; a shorter window scrolls to the rest of it. */
private val SheetMinBody = 360.dp

@Composable
private fun FullScreenSheet(
    title: String,
    onDismiss: () -> Unit,
    closeLabel: String,
    edgeToEdge: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val window = LocalWindowInfo.current.containerSize
    val tiny = with(LocalDensity.current) { isTinyWindow(window.width.toDp(), window.height.toDp()) }
    val margin = if (tiny) GapGroup else GapSection
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = margin, end = margin, top = if (tiny) GapRow else margin, bottom = if (tiny) GapRow else GapGroup),
            horizontalArrangement = Arrangement.spacedBy(GapRow),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DsText(title, role = DsTextRole.Headline, modifier = Modifier.weight(1f))
            // Where width or height is scarce the title keeps the room: the cross alone says close.
            if (tiny) {
                MorphIconButton(onClick = onDismiss, description = closeLabel) { BlooIcon(AppIcons.Close, size = IconSize.Feature) }
            } else {
                DsButton(closeLabel, onDismiss, icon = AppIcons.Close)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            // A web page scrolls itself; everything else gets a floor under its height so nothing is squeezed to nothing.
            val scrolls = !edgeToEdge && maxHeight < SheetMinBody
            val bodyScroll = rememberScrollState()
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (scrolls) Modifier.blooScrollbar(bodyScroll).verticalScroll(bodyScroll).height(SheetMinBody) else Modifier.fillMaxSize())
                    .then(if (edgeToEdge) Modifier else Modifier.padding(start = margin, end = margin, bottom = margin)),
                content = content,
            )
        }
    }
}
