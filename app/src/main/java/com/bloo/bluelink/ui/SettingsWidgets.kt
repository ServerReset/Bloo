package com.bloo.bluelink.ui

import com.bloo.bluelink.data.SETTINGS_CARD_VIN
import com.bloo.bluelink.data.SettingsPseudoVehicle

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.PebbleShell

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.bloo.uicommon.MorphSegmented
import com.bloo.uicommon.SegmentOption
import com.bloo.bluelink.data.SurroundViewAccess
import com.bloo.uicommon.content

/** One option in a [MorphSegmented] control; re-exported from :uicommon. */
typealias SegmentOption = SegmentOption

/** Any picker in the app: see [ChoicePicker], which this is. */
@Composable
fun MorphSegmented(
    options: List<SegmentOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    trackHeight: Dp? = null,
) = ChoicePicker(options, selectedKey, onSelect, modifier, containerColor, trackHeight)

/**
 * The app's ONE "pick one of these": a segmented slider while every option fits across it in full, and a vertical list (each option a
 * full-width row with a check) once they would not: too many options, labels too long for the width, or large text. Decided from the
 * labels as they will be drawn and the room there is, so the same picker is a slider on a tablet and a list on a narrow phone, and
 * never squeezes a label to a sliver.
 */
@Composable
fun ChoicePicker(
    options: List<SegmentOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    trackHeight: Dp? = null,
) {
    // The room is read from the picker's own laid-out width, starting from the window's width less a card's insets, so the first frame
    // is nearly always right; BoxWithConstraints composed every picker's contents in a second, separate pass.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val windowWidth = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
    var measuredRoom by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val room = if (measuredRoom > 0) measuredRoom else (windowWidth - with(density) { PickerGuessInset.roundToPx() }).coerceAtLeast(1)
    androidx.compose.foundation.layout.Box(modifier.fillMaxWidth().onSizeChanged { if (it.width > 0) measuredRoom = it.width }) {
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val style = ButtonLabelStyle
        val fits = remember(options, room, style, density) {
            if (options.size > PICKER_MAX_SEGMENTS) return@remember false
            with(density) {
                // Each segment needs its label (semi-bold, as when chosen), its icon, and the margin either side; the track adds its
                // padding and the gaps between segments. Kept a little short of the room, so a fit is a comfortable one.
                val chosenStyle = style.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                var each = 0
                for (o in options) {
                    val label: Int = measurer.measure(o.label, chosenStyle).size.width
                    val icon: Int = if (o.icon != null) (16.dp + 6.dp).roundToPx() else 0
                    each += label + icon + 20.dp.roundToPx()
                }
                val chrome = 8.dp.roundToPx() + (options.size - 1) * 4.dp.roundToPx()
                (each + chrome).toFloat() <= room * PICKER_FILL
            }
        }
        if (fits) SegmentedTrack(options, selectedKey, onSelect, containerColor, trackHeight)
        else {
            Column(verticalArrangement = Arrangement.spacedBy(GapHairline)) {
                options.forEach { o -> ListButton(title = o.label, onClick = { if (o.key != selectedKey) onSelect(o.key) }, icon = o.icon, active = o.key == selectedKey, showCheck = true) }
            }
        }
    }
}

/** A first guess at the insets around a picker inside a settings card (page gutters, card and group padding), before it is measured. */
private val PickerGuessInset = 72.dp

/** More options than this never go side by side: past five, even short labels make a slider hard to hit. */
private const val PICKER_MAX_SEGMENTS = 5

/** How much of the width the labels may take for a slider (the rest is breathing room). */
private const val PICKER_FILL = 0.92f

/** The slider form of [ChoicePicker]: a tonal track whose chosen segment fills with the accent, with the app's label type and haptics. */
@Composable
private fun SegmentedTrack(
    options: List<SegmentOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    containerColor: Color?,
    trackHeight: Dp?,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHaptics.current
    val scheme = MaterialTheme.colorScheme
    MorphSegmented(
        options = options,
        selectedKey = selectedKey,
        onSelect = onSelect,
        containerColor = containerColor ?: buttonContainer(),
        // The one button label style, so a picker matches the buttons beside it.
        textStyle = ButtonLabelStyle,
        onTick = { haptics?.tick() },
        modifier = modifier,
        trackHeight = trackHeight ?: (if (options.any { it.icon != null }) 48.dp else 44.dp),
        // Hairline rim like every other interactive surface.
        borderColor = scheme.outline.copy(alpha = com.bloo.uicommon.BlooAlpha.Hairline),
    )
}

