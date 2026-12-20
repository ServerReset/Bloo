package com.bloo.bluelink.ui

import com.bloo.uicommon.DsCaption


import com.bloo.uicommon.ListButton



import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsSegmented

import com.bloo.uicommon.PebbleShell
import com.bloo.uicommon.GlassCardBackdrop

import com.bloo.uicommon.StaggeredRevealColumn

import com.bloo.uicommon.BodySmallText



import com.bloo.uicommon.RevealToggle

import com.bloo.uicommon.RowLabel
import com.bloo.uicommon.ToggleRow
import com.bloo.uicommon.SettingsCaption

import com.bloo.uicommon.entrance

import androidx.compose.ui.layout.onSizeChanged
import com.bloo.uicommon.GapHairline
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.Powertrain
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.collapsedSections
import com.bloo.uicommon.ButtonIcon
import com.bloo.uicommon.SecondaryTextStyle
import kotlin.math.max
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.ButtonTargetHeight
import com.bloo.uicommon.buttonContainer
import com.bloo.uicommon.ButtonLabelStyle
import com.bloo.uicommon.ButtonIconGap
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ChipPaddingH
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.GroupWeightProportional
import com.bloo.uicommon.MorphButton
import com.bloo.uicommon.TitleSubtitle
import com.bloo.uicommon.SegmentOption
import com.bloo.bluelink.data.SurroundViewAccess
import com.bloo.uicommon.content
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.SETTINGS_CARD_VIN
import com.bloo.bluelink.data.SettingsPseudoVehicle

/** One option in a [DsSegmented] control; re-exported from :uicommon. */
typealias SegmentOption = SegmentOption

/**
 * A [DsSegmented] over every entry of an enum: the option key is the enum's name, so call sites
 * state only labels and icons.
 */
@Composable
internal fun <T : Enum<T>> EnumSegmented(
    entries: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    icon: (T) -> ImageVector? = { null },
) {
    // An icon per option (Gas/Hybrid/PHEV/EV) instead of text-only segments -- a quick visual
    // "shape" for each choice, not just a label to read.
    DsSegmented(
        options = entries.map { SegmentOption(it.name, label(it), icon(it)) },
        selectedKey = selected.name,
        onSelect = { key -> entries.firstOrNull { it.name == key }?.let(onSelect) },
    )
}

/** A car's powertrain (Gas/Hybrid/PHEV/EV), an icon per option. */
@Composable
internal fun PowertrainPicker(current: Powertrain, onSelect: (Powertrain) -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    EnumSegmented(
        Powertrain.entries, current, onSelect = onSelect,
        label = { when (it) { Powertrain.GAS -> strings.powertrainGas; Powertrain.HYBRID -> strings.powertrainHybrid; Powertrain.PHEV -> strings.powertrainPhev; Powertrain.EV -> strings.powertrainEv } },
        icon = { when (it) { Powertrain.GAS -> Icons.Filled.LocalGasStation; Powertrain.HYBRID -> AppIcons.Bolt; Powertrain.PHEV -> Icons.Filled.Power; Powertrain.EV -> Icons.Filled.FlashOn } },
    )
}


/** Which cars show the surround-view features: limited ccNC trims (the default), every car the brand has them on, or none. */
@Composable
internal fun SurroundViewPicker(current: SurroundViewAccess, onSelect: (SurroundViewAccess) -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    EnumSegmented(
        SurroundViewAccess.entries, current, onSelect = onSelect,
        label = { when (it) {
            SurroundViewAccess.AUTO -> strings.surroundLimitedTrims
            SurroundViewAccess.ON -> strings.surroundAlways
            SurroundViewAccess.OFF -> strings.off
        } },
    )
}

/**
 * The Display card's "Appearance" segmented row, shared with the Settings search entry and
 * onboarding.
 */
@Composable
fun ThemeModeSegmentedRow(appearance: SettingsStore.Appearance, modifier: Modifier = Modifier, onSelect: (ThemeMode) -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    SettingsSegmentedRow(
        label = strings.appearanceLabel,
        options = ThemeMode.entries.map { mode ->
            SegmentOption(mode.name, when (mode) {
                ThemeMode.SYSTEM -> strings.themeSystem
                ThemeMode.LIGHT -> strings.themeLight
                ThemeMode.DARK -> strings.themeDark
            }, null)
        },
        selectedKey = appearance.themeMode.name,
        modifier = modifier,
        onSelect = { onSelect(ThemeMode.valueOf(it)) },
    )
}

