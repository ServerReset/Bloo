package com.bloo.bluelink.widget

import com.bloo.bluelink.R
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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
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
@Composable
internal fun WidgetPreview(model: WidgetModel, photoUrl: String?, choice: WidgetOptions, size: PreviewSize) {
    val scheme = MaterialTheme.colorScheme
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val car = model as? WidgetModel.Car
    if (car == null) {
        // No car: the live widget shows a message, so the preview must not invent one.
        val message = widgetMessage(model, strings) ?: return
        Box(
            Modifier.size(size.width, size.height).clip(RoundedCornerShape(choice.corner.dp.dp))
                .background(scheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                com.bloo.uicommon.BlooIcon(com.bloo.uicommon.AppIcons.DirectionsCar, size = com.bloo.uicommon.IconSize.Row, tint = scheme.primary)
                DsText(message.first, color = scheme.onSurface)
                DsText(message.second, color = scheme.onSurfaceVariant)
            }
        }
        return
    }
    // The system's font size too, as the widget on the home screen is planned with it.
    val fontScale = LocalDensity.current.fontScale
    val layout = remember(car, choice, size, fontScale) { layoutCard(car, choice, size.width.value, size.height.value, fontScale) }
    val plan = layout.plan
    val pad = widgetPad(choice.compact).dp
    // The real widget's photo is sharper than it was (see WidgetPhoto), so the preview blurs only a little.
    val blurRadius = when (choice.blur) {
        WidgetPhoto.BLUR_LIGHT -> com.bloo.uicommon.BlooSize.Zero
        WidgetPhoto.BLUR_STRONG -> com.bloo.uicommon.BlooGlass.WidgetPhotoBlurStrong
        else -> com.bloo.uicommon.BlooGlass.WidgetPhotoBlurSoft
    }
    val levelColor = car.levelArgb?.let { Color(it) } ?: scheme.onSurface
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
            }
            Box(Modifier.fillMaxSize().padding(pad)) {
                val header: @Composable () -> Unit = { PreviewHeader(car.name, plan.refresh, layout.nameSp) }
                val value: @Composable () -> Unit = {
                    PreviewText(car.value, layout.valueSp, levelColor, Modifier.fillMaxWidth(), lineSp = layout.valueSp * VALUE_LINE, weight = FontWeight.Bold, overflow = TextOverflow.Clip, big = true)
                }
                val status: @Composable () -> Unit = {
                    layout.status?.let { PreviewLine(it, layout.statusSp, if (layout.statusIsNote) scheme.error else scheme.onSurfaceVariant) }
                }
                when (plan.arrangement) {
                    WidgetArrangement.MINIMAL -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                        // No header: at this size it only ellipsized to "..." and took the value's room.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { value() }
                            layout.controls.firstOrNull()?.let { PreviewControl(it.first(), plan.buttonHeightDp, Modifier.width(plan.buttonHeightDp.dp)) }
                        }
                        status()
                    }
                    WidgetArrangement.SIDE -> Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            header()
                            value()
                            status()
                        }
                        Spacer(Modifier.width(com.bloo.uicommon.BlooSize.MicroGap12))
                        PreviewControls(layout, circles = true)
                    }
                    // The controls are measured first and the rest takes what is left, as on the real widget (its controls are
                    // anchored to the bottom): text running taller than planned gives way at the top, never cutting a control off.
                    WidgetArrangement.STACK -> Column(Modifier.fillMaxSize()) {
                      Column(Modifier.weight(1f).clipToBounds()) {
                        header()
                        // As the widget does it: half of what the plan left over goes above the value.
                        Spacer(Modifier.height((plan.spareDp / 2f).dp))
                        value()
                        status()
                        layout.detail?.let {
                            Spacer(Modifier.height(com.bloo.uicommon.BlooSize.MicroGap4))
                            PreviewLine(it, layout.detailSp, scheme.onSurfaceVariant)
                        }
                        layout.barPercent?.let {
                            Spacer(Modifier.height(com.bloo.uicommon.BlooSize.WidgetGap * 2))
                            PreviewBar(it, if (choice.levelTint) levelColor else scheme.primary)
                        }
                        if (layout.chips.isNotEmpty()) {
                            Spacer(Modifier.height(com.bloo.uicommon.BlooSize.WidgetGap))
                            PreviewChips(layout.chips)
                        }
                      }
                        Spacer(Modifier.height(com.bloo.uicommon.BlooSize.WidgetGap))
                        PreviewControls(layout, circles = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewHeader(name: String, refresh: Boolean, nameSp: Float) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Too narrow for a name: the glyph alone reads better than "..." in its place.
        val showName = maxWidth >= 96.dp
        val centred = refresh && centresHeader(name, maxWidth.value, nameSp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (centred) Spacer(Modifier.width(com.bloo.uicommon.BlooSize.WidgetButtonDisc))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                com.bloo.uicommon.BlooIcon(Icons.Filled.DirectionsCar, size = com.bloo.uicommon.IconSize.Inline, tint = scheme.primary)
                if (showName) {
                    Spacer(Modifier.width(com.bloo.uicommon.BlooSize.MicroGap6))
                    PreviewText(name, nameSp, scheme.onSurface, Modifier.weight(1f, fill = false), weight = FontWeight.Bold, big = true)
                }
            }
            if (refresh) {
                PreviewDisc(R.drawable.ic_widget_refresh, com.bloo.uicommon.BlooSize.WidgetButtonGlyph, false, Modifier.size(com.bloo.uicommon.BlooSize.WidgetButtonDisc))
            }
        }
    }
}

