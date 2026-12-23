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
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.Shortcuts
import com.bloo.bluelink.data.BlooColors
import com.bloo.uicommon.content

/**
 * The widget's per-instance options, chosen on the configuration screen and stored in the widget's
 * own Glance state. Everything defaults to on/shown, so a widget placed without configuring still
 * does the useful thing.
 */
internal data class WidgetOptions(
    val climate: Boolean,
    val charge: Boolean,
    val flash: Boolean,
    val refresh: Boolean,
    val compact: Boolean,
    val photo: Boolean,
    val blur: Int,
    val extras: Boolean,
    val corner: WidgetCorner,
    val textSize: WidgetTextSize,
    val levelTint: Boolean,
) {
    companion object {
        fun of(prefs: Preferences) = WidgetOptions(
            climate = prefs[WidgetKeys.SHOW_CLIMATE] ?: true,
            charge = prefs[WidgetKeys.SHOW_CHARGE] ?: true,
            flash = prefs[WidgetKeys.SHOW_FLASH] ?: true,
            refresh = prefs[WidgetKeys.SHOW_REFRESH] ?: true,
            compact = prefs[WidgetKeys.COMPACT] ?: false,
            photo = prefs[WidgetKeys.SHOW_PHOTO] ?: true,
            blur = prefs[WidgetKeys.PHOTO_BLUR] ?: WidgetPhoto.BLUR_MEDIUM,
            extras = prefs[WidgetKeys.SHOW_EXTRAS] ?: true,
            corner = WidgetCorner.entries.getOrElse(prefs[WidgetKeys.CORNER] ?: WidgetCorner.MEDIUM.ordinal) { WidgetCorner.MEDIUM },
            textSize = WidgetTextSize.entries.getOrElse(prefs[WidgetKeys.TEXT_SIZE] ?: WidgetTextSize.NORMAL.ordinal) { WidgetTextSize.NORMAL },
            levelTint = prefs[WidgetKeys.LEVEL_TINT] ?: false,
        )
    }
}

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
    val car = if (data.sealed) null else {
        // This widget's own car, else the app's selected one (same car as the app and tile), else the first.
        data.cars.firstOrNull { it.vin == prefs[WidgetKeys.VIN] }
            ?: data.cars.firstOrNull { it.vin == data.selectedVin }
            ?: data.cars.firstOrNull()
    }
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
        WidgetPhotoLayer(car, opts)
        val root = GlanceModifier.fillMaxSize().padding(pad)
        val strings = LocalWidgetStrings.current
        if (data.sealed) {
            Message(root, strings.widgetOpenToSignIn, strings.widgetRestartedDetail)
        } else if (car == null) {
            Message(root, strings.widgetNoCarYet, strings.widgetOpenToAddOne)
        } else {
            val pending = prefs[WidgetKeys.PENDING]
            val now = System.currentTimeMillis()
            val armed = prefs.unlockArmedFor(car.vin, now)
            val note = prefs.freshNote(now)
            AdaptiveBody(root, car, pending, armed, note, opts)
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
private fun AdaptiveBody(root: GlanceModifier, car: VehicleSnapshot, pending: String?, armed: Boolean, note: String?, opts: WidgetOptions) {
    val strings = LocalWidgetStrings.current
    val size = LocalSize.current
    val context = androidx.glance.LocalContext.current
    val actionCount = widgetActionKeys(opts.climate, opts.charge, opts.flash, car.hasBattery).size
    val plan = planWidget(
        widthDp = size.width.value,
        heightDp = size.height.value,
        fontScale = context.resources.configuration.fontScale * opts.textSize.scale,
        compact = opts.compact,
        valueChars = car.localizedBigValue(strings).length,
        actionCount = actionCount,
        refreshButton = opts.refresh,
    )
    // The wearer's text size multiplies every size the plan chose; the plan was budgeted with it, so it still fits.
    val us = opts.textSize.scale
    val levelColor = if (opts.levelTint && car.percent != null) levelTint(car) else null
    val valueStyle = TextStyle(color = levelColor ?: GlanceTheme.colors.onSurface, fontSize = (plan.valueSp * us).sp, fontWeight = FontWeight.Bold)

    when (plan.arrangement) {
        WidgetArrangement.MINIMAL -> Column(root) {
            Header(car, showUpdated = false, refresh = plan.refresh, pending = pending, nameSp = (plan.nameSp * us).sp, updatedSp = (com.bloo.uicommon.BlooWidgetText.Updated * us).sp)
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(car.localizedBigValue(strings), maxLines = 1, modifier = GlanceModifier.defaultWeight(), style = valueStyle)
                ActionButton(car, CarAction.TOGGLE_LOCK, pending, armed, heightDp = plan.buttonHeightDp)
            }
        }
        WidgetArrangement.SIDE -> Row(root, verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
                Header(car, showUpdated = plan.showUpdated, refresh = plan.refresh, pending = pending, nameSp = (plan.nameSp * us).sp, updatedSp = (com.bloo.uicommon.BlooWidgetText.Updated * us).sp)
                Spacer(GlanceModifier.defaultWeight())
                Text(car.localizedBigValue(strings), maxLines = 1, style = valueStyle)
                if (plan.showStatus) StatusText(car, note, (plan.statusSp * us).sp, withLock = !plan.statusWithoutLock)
            }
            Spacer(GlanceModifier.width(com.bloo.uicommon.BlooSize.MicroGap12))
            ControlGrid(car, pending, armed, opts, plan)
        }
        WidgetArrangement.STACK -> Box(root) {
            Column(GlanceModifier.fillMaxSize()) {
                Header(car, showUpdated = plan.showUpdated, refresh = plan.refresh, pending = pending, nameSp = (plan.nameSp * us).sp, updatedSp = (com.bloo.uicommon.BlooWidgetText.Updated * us).sp)
                // What the plan left over is one fixed gap above the value.
                Spacer(GlanceModifier.height((plan.spareDp / 2f).dp))
                Text(car.localizedBigValue(strings), maxLines = 1, style = valueStyle)
                if (plan.showStatus) StatusText(car, note, (plan.statusSp * us).sp, withLock = !plan.statusWithoutLock)
                if (plan.showDetails) {
                    car.detailLine(LocalWidgetMetric.current, strings)?.let { line ->
                        Spacer(GlanceModifier.height(com.bloo.uicommon.BlooSize.MicroGap4))
                        Text(line, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = (plan.detailSp * us).sp))
                    }
                }
                if (plan.showBar && opts.extras) {
                    Spacer(GlanceModifier.height(com.bloo.uicommon.BlooSize.WidgetGap * 2))
                    ChargeBar(car, levelColor)
                }
                if (plan.showChips && opts.extras) {
                    Spacer(GlanceModifier.height(com.bloo.uicommon.BlooSize.WidgetGap))
                    StatusChips(car, plan.maxChips)
                }
            }
            // The controls sit on their own layer pinned to the bottom, so the readout can never push them off.
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.Bottom) {
                Actions(car, pending, armed, opts, maxActions = plan.maxActions, heightDp = plan.buttonHeightDp, gridColumns = plan.gridColumns)
            }
        }
    }
}

