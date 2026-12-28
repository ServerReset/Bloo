package com.bloo.uicommon

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntSize

/** The inside of every dialog: optional icon badge, title row, scrolling body, then the buttons. */
@Composable
fun DsDialogCard(
    icon: ImageVector?,
    title: String,
    titleTrailing: (@Composable () -> Unit)?,
    text: @Composable ColumnScope.() -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val tiny = LocalDialogTiny.current
    val scroll = rememberScrollState()
    val bodyScroll = rememberScrollState()
    DialogSections(
        fill = tiny,
        padding = if (tiny) GapGroup else GapBlock,
        gap = if (tiny) GapRow else GapSection,
        // Animating size so a body that changes grows or shrinks smoothly instead of snapping: on the
        // theme's expressive spatial motion, so a dialog moves like the rest of the app.
        modifier = Modifier
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>())
            .blooScrollbar(scroll),
        scroll = scroll,
        header = {
            Column {
                // The badge is ornament: a window with no height to spare keeps the words.
                if (icon != null && !tiny) {
                    IconBadge(icon, tint = scheme.onPrimaryContainer, containerColor = scheme.primaryContainer, badge = com.bloo.uicommon.BadgeSize.Hero)
                    Spacer(Modifier.height(GapSection))
                }
                com.bloo.uicommon.TitleRow(title, trailing = titleTrailing?.let { t -> { t() } })
            }
        },
        body = {
            Column(
                Modifier.blooScrollbar(bodyScroll).verticalScroll(bodyScroll),
                verticalArrangement = Arrangement.spacedBy(GapGroup),
                content = text,
            )
        },
        buttons = { Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapHairline), content = buttons) },
    )
}


