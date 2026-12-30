package com.bloo.bluelink.ui

import com.bloo.uicommon.ToggleRow
import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.ChoicePicker

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsToggle
import com.bloo.uicommon.DsGroup


import com.bloo.uicommon.AccessibilityGroup

import com.bloo.uicommon.SettingsGroup


import com.bloo.uicommon.PopVisible

import com.bloo.uicommon.InlineToggle

import com.bloo.bluelink.design.DsCard

import com.bloo.uicommon.SegmentOption
import com.bloo.bluelink.data.FontChoice
import com.bloo.uicommon.MorphIconButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.deleteCustomPalette
import com.bloo.bluelink.data.saveCustomPalette
import com.bloo.bluelink.data.setActiveCustomPaletteId
import com.bloo.bluelink.data.setColorPalette
import com.bloo.bluelink.data.setDynamicColor
import com.bloo.bluelink.data.setFontChoice
import com.bloo.bluelink.data.setHapticsEnabled
import com.bloo.bluelink.data.setThemeMode
import com.bloo.bluelink.data.unitSystem
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup

/**
 * The "Visuals" card: theme and colour, font, units, text scale, the search bubble, and the welcome
 * cards.
 */
@Composable
internal fun VisualsCardContent(appearance: SettingsStore.Appearance, advanced: Boolean, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    DsCard(strings.visualsTitle, Icons.Filled.Palette, vm, status = displayStatus(appearance, strings)) {
        Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            ThemeGroups(appearance, advanced, vm)
            // SIMPLE, not advanced: Atkinson Hyperlegible is a low-vision typeface; those who need it shouldn't have to dig.
            FontGroup(appearance, vm)
            SettingsGroup {
                com.bloo.bluelink.ui.strings.LanguagePicker(
                    preference = appearance.language,
                    onSelect = { vm.setLanguage(it) },
                    layoutDirection = appearance.layoutDirection,
                    onLayoutDirectionChange = { vm.setLayoutDirection(it) },
                )
                UnitSystemRow(appearance, vm)
                PopVisible(visible = advanced) {
                    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
                        TempUnitRow(appearance, vm)
                        DistanceUnitRow(appearance, vm)
                        DsText(strings.unitsAutoNote)
                    }
                }
            }
            // A knob you set once, so advanced only.
            PopVisible(visible = advanced) {
                DsGroup(strings.sizeGroup) { UiScaleSlider(appearance, vm, label = strings.textLayoutScale) }
            }
            DsGroup(strings.welcomeCardsGroup) {
                DsButton(strings.showWelcomeCards, onClick = { vm.showWelcomeCards() }, icon = Icons.Filled.Style)
            }
            PopVisible(visible = advanced) {
                SettingsGroup(strings.handGroup, description = strings.handGroupDesc) {
                    HandModeRow(appearance, vm)
                }
            }
        }
    }
}

/** "Dark · Aurora · Metric": the Display card's one-line summary. */
private fun displayStatus(appearance: SettingsStore.Appearance, strings: com.bloo.bluelink.ui.strings.BlooStrings): String = listOfNotNull(
    when (appearance.themeMode) {
        ThemeMode.SYSTEM -> strings.themeSystem
        ThemeMode.LIGHT -> strings.themeLight
        ThemeMode.DARK -> strings.themeDark
    },
    if (appearance.unitSystem == "metric") strings.unitMetric else strings.unitImperial,
).joinToString(" · ")

/** The "Font" group of the Visuals card: which typeface the app is set in. */
@Composable
private fun FontGroup(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    DsGroup(strings.fontGroup) {
        ChoicePicker(
            options = FontChoice.entries.map { SegmentOption(it.name, fontChoiceLabel(it, strings), null) },
            selectedKey = appearance.fontChoice.name,
            onSelect = { key -> vm.persist { setFontChoice(FontChoice.valueOf(key)) } },
        )
        DsToggle(
            strings.classicHeadings,
            appearance.classicHeadings,
            description = strings.classicHeadingsDesc,
        ) { vm.setClassicHeadings(it) }
    }
}

/** The "Sounds & vibration" card: one switch, so it sits on the title row. */
@Composable
internal fun SoundsVibrationCardContent(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    DsCard(
        com.bloo.bluelink.ui.strings.LocalBlooStrings.current.soundsVibrationTitle,
        Icons.Filled.Vibration,
        vm,
        inlineSetting = { InlineToggle(appearance.hapticsEnabled) { vm.persist { setHapticsEnabled(it) } } },
    ) {}
}

/**
 * The theme groups of the Display card: light or dark, the background, colour and style. The finer
 * controls are advanced.
 */
