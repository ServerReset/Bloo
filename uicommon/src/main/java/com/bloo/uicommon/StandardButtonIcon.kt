@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.bloo.uicommon

import androidx.compose.material.icons.filled.Delete
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.bloo.uicommon.RevealText
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.MaterialTheme

/**
 * The standard glyph for a button label, keyed on the user-facing string so each choice lives in one
 * place. Keys are the English and Spanish display values from the strings records (phone and wear);
 * keep both lists in sync when a label's wording changes, or that button simply gets no glyph.
 */
fun standardButtonIcon(label: String): ImageVector? = when (label) {
    // Dismissive
    "Cancel", "Cancelar", "Not now", "Ahora no", "Dismiss", "Descartar" -> AppIcons.Close
    // Destructive: the bin, so removing something never looks like cancelling.
    "Clear", "Remove", "Eliminar", "Delete", "Remove PIN" -> Icons.Filled.Delete
    "Sign out", "Cerrar sesión" -> Icons.AutoMirrored.Filled.Logout
    "Unpin" -> Icons.Filled.PushPin
    "Done", "Listo" -> AppIcons.Check
    // Confirmation: the second tap of a two-step action takes the affirmative glyph.
    "Tap again to confirm", "Toca de nuevo para confirmar", "Tap again to reset", "Keep it", "Keep PIN" -> AppIcons.Check
    // Content. "Choose photo" opens the system picker; a label with no glyph can't compact its row.
    "Choose photo", "Elegir foto" -> Icons.Filled.FileOpen
    "Choose device", "Elegir dispositivo" -> Icons.Filled.Bluetooth
    "Copy", "Copiar" -> Icons.Filled.ContentCopy
    "Export", "Exportar" -> Icons.Filled.Download
    "Restore", "Restaurar" -> Icons.Filled.CloudDone
    "Save", "Guardar" -> AppIcons.Check
    "Save as preset", "Guardar como preajuste" -> Icons.Filled.Star
    // Disclosure: one chevron for both directions.
    "Show", "Full notes", "Trouble installing?" -> Icons.Filled.KeyboardArrowDown
    "Hide", "Hide install help", "Hide diagnostics", "Ocultar diagnósticos" -> Icons.Filled.KeyboardArrowDown
    // Navigation / external
    "GitHub", "Open release page", "Abrir página de la versión" -> Icons.AutoMirrored.Filled.OpenInNew
    "Simulate leaving", "Simular salida" -> AppIcons.DirectionsCar
    // Sync / run
    "Test sync", "Probar sincronización", "Pull from primary", "Tomar del dispositivo principal", "Change Drive file", "Cambiar archivo de Drive" -> Icons.Filled.CloudSync
    "Run it", "Ejecutar", "Working…", "Trabajando…" -> AppIcons.Bolt
    "Remind me", "Recuérdame", "Retry" -> Icons.Filled.Refresh
    // Security
    "Use biometrics" -> Icons.Filled.Fingerprint
    "Use PIN", "Update PIN", "Actualizar PIN", "Change PIN", "Set up PIN" -> Icons.Filled.Pin
    // Places / appearance
    "Set place", "Fijar lugar" -> Icons.Filled.Place
    "Reset appearance" -> Icons.Filled.Palette
    else -> null
}

/**
 * Standard leading slot for a [MorphButton]: shows the [icon], or a same-sized spinner while
 * [pending], so the button width never changes just from loading.
 */
@Composable
private fun MorphButtonGlyph(icon: ImageVector, pending: Boolean, iconSize: Dp, spinning: Boolean) {
    if (pending) {
        LoadingIndicator(Modifier.size(iconSize))
    } else {
        val angle = rememberSpinAngle(spinning)
        // The glyph cross-fades when it changes; the spin is applied in the draw phase, since reading
        // the looping `angle` through Modifier.rotate() recomposed the Icon every frame.
        androidx.compose.animation.Crossfade(
            targetState = icon,
            modifier = Modifier.size(iconSize).graphicsLayer { rotationZ = angle.value },
            // The theme's expressive effects motion, not a fixed duration: every button's glyph
            // cross-fade follows the app's motion scheme.
            animationSpec = androidx.compose.material3.MaterialTheme.motionScheme.defaultEffectsSpec<Float>(),
            label = "buttonGlyph",
        ) { glyph ->
            com.bloo.uicommon.BlooIcon(glyph, size = iconSize, tint = LocalContentColor.current)
        }
    }
}


/** False inside a control that must stay one line tall (a connected cluster): its labels drop to the symbol rather than wrap. */
val LocalButtonLabelMayWrap = androidx.compose.runtime.compositionLocalOf { true }

/**
 * A button's glyph and label as one layout that drops the label when it lacks room. maxIntrinsicWidth
 * is glyph + gap + label, minIntrinsicWidth the glyph alone.
 */
