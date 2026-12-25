package com.bloo.bluelink.widget

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.bloo.bluelink.MainActivity
import com.bloo.bluelink.R
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.CarLabels
import com.bloo.uicommon.container
import com.bloo.uicommon.content

/** The charge (or fuel) as a bar, with the charge limit's share in a lighter tone when it is known. */
@Composable
internal fun ChargeBar(percent: Int?, tint: androidx.glance.unit.ColorProvider? = null) {
    val pct = percent ?: return
    androidx.glance.appwidget.LinearProgressIndicator(
        progress = (pct / 100f).coerceIn(0f, 1f),
        modifier = GlanceModifier.fillMaxWidth().height(WIDGET_BAR_DP.dp).cornerRadius((WIDGET_BAR_DP / 2).dp),
        color = tint ?: GlanceTheme.colors.primary,
        backgroundColor = GlanceTheme.colors.secondaryContainer,
    )
}

/** Small pills for the states worth a glance on a big widget: climate and charging. */
@Composable
internal fun StatusChips(all: List<WidgetChip>, maxChips: Int = 3) {
    val chips = all.take(maxChips)
    if (chips.isEmpty()) return
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        chips.forEachIndexed { i, (text, on) ->
            if (i > 0) Spacer(GlanceModifier.width(com.bloo.uicommon.BlooSize.MicroGap6))
            Box(
                GlanceModifier.height(WIDGET_CHIP_DP.dp)
                    .cornerRadius((WIDGET_CHIP_DP / 2).dp)
                    .background(if (on) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.secondaryContainer)
                    .padding(horizontal = com.bloo.uicommon.BlooSize.MicroGap12),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text, maxLines = 1,
                    style = TextStyle(
                        color = if (on) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSecondaryContainer,
                        fontSize = com.bloo.uicommon.BlooWidgetText.Chip.sp, fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

/** SIDE: the controls as a grid of circles beside the readout. */
@Composable
internal fun ControlGrid(car: WidgetModel.Car, plan: WidgetPlan) {
    val actions = car.controls.take(plan.maxActions)
    val cols = plan.gridColumns.coerceAtLeast(1)
    Column(verticalAlignment = Alignment.CenterVertically) {
        actions.chunked(cols).forEachIndexed { r, rowActions ->
            if (r > 0) Spacer(GlanceModifier.height(com.bloo.uicommon.BlooSize.WidgetGap))
            Row {
                rowActions.forEachIndexed { i, action ->
                    if (i > 0) Spacer(GlanceModifier.width(com.bloo.uicommon.BlooSize.WidgetGap))
                    ActionButton(car.vin, action, heightDp = plan.buttonHeightDp)
                }
            }
        }
    }
}

/** The line under the value: a failure note (in red) else the car's state line. */
@Composable
internal fun StatusText(car: WidgetModel.Car, size: TextUnit, withLock: Boolean = true) {
    val note = car.note
    Text(
        note ?: if (withLock) car.stateLine else car.stateLineNoLock, maxLines = 1,
        style = TextStyle(
            color = if (note != null) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
            fontSize = size,
            fontWeight = FontWeight.Medium,
        ),
    )
}

// --- Header and controls -----------------------------------------------------------------------

@Composable
internal fun Header(car: WidgetModel.Car, showUpdated: Boolean, refresh: Boolean, nameSp: TextUnit = com.bloo.uicommon.BlooWidgetText.Title.sp, updatedSp: TextUnit = com.bloo.uicommon.BlooWidgetText.Updated.sp) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(
            ImageProvider(R.drawable.ic_widget_car), null,
            modifier = GlanceModifier.size(com.bloo.uicommon.BlooSize.WidgetGlyphSmall),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
        )
        Spacer(GlanceModifier.width(com.bloo.uicommon.BlooSize.MicroGap6))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                car.name, maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = nameSp, fontWeight = FontWeight.Bold),
            )
            if (showUpdated) {
                car.updated?.let { updated ->
                    Text(
                        updated, maxLines = 1,
                        style = TextStyle(color = if (car.stale) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant, fontSize = updatedSp),
                    )
                }
            }
        }
        if (refresh) RefreshButton(car.vin, car.refreshBusy)
    }
}

/** A small refresh control in the header: re-fetches this car's status through the same runner. */
@Composable
private fun RefreshButton(vin: String, busy: Boolean) {
    Box(
        modifier = GlanceModifier.size(com.bloo.uicommon.BlooSize.WidgetButtonDisc).cornerRadius(com.bloo.uicommon.BlooShape.Radius).background(GlanceTheme.colors.secondaryContainer)
            .clickable(actionFor(vin, WidgetControl(CarAction.REFRESH, active = false, locked = false, busy = busy, armed = false))),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(R.drawable.ic_widget_refresh), "Refresh",
            modifier = GlanceModifier.size(com.bloo.uicommon.BlooSize.WidgetButtonGlyph),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondaryContainer),
        )
    }
}

/**
 * The controls, honouring the widget's options and the room available: at most [maxActions] of them,
 * left to right, so a narrow widget never pushes a button off the edge.
 */