@Composable
private fun ThemeGroups(appearance: SettingsStore.Appearance, advanced: Boolean, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            DsGroup(strings.modeGroup) {
                ThemeModeSegmentedRow(appearance) { vm.setThemeMode(it) }
            }
            PopVisible(visible = advanced) {
                Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
                    SettingsGroup {
                        DsToggle(
                            strings.dynamicColor,
                            appearance.dynamicColor,
                            description = strings.dynamicColorDesc,
                        ) { vm.setDynamicColor(it) }
                        PopVisible(visible = !appearance.dynamicColor) { PaletteChooser(appearance, vm) }
                        VibrancySlider(appearance, vm)
                    }
                    DsGroup(strings.styleGroup) {
                        GlassClaritySlider(appearance, vm)
                    }
                }
            }
        }
}

/** Built-in and custom colour palettes, and the editor for the custom ones. */
@Composable
private fun PaletteChooser(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    var editing by remember { mutableStateOf<CustomPaletteData?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        DsCaption(strings.builtInPalettes)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(GapRow), verticalArrangement = Arrangement.spacedBy(GapRow)) {
            ColorPalette.entries.forEach { palette ->
                PaletteSwatch(
                    palette = palette,
                    selected = appearance.activeCustomPaletteId == null && appearance.colorPalette == palette,
                    onClick = { vm.setColorPalette(palette); vm.setActiveCustomPaletteId(null) },
                )
            }
        }
        DsCaption(strings.customPalettes)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(GapRow), verticalArrangement = Arrangement.spacedBy(GapRow)) {
            appearance.customPalettes.forEach { palette ->
                CustomPaletteSwatch(
                    palette = palette,
                    selected = appearance.activeCustomPaletteId == palette.id,
                    onClick = { vm.setActiveCustomPaletteId(palette.id) },
                    onEdit = { editing = palette; showEditor = true },
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MorphIconButton(onClick = { editing = null; showEditor = true }, description = strings.newCustomPalette) {
                    com.bloo.uicommon.BlooIcon(Icons.Filled.Add, size = com.bloo.uicommon.IconSize.Standard, description = strings.newCustomPalette)
                }
                DsText(strings.newItem)
            }
        }
    }
    if (showEditor) {
        PaletteEditorDialog(
            editing = editing,
            onSave = { vm.saveCustomPalette(it); vm.setActiveCustomPaletteId(it.id); showEditor = false },
            onDelete = { vm.persist { deleteCustomPalette(it) }; showEditor = false },
            onDismiss = { showEditor = false },
        )
    }
}

/**
 * Accessibility, on its own card: every switch that changes how the app moves, reads or answers the keyboard. Each one is the
 * user's choice unless the device holds it (Battery Saver, Remove animations), which the switch says.
 */
@Composable
internal fun AccessibilityCardContent(appearance: SettingsStore.Appearance, advanced: Boolean, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    DsCard(strings.accessibilityGroupTitle, Icons.Filled.Accessibility, vm) {
        Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            AccessibilityGroup(
                onReduceMotion = { vm.setReduceMotion(it) },
                onKeyboardShortcuts = { vm.setKeyboardShortcuts(it) },
                title = strings.accessibilityGroupTitle,
                screenReaderOnText = strings.a11yScreenReaderOnText,
                talkBackText = strings.a11yTalkbackHintText,
                reduceMotionLabel = strings.a11yReduceMotionLabel,
                reduceMotionDesc = strings.a11yReduceMotionDesc,
                keyboardShortcutsLabel = strings.a11yKeyboardLabel,
                keyboardShortcutsDesc = strings.a11yKeyboardDesc,
                heldBatterySaverText = strings.heldBatterySaverText,
                reduceTransparency = appearance.reduceTransparency,
                reduceTransparencyLabel = strings.a11yReduceTransparencyLabel,
                reduceTransparencyDesc = strings.a11yReduceTransparencyDesc,
                onReduceTransparency = { vm.setReduceTransparency(it) },
                heldSystemAnimText = strings.heldSystemAnimText,
            )
            // Reading size is an accessibility setting, so it is not hidden behind Advanced.
            DsGroup(strings.sizeGroup) { UiScaleSlider(appearance, vm, label = strings.textLayoutScale) }
            DsGroup(strings.soundsVibrationTitle) {
                ToggleRow(
                    label = strings.a11yHapticsLabel,
                    checked = appearance.hapticsEnabled,
                    description = strings.a11yHapticsDesc,
                ) { vm.persist { setHapticsEnabled(it) } }
            }
            PopVisible(visible = advanced) {
                DsGroup(strings.keyboardGroup, description = strings.keyboardGroupDesc) {
                    DsButton(strings.showKeyboardShortcuts, onClick = { vm.shortcutEvents.tryEmit(Shortcut.Help) }, icon = Icons.Filled.Keyboard)
                }
            }
        }
    }
}
