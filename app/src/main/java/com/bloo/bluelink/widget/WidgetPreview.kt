package com.bloo.bluelink.widget

import com.bloo.uicommon.DsText


import com.bloo.uicommon.AppIcons
import com.bloo.bluelink.ui.rememberPhotoModel
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.bloo.bluelink.data.BlooColors
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.bigValue
import com.bloo.uicommon.ExpressiveShapes

/** The widget sizes the settings preview can show: launcher cells as the widget sees them (110dp is 2 cells). */
internal enum class PreviewSize(val label: String, val width: Dp, val height: Dp) {
    SMALL("Small", com.bloo.uicommon.BlooSize.WidgetPreviewSmall, com.bloo.uicommon.BlooSize.WidgetPreviewSmall),
    TALL("Tall", com.bloo.uicommon.BlooSize.WidgetPreviewSmall, com.bloo.uicommon.BlooSize.WidgetPreviewTall),
    WIDE("Wide", com.bloo.uicommon.BlooSize.WidgetPreviewTall, com.bloo.uicommon.BlooSize.WidgetPreviewSmall),
    LARGE("Large", com.bloo.uicommon.BlooSize.WidgetPreviewTall, com.bloo.uicommon.BlooSize.WidgetPreviewTall),
    // The widget's real maximum since it was freed of the 320dp cap: a tablet or foldable span.
    HUGE("Huge", com.bloo.uicommon.BlooSize.WidgetPreviewHuge, com.bloo.uicommon.BlooSize.WidgetPreviewHuge),
}

/**
 * The widget as it will look at [size], drawn with ordinary Compose so it changes live with every choice. It is laid out
 * from the SAME plan the real widget uses ([planWidget]), so what the preview shows at a size -- the value's size,
 * whether controls run in a row or a grid, the chips, the spacing -- is what the widget does at that size, tall and
 * narrow included.
 */
