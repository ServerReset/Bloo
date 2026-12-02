package com.bloo.bluelink.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.bloo.bluelink.MainActivity
import com.bloo.bluelink.R
import com.bloo.bluelink.data.BootGate
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.CarLabels
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.bigValue
import com.bloo.bluelink.data.chargingLabel
import com.bloo.bluelink.data.isStale
import com.bloo.bluelink.data.stateLineOrParked
import com.bloo.bluelink.data.updatedLabel
import com.bloo.uicommon.container
import com.bloo.bluelink.Shortcuts
import com.bloo.bluelink.data.BlooColors
import com.bloo.uicommon.content

/** The charge (or fuel) as a bar, with the charge limit's share in a lighter tone when it is known. */
@Composable
internal fun ChargeBar(car: VehicleSnapshot, tint: androidx.glance.unit.ColorProvider? = null) {
    val pct = car.percent ?: return
    androidx.glance.appwidget.LinearProgressIndicator(
        progress = (pct / 100f).coerceIn(0f, 1f),
        modifier = GlanceModifier.fillMaxWidth().height(WIDGET_BAR_DP.dp).cornerRadius((WIDGET_BAR_DP / 2).dp),
        color = tint ?: GlanceTheme.colors.primary,
        backgroundColor = GlanceTheme.colors.secondaryContainer,
    )
}

