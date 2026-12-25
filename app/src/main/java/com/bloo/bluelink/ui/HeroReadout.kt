package com.bloo.bluelink.ui

import com.bloo.uicommon.RollingNumber

import com.bloo.uicommon.MutedContentAlpha

import com.bloo.uicommon.LocalForceExpanded

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.bloo.bluelink.data.CHARGING_WORD
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.displayChargeLimit
import com.bloo.bluelink.data.fmtMinutes
import com.bloo.bluelink.data.formatDistance
import com.bloo.bluelink.data.isPluggedOrCharging
import com.bloo.bluelink.data.plugKind
import com.bloo.bluelink.data.percentFor
import com.bloo.bluelink.data.rangeMiFor
import com.bloo.uicommon.lowPowerBounce
import kotlin.math.roundToInt
import com.bloo.uicommon.MotionMedium
import com.bloo.uicommon.legible
import com.bloo.uicommon.GapRow
import androidx.compose.runtime.Immutable
import com.bloo.uicommon.ColdStartWindow
import com.bloo.uicommon.shrinkToWidth
import androidx.compose.ui.unit.Constraints

/** What a screen reader says for the readout: the charge, the range and the state, in one sentence instead of three loose numbers. */
internal fun ChargeReadout.spoken(strings: com.bloo.bluelink.ui.strings.BlooStrings): String = listOfNotNull(
    pctText.takeIf { it.any(Char::isDigit) }?.let { strings.chargeSpokenTpl.replace("%1\$s", it) },
    rangeText?.takeIf { it.any(Char::isDigit) }?.let { strings.rangeSpokenTpl.replace("%1\$s", it) },
    fuelPct?.let { strings.fuelSpokenTpl.replace("%1\$s", "$it%") },
    statusLine.takeIf { it.isNotBlank() }?.replace(" · ", ", "),
).joinToString(", ")

/** Immutable and compared by value, so the hero's readout and numbers skip recomposing when nothing changed. */
@Immutable
internal data class ChargeReadout(
    val pctText: String,
    val rangeText: String?,
    val statusLine: String,
    val statusColor: Color,
    val charging: Boolean,
    /** Plugged in, charging or not: drives the sheen on the full part of the bar. */
    val plugged: Boolean,
    /** Whether the state line is worth bolding: charging, or actually moving. */
    val emphasizeStatus: Boolean,
    /**
     * Target fill, 0..1: the target, not an animated value, so each site springs to it with the same spec (agreeing at
     * rest) and this object is not rebuilt every frame.
     */
    val frac: Float,
    /** The AC/DC charge limit to mark, when plugged in and below full. */
    val limitPct: Int?,
    /** The pack reached its configured limit ("topped up"), independent of [charging]. */
    val stuckAtLimit: Boolean,
    /** Plug-in hybrid only: the fuel tank alongside the pack; null when there is none, so no second test is needed. */
    val fuelPct: Int?,
)