/**
 * A labelled [DsSegmented]: a caption above a full-width segmented control. Use instead of a
 * switch when the setting is a choice between two equal alternatives (°C/°F) rather than on/off.
 */
@Composable
fun SettingsSegmentedRow(
    label: String,
    options: List<SegmentOption>,
    selectedKey: String,
    modifier: Modifier = Modifier,
    /** See ToggleRow's `description`. */
    description: String? = null,
    onSelect: (String) -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        DsCaption(label)
        Spacer(Modifier.height(GapRow))
        DsSegmented(options = options, selectedKey = selectedKey, onSelect = onSelect)
        if (description != null) SettingsCaption(description)
    }
}

/**
 * A Settings card built on [PebbleShell], the same expandable-card system as garage pebbles (shared
 * bounce/close springs, [StaggeredRevealColumn], tonal fill).
 */

/**
 * The outer wrapper every top-level Settings pebble sits in: full width, inter-card gap and
 * TalkBack heading semantics. Shared with the single-car case in SettingsScreen.
 */
@Composable
internal fun Modifier.settingsCardSlot(): Modifier =

    fillMaxWidth()
        .semantics { heading() }

@Composable
internal fun SettingsCard(
    title: String,
    icon: ImageVector? = null,
    vm: AppViewModel,
    /**
     * For a card whose body is ONE control: render it on the title row and drop the
     * expand/collapse. Unconditional (not gated on simple mode) since there is nothing else to
     * show.
     */
    inlineSetting: (@Composable () -> Unit)? = null,
    /**
     * A short piece of state for the title row ("2 accounts", "On · auto"), so a collapsed card shows
     * its current setting the way a car pebble does.
     */
    status: String? = null,
    content: @Composable () -> Unit,
) {
    // Inside a search result the pill is the container: just the controls.
    if (LocalBareSettingsCards.current) {
        androidx.compose.foundation.layout.Column { content() }
        return
    }
    // Open/closed uses the car pebbles' collapse set via SettingsPseudoVehicle, so it survives process death.
    // Only this card's entry is read, through a derived value, so other cards opening don't recompose it.
    val collapsedSet = vm.collapsedSections.collectAsStateWithLifecycle()
    val collapseKey = "$SETTINGS_CARD_VIN:$title"
    val collapsed by remember(collapseKey) { androidx.compose.runtime.derivedStateOf { collapseKey in collapsedSet.value } }
    val inline = inlineSetting != null
    val expanded = !inline && !collapsed
    // heading() sits on the outer wrapper because PebbleShell exposes no hook into its title
    // Modifier; its header row is already one merged TalkBack stop.
    Box(Modifier.entrance("settings:$title").settingsCardSlot()) {
        PebbleShell(
            expanded = expanded,
            onToggle = { if (!inline) vm.togglePebble(SettingsPseudoVehicle, title) },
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
            // Settings cards space their own rows with Spacers, so the shell must not add its default row gap too.
            contentGap = 0.dp,
            // The same haze glass backdrop garage pebbles get through Pebble (PebbleShell.kt): without
            // it the shell falls back to its empty default and settings cards render as flat fills.
            glassBackdrop = { shape, tint -> GlassCardBackdrop(shape, tint, ultra = com.bloo.uicommon.LocalGlassSettings.current.ultraGlass) },
            content = { content() },
        )
    }
}

@Composable
internal fun SecretRow(label: String, value: String) {
    var show by remember { mutableStateOf(false) }
    // Three-part row: label left, value hugging the button on the right. SpaceBetween, since
    // `weight(1f, fill = false)` still reserves half the width.
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        RowLabel(label, Modifier.weight(1f))
        Spacer(Modifier.width(GapGroup))
        DsText(
            if (show) value else "•".repeat(value.length.coerceIn(4, 10)),
            weight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 168.dp),
        )
        Spacer(Modifier.width(GapGroup))
        RevealToggle(show, label) { show = !show }
    }
}


