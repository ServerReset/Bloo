package com.bloo.bluelink.wear

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.RadioButton
import androidx.wear.compose.material3.Text
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.uicommon.AppIcons

/**
 * The chooser for one quarter of the face: the controls this car can do, grouped by what they act on, as a standard
 * single-choice list -- the one the quarter holds now is selected, and "Leave empty" is last. A tap picks it and
 * returns; "Climate preset..." goes on to the list of presets.
 */
@Composable
internal fun WearControlPicker(
    position: String,
    current: String,
    car: VehicleSnapshot,
    onPick: (String) -> Unit,
    onBack: () -> Unit,
) {
    // A quarter holding a climate preset (or smart climate) selects the "Climate preset..." entry that leads to them.
    val strings = LocalWearStrings.current
    val selected = if (WearFaceControls.isClimatePick(current)) WearFaceControls.CLIMATE_PICK else current
    val groups = remember(car, strings) { WearFaceControls.choicesFor(car, strings).groupBy { it.group } }
    // Swiping right (or the back button) returns to the editor it was opened from.
    WearBackable(onBack) {
        WearListScreen {
            item(key = "title") {
                ListHeader {
                    Text(position, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
            }
            item(key = "hint") {
                Text(
                    strings.controlPickerHint,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.WearContentPadH),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            FaceGroup.entries.forEach { group ->
                val controls = groups[group].orEmpty()
                if (controls.isEmpty()) return@forEach
                item(key = "header-${group.name}") { ListHeader { Text(faceGroupTitle(group, strings)) } }
                controls.forEach { control ->
                    item(key = control.key) {
                        RadioButton(
                            selected = control.key == selected,
                            onSelect = { onPick(control.key) },
                            label = { Text(control.choice) },
                            secondaryLabel = control.hint.ifBlank { null }?.let { { Text(it, maxLines = 4) } },
                            icon = { Icon(control.icon(car), contentDescription = null) },
                        )
                    }
                }
            }
            item(key = "empty-header") { ListHeader { Text(strings.nothingWord) } }
            item(key = "empty") {
                RadioButton(
                    selected = selected == WearFaceControls.NONE,
                    onSelect = { onPick(WearFaceControls.NONE) },
                    label = { Text(strings.leaveEmpty) },
                    secondaryLabel = { Text(strings.quietQuarter, maxLines = 4) },
                    icon = { Icon(AppIcons.Close, contentDescription = null) },
                )
            }
        }
    }
}
