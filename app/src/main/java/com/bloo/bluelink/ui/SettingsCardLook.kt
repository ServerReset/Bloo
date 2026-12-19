package com.bloo.bluelink.ui

import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.ChoicePicker

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsToggle
import com.bloo.uicommon.DsGroup

import com.bloo.uicommon.BodySmallText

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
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
import com.bloo.uicommon.MorphTextButton

/**
 * The "Visuals" card: theme and colour, font, units, text scale, the search bubble, and the welcome
 * cards.
 */
@Composable
internal fun VisualsCardContent(appearance: SettingsStore.Appearance, advanced: Boolean, vm: AppViewModel) {
    DsCard("Visuals", Icons.Filled.Palette, vm, status = displayStatus(appearance)) {
        Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            ThemeGroups(appearance, advanced, vm)
            // SIMPLE, not advanced: Atkinson Hyperlegible is a low-vision typeface; those who need it shouldn't have to dig.
            FontGroup(appearance, vm)
            SettingsGroup {
                com.bloo.bluelink.ui.strings.LanguagePicker(preference = appearance.language) { vm.setLanguage(it) }
                UnitSystemRow(appearance, vm)
                PopVisible(visible = advanced) {
                    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
                        TempUnitRow(appearance, vm)
                        DistanceUnitRow(appearance, vm)
                        DsText("Auto follows the system default. Units mix freely.")
                    }
                }
            }
            // A knob you set once, so advanced only.
            PopVisible(visible = advanced) {
                DsGroup("Size") { UiScaleSlider(appearance, vm) }
            }
            DsGroup("Welcome cards") {
                DsButton("Show welcome cards", onClick = { vm.showWelcomeCards() }, icon = Icons.Filled.Style)
            }
            SettingsGroup("Hand", description = "Right puts the main controls on the right; Left mirrors the whole app for one-handed use. Auto follows the language direction.") {
                HandModeRow(appearance, vm)
            }
            AccessibilityGroup({ vm.setReduceMotion(it) }, { vm.setKeyboardShortcuts(it) })
            DsGroup("Keyboard", description = "Keyboard shortcuts. Press F1 to see them.") {
                DsButton("Show keyboard shortcuts", onClick = { vm.shortcutEvents.tryEmit(Shortcut.Help) }, icon = Icons.Filled.Keyboard)
            }
        }
    }
}

/** "Dark · Aurora · Metric": the Display card's one-line summary. */
private fun displayStatus(appearance: SettingsStore.Appearance): String = listOfNotNull(
    when (appearance.themeMode) {
        ThemeMode.SYSTEM -> "System"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    },
    if (appearance.unitSystem == "metric") "Metric" else "Imperial",
).joinToString(" · ")

/** The "Font" group of the Visuals card: which typeface the app is set in. */
@Composable
private fun FontGroup(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    DsGroup("Font") {
        ChoicePicker(
            options = FontChoice.entries.map { SegmentOption(it.name, it.label, null) },
            selectedKey = appearance.fontChoice.name,
            onSelect = { key -> vm.persist { setFontChoice(FontChoice.valueOf(key)) } },
        )
        DsToggle(
            "Classic headings",
            appearance.classicHeadings,
            description = "Serif titles and headings.",
        ) { vm.setClassicHeadings(it) }
    }
}

/** The "Sounds & vibration" card: one switch, so it sits on the title row. */
@Composable
internal fun SoundsVibrationCardContent(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    DsCard(
        "Sounds & vibration",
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
    Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            DsGroup("Mode") {
                ThemeModeSegmentedRow(appearance) { vm.setThemeMode(it) }
            }
            PopVisible(visible = advanced) {
                Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
                    SettingsGroup {
                        DsToggle(
                            "Dynamic colour (Material You)",
                            appearance.dynamicColor,
                            description = "Bloo uses your wallpaper's palette (Android 12+).",
                        ) { vm.setDynamicColor(it) }
                        PopVisible(visible = !appearance.dynamicColor) { PaletteChooser(appearance, vm) }
                        VibrancySlider(appearance, vm)
                    }
                    DsGroup("Style") {
                        GlassClaritySlider(appearance, vm)
                    }
                }
            }
        }
}

/** Built-in and custom colour palettes, and the editor for the custom ones. */
@Composable
private fun PaletteChooser(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    var editing by remember { mutableStateOf<CustomPaletteData?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        DsCaption("Built-in palettes")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(GapRow), verticalArrangement = Arrangement.spacedBy(GapRow)) {
            ColorPalette.entries.forEach { palette ->
                PaletteSwatch(
                    palette = palette,
                    selected = appearance.activeCustomPaletteId == null && appearance.colorPalette == palette,
                    onClick = { vm.setColorPalette(palette); vm.setActiveCustomPaletteId(null) },
                )
            }
        }
        DsCaption("Custom palettes")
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
                MorphIconButton(onClick = { editing = null; showEditor = true }, description = "New custom palette") {
                    com.bloo.uicommon.BlooIcon(Icons.Filled.Add, size = com.bloo.uicommon.IconSize.Standard, description = "New custom palette")
                }
                DsText("New")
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
