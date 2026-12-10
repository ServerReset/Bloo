package com.bloo.bluelink.design

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.bloo.bluelink.ui.AppViewModel
import com.bloo.bluelink.ui.SettingsCard
import com.bloo.bluelink.ui.SettingsGroup
import com.bloo.bluelink.ui.ToggleRow
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.RevealText

/*
 * The app's standard component vocabulary.
 *
 * Screens are meant to read as declarations -- "a card, a caption, a toggle, a
 * button" -- and this package is the only place that decides what those look
 * like. Everything here wraps the existing primitives, so the look and feel is
 * exactly the app's current one; what changes is that a screen no longer picks
 * styles, gaps or colours itself.
 */

// --- Text -------------------------------------------------------------------

/** The text roles a screen may use. A new role is a decision made here, once. */
enum class DsTextRole { Title, Heading, Body, Caption, Label }

@Composable
fun DsText(
    text: String,
    modifier: Modifier = Modifier,
    role: DsTextRole = DsTextRole.Body,
    color: Color = Color.Unspecified,
    weight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    val style = when (role) {
        DsTextRole.Title -> MaterialTheme.typography.headlineSmall
        DsTextRole.Heading -> MaterialTheme.typography.titleMedium
        DsTextRole.Body -> MaterialTheme.typography.bodyMedium
        DsTextRole.Caption -> MaterialTheme.typography.bodySmall
        DsTextRole.Label -> MaterialTheme.typography.labelLarge
    }
    RevealText(text, modifier = modifier, color = color, fontWeight = weight, maxLines = maxLines, style = style)
}

// --- Buttons ----------------------------------------------------------------

/** What a button is for; the tone (colour) follows from it. */
enum class DsButtonTone { Tonal, Confirm, Deny }

@Composable
fun DsButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: DsButtonTone = DsButtonTone.Tonal,
    enabled: Boolean = true,
    pending: Boolean = false,
    icon: ImageVector? = null,
) {
    MorphTextButton(
        text = label,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        pending = pending,
        emphasis = when (tone) {
            DsButtonTone.Tonal -> ButtonEmphasis.Tonal
            DsButtonTone.Confirm -> ButtonEmphasis.Confirm
            DsButtonTone.Deny -> ButtonEmphasis.Deny
        },
        icon = icon,
    )
}

// --- Rows -------------------------------------------------------------------

@Composable
fun DsToggle(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) = ToggleRow(label, checked, modifier, enabled = enabled, description = description, onChange = onChange)

// --- Containers -------------------------------------------------------------

/** A titled, collapsible card. */
@Composable
fun DsCard(
    title: String,
    icon: ImageVector? = null,
    vm: AppViewModel,
    status: String? = null,
    content: @Composable () -> Unit,
) = SettingsCard(title, icon, vm, status = status) { content() }

/** A titled group inside a card. */
@Composable
fun DsGroup(
    title: String? = null,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) = SettingsGroup(title, description = description, content = content)

/** The vertical rhythm between peer components in a column. */
val DsGap: Dp @Composable get() = GapGroup