/** Small pills for the states worth a glance on a big widget: climate and charging. */
@Composable
internal fun StatusChips(car: VehicleSnapshot, maxChips: Int = 3) {
    val chips = buildList {
        car.climateOn?.let { add(com.bloo.bluelink.data.climateLabel(it) to it) }
        if (car.hasBattery) car.charging?.let { add(chargingLabel(it) to it) }
        car.chargeLimitPct?.let { add("Limit $it%" to false) }
    }.take(maxChips)
    if (chips.isEmpty()) return
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        chips.forEachIndexed { i, (text, on) ->
            if (i > 0) Spacer(GlanceModifier.width(6.dp))
            Box(
                GlanceModifier.height(WIDGET_CHIP_DP.dp)
                    .cornerRadius((WIDGET_CHIP_DP / 2).dp)
                    .background(if (on) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.secondaryContainer)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text, maxLines = 1,
                    style = TextStyle(
                        color = if (on) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSecondaryContainer,
                        fontSize = 12.sp, fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

/** The controls the widget offers for [car], in order, honouring its options: lock always, then climate, charge (a car with a battery) and lights, at most [max]. */
private fun widgetActions(car: VehicleSnapshot, opts: WidgetOptions, max: Int): List<String> =
    widgetActionKeys(opts.climate, opts.charge, opts.flash, car.hasBattery).take(max)

/** SIDE: the controls as a grid of circles beside the readout. */
@Composable
internal fun ControlGrid(car: VehicleSnapshot, pending: String?, armed: Boolean, opts: WidgetOptions, plan: WidgetPlan) {
    val actions = widgetActions(car, opts, plan.maxActions)
    val cols = plan.gridColumns.coerceAtLeast(1)
    Column(verticalAlignment = Alignment.CenterVertically) {
        actions.chunked(cols).forEachIndexed { r, rowActions ->
            if (r > 0) Spacer(GlanceModifier.height(WidgetGap))
            Row {
                rowActions.forEachIndexed { i, action ->
                    if (i > 0) Spacer(GlanceModifier.width(WidgetGap))
                    ActionButton(car, action, pending, armed, heightDp = plan.buttonHeightDp)
                }
            }
        }
    }
}

/** The line under the value: a failure note (in red) else the car's state line. */
@Composable
internal fun StatusText(car: VehicleSnapshot, note: String?, size: TextUnit, withLock: Boolean = true) {
    Text(
        note ?: car.stateLineOrParked(LocalWidgetMetric.current, withLock), maxLines = 1,
        style = TextStyle(
            color = if (note != null) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
            fontSize = size,
            fontWeight = FontWeight.Medium,
        ),
    )
}

// --- Header and controls -----------------------------------------------------------------------

@Composable
internal fun Header(car: VehicleSnapshot, showUpdated: Boolean, refresh: Boolean, pending: String?, nameSp: TextUnit = 15.sp) {
    val stale = car.isStale()
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(
            ImageProvider(R.drawable.ic_widget_car), null,
            modifier = GlanceModifier.size(16.dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
        )
        Spacer(GlanceModifier.width(6.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                car.name, maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = nameSp, fontWeight = FontWeight.Bold),
            )
            if (showUpdated) {
                car.updatedLabel()?.let { updated ->
                    Text(
                        updated, maxLines = 1,
                        style = TextStyle(color = if (stale) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                    )
                }
            }
        }
        if (refresh) RefreshButton(car, pending)
    }
}

/** A small refresh control in the header: re-fetches this car's status through the same runner. */
@Composable
private fun RefreshButton(car: VehicleSnapshot, pending: String?) {
    val busy = pending == "${car.vin}:${CarAction.REFRESH}"
    Box(
        modifier = GlanceModifier.size(32.dp).cornerRadius(16.dp).background(GlanceTheme.colors.secondaryContainer)
            .clickable(actionFor(car, CarAction.REFRESH, busy)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(R.drawable.ic_widget_refresh), "Refresh",
            modifier = GlanceModifier.size(18.dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondaryContainer),
        )
    }
}

/**
 * The controls, honouring the widget's options and the room available: at most [maxActions] of them,
 * left to right, so a narrow widget never pushes a button off the edge.
 */
@Composable
internal fun Actions(car: VehicleSnapshot, pending: String?, armed: Boolean, opts: WidgetOptions, maxActions: Int, heightDp: Float, gridColumns: Int = 0) {
    val actions = widgetActions(car, opts, maxActions)
    // The controls SHARE the row, each an equal slice: no empty run beside them, and every tap target is as
    // big as the widget allows (never under the 44dp the row is tall).
    if (gridColumns > 0) {
        // A narrow widget: the controls wrap into rows of [gridColumns], every cell an equal slice and a
        // lone last control taking its whole row.
        Column(GlanceModifier.fillMaxWidth()) {
            actions.chunked(gridColumns).forEachIndexed { r, rowActions ->
                if (r > 0) Spacer(GlanceModifier.height(WidgetGap))
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    rowActions.forEachIndexed { i, a ->
                        if (i > 0) Spacer(GlanceModifier.width(WidgetGap))
                        ActionButton(car, a, pending, armed, modifier = GlanceModifier.defaultWeight(), heightDp = heightDp)
                    }
                }
            }
        }
        return
    }
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        actions.forEachIndexed { i, a ->
            if (i > 0) Spacer(GlanceModifier.width(WidgetGap))
            ActionButton(car, a, pending, armed, modifier = GlanceModifier.defaultWeight(), heightDp = heightDp)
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
    car: VehicleSnapshot,
    action: String,
    pending: String?,
    armed: Boolean,
    /** A width from the row (an equal share); none = a circle. */
    modifier: GlanceModifier? = null,
    /** The control's height from the plan (taller on a taller widget). */
    heightDp: Float = 46f,
) {
    val busy = pending == "${car.vin}:$action"
    val locked = car.locked == true
    val active = when (action) {
        CarAction.TOGGLE_CLIMATE -> car.climateOn == true
        CarAction.TOGGLE_CHARGE -> car.charging == true
        else -> false
    }
    val icon = when (action) {
        CarAction.TOGGLE_LOCK -> if (locked) R.drawable.ic_widget_unlock else R.drawable.ic_widget_lock
        CarAction.TOGGLE_CLIMATE -> R.drawable.ic_widget_climate
        CarAction.FLASH_LIGHTS -> R.drawable.ic_widget_flash
        else -> R.drawable.ic_widget_bolt
    }
    // What a tap will DO, in the app's own words, for a screen reader ("Climate" alone doesn't say start or stop).
    val spoken = when (action) {
        CarAction.TOGGLE_LOCK -> if (locked) "Unlock" else "Lock"
        CarAction.TOGGLE_CLIMATE -> if (active) CarLabels.STOP_CLIMATE else CarLabels.START_CLIMATE
        CarAction.TOGGLE_CHARGE -> if (active) CarLabels.STOP_CHARGING else CarLabels.START_CHARGING
        CarAction.FLASH_LIGHTS -> CarLabels.FLASH_LIGHTS
        else -> action
    }
    // Armed is the pending UNLOCK: only the lock button is waiting on it.
    val armedHere = armed && action == CarAction.TOGGLE_LOCK
    val text = when {
        busy -> "..."
        armedHere -> "OK?"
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
            .clickable(actionFor(car, action, busy)),
        contentAlignment = Alignment.Center,
    ) {
        if (text == null) {
            Image(
                // Said aloud by a screen reader: the button's only content is this glyph.
                ImageProvider(icon), spoken,
                modifier = GlanceModifier.size(if (heightDp >= 56f) 26.dp else 22.dp),
                colorFilter = ColorFilter.tint(content),
            )
        } else {
            Text(text, maxLines = 1, style = TextStyle(color = content, fontSize = if (heightDp >= 56f) 16.sp else 14.sp, fontWeight = FontWeight.Bold))
        }
    }
}

/**
 * What a tap does: run the command, unless it is already busy, when it opens the app instead (so a
 * stuck command is one tap from the app rather than a dead button).
 */
@Composable
private fun actionFor(car: VehicleSnapshot, action: String, busy: Boolean): Action =
    if (busy) {
        actionStartActivity(Intent(androidx.glance.LocalContext.current, MainActivity::class.java))
    } else {
        actionRunCallback<CarActionCallback>(
            actionParametersOf(WidgetKeys.PARAM_VIN to car.vin, WidgetKeys.PARAM_ACTION to action),
        )
    }
