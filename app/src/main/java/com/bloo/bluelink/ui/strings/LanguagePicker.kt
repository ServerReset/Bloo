package com.bloo.bluelink.ui.strings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.bloo.uicommon.ChoicePicker
import com.bloo.uicommon.DsText
import com.bloo.uicommon.GapRow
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
) {
    val strings = LocalBlooStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        DsText(strings.languageTitle)
        ChoicePicker(
            options = languageOptions(strings),
            selectedKey = preference,
            onSelect = onSelect,
        )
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
internal fun languageOptions(strings: BlooStrings): List<SegmentOption> {
    val endonyms = mapOf(
        Language.ENGLISH to "English",
        Language.SPANISH to "Español",
        Language.FRENCH to "Français",
        Language.PORTUGUESE to "Português",
        Language.HINDI to "हिन्दी",
        Language.ARABIC to "العربية",
        Language.CHINESE to "中文",
    )
    return Language.entries.map { language ->
        SegmentOption(
            language.prefValue,
            if (language == Language.SYSTEM) strings.languageSystem else endonyms.getValue(language),
        )
    }
}