// After the no-car guard the rest of the body is non-null, so its defensive ?. calls are
// "unnecessary" to the compiler but deliberate: they stay, for the next nullable field.
@Suppress("UNNECESSARY_SAFE_CALL")
@Composable
internal fun WidgetPreview(car: VehicleSnapshot?, photoUrl: String?, choice: Choice, size: PreviewSize) {
    val scheme = MaterialTheme.colorScheme
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    if (car == null) {
        // No car: the live widget shows a message, so the preview must not invent one.
        Box(
            Modifier.size(size.width, size.height).clip(RoundedCornerShape(choice.corner.dp.dp))
                .background(scheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                com.bloo.uicommon.BlooIcon(com.bloo.uicommon.AppIcons.DirectionsCar, size = com.bloo.uicommon.IconSize.Row, tint = scheme.primary)
                DsText(strings.widgetNoCarYet, color = scheme.onSurface)
                DsText(strings.widgetOpenToAddOne, color = scheme.onSurfaceVariant)
            }
        }
        return
    }
    val us = choice.textSize.scale
    val valueText = car?.bigValue() ?: "80%"
    val actions = widgetActionKeys(choice.climate, choice.charge, choice.flash, car?.hasBattery != false).size
    val plan = remember(size, choice, valueText, actions) {
        planWidget(size.width.value, size.height.value, us, choice.compact, valueText.length, actions, choice.refresh)
    }
    val pad = widgetPad(choice.compact).dp
    // The real widget's photo is sharper than it was (see WidgetPhoto), so the preview blurs only a little.
    val blurRadius = when (choice.blur) {
        WidgetPhoto.BLUR_LIGHT -> com.bloo.uicommon.BlooSize.Zero
        WidgetPhoto.BLUR_STRONG -> com.bloo.uicommon.BlooGlass.WidgetPhotoBlurStrong
        else -> com.bloo.uicommon.BlooGlass.WidgetPhotoBlurSoft
    }
    val levelColor = if (choice.levelTint) {
        Color(BlooColors.levelColor(car?.percent ?: 80, car?.charging == true, 0xFF888888.toInt()))
    } else {
        scheme.onSurface
    }
    // A stand-in wallpaper, so the widget reads as an object on a screen.
    Box(
        Modifier.fillMaxWidth().clip(ExpressiveShapes.extraLarge)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(scheme.primaryContainer, scheme.tertiaryContainer)))
            .padding(com.bloo.uicommon.BlooSize.MicroGap18),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(size.width, size.height).clip(RoundedCornerShape(choice.corner.dp.dp)).background(scheme.surfaceContainer),
        ) {
            if (choice.photo && photoUrl != null) {
                AsyncImage(
                    model = rememberPhotoModel(photoUrl), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().scale(com.bloo.uicommon.MotionWidgetPreviewScale).then(if (blurRadius > com.bloo.uicommon.BlooSize.Zero) Modifier.blur(blurRadius) else Modifier),
                )
                Box(Modifier.fillMaxSize().background(scheme.surface.copy(alpha = if (isSystemInDarkTheme()) 0.55f else 0.65f)))
                // The soft band the real widget bakes into its photo under the text, in the veil's own colour.
                Box(
                    Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to Color.Transparent, com.bloo.bluelink.data.BlooColors.widgetBandStart to Color.Transparent,
                            1f to scheme.surface.copy(alpha = com.bloo.bluelink.data.BlooColors.widgetBandAlpha),
                        ),
                    ),
                )
            } else {
                // No photo: the car itself, faint and large, so a photo-less widget is not an empty middle.
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(com.bloo.bluelink.R.drawable.ic_widget_car),
                    contentDescription = null,
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(scheme.onSurfaceVariant.copy(alpha = 0.12f)),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(com.bloo.uicommon.BlooSize.MicroGap32),
                )
            }
            Box(Modifier.fillMaxSize().padding(pad)) {
                val header: @Composable () -> Unit = { PreviewHeader(car, plan.refresh, plan.nameSp * us) }
                val value: @Composable () -> Unit = {
                    DsText(valueText, fontSize = (plan.valueSp * us).sp, lineHeight = (plan.valueSp * us * VALUE_LINE).sp, weight = FontWeight.Bold, color = levelColor, maxLines = 1, overflow = TextOverflow.Clip)
                }
                val status: @Composable () -> Unit = {
                    if (plan.showStatus) {
                        DsText(
                            car?.localizedStateLineOrParked(com.bloo.bluelink.ui.LocalAppearance.current.metricDistance, com.bloo.bluelink.ui.strings.LocalBlooStrings.current, withLock = !plan.statusWithoutLock)
                                ?: if (plan.statusWithoutLock) "210 mi" else "Locked · 210 mi", fontSize = (plan.statusSp * us).sp,
                            lineHeight = (plan.statusSp * us * LINE).sp,
                            color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                when (plan.arrangement) {
                    WidgetArrangement.MINIMAL -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                        // No header: at this size it only ellipsized to "..." and took the value's room.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { value() }
                            if (plan.buttonHeightDp > 0f) PreviewButton(Icons.Filled.Lock, plan.buttonHeightDp.dp, Modifier)
                        }
                        if (plan.showStatus) status()
                    }
                    WidgetArrangement.SIDE -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            header()
                            value()
                            if (plan.showStatus) status()
                        }
                        Spacer(Modifier.width(com.bloo.uicommon.BlooSize.MicroGap12))
                        PreviewControls(choice, car, plan, circles = true)
                    }
                    // The controls are measured first and the rest takes what is left, as on the real widget (its controls are
                    // anchored to the bottom): text running taller than planned gives way at the top, never cutting a control off.
                    WidgetArrangement.STACK -> Column(Modifier.fillMaxSize()) {
                      Column(Modifier.weight(1f).clipToBounds()) {
                        header()
                        // No spacers of our own: the plan already distributed the height (spareDp is what is left).
                        value()
                        status()
                        if (plan.showDetails) car?.detailLine(com.bloo.bluelink.ui.LocalAppearance.current.metricDistance, com.bloo.bluelink.ui.strings.LocalBlooStrings.current)?.let {
                            Spacer(Modifier.height(com.bloo.uicommon.BlooSize.MicroGap4))
                            DsText(it, fontSize = (plan.detailSp * us).sp, lineHeight = (plan.detailSp * us * LINE).sp, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (plan.showBar && choice.extras) {
                            Spacer(Modifier.height(com.bloo.uicommon.BlooSize.MicroGap16))
                            val pct = (car?.percent ?: 80) / 100f
                            Box(Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.WidgetPreviewBar).clip(CircleShape).background(scheme.secondaryContainer)) {
                                Box(Modifier.fillMaxWidth(pct.coerceIn(0f, 1f)).height(com.bloo.uicommon.BlooSize.WidgetPreviewBar).clip(CircleShape).background(if (choice.levelTint) levelColor else scheme.primary))
                            }
                        }
                        if (plan.showChips && choice.extras) {
                            Spacer(Modifier.height(com.bloo.uicommon.BlooSize.MicroGap8))
                            PreviewChips(car, plan.maxChips)
                        }
                      }
                        Spacer(Modifier.height(com.bloo.uicommon.BlooSize.MicroGap8))
                        PreviewControls(choice, car, plan, circles = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewHeader(car: VehicleSnapshot?, refresh: Boolean, nameSp: Float) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Too narrow for a name: the glyph alone reads better than "..." in its place.
        val showName = maxWidth >= 96.dp
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            com.bloo.uicommon.BlooIcon(Icons.Filled.DirectionsCar, size = com.bloo.uicommon.IconSize.Inline, tint = scheme.primary)
            if (showName) {
                Spacer(Modifier.width(com.bloo.uicommon.BlooSize.MicroGap6))
                DsText(car?.name ?: com.bloo.bluelink.ui.strings.LocalBlooStrings.current.yourCar, weight = FontWeight.Bold, color = scheme.onSurface, fontSize = nameSp.sp, lineHeight = (nameSp * LINE).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (refresh) PreviewButton(Icons.Filled.Refresh, com.bloo.uicommon.BlooSize.MicroGap32, Modifier)
        }
    }
}

@Composable
private fun PreviewButton(icon: ImageVector, diameter: Dp, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.size(diameter).clip(CircleShape).background(scheme.secondaryContainer), contentAlignment = Alignment.Center) {
        com.bloo.uicommon.BlooIcon(icon, size = (diameter.value * 0.45f).coerceIn(14f, 26f).dp, tint = scheme.onSecondaryContainer)
    }
}

/** The controls as the plan lays them out: round buttons in a grid beside the readout, or a row / grid under it. */
@Composable
private fun PreviewControls(choice: Choice, car: VehicleSnapshot?, plan: WidgetPlan, circles: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val items = widgetActionKeys(choice.climate, choice.charge, choice.flash, car?.hasBattery != false).map { key ->
        when (key) {
            com.bloo.bluelink.data.CarAction.TOGGLE_CLIMATE -> Icons.Filled.AcUnit to "Climate"
            com.bloo.bluelink.data.CarAction.TOGGLE_CHARGE -> Icons.Filled.Bolt to "Charge"
            com.bloo.bluelink.data.CarAction.FLASH_LIGHTS -> AppIcons.Flash to "Flash"
            else -> Icons.Filled.Lock to "Lock"
        }
    }.take(plan.maxActions)
    val d = plan.buttonHeightDp.dp
    if (circles) {
        val cols = plan.gridColumns.coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.MicroGap8), horizontalAlignment = Alignment.CenterHorizontally) {
            items.chunked(cols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.MicroGap8)) { row.forEach { PreviewButton(it.first, d, Modifier) } }
            }
        }
        return
    }
    val perRow = if (plan.gridColumns > 0) plan.gridColumns else items.size.coerceAtLeast(1)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.MicroGap8)) {
        items.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.MicroGap8)) {
                row.forEach { (icon, _) ->
                    Box(
                        Modifier.weight(1f).height(d).clip(RoundedCornerShape(d / 2)).background(scheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        com.bloo.uicommon.BlooIcon(icon, size = com.bloo.uicommon.IconSize.Feature, tint = scheme.onSecondaryContainer)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewChips(car: VehicleSnapshot?, max: Int) {
    val scheme = MaterialTheme.colorScheme
    val chips = buildList {
        val ws = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
        add((if (car?.climateOn == true) ws.climateOnWord else ws.climateOffWord) to (car?.climateOn == true))
        if (car?.hasBattery != false) add((if (car?.charging == true) ws.charging else ws.notChargingWord) to (car?.charging == true))
        car?.chargeLimitPct?.let { add(ws.widgetChargeLimitTpl.replace("%1\$s", "$it") to false) }
    }.take(max)
    Row(horizontalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.MicroGap6)) {
        chips.forEach { (text, on) ->
            Box(
                Modifier.height(com.bloo.uicommon.BlooSize.MicroGap30).clip(CircleShape).background(if (on) scheme.primaryContainer else scheme.secondaryContainer).padding(horizontal = com.bloo.uicommon.BlooSize.MicroGap12),
                contentAlignment = Alignment.Center,
            ) { DsText(text, fontSize = com.bloo.uicommon.BlooWidgetText.Chip.sp, weight = FontWeight.Medium, maxLines = 1) }
        }
    }
}
