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
        Row(horizontalArrangement = Arrangement.spacedBy(SplitSeam), verticalAlignment = Alignment.CenterVertically) {
            DsText(palette.name, role = DsTextRole.Secondary, color = swatchLabelColor(selected))
            // 32dp: it sits in a caption row inside a tight 58dp swatch column.
            MorphIconButton(onClick = onEdit, description = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.editPaletteDesc, modifier = Modifier.size(com.bloo.uicommon.BlooSize.SwatchEditButton)) {
                com.bloo.uicommon.BlooIcon(AppIcons.Settings, size = com.bloo.uicommon.IconSize.Inline, tint = MaterialTheme.colorScheme.onSurfaceVariant, description = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.editPaletteDesc)
            }
        }
    }
}

/** Canvas colour picker (hue bar + saturation/value square), seeded once from [color]; drags report via [onColorChange]. */
@Composable
internal fun ColorPickerCanvas(color: Color, onColorChange: (Color) -> Unit, modifier: Modifier = Modifier) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // Internal HSV state initialised from the incoming colour once: one conversion and one array,
    // where the three separate remembers each ran colorToHSV with their own FloatArray.
    val initialHsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1].coerceAtLeast(0.05f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.3f)) }

    fun update() {
        onColorChange(Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))))
    }

    val pureHue = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    val picked = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
    val hueGradient = remember(Unit) {
        (0..12).map { i -> Color(android.graphics.Color.HSVToColor(floatArrayOf(i * 30f, 1f, 1f))) }
    }
    // Remembered: the square redraws on every drag move, but satValueBrush only changes with hue and hueBrush never.
    val satValueBrush = remember(pureHue) { Brush.horizontalGradient(listOf(Color.White, pureHue)) }
    val hueBrush = remember(hueGradient) { Brush.horizontalGradient(hueGradient) }
    // A text field as the accessible alternative to the drag-only canvases; re-synced only on canvas change.
    var hexInput by remember { mutableStateOf(picked.hexCode()) }
    var hexError by remember { mutableStateOf(false) }
    LaunchedEffect(picked) { if (hexInput != picked.hexCode()) { hexInput = picked.hexCode(); hexError = false } }
    fun commitHex() {
        val parsed = runCatching {
            (if (hexInput.startsWith("#")) hexInput else "#$hexInput").toColorInt()
        }.getOrNull()
        if (parsed == null) {
            hexError = true
            return
        }
        hexError = false
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(parsed, hsv)
        hue = hsv[0]
        sat = hsv[1].coerceAtLeast(0.05f)
        value = hsv[2].coerceAtLeast(0.3f)
        update()
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(GapRow)) {
        // Saturation × Value square
        Canvas(
            Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.PaletteSquareHeight).clip(SmallShape)
                .semantics {
                    contentDescription = strings.saturationPickerDesc
                }
                .dragPicker { at ->
                    sat = snapStep((at.x / size.width).coerceIn(0.1f, 1f), 0.1f).coerceIn(0.1f, 1f)
                    value = snapStep(1f - (at.y / size.height).coerceIn(0f, 1f), 0.1f).coerceIn(0.3f, 1f)
                    update()
                }
        ) {
            drawRect(satValueBrush)
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            val cx = sat * size.width
            val cy = (1f - value) * size.height
            drawCircle(Color.White, com.bloo.uicommon.BlooSize.PaletteDotOuter.toPx(), Offset(cx, cy))
            drawCircle(picked, com.bloo.uicommon.BlooSize.MicroGap8.toPx(), Offset(cx, cy))
        }

        // Hue bar
        Canvas(
            Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.PaletteHueBarHeight).clip(CircleShape)
                .semantics {
                    contentDescription = strings.huePickerDesc
                }
                .dragPicker { at ->
                    hue = snapStep((at.x / size.width) * 360f, 15f).coerceIn(0f, 345f)
                    update()
                }
        ) {
            drawRect(hueBrush)
            val tx = (hue / 360f) * size.width
            drawCircle(Color.White, com.bloo.uicommon.BlooSize.MicroGap14.toPx(), Offset(tx, size.height / 2f))
            drawCircle(pureHue, com.bloo.uicommon.BlooSize.PaletteDotOuter.toPx(), Offset(tx, size.height / 2f))
        }

        // Preview swatch
        Box(
            Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.PalettePreviewHeight).clip(TinyShape)
                .background(picked)
        )

        BlooTextField(
            value = hexInput,
            onValueChange = { hexInput = it; hexError = false },
            label = { DsText(strings.hexColourLabel) },
            singleLine = true,
            // FieldShape, like every other text field (including the dialog's "Name" field just below).
            isError = hexError,
            supportingText = if (hexError) { { DsText(strings.hexColourInvalid) } } else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commitHex() }),
            modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) commitHex() },
        )
    }
}

/** Rounds [v] to the nearest [step]: the picker only offers fixed values. */
private fun snapStep(v: Float, step: Float): Float = Math.round(v / step) * step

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
internal fun Color.hexCode(): String = String.format(java.util.Locale.US, "#%06X", 0xFFFFFF and toArgb())

/** A press-and-drag picking surface: [onAt] gets every touch position while down, with the surface's size in reach. */
private fun Modifier.dragPicker(onAt: androidx.compose.ui.input.pointer.PointerInputScope.(Offset) -> Unit): Modifier = pointerInput(Unit) {
    val scope = this
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        scope.onAt(down.position)
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull() ?: break
            if (!change.pressed) break
            change.consume()
            scope.onAt(change.position)
        }
    }
}
