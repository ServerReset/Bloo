package com.bloo.bluelink.ui.strings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import com.bloo.uicommon.ChoicePicker
import com.bloo.uicommon.DsText
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.ListButton
import com.bloo.uicommon.SegmentOption

/**
 * The core-experience selectors, shared by Settings (Visuals), the sign-in screen and the
 * welcome step: the language (System = the device language, English, Spanish, French; option
 * labels are endonyms on purpose) and the layout direction (Auto follows the system setting,
 * with explicit left-to-right / right-to-left overrides). Sign-in passes
 * [showLayoutDirection] = false to stay compact.
 */
@Composable
internal fun LanguagePicker(
    preference: String,
    onSelect: (String) -> Unit,
    layoutDirection: String = "auto",
    onLayoutDirectionChange: (String) -> Unit = {},
    showLayoutDirection: Boolean = true,
    /** Collapsed to the current language until tapped (sign-in, onboarding): picking collapses it again. */
    collapsible: Boolean = false,
) {
    val strings = LocalBlooStrings.current
    var expanded by rememberSaveable { mutableStateOf(!collapsible) }
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        DsText(strings.languageTitle)
        if (collapsible && !expanded) {
            ListButton(
                title = Language.entries.firstOrNull { it.prefValue == preference }?.endonym ?: strings.languageSystem,
                onClick = { expanded = true },
                active = true,
                showCheck = true,
            )
        } else {
            ChoicePicker(
                options = languageOptions(strings),
                selectedKey = preference,
                onSelect = { onSelect(it); if (collapsible) expanded = false },
            )
        }
        if (showLayoutDirection) {
            DsText(strings.layoutDirectionTitle)
            ChoicePicker(
                options = listOf(
                    SegmentOption("auto", strings.autoOption),
                    SegmentOption("ltr", strings.layoutLtr),
                    SegmentOption("rtl", strings.layoutRtl),
                ),
                selectedKey = layoutDirection,
                onSelect = onLayoutDirectionChange,
            )
            com.bloo.uicommon.DsSubtle(strings.layoutDirectionHint)
        }
    }
}

/**
 * The picker's options, derived from [Language.entries] so a new language appears here by
 * adding its enum case, record and endonym below - never by editing a second list. Labels
 * are endonyms on purpose (they read the same in every UI language); only System follows
 * the active strings. A missing endonym fails fast via [Map.getValue].
 */
internal fun languageOptions(strings: BlooStrings): List<SegmentOption> =
    Language.entries.map { language ->
        SegmentOption(language.prefValue, language.endonym ?: strings.languageSystem)
    }
