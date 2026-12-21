package com.bloo.uicommon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
    Box(Modifier.entrance("settings:$title").fillMaxWidth().semantics { heading() }) {
        PebbleShell(
            expanded = expanded,
            onToggle = { if (!inline) onToggle() },
            icon = icon ?: AppIcons.Settings,
            title = title,
            canToggle = !inline,
            titleTrailing = inlineSetting ?: status?.takeIf { it.isNotBlank() }?.let {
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
