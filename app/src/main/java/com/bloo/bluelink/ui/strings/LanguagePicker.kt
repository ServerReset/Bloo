package com.bloo.bluelink.ui.strings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.bloo.uicommon.ChoicePicker
import com.bloo.uicommon.DsText
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.SegmentOption

/**
 * The language selector, shared by Settings (Visuals) and the welcome step: System (the device
 * language), English, or Spanish. Option labels are endonyms on purpose -- "Español" reads the
 * same in every UI language; only the "System" label follows the active strings.
 */
@Composable
internal fun LanguagePicker(preference: String, onSelect: (String) -> Unit) {
    val strings = LocalBlooStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        DsText(strings.languageTitle)
        ChoicePicker(
            options = listOf(
                SegmentOption(Language.SYSTEM.prefValue, strings.languageSystem),
                SegmentOption(Language.ENGLISH.prefValue, "English"),
                SegmentOption(Language.SPANISH.prefValue, "Español"),
                SegmentOption(Language.FRENCH.prefValue, "Français"),
            ),
            selectedKey = preference,
            onSelect = onSelect,
        )
    }
}
