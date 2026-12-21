package com.bloo.uicommon

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.graphics.toColorInt
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction

/** Canvas colour picker (hue bar + saturation/value square), seeded once from [color]; drags report via [onColorChange]. */
@Composable
fun ColorPickerCanvas(
    color: Color,
    onColorChange: (Color) -> Unit,
    saturationDesc: String,
    hueDesc: String,
    hexLabel: String,
    hexInvalid: String,
    modifier: Modifier = Modifier,
) {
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
            Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.PaletteSquareHeight).clip(RoundedCornerShape(BlooSize.CornerSmall))
                .semantics {
                    contentDescription = saturationDesc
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
                    contentDescription = hueDesc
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
            Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.PalettePreviewHeight).clip(RoundedCornerShape(BlooSize.CornerTiny))
                .background(picked)
        )

        BlooTextField(
            value = hexInput,
            onValueChange = { hexInput = it; hexError = false },
            label = { DsText(hexLabel) },
            singleLine = true,
            // FieldShape, like every other text field (including the dialog's "Name" field just below).
            isError = hexError,
            supportingText = if (hexError) { { DsText(hexInvalid) } } else null,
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

fun Color.hexCode(): String = String.format(java.util.Locale.US, "#%06X", 0xFFFFFF and toArgb())
