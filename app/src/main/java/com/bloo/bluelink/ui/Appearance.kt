package com.bloo.bluelink.ui

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.hapticClickable



import com.bloo.uicommon.BlooTextField

import com.bloo.uicommon.bounceSpring
import com.bloo.uicommon.MorphIconButton
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.core.graphics.toColorInt
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow

/** The round colour disc shared by every palette swatch: the colour, plus a ring, check and small pop when selected. */
@Composable
private fun SwatchDisc(color: Color, selected: Boolean, description: String, onClick: () -> Unit) {
    val ring by animateDpAsState(if (selected) com.bloo.uicommon.BlooSize.MicroGap3 else com.bloo.uicommon.BlooSize.Zero, spring(stiffness = Spring.StiffnessMediumLow), label = "swatchRing")
    val scale by animateFloatAsState(
        if (selected) 1.12f else 1f,
        bounceSpring(stiffness = Spring.StiffnessLow),
        label = "swatchScale",
    )
    // The 58dp slot leaves room for the 1.12x pop. A RadioButton so TalkBack announces name and state.
    Box(
        Modifier.size(com.bloo.uicommon.BlooSize.SwatchSlot)
            // The colour name lives in a sibling Text, so it is set here or TalkBack announces an unlabelled swatch.
            .semantics {
                contentDescription = description
                role = Role.RadioButton
                this.selected = selected
            }
            .hapticClickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(com.bloo.uicommon.BlooSize.SwatchDisc)
                // Read at draw time, not in composition.
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outline)
                .padding(ring)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) SelectedCheck()
        }
    }
}

/** A built-in palette in the picker: its seed colour and name. */
@Composable
internal fun PaletteSwatch(palette: ColorPalette, selected: Boolean, onClick: () -> Unit) {
    val label = paletteLabel(palette, com.bloo.bluelink.ui.strings.LocalBlooStrings.current)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        SwatchDisc(palette.swatch, selected, label, onClick)
        Spacer(Modifier.height(GapHairline))
        DsText(label, role = DsTextRole.Secondary, color = swatchLabelColor(selected))
    }
}

/** A user-made palette in the picker, with an edit button beside its name. */
@Composable
internal fun CustomPaletteSwatch(palette: CustomPaletteData, selected: Boolean, onClick: () -> Unit, onEdit: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        SwatchDisc(Color(palette.primaryArgb.toLong() and 0xFFFFFFFFL), selected, palette.name, onClick)
        Spacer(Modifier.height(GapHairline))
        Row(horizontalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.SplitSeam), verticalAlignment = Alignment.CenterVertically) {
            DsText(palette.name, role = DsTextRole.Secondary, color = swatchLabelColor(selected))
            // 32dp: it sits in a caption row inside a tight 58dp swatch column.
            MorphIconButton(onClick = onEdit, description = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.editPaletteDesc, modifier = Modifier.size(com.bloo.uicommon.BlooSize.SwatchEditButton)) {
                com.bloo.uicommon.BlooIcon(AppIcons.Settings, size = com.bloo.uicommon.IconSize.Inline, tint = MaterialTheme.colorScheme.onSurfaceVariant, description = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.editPaletteDesc)
            }
        }
    }
}



/** A swatch caption's colour: full-strength when chosen, muted otherwise. */
@Composable
private fun SelectedCheck() {
    com.bloo.uicommon.BlooIcon(AppIcons.Check, size = com.bloo.uicommon.IconSize.Feature, tint = Color.White)
}

/** A swatch caption's colour: full-strength when chosen, muted otherwise. */
@Composable
private fun swatchLabelColor(selected: Boolean): Color =
    if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant

/** A colour as its web hex, "#RRGGBB" (the alpha is dropped). */

