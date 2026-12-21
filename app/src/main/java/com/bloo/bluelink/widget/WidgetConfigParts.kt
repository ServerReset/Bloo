package com.bloo.bluelink.widget

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole


import com.bloo.uicommon.SettingsGroup



import com.bloo.uicommon.SettingsCaption

import com.bloo.uicommon.AppIcons
import com.bloo.bluelink.ui.rememberPhotoModel
import android.app.Activity
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import coil.compose.AsyncImage
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.bigValue
import kotlinx.coroutines.launch
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.graphicsLayer

/** A note where a group's controls would be (no cars, or sealed): the app's standard group with one caption. */
@Composable
internal fun NoteGroup(text: String) = SettingsGroup { SettingsCaption(text, bottomGap = com.bloo.uicommon.BlooSize.Zero) }

/** A car to show, as a card with its photo (or the palette when it has none); the chosen one is ringed. */
@Composable
internal fun CarCard(car: VehicleSnapshot, photoUrl: String?, selected: Boolean, onSelect: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val ring by animateColorAsState(if (selected) scheme.primary else Color.Transparent, label = "carRing")
    // Read in the layer, not here: the pick's bounce then redraws the card without recomposing it every frame.
    val lift = animateFloatAsState(if (selected) 1f else com.bloo.uicommon.MotionSelectRestScale, spring(dampingRatio = com.bloo.uicommon.BounceDamping), label = "carLift")
    Column(
        Modifier.width(com.bloo.uicommon.BlooSize.WidgetPreviewWidth).graphicsLayer { scaleX = lift.value; scaleY = lift.value }.clip(RoundedCornerShape(com.bloo.uicommon.BlooShape.WidgetPreview))
            .border(BorderStroke(com.bloo.uicommon.BlooSize.RingStroke, ring), RoundedCornerShape(com.bloo.uicommon.BlooShape.WidgetPreview))
            .background(if (selected) scheme.secondaryContainer else scheme.surfaceContainerHighest)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
    ) {
        Box(Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.Control).background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary)))) {
            if (photoUrl != null) {
                AsyncImage(
                    model = rememberPhotoModel(photoUrl), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                com.bloo.uicommon.BlooIcon(Icons.Filled.DirectionsCar, modifier = Modifier.align(Alignment.Center), size = com.bloo.uicommon.IconSize.Hero, tint = scheme.onPrimary.copy(alpha = com.bloo.uicommon.BlooAlpha.IconOnFill))
            }
        }
        Column(Modifier.padding(horizontal = com.bloo.uicommon.BlooSize.MicroGap12, vertical = com.bloo.uicommon.BlooSize.MicroGap10)) {
            DsText(car.name, role = DsTextRole.WidgetTitle, weight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            DsText(car.bigValue(), role = DsTextRole.WidgetCaption, color = scheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

internal fun stripControlIcon(c: StripControl) = when (c) {
    StripControl.LOCK -> Icons.Filled.Lock
    StripControl.CLIMATE -> Icons.Filled.AcUnit
    StripControl.CHARGE -> Icons.Filled.Bolt
    StripControl.FLASH -> AppIcons.Flash
}

/** The strip as the settings draw it: its shape, photo and the first [count] chosen buttons, as the real strip would keep them. */
@Composable
internal fun StripPreview(car: VehicleSnapshot?, photoUrl: String?, choice: Choice, count: Int) {
    val scheme = MaterialTheme.colorScheme
    val shape = choice.stripShape.squareDp?.let { RoundedCornerShape(it.dp) } ?: RoundedCornerShape(percent = com.bloo.uicommon.PillCornerPercent.toInt())
    Box(Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.StripPreview).clip(shape).background(scheme.surfaceContainerHigh)) {
        if (choice.photo && photoUrl != null) {
            AsyncImage(
                model = rememberPhotoModel(photoUrl),
                contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(scheme.surface.copy(alpha = com.bloo.uicommon.BlooAlpha.PhotoDim)))
        }
        Row(Modifier.fillMaxSize().padding(horizontal = com.bloo.uicommon.BlooSize.MicroGap18), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                DsText(car?.name ?: com.bloo.bluelink.ui.strings.LocalBlooStrings.current.yourCar, role = DsTextRole.WidgetLabel, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                DsText(car?.bigValue() ?: "82%", role = DsTextRole.WidgetValue, weight = FontWeight.Bold, maxLines = 1)
            }
            choice.stripControls.take(count).forEach { c ->
                Spacer(Modifier.width(com.bloo.uicommon.BlooSize.MicroGap8))
                Box(Modifier.size(com.bloo.uicommon.BlooSize.StripControlDisc).clip(CircleShape).background(scheme.secondaryContainer), contentAlignment = Alignment.Center) {
                    com.bloo.uicommon.BlooIcon(stripControlIcon(c), size = com.bloo.uicommon.IconSize.Row, tint = scheme.onSecondaryContainer)
                }
            }
        }
    }
}

internal fun saveAndFinish(
    context: Context,
    scope: kotlinx.coroutines.CoroutineScope,
    widgetId: Int,
    choice: Choice,
    finish: (Int) -> Unit,
) {
    scope.launch {
        // The widget may not be bound yet (its first add). Either way the launcher places it; on a failure it
        // simply uses its defaults, so never block finishing on the write.
        runCatching {
            val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(widgetId)
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { p ->
                p.toMutablePreferences().also { m ->
                    m.remove(WidgetKeys.VIN)
                    choice.vin?.let { m[WidgetKeys.VIN] = it }
                    m[WidgetKeys.SHOW_CLIMATE] = choice.climate
                    m[WidgetKeys.SHOW_CHARGE] = choice.charge
                    m[WidgetKeys.SHOW_FLASH] = choice.flash
                    m[WidgetKeys.SHOW_REFRESH] = choice.refresh
                    m[WidgetKeys.COMPACT] = choice.compact
                    m[WidgetKeys.SHOW_PHOTO] = choice.photo
                    m[WidgetKeys.PHOTO_BLUR] = choice.blur
                    m[WidgetKeys.SHOW_EXTRAS] = choice.extras
                    m[WidgetKeys.CORNER] = choice.corner.ordinal
                    m[WidgetKeys.TEXT_SIZE] = choice.textSize.ordinal
                    m[WidgetKeys.LEVEL_TINT] = choice.levelTint
                    m[WidgetKeys.STRIP_SHAPE] = choice.stripShape.ordinal
                    m[WidgetKeys.STRIP_CONTROLS] = StripControl.encode(choice.stripControls)
                }
            }
            // The strip shares this screen: redraw whichever widget this id belongs to.
            if (GlanceAppWidgetManager(context).getGlanceIds(BlooStripWidget::class.java).contains(glanceId)) {
                BlooStripWidget().update(context, glanceId)
            } else {
                BlooWidget().update(context, glanceId)
            }
        }
        finish(Activity.RESULT_OK)
    }
}