@Composable
fun MorphButtonLabel(
    icon: ImageVector,
    label: String,
    pending: Boolean,
    iconSize: Dp = ButtonIconSize,
    spinning: Boolean = false,
    /**
     * The label's type: a parameter because the watch has its own type scale (a phone label is far
     * too large on a 227dp face).
     */
    style: TextStyle = ButtonLabelStyle,
) {
    // Icon only: skip the Layout so no gap is reserved and the glyph stays centred.
    if (label.isEmpty()) {
        MorphButtonGlyph(icon, pending, iconSize, spinning)
        return
    }
    val gap = ButtonIconGap
    // A label too long for half the window (a narrow cover screen, very large text) may wrap in whole words when it does not fit; anything shorter stays on one line, so a button squeezed by its pressed neighbour never changes height.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val windowWidth = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
    val mayWrap = LocalButtonLabelMayWrap.current
    val wraps = mayWrap && remember(label, style, density, windowWidth) {
        windowWidth > 0 && with(density) {
            measurer.measure(label, style.copy(fontWeight = FontWeight.SemiBold)).size.width + (iconSize + gap).roundToPx() >
                windowWidth / 2
        }
    }
    val longestWord = remember(label, style, density) {
        label.split(' ', '\n', '-').maxOf { measurer.measure(it, style.copy(fontWeight = FontWeight.SemiBold)).size.width }
    }
    Layout(
        content = {
            MorphButtonGlyph(icon, pending, iconSize, spinning)
            // The label crossfades when its text changes, so "Update" to "Install" does not snap.
            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    fadeIn(tween(MotionShort)) togetherWith fadeOut(tween(MotionShort)) using SizeTransform(clip = false)
                },
                label = "buttonLabelText",
            ) { text ->
                RevealText(
                    text,
                    style = style,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (wraps) 3 else 1,
                    softWrap = wraps,
                    overflow = TextOverflow.Clip,
                )
            }
        },
        measurePolicy = remember(gap, wraps, longestWord) {
            object : MeasurePolicy {
                override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
                    val gapPx = gap.roundToPx()
                    val free = constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity, minHeight = 0)
                    val glyph = measurables[0].measure(free)
                    // Measure the label under the same `free` constraints so Compose caches its layout;
                    // maxIntrinsicWidth() re-laid it out every frame of a group press.
                    val room = constraints.maxWidth - gapPx - glyph.width
                    val inRoom = wraps && room >= longestWord
                    // No room for its longest word beside the icon, but there is without it: the words say more than the symbol.
                    if (wraps && !inRoom && constraints.maxWidth >= longestWord) {
                        val alone = measurables[1].measure(free.copy(maxWidth = constraints.maxWidth))
                        val h = maxOf(glyph.height, alone.height)
                        return layout(alone.width, h) { alone.place(0, (h - alone.height) / 2) }
                    }
                    val text = measurables[1].measure(if (inRoom) free.copy(maxWidth = room) else free)
                    // Whole label or no label -- anything in between is a truncated word.
                    if (constraints.maxWidth < glyph.width + gapPx + text.width) {
                        val w = glyph.width.coerceAtMost(constraints.maxWidth)
                        // Height still accounts for the undrawn label.
                        val h = maxOf(glyph.height, text.height)
                        return layout(w, h) {
                            glyph.place((w - glyph.width) / 2, (h - glyph.height) / 2)
                        }
                    }
                    val w = glyph.width + gapPx + text.width
                    val h = maxOf(glyph.height, text.height)
                    return layout(w, h) {
                        glyph.place(0, (h - glyph.height) / 2)
                        text.place(glyph.width + gapPx, (h - text.height) / 2)
                    }
                }

                /** Glyph only: the smallest this content can be and still say something. */
                override fun IntrinsicMeasureScope.minIntrinsicWidth(
                    measurables: List<IntrinsicMeasurable>,
                    height: Int,
                ): Int = measurables[0].maxIntrinsicWidth(height)

                override fun IntrinsicMeasureScope.maxIntrinsicWidth(
                    measurables: List<IntrinsicMeasurable>,
                    height: Int,
                ): Int = measurables[0].maxIntrinsicWidth(height) +
                    gap.roundToPx() +
                    measurables[1].maxIntrinsicWidth(height)

                override fun IntrinsicMeasureScope.minIntrinsicHeight(
                    measurables: List<IntrinsicMeasurable>,
                    width: Int,
                ): Int = measurables.maxOf { it.minIntrinsicHeight(width) }

                override fun IntrinsicMeasureScope.maxIntrinsicHeight(
                    measurables: List<IntrinsicMeasurable>,
                    width: Int,
                ): Int = measurables.maxOf { it.maxIntrinsicHeight(width) }
            }
        },
    )
}

// --- Pebble (expandable, reorderable section) -----------------------------




/** The one label style every button uses. */
val ButtonLabelStyle: TextStyle
    @Composable get() = MaterialTheme.typography.titleMedium