/** Derives the [ChargeReadout] - the single source for both densities. */
@Composable
internal fun chargeReadoutOf(
    status: VehicleStatus?,
    hasBattery: Boolean,
    hasFuel: Boolean,
    drivingLabel: String?,
    metric: Boolean,
    /** Where the car is, when it is charging: "Charging at <place>" reads the charger's place straight from the car. */
    place: String? = null,
): ChargeReadout {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val pct = status?.percentFor(hasBattery)
    val range = status?.rangeMiFor(hasBattery)
    val charging = hasBattery && status?.evStatus?.batteryCharge == true
    val plugged = hasBattery && status?.evStatus.isPluggedOrCharging
    // displayChargeLimit, not targetForCurrentPlug, which is null when unplugged and would drop the split bar.
    val limitPct = status?.evStatus?.displayChargeLimit()?.takeIf { it in 1..99 }
    // Charging time + type go in the badge slot (parked/driving is hidden while charging).
    val chargeMinutes = status?.evStatus?.minutesToFull
    val chargeType = plugKind(status?.evStatus?.batteryPlugin)?.short
    return ChargeReadout(
        pctText = pct?.let { "$it%" } ?: "--",
        rangeText = range?.let { formatDistance(it, metric) },
        // State line: charging (time/type), then driving/parked, then a plain battery/fuel descriptor.
        statusLine = when {
            charging -> buildString {
                // Localized at this layer; the shared CHARGING_WORD also serves widget/watch in canonical English.
                append(strings.charging)
                place?.let { append(strings.atPlaceTpl.replace("%1\$s", it)) }
                chargeMinutes?.let { append(" · ${fmtMinutes(it)}") }
                chargeType?.let { append(" · $it") }
            }
            // The driving label arrives as canonical data ("Parked"); mapped here, compared canonically below.
            drivingLabel != null -> when (drivingLabel) {
                "Driving" -> strings.drivingWord
                "Running" -> strings.runningWord
                "Parked" -> strings.parkedWord
                else -> drivingLabel
            }
            else -> if (hasBattery) strings.batteryWord else strings.pebbleFuel
        },
        statusColor = when {
            charging -> Color(com.bloo.bluelink.data.BlooColors.chargeGreen)
            drivingLabel == "Driving" || drivingLabel == "Running" -> MaterialTheme.colorScheme.primary
            // Unspecified: resolved to LocalContentColor at render, so "Parked" tracks the on-photo colour through the morph.
            drivingLabel == "Parked" -> Color.Unspecified
            else -> {
                // Muted inherited content colour, tracking the scheme and the hero's scrim.
                LocalContentColor.current.copy(alpha = if (LocalForceExpanded.current) 0.92f else MutedContentAlpha)
            }
        },
        charging = charging,
        plugged = plugged,
        emphasizeStatus = charging || drivingLabel == "Driving",
        frac = ((pct ?: 0).coerceIn(0, 100)) / 100f,
        limitPct = limitPct,
        stuckAtLimit = pct != null && limitPct != null && pct >= limitPct,
        fuelPct = status?.fuelLevel?.takeIf { hasBattery && hasFuel },
    )
}

/** The one spring the charge fill uses, so collapsed and expanded bars animate identically. */
@Composable
internal fun animatedChargeFrac(target: Float): State<Float> {
    // Bouncy, so the fill "lands" on the value. In the app's first moments it starts empty and fills up. (The charging glint
    // is separate: see ChargeSegmentBar.)
    val spec = lowPowerBounce<Float>()
    // Empty only in the first moments; a bar composed later (mid-swipe) starts at its charge.
    val fill = remember { Animatable(if (ColdStartWindow.isOpen()) 0f else target) }
    LaunchedEffect(target) { fill.animateTo(target, spec) }
    // The State, not its value: the bar reads it in draw, so the spring redraws the bar without recomposing the readout.
    return fill.asState()
}

/** How far above its resting position the hero photo starts (entrance) or travels to (exit). */

/**
 * The collapsed percentage and range, drawn as the title Row's trailing content beside the name. A second copy lives in
 * [HeroMorphReadout]; disjoint alpha ranges keep them apart.
 */
@Composable
internal fun HeroCollapsedNumbers(
    data: ChargeReadout,
    t: Float,
    /** Reports where this row landed, in the overlay's coordinate space. */
    onPositioned: (LayoutCoordinates) -> Unit = {},
    /** True once the overlay draws the real numbers; this row still measures but paints nothing. */
    hoisted: Boolean = false,
) {
    // Gone by t = 0.35, where the expanded copy appears, unless hoisted: then it stays laid out as the anchor, never painting.
    val fade = (1f - t / 0.35f).coerceIn(0f, 1f)
    if (fade <= 0f && !hoisted) return
    // At rest both use titleMedium, so CenterVertically lines numbers up with the name (see PebbleShell's `atRestScale`).
    Row(
        // Leading gap off the name (PebbleShell adds none before `titleTrailing`), inside the faded Row.
        Modifier
            // Keeps reporting position but gives up its width as the card opens, so the name is not squeezed.
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints.copy(maxWidth = Constraints.Infinity))
                val w = (p.width * fade).roundToInt().coerceAtMost(constraints.maxWidth)
                layout(w, p.height) { p.place(0, 0) }
            }
            .graphicsLayer { alpha = if (hoisted) 0f else fade }
            .padding(start = GapRow)
            .onGloballyPositioned(onPositioned)
            // Once the overlay draws (and speaks) the numbers, this measuring copy stays silent.
            .then(if (hoisted) Modifier.clearAndSetSemantics {} else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeroNumbers(data, t = 0f, verticalAlign = Alignment.CenterVertically)
    }
}

