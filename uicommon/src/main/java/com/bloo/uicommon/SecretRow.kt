package com.bloo.uicommon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

/**
 * A label beside a secret value, masked behind bullets until the eye button reveals it.
 * [hideLabel]/[showLabel] are the spoken labels for the two states (e.g. the caller's
 * localized "Hide %1$s"/"Show %1$s" templates formatted with [label]).
 */
@Composable
fun SecretRow(
    label: String,
    value: String,
    hideLabel: String,
    showLabel: String,
) {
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
            if (show) value else BulletGlyph.repeat(value.length.coerceIn(4, 10)),
            weight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = BlooSize.SettingsMenuMaxWidth),
        )
        Spacer(Modifier.width(GapGroup))
        RevealToggle(show, hideLabel, showLabel) { show = !show }
    }
}
