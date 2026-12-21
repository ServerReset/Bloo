package com.bloo.uicommon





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
 * the body run to the screen edges (a web page); the title row keeps its margins.
 */
@Composable
fun FullScreenDialog(
    title: String,
    onDismiss: () -> Unit,
    closeLabel: String,
    edgeToEdge: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = GapSection, end = GapSection, top = GapSection, bottom = GapGroup),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DsText(title, role = DsTextRole.Headline, modifier = Modifier.weight(1f))
                    DsButton(closeLabel, onDismiss, icon = AppIcons.Close)
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(if (edgeToEdge) Modifier else Modifier.padding(start = GapSection, end = GapSection, bottom = GapSection)),
                    content = content,
                )
            }
        }
    }
}
