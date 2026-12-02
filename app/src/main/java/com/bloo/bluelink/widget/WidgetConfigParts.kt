package com.bloo.bluelink.widget

import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.IconBadge
import com.bloo.uicommon.segmentsOf
import com.bloo.bluelink.ui.rememberPhotoModel
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import coil.compose.AsyncImage
import com.bloo.bluelink.ui.ActionRow
import com.bloo.bluelink.ui.BlooTheme
import com.bloo.bluelink.ui.ScreenGutter
import com.bloo.bluelink.ui.SettingsCaption
import com.bloo.bluelink.ui.SettingsGroup
import com.bloo.bluelink.ui.SettingsSegmentedRow
import com.bloo.bluelink.ui.ToggleRow
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.SegmentOption
import com.bloo.bluelink.data.BootGate
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.bigValue
import com.bloo.bluelink.data.imageUrl
import kotlinx.coroutines.launch
import com.bloo.bluelink.suspendRunCatching
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.graphicsLayer

/** A note where a group's controls would be (no cars, or sealed): the app's standard group with one caption. */
@Composable
internal fun NoteGroup(text: String) = SettingsGroup { SettingsCaption(text, bottomGap = 0.dp) }

/** A car to show, as a card with its photo (or the palette when it has none); the chosen one is ringed. */
@Composable
internal fun CarCard(car: VehicleSnapshot, photoUrl: String?, selected: Boolean, onSelect: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val ring by animateColorAsState(if (selected) scheme.primary else Color.Transparent, label = "carRing")
    // Read in the layer, not here: the pick's bounce then redraws the card without recomposing it every frame.
    val lift = animateFloatAsState(if (selected) 1f else 0.94f, spring(dampingRatio = 0.6f), label = "carLift")
    Column(
        Modifier.width(150.dp).graphicsLayer { scaleX = lift.value; scaleY = lift.value }.clip(RoundedCornerShape(22.dp))
            .border(BorderStroke(2.dp, ring), RoundedCornerShape(22.dp))
            .background(if (selected) scheme.secondaryContainer else scheme.surfaceContainerHighest)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
    ) {
        Box(Modifier.fillMaxWidth().height(84.dp).background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary)))) {
            if (photoUrl != null) {
                AsyncImage(
                    model = rememberPhotoModel(photoUrl), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Filled.DirectionsCar, null,
                    tint = scheme.onPrimary.copy(alpha = 0.8f),
                    modifier = Modifier.size(36.dp).align(Alignment.Center),
                )
            }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            RevealText(car.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            RevealText(car.bigValue(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1)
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
    val shape = RoundedCornerShape(choice.stripShape.squareDp?.dp ?: 50.dp)
    Box(Modifier.fillMaxWidth().height(64.dp).clip(shape).background(scheme.surfaceContainerHigh)) {
        if (choice.photo && photoUrl != null) {
            AsyncImage(
                model = rememberPhotoModel(photoUrl),
                contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.fillMaxSize().background(scheme.surface.copy(alpha = 0.6f)))
        }
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                RevealText(car?.name ?: "Your car", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                RevealText(car?.bigValue() ?: "82%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            choice.stripControls.take(count).forEach { c ->
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(38.dp).clip(CircleShape).background(scheme.secondaryContainer), contentAlignment = Alignment.Center) {
                    Icon(stripControlIcon(c), null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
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
