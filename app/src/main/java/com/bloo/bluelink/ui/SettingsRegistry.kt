package com.bloo.bluelink.ui

import com.bloo.uicommon.ChoicePicker

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.MinutesField


import com.bloo.uicommon.SegmentOption
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.FontChoice
import com.bloo.bluelink.data.AlertKeys
import com.bloo.bluelink.data.PrefKeys
import com.bloo.bluelink.data.setDoorOpenMinutes
import com.bloo.bluelink.data.setFontChoice
import com.bloo.bluelink.data.setRunningMinutes
import com.bloo.bluelink.data.setUnlockedMinutes
import com.bloo.uicommon.segmentsOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.bloo.bluelink.data.SettingsCatalog
import com.bloo.bluelink.data.SettingsStore
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.content
import com.bloo.uicommon.SettingsSegmentedRow

/**
 * The searchable settings that are not plain on/off switches -- the ranges (sliders and minute
 * fields) and the pickers (units, font, mode). Like [ToggleSpec], the title and keywords come from
 * [SettingsCatalog] by [key]; this file adds only the control to draw.
 */
internal class SettingSpec(
    val key: String,
    val kind: SettingKind,
    val phrases: String = "",
    val visible: (UiState) -> Boolean = { true },
    val content: @Composable (SettingsStore.Appearance, SettingsStore.NotificationPrefs, UiState, AppViewModel) -> Unit,
) {
    val title: String = SettingsCatalog.titleOf(key) ?: key
    val keywords: String = SettingsCatalog.keywordsOf(key)
}

internal enum class SettingKind { Range, Choice }

internal val RangeSettings: List<SettingSpec> = listOf(
    SettingSpec(
        key = PrefKeys.UI_SCALE, kind = SettingKind.Range,
        phrases = "make the text bigger make everything smaller text is too small can't read",
    ) { a, _, _, vm -> UiScaleSlider(a, vm, label = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.scaleLabel) },
    SettingSpec(
        key = PrefKeys.GLASS_CLARITY, kind = SettingKind.Range,
        phrases = "make it see through make the glass clearer more transparent less blurry stronger glass edge",
    ) { a, _, _, vm -> GlassClaritySlider(a, vm) },
    SettingSpec(
        key = PrefKeys.VIBRANCY, kind = SettingKind.Range,
        phrases = "make the colors brighter less colorful more vivid washed out",
    ) { a, _, _, vm -> VibrancySlider(a, vm) },
    SettingSpec(
        key = AlertKeys.UNLOCKED_MINUTES, kind = SettingKind.Range,
        phrases = "how long before it warns me the car is unlocked",
    ) { _, n, _, vm -> MinutesField(n.unlockedMinutes, com.bloo.bluelink.ui.strings.LocalBlooStrings.current.minutesUnlockedLabel, { vm.persist { setUnlockedMinutes(it) } }) },
    SettingSpec(
        key = AlertKeys.DOOR_MINUTES, kind = SettingKind.Range,
        phrases = "how long before it warns me a door is open",
    ) { _, n, _, vm -> MinutesField(n.doorOpenMinutes, com.bloo.bluelink.ui.strings.LocalBlooStrings.current.minutesDoorLabel, { vm.persist { setDoorOpenMinutes(it) } }) },
    SettingSpec(
        key = AlertKeys.RUNNING_MINUTES, kind = SettingKind.Range,
        phrases = "how long before it warns me the car is still running",
    ) { _, n, _, vm -> MinutesField(n.runningMinutes, com.bloo.bluelink.ui.strings.LocalBlooStrings.current.minutesRunningLabel, { vm.persist { setRunningMinutes(it) } }) },
)

/** Every app-wide picker: one choice out of a few. */
internal val ChoiceSettings: List<SettingSpec> = listOf(
    SettingSpec(
        key = PrefKeys.THEME_MODE, kind = SettingKind.Choice,
        phrases = "turn on dark mode switch to light mode black background follow the phone",
    ) { a, _, _, vm -> ThemeModeSegmentedRow(a) { vm.setThemeMode(it) } },
    SettingSpec(
        key = PrefKeys.UNIT_SYSTEM, kind = SettingKind.Choice,
        phrases = "use kilometres use miles celsius or fahrenheit",
    ) { a, _, _, vm -> UnitSystemRow(a, vm) },
    SettingSpec(
        key = PrefKeys.HAND_MODE, kind = SettingKind.Choice,
        phrases = "i hold my phone in my left hand right handed left handed one handed mirror the layout flip the app",
    ) { a, _, _, vm -> HandModeRow(a, vm) },
    SettingSpec(
        key = PrefKeys.TEMP_UNIT, kind = SettingKind.Choice,
        phrases = "show temperatures in celsius show fahrenheit",
    ) { a, _, _, vm -> TempUnitRow(a, vm) },
    SettingSpec(
        key = PrefKeys.DISTANCE_UNIT, kind = SettingKind.Choice,
        phrases = "show distances in miles show kilometres",
    ) { a, _, _, vm -> DistanceUnitRow(a, vm) },
    SettingSpec(
        key = PrefKeys.SETTINGS_MODE, kind = SettingKind.Choice,
        phrases = "show me more settings hide the advanced options keep it simple",
    ) { _, _, s, vm ->
        val mode by vm.settingsMode.collectAsStateWithLifecycle()
        SettingsSegmentedRow(
            label = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.suggestionsSettingsHeading,
            options = segmentsOf("simple" to com.bloo.bluelink.ui.strings.LocalBlooStrings.current.logLevelSimple, "advanced" to com.bloo.bluelink.ui.strings.LocalBlooStrings.current.logLevelAdvanced),
            selectedKey = mode,
            onSelect = { vm.setSettingsMode(it) },
        )
    },
    SettingSpec(
        key = PrefKeys.COLOR_PALETTE, kind = SettingKind.Choice,
        phrases = "change the accent colour make the app green use a different color",
    ) { a, _, _, vm ->
        Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
            ChoicePicker(
                options = ColorPalette.entries.map { SegmentOption(it.name, paletteLabel(it, com.bloo.bluelink.ui.strings.LocalBlooStrings.current), null) },
                selectedKey = a.colorPalette.name,
                onSelect = { key -> vm.setColorPalette(ColorPalette.valueOf(key)) },
            )
        }
    },
    SettingSpec(
        key = PrefKeys.FONT_CHOICE, kind = SettingKind.Choice,
        phrases = "change the font easier to read dyslexia friendly",
    ) { a, _, _, vm ->
        Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
            ChoicePicker(
                options = FontChoice.entries.map { SegmentOption(it.name, fontChoiceLabel(it, com.bloo.bluelink.ui.strings.LocalBlooStrings.current), null) },
                selectedKey = a.fontChoice.name,
                onSelect = { key -> vm.persist { setFontChoice(FontChoice.valueOf(key)) } },
            )
        }
    },
)
