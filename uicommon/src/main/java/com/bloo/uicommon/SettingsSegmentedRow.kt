package com.bloo.uicommon

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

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