/** A round or pill button as the widget's, filled when [lit]; [modifier] gives its size. */
@Composable
private fun PreviewDisc(glyph: Int, glyphSize: Dp, lit: Boolean, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.clip(CircleShape).background(if (lit) scheme.primary else scheme.secondaryContainer), contentAlignment = Alignment.Center) {
        Icon(painterResource(glyph), contentDescription = null, modifier = Modifier.size(glyphSize), tint = if (lit) scheme.onPrimary else scheme.onSecondaryContainer)
    }
}

/** One control at the plan's height: the widget's own glyph and fill for the car's state. */
@Composable
internal fun PreviewControl(control: WidgetControl, heightDp: Float, modifier: Modifier) {
    PreviewDisc(widgetGlyph(control), widgetGlyphSize(heightDp), control.lit, modifier.height(heightDp.dp))
}

/** A line as the home screen sets it: the system's own font, which the widget is planned for, not the app's. */
@Composable
private fun PreviewText(
    text: String,
    sp: Float,
    color: Color,
    modifier: Modifier = Modifier,
    lineSp: Float = sp * LINE,
    weight: FontWeight = FontWeight.Normal,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    big: Boolean = false,
) {
    androidx.compose.foundation.text.BasicText(
        text, modifier, maxLines = 1, overflow = overflow,
        style = androidx.compose.ui.text.TextStyle(
            color = color, fontSize = sp.sp, lineHeight = lineSp.sp, fontWeight = weight,
            fontFamily = if (big && LocalWidgetSerif.current) androidx.compose.ui.text.font.FontFamily.Serif else androidx.compose.ui.text.font.FontFamily.SansSerif, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        ),
    )
}

@Composable
private fun PreviewLine(text: String, sp: Float, color: Color) {
    PreviewText(text, sp, color, Modifier.fillMaxWidth())
}

@Composable
internal fun PreviewBar(percent: Int, fill: Color) {
    val height = WIDGET_BAR_DP.dp
    Box(Modifier.fillMaxWidth().height(height).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer)) {
        Box(Modifier.fillMaxWidth((percent / 100f).coerceIn(0f, 1f)).height(height).clip(CircleShape).background(fill))
    }
}

/** A control's glyph in the settings' picker, where no car state applies. */
internal fun previewGlyph(action: String): ImageVector = when (action) {
    com.bloo.bluelink.data.CarAction.TOGGLE_CLIMATE -> Icons.Filled.AcUnit
    com.bloo.bluelink.data.CarAction.TOGGLE_CHARGE -> Icons.Filled.Bolt
    com.bloo.bluelink.data.CarAction.FLASH_LIGHTS -> AppIcons.Flash
    else -> Icons.Filled.Lock
}

/** The layout's buttons, row by row: round ones in a grid beside the readout, or pills sharing each row under it. */
@Composable
private fun PreviewControls(layout: CardLayout, circles: Boolean) {
    Column(
        if (circles) Modifier else Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.MicroGap8),
        horizontalAlignment = if (circles) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        layout.controls.forEach { row ->
            Row(if (circles) Modifier else Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.MicroGap8)) {
                row.forEach { control ->
                    val h = layout.plan.buttonHeightDp
                    PreviewControl(control, h, if (circles) Modifier.width(h.dp) else Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PreviewChips(chips: List<WidgetChip>) {
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.MicroGap6)) {
        chips.forEach { (text, on) ->
            Box(
                Modifier.height(WIDGET_CHIP_DP.dp).clip(CircleShape).background(if (on) scheme.primaryContainer else scheme.secondaryContainer).padding(horizontal = com.bloo.uicommon.BlooSize.MicroGap12),
                contentAlignment = Alignment.Center,
            ) { DsText(text, fontSize = com.bloo.uicommon.BlooWidgetText.Chip.sp, weight = FontWeight.Medium, maxLines = 1) }
        }
    }
}
