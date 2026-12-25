package com.bloo.bluelink.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.bloo.bluelink.R
import com.bloo.bluelink.Shortcuts
import com.bloo.bluelink.data.BlooColors
import com.bloo.uicommon.content

/**
 * The homescreen widget: one car's charge, range and lock at a glance, with lock, climate, charge,
 * flash and refresh controls. Material You colours, every size from 2x2 to 5x5 (the content adapts
 * to the span rather than overflowing it -- see [AdaptiveBody]), per-widget options, and a sealed
 * state that shows no car data until the app is signed in after a restart.
 */
class BlooWidget : BlooGlanceWidget() {
    @Composable
    override fun Content(data: WidgetCars) = WidgetContent(data)
}

@Composable
private fun WidgetContent(data: WidgetCars) {
    val prefs = currentState<Preferences>()
    val context = androidx.glance.LocalContext.current
    val opts = WidgetOptions.of(prefs)
    val strings = LocalWidgetStrings.current
    val model = widgetModel(data, opts, prefs, strings, updatedLabel = { widgetUpdatedLabel(context, it, strings) })
    val car = model as? WidgetModel.Car
    // Tapping the widget opens the app on THIS car, not just the app.
    val open = actionStartActivity(openCarIntent(context, car?.vin))
    val pad = widgetPad(opts.compact).dp
    Box(
        GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(opts.corner.dp.dp).clickable(open),
    ) {
        // The car, faint, under everything: the photo covers it when there is one, and a
        // photo-less widget is then not an empty middle.
        Image(
            provider = ImageProvider(R.drawable.ic_widget_car_faint),
            contentDescription = null,
            modifier = GlanceModifier.fillMaxSize().padding(com.bloo.uicommon.GapHero),
            colorFilter = androidx.glance.ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
        )
        WidgetPhotoLayer(car?.vin, opts)
        val root = GlanceModifier.fillMaxSize().padding(pad)
        when (model) {
            WidgetModel.Sealed -> Message(root, strings.widgetOpenToSignIn, strings.widgetRestartedDetail)
            WidgetModel.NoCar -> Message(root, strings.widgetNoCarYet, strings.widgetOpenToAddOne)
            is WidgetModel.Car -> AdaptiveBody(root, model, opts)
        }
    }
}

/** The veil over a photo background: light enough to keep the car visible, firm enough for the text. */
internal val PhotoVeilDay = androidx.compose.ui.graphics.Color(com.bloo.bluelink.data.BlooColors.widgetVeilDay)

internal val PhotoVeilNight = androidx.compose.ui.graphics.Color(com.bloo.bluelink.data.BlooColors.widgetVeilNight)

@Composable
private fun Message(root: GlanceModifier, title: String, detail: String) {
    Column(root, verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            ImageProvider(R.drawable.ic_widget_car), null,
            modifier = GlanceModifier.size(com.bloo.uicommon.BlooSize.WidgetGlyphLarge),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.primary),
        )
        Spacer(GlanceModifier.height(com.bloo.uicommon.BlooSize.MicroGap6))
        Text(title, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = com.bloo.uicommon.BlooWidgetText.Title.sp, fontWeight = FontWeight.Bold))
        Text(detail, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = com.bloo.uicommon.BlooWidgetText.Detail.sp))
    }
}

/**
 * ONE body that adapts to the widget's real size: [planWidget] budgets every line against the actual height
 * (in the user's font scale) so nothing is cut off, drops the least important lines first, and gives the big
 * value whatever height is left so no size sits half empty. A widget too short for a control row puts the
 * value and the lock side by side.
 */
@Composable
private fun AdaptiveBody(root: GlanceModifier, car: WidgetModel.Car, opts: WidgetOptions) {
    val size = LocalSize.current
    val context = androidx.glance.LocalContext.current
    val plan = planWidget(
        widthDp = size.width.value,
        heightDp = size.height.value,
        fontScale = context.resources.configuration.fontScale * opts.textSize.scale,
        compact = opts.compact,
        valueChars = car.value.length,
        actionCount = car.controls.size,
        refreshButton = opts.refresh,
    )
    // The wearer's text size multiplies every size the plan chose; the plan was budgeted with it, so it still fits.
    val us = opts.textSize.scale
    val levelColor = car.levelArgb?.let { ColorProvider(androidx.compose.ui.graphics.Color(it)) }
    val valueStyle = TextStyle(color = levelColor ?: GlanceTheme.colors.onSurface, fontSize = (plan.valueSp * us).sp, fontWeight = FontWeight.Bold)

    when (plan.arrangement) {
        WidgetArrangement.MINIMAL -> Column(root) {
            Header(car, showUpdated = false, refresh = plan.refresh, nameSp = (plan.nameSp * us).sp, updatedSp = (com.bloo.uicommon.BlooWidgetText.Updated * us).sp)
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(car.value, maxLines = 1, modifier = GlanceModifier.defaultWeight(), style = valueStyle)
                ActionButton(car.vin, car.controls.first(), heightDp = plan.buttonHeightDp)
            }
        }
        WidgetArrangement.SIDE -> Row(root, verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
                Header(car, showUpdated = plan.showUpdated, refresh = plan.refresh, nameSp = (plan.nameSp * us).sp, updatedSp = (com.bloo.uicommon.BlooWidgetText.Updated * us).sp)
                Spacer(GlanceModifier.defaultWeight())
                Text(car.value, maxLines = 1, style = valueStyle)
                if (plan.showStatus) StatusText(car, (plan.statusSp * us).sp, withLock = !plan.statusWithoutLock)
            }
            Spacer(GlanceModifier.width(com.bloo.uicommon.BlooSize.MicroGap12))
            ControlGrid(car, plan)
        }
        WidgetArrangement.STACK -> Box(root) {
            Column(GlanceModifier.fillMaxSize()) {
                Header(car, showUpdated = plan.showUpdated, refresh = plan.refresh, nameSp = (plan.nameSp * us).sp, updatedSp = (com.bloo.uicommon.BlooWidgetText.Updated * us).sp)
                // What the plan left over is one fixed gap above the value.
                Spacer(GlanceModifier.height((plan.spareDp / 2f).dp))
                Text(car.value, maxLines = 1, style = valueStyle)
                if (plan.showStatus) StatusText(car, (plan.statusSp * us).sp, withLock = !plan.statusWithoutLock)
                if (plan.showDetails) {
                    car.detailLine?.let { line ->
                        Spacer(GlanceModifier.height(com.bloo.uicommon.BlooSize.MicroGap4))
                        Text(line, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = (plan.detailSp * us).sp))
                    }
                }
                if (plan.showBar && opts.extras) {
                    Spacer(GlanceModifier.height(com.bloo.uicommon.BlooSize.WidgetGap * 2))
                    ChargeBar(car.percent, levelColor)
                }
                if (plan.showChips && opts.extras) {
                    Spacer(GlanceModifier.height(com.bloo.uicommon.BlooSize.WidgetGap))
                    StatusChips(car.chips, plan.maxChips)
                }
            }
            // The controls sit on their own layer pinned to the bottom, so the readout can never push them off.
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.Bottom) {
                Actions(car, maxActions = plan.maxActions, heightDp = plan.buttonHeightDp, gridColumns = plan.gridColumns)
            }
        }
    }
}

/** The gap between the widget's controls and lines (its padding is [widgetPad]). */

/** The intent a tap on the widget fires: the app on the widget's car, exactly as a notification or launcher shortcut opens it. */
internal fun openCarIntent(context: Context, vin: String?): Intent = Shortcuts.openCardIntent(context, vin)
