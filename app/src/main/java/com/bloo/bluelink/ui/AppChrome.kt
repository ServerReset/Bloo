package com.bloo.bluelink.ui

import com.bloo.uicommon.bounceSpring
import com.bloo.uicommon.IconBadge
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.PrimaryTextStyle
import kotlin.math.sin
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.coroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bloo.bluelink.data.SettingsStore
import kotlin.math.max
import kotlinx.coroutines.delay
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.LocalPowerPolicy
import com.bloo.uicommon.MotionMedium
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.GapBlock
import com.bloo.uicommon.content
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Shared app-wide chrome: the glass dialog shell and the animated aurora background. */

/**
 * The shared dialog shell: one elevated card per the M3 basic-dialog layout, not AlertDialog's slots, which render as
 * disconnected clipped boxes.
 */
@Composable
internal fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: @Composable ColumnScope.() -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
    // Optional leading icon in a 48dp primaryContainer circle; omitted entirely when null.
    icon: ImageVector? = null,
    // Optional trailing action in the title row (e.g. a delete button).
    titleTrailing: (@Composable () -> Unit)? = null,
) {
    val host = LocalDialogHost.current
    val card: @Composable () -> Unit = { DialogCard(icon, title, titleTrailing, text, buttons) }
    if (host != null) {
        // Drawn by the app's dialog layer (DialogMotion.kt): glass over the live app.
        val entry = remember { DialogEntry() }
        SideEffect {
            entry.onDismiss = onDismissRequest
            entry.content = card
        }
        DisposableEffect(entry) {
            host.entries.add(entry)
            onDispose { entry.leaving = true }
        }
        return
    }
    // No layer to draw into (a preview, a secondary window): an ordinary platform dialog.
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassSurface(
            shape = ExtraLargeShape,
            // Fills the screen: a small inset on a phone, a wider card on a tablet.
            modifier = Modifier.padding(horizontal = GapGroup).widthIn(max = 640.dp).fillMaxWidth(),
            tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
        ) { card() }
    }
}

/** One full-width button in a dialog's button stack: every dialog's buttons are these, one under the next. */
@Composable
internal fun DialogButton(
    label: String,
    onClick: () -> Unit,
    emphasis: ButtonEmphasis = ButtonEmphasis.Tonal,
    enabled: Boolean = true,
) {
    MorphTextButton(label, onClick = onClick, enabled = enabled, emphasis = emphasis, modifier = Modifier.fillMaxWidth())
}

/** The dialog's usual two buttons, stacked: the action (a Confirm button unless [confirmEmphasis] says otherwise) over its way out. */
@Composable
internal fun ConfirmCancelButtons(
    confirm: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    enabled: Boolean = true,
    confirmEmphasis: ButtonEmphasis = ButtonEmphasis.Confirm,
    cancel: String = "Cancel",
) {
    DialogButton(confirm, onConfirm, confirmEmphasis, enabled)
    DialogButton(cancel, onCancel)
}

/** The inside of every dialog: optional icon badge, title row, scrolling body, then the buttons. */
@Composable
private fun DialogCard(
    icon: ImageVector?,
    title: String,
    titleTrailing: (@Composable () -> Unit)?,
    text: @Composable ColumnScope.() -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // The card grows to fit, up to the screen; past that the body scrolls and shows a scrollbar.
    val screenHDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val bodyScroll = rememberScrollState()
    // Animating size so a body that changes grows or shrinks smoothly instead of snapping.
    Column(
        Modifier
            .animateContentSize(spring(dampingRatio = GentleDamping, stiffness = Spring.StiffnessMediumLow))
            .heightIn(max = (screenHDp * 0.9f))
            .padding(GapBlock),
    ) {
        if (icon != null) {
            IconBadge(icon, tint = scheme.onPrimaryContainer, containerColor = scheme.primaryContainer, size = 48.dp)
            Spacer(Modifier.height(GapSection))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RevealText(title, style = PrimaryTextStyle(), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (titleTrailing != null) {
                Spacer(Modifier.width(GapRow))
                titleTrailing()
            }
        }
        Spacer(Modifier.height(GapRow))
        Column(
            // fill = false: wrap the body while it fits, take only the leftover (and scroll) once capped.
            Modifier.weight(1f, fill = false).verticalScroll(bodyScroll).dialogScrollbar(bodyScroll),
            verticalArrangement = Arrangement.spacedBy(GapGroup),
            content = text,
        )
        Spacer(Modifier.height(GapSection))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapHairline), content = buttons)
    }
}

/** A thin scrollbar on a dialog body, shown only while there is more to scroll. */
@Composable
private fun Modifier.dialogScrollbar(state: ScrollState): Modifier {
    val thumb = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    return drawWithContent {
        drawContent()
        val max = state.maxValue
        if (max <= 0) return@drawWithContent
        val trackH = size.height
        val contentH = trackH + max
        val w = 4.dp.toPx()
        val thumbH = (trackH * (trackH / contentH)).coerceIn(24.dp.toPx().coerceAtMost(trackH), trackH)
        val y = (trackH - thumbH) * (state.value.toFloat() / max).coerceIn(0f, 1f)
        drawRoundRect(
            color = thumb,
            topLeft = Offset(size.width - w - 3.dp.toPx(), y),
            size = Size(w, thumbH),
            cornerRadius = CornerRadius(w / 2f),
        )
    }
}

/**
 * How far the lean must move before it is written: it is read in the draw phase, so each write repaints the backdrop.
 * This step is invisible but cuts ~120 repaints per swipe to ~20.
 */
internal const val AuroraLeanStep = 0.05f

/** How long with no touch before the ambient drift stops, sparing the idle phone the redraw. */
internal const val AmbientIdleMs = 8_000L