/**
 * The percentage and range as one definition for the collapsed anchor, expanded anchor and travelling overlay. The
 * anchors are only measured; [t] drives only type size.
 */
@Composable
internal fun HeroNumbers(
    data: ChargeReadout,
    t: Float,
    width: Dp? = null,
    // Stretches the inner Row to the parent's resolved width; ignored when [width] is set.
    fillWidth: Boolean = false,
    // The status line's own fade (see the caller's `statusAlpha`); defaults to `t` for the collapsed anchor, which never
    // shows the line.
    statusAlpha: Float = t,
    /** Vertical alignment for the numbers: bottom when expanded, centred beside the name when collapsed. */
    verticalAlign: Alignment.Vertical = Alignment.Bottom,
) {
    val type = MaterialTheme.typography
    // Quantised: a TextStyle lerp allocates, and this runs every frame of the hero morph. Sixteen
    // steps over the animation is not visible; an allocation per frame is measurable.
    val styleT = (t * 16f).roundToInt() / 16f
    val pctStyle = remember(type, styleT) { lerp(type.titleMedium, type.displayMedium, styleT).copy(textDirection = androidx.compose.ui.text.style.TextDirection.Unspecified) }
    // Expanded, the range is a headline: it is the figure the driver acts on.
    val rangeStyle = remember(type, styleT) { lerp(type.titleMedium, type.headlineMedium, styleT).copy(textDirection = androidx.compose.ui.text.style.TextDirection.Unspecified) }
    Row(
        modifier = when {
            // Both figures are always shown whole: on a narrow card, or with large text, they get smaller together.
            width != null -> Modifier.width(width).shrinkToWidth()
            fillWidth -> Modifier.fillMaxWidth().shrinkToWidth()
            else -> Modifier
        },
        verticalAlignment = verticalAlign,
        // With a width, percentage left and range right; collapsed it equals content width.
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // RollingNumber keeps the digit roll on the only percentage instance.
        RollingNumber(
            data.pctText,
            pctStyle,
            FontWeight.Bold,
            // Collapsed charging shows in colour (no room for the word), fading to content colour on open.
            color = (if (data.charging) lerp(Color(com.bloo.bluelink.data.BlooColors.chargeGreen), LocalContentColor.current, t) else LocalContentColor.current).legible(),
        )
        Spacer(Modifier.width(lerp(com.bloo.uicommon.BlooSize.MicroGap8, com.bloo.uicommon.BlooSize.MicroGap14, t)))
        Column(horizontalAlignment = Alignment.End) {
            // LocalContentColor so the range picks up the on-photo colour like the percentage.
            RollingNumber(data.rangeText ?: "--", rangeStyle, FontWeight.Bold, color = LocalContentColor.current)
            // The status line ("Parked", "Charging - 25 min - DC") travels under the range, right-aligned.
            val density = LocalDensity.current
            val statusSlot = remember(type, density) { with(density) { type.labelLarge.lineHeight.toDp() } }
            Box(Modifier.height(lerp(com.bloo.uicommon.BlooSize.Zero, statusSlot, t)).clipToBounds()) {
                if (t > com.bloo.uicommon.MotionVisibleEpsilon) {
                    val statusColor by androidx.compose.animation.animateColorAsState(
                        data.statusColor.takeOrElse { LocalContentColor.current }.legible(),
                        animationSpec = tween(MotionMedium), label = "statusLineColor",
                    )
                    RollingNumber(
                        data.statusLine,
                        style = type.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = statusColor,
                        modifier = Modifier.graphicsLayer { alpha = statusAlpha.coerceIn(0f, 1f) },
                    )
                }
            }
        }
    }
}
