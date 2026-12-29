package com.bloo.uicommon




import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp

// --- Settings -------------------------------------------------------------
// (The settings screen lives in SettingsScreen.kt's family.)

// --- Small reusable pieces ------------------------------------------------

/**
 * The label of a label/value row, in the muted tone every such row uses (a status row, the account's password
 * row): bodyMedium at [MutedContentAlpha] -- 0.92 in a forced-open context (LocalForceExpanded) so the pair
 * stays distinguishable -- on one line, so a long label clips instead of wrapping per character.
 */
@Composable
fun RowLabel(label: String, modifier: Modifier = Modifier) {
    RevealText(
        label,
        modifier = modifier,
        style = SecondaryTextStyle(),
        color = LocalContentColor.current.copy(alpha = if (LocalForceExpanded.current) 0.92f else MutedContentAlpha),
        // On a window a few words wide the label wraps between words; one line would hide most of it.
        maxLines = if (roomForTextIsNarrow()) 3 else 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun StatusRow(label: String, value: String, valueMono: Boolean = false) {
    if (LocalFactTiles.current) {
        FactTile(label, value, valueMono)
        return
    }
    // The shared label-and-value row (:uicommon's LabelValueRow); the app only chooses the label's muted tone.
    LabelValueRow(
        label = label, value = value,
        labelColor = LocalContentColor.current.copy(alpha = if (LocalForceExpanded.current) 0.92f else MutedContentAlpha),
        valueMono = valueMono,
    )
}

/** One fact as a tile: the value large, its name under it; in the error tone when [alert]. The app's only fact tile. */
@Composable
internal fun FactTile(label: String, value: String, valueMono: Boolean = false, alert: Boolean = false, modifier: Modifier = Modifier) {
    Column(
        modifier.layoutId(FactTileId).tonePanel(if (alert) PanelTone.Alert else PanelTone.Subtle, androidx.compose.foundation.layout.PaddingValues(GapGroup))
            .semantics(mergeDescendants = true) {},
    ) {
        RevealText(
            value,
            style = MaterialTheme.typography.titleMedium.let { if (valueMono) it.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace) else it },
            fontWeight = FontWeight.Bold,
            color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        RevealText(label, style = MaterialTheme.typography.labelMedium, color = LocalContentColor.current.copy(alpha = MutedContentAlpha))
    }
}

/** A fact whose value is long (an address): the label above it and the value below, full width, instead of a squeezed half row. */
@Composable
fun StackedRow(label: String, value: String) {
    if (LocalFactTiles.current) {
        FactTile(label, value)
        return
    }
    Column(Modifier.fillMaxWidth()) {
        RowLabel(label)
        RevealText(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** A small bold group heading used inside the Car-info pebble. */
@Composable
fun SectionLabel(text: String) {
    // The shared sub-heading (:uicommon's GroupHeading): a heading to screen readers, muted a little under its section's title.
    GroupHeading(text, modifier = Modifier.padding(top = com.bloo.uicommon.BlooSize.MicroGap), color = LocalContentColor.current.copy(alpha = com.bloo.uicommon.BlooAlpha.Heading))
}

/**
 * The app's one toggle control for boolean settings: a custom pill track+thumb (spring-timed like
 * [MorphButton]) in place of a stock Material [Switch].
 */
@Composable
fun ToggleRow(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    /**
     * False holds the switch where it is: it is drawn dimmed and cannot be tapped or set by a screen reader. Used when something else
     * (Battery Saver, Android's own setting) has decided its value; the description says why.
     */
    enabled: Boolean = true,
    /**
     * The explanatory line under the switch. Owning it here gives one style and rhythm, and keeps
     * it outside the toggleable so TalkBack reports a single switch.
     */
    description: String? = null,
    onChange: (Boolean) -> Unit,
) {
    val rowModifier = modifier.cascadeItem()
    // No wrapper without a caption, so existing call sites keep exactly their layout.
    if (description == null) {
        ToggleRowControl(label, checked, enabled, rowModifier, onChange)
    } else {
        Column(rowModifier.fillMaxWidth()) {
            ToggleRowControl(label, checked, enabled, onChange = onChange)
            SettingsCaption(description)
        }
    }
}

/**
 * The caption style shared by [ToggleRow]'s `description` and switchless settings rows. Bottom
 * padding: it belongs to the control it explains.
 */
@Composable
fun SettingsCaption(
    text: String,
    modifier: Modifier = Modifier,
    /**
     * The gap below. The default is the group gap, because a caption normally trails the control it
     * explains and what matters is the distance to the NEXT one. Pass a smaller one where the
     * caption instead LEADS its own control, so the two read as a pair.
     */
    bottomGap: Dp = GapGroup,
) {
    RevealText(
        text,
        style = secondaryTextStyle(),
        modifier = modifier.cascadeItem().padding(top = BlooSize.MicroGap, bottom = bottomGap),
        color = secondaryTextColor(),
    )
}

/** How faint a held switch is: dimmed, but still legible, so the reason under it reads as the point. */
private const val DisabledAlpha = 0.45f

/**
 * The `toggleable` (for checked/Role.Switch semantics), no-ripple and toggle-haptics wrapper shared
 * by [InlineToggle] and [ToggleRowControl].
 */
@Composable
private fun Modifier.hapticToggleable(checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit): Modifier {
    val haptics = LocalHaptics.current
    // No blockPageSwipe: a sideways drag from a toggle swipes the page (a real tap is inside the
    // touch slop, so the toggle still wins).
    val flip = {
        val next = !checked
        if (next) haptics?.toggleOn() else haptics?.toggleOff()
        onChange(next)
    }
    // The key handler comes BEFORE the toggleable, so it wraps the focusable switch. A chained after it would sit inside that focus target,
    // and the Enter or Space pressed on the focused switch would never reach it.
    return onKeyEvent { event ->
        if (enabled && event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.Spacebar)) {
            flip()
            true
        } else {
            false
        }
    }.toggleable(
        value = checked,
        enabled = enabled,
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        role = Role.Switch,
    ) {
        flip()
    }
}

/**
 * A bare toggle (no row or label) for a card whose whole body is one setting; same track and
 * semantics as [ToggleRow].
 */
@Composable
fun InlineToggle(checked: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Box(modifier.hapticToggleable(checked, enabled = true, onChange = onChange)) {
        MorphToggleTrack(checked)
    }
}

@Composable
private fun ToggleRowControl(label: String, checked: Boolean, enabled: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    SettingRow(
        modifier
            .fillMaxWidth()
            // toggleable gives a Role.Switch + checked node; the track clears its own so TalkBack
            // sees one toggle.
            .hapticToggleable(checked, enabled, onChange)
            .alpha(if (enabled) 1f else DisabledAlpha)
            .padding(vertical = GapHairline),
        gap = GapGroup,
        label = { labelModifier ->
            RevealText(
                label,
                labelModifier,
                style = SecondaryTextStyle(),
                fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                // Cap at 2 lines; long labels wrap at spaces rather than growing the row.
                maxLines = if (roomForTextIsNarrow()) 4 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailing = { MorphToggleTrack(checked) },
    )
}
