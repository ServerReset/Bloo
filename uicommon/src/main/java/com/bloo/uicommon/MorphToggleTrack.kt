package com.bloo.uicommon

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Purely visual -- [ToggleRow]'s own toggleable() modifier owns the real click target and
 * semantics, so this clears its own.
 */
@Composable
fun MorphToggleTrack(checked: Boolean) {
    // The shared switch (:uicommon's SwitchTrack), in the phone's colours.
    SwitchTrack(
        checked = checked, trackOn = MaterialTheme.colorScheme.primary, trackOff = buttonContainer(),
        thumbOn = MaterialTheme.colorScheme.onPrimary, thumbOff = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** One seat's heat + cool capability toggles, shown as two compact filter chips. */
@Composable
fun SeatConfigRow(label: String, heat: Boolean, cool: Boolean, onHeat: (Boolean) -> Unit, onCool: (Boolean) -> Unit, heatLabel: String = "Heat", coolLabel: String = "Cool") {
    val chips: @Composable () -> Unit = {
        ExpressiveButtonGroup(spacing = GapRow) {
            MorphChip(selected = heat, onClick = { onHeat(!heat) }, label = heatLabel)
            MorphChip(selected = cool, onClick = { onCool(!cool) }, label = coolLabel)
        }
    }
    // On a window a few words wide the seat's name gets its own line: beside two chips it was cut off.
    if (roomForTextIsNarrow()) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().padding(vertical = com.bloo.uicommon.BlooSize.MicroGap)) {
            RevealText(label, style = SecondaryTextStyle(), maxLines = 2, overflow = TextOverflow.Ellipsis)
            chips()
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(vertical = com.bloo.uicommon.BlooSize.MicroGap), verticalAlignment = Alignment.CenterVertically) {
            RevealText(label, Modifier.weight(1f), style = SecondaryTextStyle(), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(GapRow))
            chips()
        }
    }
}
