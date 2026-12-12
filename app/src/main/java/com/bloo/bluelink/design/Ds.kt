package com.bloo.bluelink.design

import com.bloo.uicommon.Pebble

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.RollingNumber
import com.bloo.uicommon.Pebble
import com.bloo.uicommon.PebbleHeaderAction
import com.bloo.uicommon.SettingsGroup
import com.bloo.uicommon.BodySmallText
import com.bloo.uicommon.MutedText
import com.bloo.uicommon.RevealMutedText
import com.bloo.uicommon.BodyMediumText
import com.bloo.uicommon.TitleSmallText
import com.bloo.uicommon.mutedContentColor
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.BoxScope
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.ui.AppViewModel
import com.bloo.bluelink.ui.togglePebble
import com.bloo.bluelink.ui.SettingsCard
import com.bloo.uicommon.secondaryTextColor
import com.bloo.uicommon.ActionButtons
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.ButtonLabelStyle
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.SegmentOption
import com.bloo.bluelink.ui.MorphSegmented
import com.bloo.uicommon.TitleRow
import com.bloo.uicommon.ToggleRow
import com.bloo.uicommon.cascadeItem
import com.bloo.uicommon.SecondaryTextStyle
import com.bloo.uicommon.PrimaryTextStyle
import com.bloo.uicommon.UiAction
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.SheetNote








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

// --- Buttons ----------------------------------------------------------------

// --- Rows -------------------------------------------------------------------

/** The standard segmented control. */
@Composable
fun DsSegmented(
    options: List<SegmentOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) = MorphSegmented(options, selectedKey, onSelect, modifier)

/** The serif Bloo wordmark. */
@Composable
fun DsWordmark(text: String = "Bloo", large: Boolean = false, modifier: Modifier = Modifier, color: Color = Color.Unspecified) =
    RevealText(
        text, modifier,
        color = color,
        style = (if (large) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displaySmall)
            .copy(fontFamily = FontFamily.Serif),
    )

// --- Containers -------------------------------------------------------------

/**
 * A titled, collapsible card.
 *
 * Stays in the app (unlike the rest of the vocabulary): it adapts the app's ViewModel-bound
 * SettingsCard, whose open/closed state persists per card through the settings store. A shared
 * version would take `(collapsed, onToggle)` and let the app supply them.
 */
@Composable
fun DsCard(
    title: String,
    icon: ImageVector? = null,
    vm: AppViewModel,
    status: String? = null,
    inlineSetting: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) = SettingsCard(title, icon, vm, inlineSetting = inlineSetting, status = status) { content() }

/**
 * A pebble, declared. The one place a screen says "a standard pebble with this
 * title and icon"; the shell's own decisions stay in the shell.
 */
@Composable
internal fun DsPebble(
    v: Vehicle,
    section: String,
    title: String,
    icon: ImageVector,
    state: UiState,
    vm: AppViewModel,
    modifier: Modifier = Modifier,
    summary: String? = null,
    containerColor: Color? = null,
    headerAction: PebbleHeaderAction? = null,
    background: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Pebble(
        v, section, title, icon, state, onToggle = { vm.togglePebble(v, section) }, modifier,
        traceExpand = { com.bloo.bluelink.perf.PerfMonitor.scope("pebble-$it", 900) },
        summary = summary,
        containerColor = containerColor ?: MaterialTheme.colorScheme.surfaceVariant,
        headerAction = headerAction,
        background = background,
        content = content,
    )
}
