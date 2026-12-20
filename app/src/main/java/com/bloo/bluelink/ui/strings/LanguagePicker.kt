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
            options = listOf(
                SegmentOption(Language.SYSTEM.prefValue, strings.languageSystem),
                SegmentOption(Language.ENGLISH.prefValue, "English"),
                SegmentOption(Language.SPANISH.prefValue, "Español"),
                SegmentOption(Language.FRENCH.prefValue, "Français"),
                SegmentOption(Language.PORTUGUESE.prefValue, "Português"),
                SegmentOption(Language.HINDI.prefValue, "हिन्दी"),
                SegmentOption(Language.ARABIC.prefValue, "العربية"),
                SegmentOption(Language.CHINESE.prefValue, "中文"),
            ),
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
