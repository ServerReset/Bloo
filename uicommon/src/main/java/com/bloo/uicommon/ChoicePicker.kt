package com.bloo.uicommon

import com.bloo.uicommon.ListButton
import com.bloo.uicommon.SettingsCardShell
import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.PebbleShell
import com.bloo.uicommon.StaggeredRevealColumn
import com.bloo.uicommon.BodySmallText
import com.bloo.uicommon.RevealToggle
import com.bloo.uicommon.RowLabel
import com.bloo.uicommon.ToggleRow
import com.bloo.uicommon.SettingsCaption
import com.bloo.uicommon.entrance
import androidx.compose.ui.layout.onSizeChanged
import com.bloo.uicommon.GapHairline
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.uicommon.ButtonIcon
import com.bloo.uicommon.SecondaryTextStyle
import kotlin.math.max
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.ButtonTargetHeight
import com.bloo.uicommon.buttonContainer
import com.bloo.uicommon.ButtonLabelStyle
import com.bloo.uicommon.ButtonIconGap
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ChipPaddingH
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.GroupWeightProportional
import com.bloo.uicommon.MorphButton
import com.bloo.uicommon.TitleSubtitle
import com.bloo.uicommon.MorphSegmented
import com.bloo.uicommon.SegmentOption
import com.bloo.uicommon.content

@Composable
fun ChoicePicker(
    options: List<SegmentOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    trackHeight: Dp? = null,
) {
    // The room is read from the picker's own laid-out width, starting from the window's width less a card's insets, so the first frame
    // is nearly always right; BoxWithConstraints composed every picker's contents in a second, separate pass.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val windowWidth = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
    var measuredRoom by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val room = if (measuredRoom > 0) measuredRoom else (windowWidth - with(density) { PickerGuessInset.roundToPx() }).coerceAtLeast(1)
    androidx.compose.foundation.layout.Box(modifier.fillMaxWidth().onSizeChanged { if (it.width > 0) measuredRoom = it.width }) {
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val style = ButtonLabelStyle
        val fits = remember(options, room, style, density) {
            if (options.size > PICKER_MAX_SEGMENTS) return@remember false
            with(density) {
                // Each segment needs its label (semi-bold, as when chosen), its icon, and the margin either side; the track adds its
                // padding and the gaps between segments. Kept a little short of the room, so a fit is a comfortable one.
                val chosenStyle = style.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                var each = 0
                for (o in options) {
                    val label: Int = measurer.measure(o.label, chosenStyle).size.width
                    val icon: Int = if (o.icon != null) (16.dp + 6.dp).roundToPx() else 0
                    each += label + icon + 20.dp.roundToPx()
                }
                val chrome = 8.dp.roundToPx() + (options.size - 1) * 4.dp.roundToPx()
                (each + chrome).toFloat() <= room * PICKER_FILL
            }
        }
        if (fits) SegmentedTrack(options, selectedKey, onSelect, containerColor, trackHeight)
        else {
            Column(verticalArrangement = Arrangement.spacedBy(GapHairline)) {
                options.forEach { o -> ListButton(title = o.label, onClick = { if (o.key != selectedKey) onSelect(o.key) }, icon = o.icon, active = o.key == selectedKey, showCheck = true) }
            }
        }
    }
}
/** A first guess at the insets around a picker inside a settings card (page gutters, card and group padding), before it is measured. */
private val PickerGuessInset = 72.dp

/** More options than this never go side by side: past five, even short labels make a slider hard to hit. */
private const val PICKER_MAX_SEGMENTS = 5

/** How much of the width the labels may take for a slider (the rest is breathing room). */
private const val PICKER_FILL = 0.92f

@Composable
private fun SegmentedTrack(
    options: List<SegmentOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    containerColor: Color?,
    trackHeight: Dp?,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHaptics.current
    val scheme = MaterialTheme.colorScheme
    MorphSegmented(
        options = options,
        selectedKey = selectedKey,
        onSelect = onSelect,
        containerColor = containerColor ?: buttonContainer(),
        // The one button label style, so a picker matches the buttons beside it.
        textStyle = ButtonLabelStyle,
        onTick = { haptics?.tick() },
        modifier = modifier,
        trackHeight = trackHeight ?: (if (options.any { it.icon != null }) 48.dp else 44.dp),
        // Hairline rim like every other interactive surface.
        borderColor = scheme.outline.copy(alpha = com.bloo.uicommon.BlooAlpha.Hairline),
    )
}