/** The gap between the widget's controls and lines (its padding is [widgetPad]). */

// --- The car's words ---------------------------------------------------------------------------

/** The detail line the roomiest layouts show: charge limit, odometer, service - whichever exist. */
internal fun VehicleSnapshot.detailLine(metric: Boolean = false, strings: com.bloo.bluelink.ui.strings.BlooStrings = com.bloo.bluelink.ui.strings.StringsEn): String? = listOfNotNull(
    chargeLimitPct?.let { strings.widgetDetailLimitTpl.replace("%1\$s", it.toString()) },
    odometer?.takeIf { it.isNotBlank() }?.let { strings.widgetDetailOdoTpl.replace("%1\$s", it) },
    lastServiceMiles?.let { strings.widgetDetailServiceTpl.replace("%1\$s", com.bloo.bluelink.data.formatDistance(it, metric)) },
).joinToString("   ·   ").ifBlank { null }

/** The value's and the bar's colour by level (red low, amber, green, blue charging), shared with the watch. */
internal fun levelTint(car: VehicleSnapshot): androidx.glance.unit.ColorProvider =
    androidx.glance.unit.ColorProvider(
        androidx.compose.ui.graphics.Color(BlooColors.levelColor(car.percent, car.charging == true, 0xFF888888.toInt())),
    )

/** The intent a tap on the widget fires: the app on the widget's car, exactly as a notification or launcher shortcut opens it. */
internal fun openCarIntent(context: Context, vin: String?): Intent = Shortcuts.openCardIntent(context, vin)
