package com.bloo.uicommon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A settings card without the settings store: the caller owns whether it is open.
 *
 * The app's `SettingsCard` is the ViewModel-bound adapter over this; shared code (and the
 * design vocabulary) can build the same card from plain values.
 */
@Composable
fun SettingsCardShell(
    title: String,
    icon: ImageVector? = null,
    collapsed: Boolean,
    onToggle: () -> Unit,
    inlineSetting: (@Composable () -> Unit)? = null,
    status: String? = null,
    content: @Composable () -> Unit,
) {
    val inline = inlineSetting != null
    val expanded = !inline && !collapsed
    // heading() sits on the outer wrapper because PebbleShell exposes no hook into its title
    // Modifier; its header row is already one merged TalkBack stop.
    // The title row gives the status its full width before the title gets any, so on a narrow card or at large text a long
    // status squeezed the title to "..". When the two do not fit side by side, the status takes its own line under the title.
    var cardWidth by remember { mutableIntStateOf(0) }
    val shownStatus = status?.takeIf { it.isNotBlank() && !inline }
    val measurer = rememberTextMeasurer()
    val titleStyle = PrimaryTextStyle().copy(fontWeight = FontWeight.Bold)
    val statusStyle = SecondaryTextStyle()
    val density = LocalDensity.current
    val stacked = remember(title, shownStatus, cardWidth, titleStyle, statusStyle, density) {
        shownStatus != null && cardWidth > 0 && !titleStatusFit(
            measurer.measure(title, titleStyle).size.width,
            measurer.measure(shownStatus, statusStyle).size.width,
            with(density) { cardWidth - HeaderChrome.roundToPx() },
        )
    }
    Box(Modifier.entrance("settings:$title").fillMaxWidth().onSizeChanged { cardWidth = it.width }.semantics { heading() }) {
        PebbleShell(
            expanded = expanded,
            onToggle = { if (!inline) onToggle() },
            icon = icon ?: AppIcons.Settings,
            title = title,
            canToggle = !inline,
            summary = shownStatus?.takeIf { stacked },
            titleTrailing = inlineSetting ?: shownStatus?.takeIf { !stacked }?.let {
                {
                    RevealText(
                        it,
                        style = SecondaryTextStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            // Hard right like every other settings control (titleTrailingAtEnd).
            titleTrailingAtEnd = true,
            glassBackdrop = { shape, tint -> GlassCardBackdrop(shape, tint, ultra = com.bloo.uicommon.LocalGlassSettings.current.ultraGlass) },
            // Settings cards space their own rows with Spacers, so the shell must not add its default row gap too.
            contentGap = BlooSize.Zero,
            content = { content() },
        )
    }
}

/** What a card's header row spends besides its title and status: the insets, the icon and its gap, the chevron button and its gap. */
private val HeaderChrome = 150.dp

/** Whether a card's title and status, [title] and [status] pixels wide, fit side by side in [room]. */
internal fun titleStatusFit(title: Int, status: Int, room: Int): Boolean = title + status <= room