@Composable
internal fun Actions(car: WidgetModel.Car, maxActions: Int, heightDp: Float, gridColumns: Int = 0) {
    val actions = car.controls.take(maxActions)
    // The controls SHARE the row, each an equal slice: no empty run beside them, and every tap target is as
    // big as the widget allows (never under the 44dp the row is tall).
    if (gridColumns > 0) {
        // A narrow widget: the controls wrap into rows of [gridColumns], every cell an equal slice and a
        // lone last control taking its whole row.
        Column(GlanceModifier.fillMaxWidth()) {
            actions.chunked(gridColumns).forEachIndexed { r, rowActions ->
                if (r > 0) Spacer(GlanceModifier.height(com.bloo.uicommon.BlooSize.WidgetGap))
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    rowActions.forEachIndexed { i, a ->
                        if (i > 0) Spacer(GlanceModifier.width(com.bloo.uicommon.BlooSize.WidgetGap))
                        ActionButton(car.vin, a, modifier = GlanceModifier.defaultWeight(), heightDp = heightDp)
                    }
                }
            }
        }
        return
    }
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        actions.forEachIndexed { i, a ->
            if (i > 0) Spacer(GlanceModifier.width(com.bloo.uicommon.BlooSize.WidgetGap))
            ActionButton(car.vin, a, modifier = GlanceModifier.defaultWeight(), heightDp = heightDp)
        }
    }
}

/**
 * THE widget control: one button for every size and layout. Left to size itself it is a circle of [heightDp]; given a
 * [modifier] with a width (an equal share of its row or grid cell) it flexes into a pill that fills it, so one shape
 * serves a single row, a grid, a skinny column and the round buttons beside the readout. It always shows an icon (the
 * car's CURRENT state: a lock closed or open, climate and charge lit when on), ignores taps while its command is in
 * flight, and for an Unlock asks "OK?" first.
 */
@Composable
internal fun ActionButton(
    vin: String,
    control: WidgetControl,
    /** A width from the row (an equal share); none = a circle. */
    modifier: GlanceModifier? = null,
    /** The control's height from the plan (taller on a taller widget). */
    heightDp: Float = 46f,
) {
    val action = control.action
    val busy = control.busy
    val locked = control.locked
    val active = control.active
    val icon = when (action) {
        CarAction.TOGGLE_LOCK -> if (locked) R.drawable.ic_widget_unlock else R.drawable.ic_widget_lock
        CarAction.TOGGLE_CLIMATE -> R.drawable.ic_widget_climate
        CarAction.FLASH_LIGHTS -> R.drawable.ic_widget_flash
        else -> R.drawable.ic_widget_bolt
    }
    // What a tap will DO, in the app's own words, for a screen reader ("Climate" alone doesn't say start or stop).
    val ws = LocalWidgetStrings.current
    val spoken = when (action) {
        CarAction.TOGGLE_LOCK -> if (locked) ws.unlockAction else ws.lockAction
        CarAction.TOGGLE_CLIMATE -> if (active) ws.stopClimate else ws.cmdStartClimate
        CarAction.TOGGLE_CHARGE -> if (active) ws.cmdStopCharging else ws.cmdStartCharging
        CarAction.FLASH_LIGHTS -> ws.flashLightsDesc
        else -> action
    }
    val armedHere = control.armed
    val text = when {
        busy -> "..."
        armedHere -> ws.armedOkWord
        else -> null
    }
    val lit = active || armedHere
    val container: ColorProvider = if (lit) GlanceTheme.colors.primary else GlanceTheme.colors.secondaryContainer
    val content: ColorProvider = if (lit) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSecondaryContainer
    val h = heightDp.dp
    Box(
        modifier = (modifier ?: GlanceModifier.width(h))
            .height(h)
            .background(container)
            .cornerRadius(h / 2)
            .clickable(actionFor(vin, control)),
        contentAlignment = Alignment.Center,
    ) {
        if (text == null) {
            Image(
                // Said aloud by a screen reader: the button's only content is this glyph.
                ImageProvider(icon), spoken,
                modifier = GlanceModifier.size(if (heightDp >= 56f) com.bloo.uicommon.BlooSize.WidgetStripGlyphLarge else com.bloo.uicommon.BlooSize.WidgetStripGlyphSmall),
                colorFilter = ColorFilter.tint(content),
            )
        } else {
            Text(text, maxLines = 1, style = TextStyle(color = content, fontSize = if (heightDp >= 56f) com.bloo.uicommon.BlooWidgetText.ValueLarge.sp else com.bloo.uicommon.BlooWidgetText.ValueSmall.sp, fontWeight = FontWeight.Bold))
        }
    }
}

/**
 * What a tap does: run the command, or ask for authentication first. While it is already busy it opens the app instead (so a
 * stuck command is one tap from the app rather than a dead button).
 */
@Composable
private fun actionFor(vin: String, control: WidgetControl): Action {
    val context = androidx.glance.LocalContext.current
    return when {
        control.busy -> actionStartActivity(Intent(context, MainActivity::class.java))
        control.needsAuth -> {
            val id = androidx.glance.appwidget.GlanceAppWidgetManager(context).getAppWidgetId(androidx.glance.LocalGlanceId.current)
            actionStartActivity(WidgetAuthActivity.intent(context, id, vin, control.action))
        }
        else -> actionRunCallback<CarActionCallback>(
            actionParametersOf(WidgetKeys.PARAM_VIN to vin, WidgetKeys.PARAM_ACTION to control.action),
        )
    }
}