/**
 * A [MorphSegmented] over every entry of an enum: the option key is the enum's name, so call sites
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
    MorphSegmented(
        options = entries.map { SegmentOption(it.name, label(it), icon(it)) },
        selectedKey = selected.name,
        onSelect = { key -> entries.firstOrNull { it.name == key }?.let(onSelect) },
    )
}

/** A car's powertrain (Gas/Hybrid/PHEV/EV), an icon per option. */
@Composable
internal fun PowertrainPicker(current: Powertrain, onSelect: (Powertrain) -> Unit) = EnumSegmented(
    Powertrain.entries, current, onSelect = onSelect,
    label = { when (it) { Powertrain.GAS -> "Gas"; Powertrain.HYBRID -> "Hybrid"; Powertrain.PHEV -> "PHEV"; Powertrain.EV -> "EV" } },
    icon = { when (it) { Powertrain.GAS -> Icons.Filled.LocalGasStation; Powertrain.HYBRID -> AppIcons.Bolt; Powertrain.PHEV -> Icons.Filled.Power; Powertrain.EV -> Icons.Filled.FlashOn } },
)


/** Which cars show the surround-view features: limited ccNC trims (the default), every car the brand has them on, or none. */
@Composable
internal fun SurroundViewPicker(current: SurroundViewAccess, onSelect: (SurroundViewAccess) -> Unit) = EnumSegmented(
    SurroundViewAccess.entries, current, onSelect = onSelect,
    label = { when (it) {
        SurroundViewAccess.AUTO -> "Limited trims"
        SurroundViewAccess.ON -> "Always"
        SurroundViewAccess.OFF -> "Off"
    } },
)

/** The three theme modes as segment options, defined once for every call site. */
val ThemeModeOptions = ThemeMode.entries.map { SegmentOption(it.name, it.name.lowercase().replaceFirstChar(Char::uppercase), null) }

/**
 * The Display card's "Appearance" segmented row, shared with the Settings search entry and
 * onboarding.
 */
@Composable
fun ThemeModeSegmentedRow(appearance: SettingsStore.Appearance, modifier: Modifier = Modifier, onSelect: (ThemeMode) -> Unit) {
    SettingsSegmentedRow(
        label = "Appearance",
        options = ThemeModeOptions,
        selectedKey = appearance.themeMode.name,
        modifier = modifier,
        onSelect = { onSelect(ThemeMode.valueOf(it)) },
    )
}

/**
 * A labelled [MorphSegmented]: a caption above a full-width segmented control. Use instead of a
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
        BodySmallText(label)
        Spacer(Modifier.height(GapRow))
        MorphSegmented(options = options, selectedKey = selectedKey, onSelect = onSelect)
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
                    DsText(
                        it,
                        role = DsTextRole.Secondary,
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


/**
 * The app's ONE full-width list button: a title, an optional caption under it and an optional leading icon,
 * on the standard [MorphButton]. A selectable option (with [showCheck]) fills and shows a check when chosen;
 * an emphasised choice (a dialog's recommended action) fills. Every "pick one of these" list in the app is
 * this, so they share padding, type and motion.
 */
@Composable
internal fun ListButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    active: Boolean = false,
    showCheck: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    MorphButton(
        onClick = onClick,
        active = active,
        interactionSource = source,
        // Idle colours stay at MorphButton's defaults; only the active state gets an explicit colour.
        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        contentPadding = PaddingValues(horizontal = ChipPaddingH, vertical = GapGroup),
        minHeight = ButtonTargetHeight,
        modifier = modifier.fillMaxWidth(),
        expressive = true, fillOnPress = true, groupWeight = GroupWeightProportional,
    ) {
        if (icon != null) {
            ButtonIcon(icon)
            Spacer(Modifier.width(ButtonIconGap))
        }
        // The shared name-and-detail column (:uicommon), in the button's own label style.
        TitleSubtitle(title, subtitle, Modifier.weight(1f), titleStyle = ButtonLabelStyle, titleWeight = FontWeight.SemiBold)
        if (showCheck) {
            AnimatedVisibility(
                visible = active,
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit = scaleOut() + fadeOut(),
            ) {
                ButtonIcon(AppIcons.Check)
            }
        }
    }
}
