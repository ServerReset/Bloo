package com.bloo.bluelink.ui

import com.bloo.uicommon.liquidRim

import com.bloo.uicommon.StandardShape
import com.bloo.uicommon.PanelShape

import com.bloo.uicommon.rememberChevronSpin
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.GroupHeading
import com.bloo.uicommon.ExpandChevronIcon
import com.bloo.uicommon.expandEnterSized
import com.bloo.uicommon.expandExitSized
import com.bloo.uicommon.BodySmallText
import com.bloo.uicommon.RevealText




import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.hairlineColor
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.RevealToggle
import com.bloo.uicommon.BlooTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A hairline-outlined box, for the few things that need a visible edge on a glass card (a log, an
 * onboarding item). No fill: cards are glass, and a solid dark box dropped on them read as a hole.
 */
@Composable
fun Modifier.outlinedPanel(padding: Dp = 12.dp): Modifier =
    this.clip(StandardShape)
        .border(1.dp, hairlineColor(), StandardShape)
        .padding(padding)

/**
 * A full-width callout: a rounded [shape] filled with a [color] that is already translucent (an alpha of a container role), padded
 * by [padding]. One definition for the warning banner, the "update available" panel and the sections' inset panel.
 */
@Composable
fun Modifier.tintedPanel(
    color: androidx.compose.ui.graphics.Color,
    shape: androidx.compose.ui.graphics.Shape = PanelShape,
    padding: PaddingValues = PaddingValues(GapSection),
): Modifier = this.fillMaxWidth().clip(shape).background(color).padding(padding)

/** What an inner panel is saying, which picks its colour: every tinted panel in a card is one of these. */
enum class PanelTone {
    /** A plain group of controls or facts. */
    Neutral,

    /** A group that should read as one without showing a box. */
    Subtle,

    /** Something on offer or worth a look (nearby chargers, a suggestion). */
    Accent,

    /** Something wrong or needing attention. */
    Alert,
}

/** The fill a [tone]'s panel uses, for a panel drawn by hand (an animated fill, a slider's track) rather than by [tonePanel]. */
@Composable
fun panelColor(tone: PanelTone): androidx.compose.ui.graphics.Color {
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        PanelTone.Neutral -> scheme.surfaceVariant.copy(alpha = com.bloo.uicommon.BlooAlpha.Panel)
        PanelTone.Subtle -> androidx.compose.material3.LocalContentColor.current.copy(alpha = com.bloo.uicommon.BlooAlpha.Faint)
        PanelTone.Accent -> scheme.primaryContainer.copy(alpha = com.bloo.uicommon.BlooAlpha.Panel)
        PanelTone.Alert -> scheme.errorContainer.copy(alpha = com.bloo.uicommon.BlooAlpha.Panel)
    }
}

/** A full-width tinted panel in [tone]'s colour (see [tintedPanel]). */
@Composable
fun Modifier.tonePanel(
    tone: PanelTone,
    shape: androidx.compose.ui.graphics.Shape = PanelShape,
    padding: PaddingValues = PaddingValues(GapSection),
): Modifier = this.tintedPanel(panelColor(tone), shape, padding)

/** The text colour that reads on a [tone]'s panel. */
@Composable
fun panelInk(tone: PanelTone): androidx.compose.ui.graphics.Color {
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        PanelTone.Neutral, PanelTone.Subtle -> scheme.onSurfaceVariant
        PanelTone.Accent -> scheme.onPrimaryContainer
        PanelTone.Alert -> scheme.onErrorContainer
    }
}

/**
 * A message in a [tone]'s panel: the one notice, banner and warning. An optional [icon] leads it (tinted to match: the error colour for
 * an alert), and an optional [action] (a button) sits under the text, full width.
 */
@Composable
fun Notice(
    text: String,
    tone: PanelTone,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val ink = panelInk(tone)
    androidx.compose.foundation.layout.Column(
        modifier.tonePanel(tone, padding = PaddingValues(horizontal = GapGroup, vertical = GapRow)),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(GapRow),
    ) {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            if (icon != null) {
                com.bloo.uicommon.ButtonIcon(icon, tint = if (tone == PanelTone.Alert) MaterialTheme.colorScheme.error else ink)
                androidx.compose.foundation.layout.Spacer(Modifier.width(GapGroup))
            }
            BodySmallText(text, color = ink, modifier = Modifier.weight(1f))
        }
        action?.invoke()
    }
}

/**
 * The app's ONE inner glass panel: a soft tonal fill with the shared frosted rim, for a group of things
 * sitting inside a glass card (settings groups, onboarding items, tips). One definition so they cannot drift.
 */
@Composable
fun Modifier.innerGlassPanel(padding: Dp = GapSection): Modifier =
    this.clip(PanelShape)
        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = com.bloo.uicommon.BlooAlpha.Wash), PanelShape)
        .liquidRim(PanelShape)
        .padding(padding)

/**
 * A titled sub-group inside a settings card: a heading, then its controls, on its own filled card (tonal
 * fill plus the frosted rim). A null/blank [title] draws no heading, for where it would only repeat the control.
 */
@Composable
fun SettingsGroup(
    title: String? = null,
    /** One line on what the group is for, under its heading (folds with it). */
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (title.isNullOrBlank()) {
        Column(Modifier.fillMaxWidth().innerGlassPanel(GapSection), verticalArrangement = Arrangement.spacedBy(GapRow)) {
            if (description != null) BodySmallText(description)
            content()
        }
        return
    }
    // A titled group folds: its heading is the button, and the group remembers whether it was open.
    var open by rememberSaveable(title) { mutableStateOf(true) }
    val spin = rememberChevronSpin(open, label = "settingsGroup")
    Column(Modifier.fillMaxWidth().innerGlassPanel(GapSection), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { GroupHeading(title) }
            ExpandChevronIcon(open, spin)
        }
        AnimatedVisibility(visible = open, enter = expandEnterSized(), exit = expandExitSized(fade = false)) {
            Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
                if (description != null) BodySmallText(description)
                content()
            }
        }
    }
}

/**
 * A digits-only "minutes" field for the notification-delay settings, clamped to 1..120. It owns the
 * edit buffer: [initial] seeds it and re-seeds whenever the persisted value changes (via
 * `remember(initial)`), while [onSet] fires only for an in-range number, so a half-typed or
 * out-of-range value is shown but never persisted.
 */
@Composable
fun MinutesField(initial: Int, label: String, onSet: (Int) -> Unit) {
    var text by remember(initial) { mutableStateOf(initial.toString()) }
    BlooTextField(
        value = text,
        onValueChange = {
            text = it.filter(Char::isDigit)
            text.toIntOrNull()?.takeIf { m -> m in 1..120 }?.let(onSet)
        },
        label = { RevealText(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().padding(top = GapRow),
    )
}

/** A digits-only mileage field. */
@Composable
fun MilesField(value: Int?, label: String, modifier: Modifier, onSet: (Int?) -> Unit) {
    BlooTextField(
        value = value?.toString() ?: "",
        onValueChange = { onSet(it.filter(Char::isDigit).toIntOrNull()) },
        label = { RevealText(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}
