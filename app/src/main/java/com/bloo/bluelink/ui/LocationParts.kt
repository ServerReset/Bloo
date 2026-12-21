package com.bloo.bluelink.ui

import com.bloo.uicommon.DsLabel

import com.bloo.uicommon.DsSubtle

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.RollingNumber

import com.bloo.uicommon.bleedHorizontally
import com.bloo.uicommon.scrollEdgeBlur



import com.bloo.uicommon.outlinedPanel



import com.bloo.uicommon.StatusRow

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.HourPoint
import com.bloo.bluelink.data.Weather
import com.bloo.bluelink.data.WeatherCode
import com.bloo.bluelink.data.cToF
import com.bloo.bluelink.data.formatSpeed
import com.bloo.uicommon.PrimaryTextStyle
import kotlin.math.roundToInt
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.canBlurBackdrops
import com.bloo.uicommon.weatherIcon
import com.bloo.uicommon.weatherTint
import com.bloo.bluelink.data.weatherDegrees

/** A weather symbol in its condition's own tint, as every weather surface draws it. */
@Composable
internal fun WeatherGlyph(code: WeatherCode, isDay: Boolean, size: Dp, describe: Boolean = true) {
    com.bloo.uicommon.BlooIcon(weatherIcon(code, isDay), size = size, tint = weatherTint(code, isDay), description = if (describe) code.label else null)
}

@Composable
internal fun weatherTint(code: WeatherCode, isDay: Boolean): Color =
    weatherTint(code, isDay, MaterialTheme.colorScheme.onSurfaceVariant)

/**
 * A compact one-line weather readout (icon, temperature, condition, optional [caption]) for the collapsed glance
 * Location pebble, where the full [WeatherBlock] has no room.
 */
@Composable
internal fun WeatherStripe(weather: Weather, fahrenheit: Boolean, caption: String?) {
    Row(
        Modifier.fillMaxWidth().outlinedPanel(com.bloo.uicommon.BlooSize.MicroGap14),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GapGroup),
    ) {
        WeatherGlyph(weather.condition, weather.isDay, com.bloo.uicommon.BlooSize.WeatherGlyphLarge, describe = false)
        Column(Modifier.weight(1f)) {
            DsText(weather.condition.label, weight = FontWeight.SemiBold, role = DsTextRole.Body)
            caption?.let { DsSubtle(it) }
        }
        RollingNumber(text = weather.tempLabel(fahrenheit), style = PrimaryTextStyle(), fontWeight = FontWeight.Bold)
    }
}

/** The full weather block for one location: current conditions, an hourly strip, detail rows and a multi-day forecast. */
@Composable
internal fun WeatherBlock(
    weather: Weather,
    fahrenheit: Boolean,
    metric: Boolean,
    title: String,
    subtitle: String? = null,
    /** True for one half of a merged (co-located) readout: [WeatherLocations] draws one shared heading instead. */
    merged: Boolean = false,
) {
    val tint = weatherTint(weather.condition, weather.isDay)
    Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
        if (!merged) WeatherLocationHeading(title, subtitle, weather)
        CurrentConditions(weather, fahrenheit, tint)
        if (weather.hourly.isNotEmpty()) WeatherHourlyStrip(weather, fahrenheit)
        WeatherDetailRows(weather, fahrenheit, metric)
        if (weather.daily.isNotEmpty()) WeatherForecastRow(weather, fahrenheit)
    }
}

/** The small "where this weather is" heading shared by a standalone and a merged block. */
@Composable
private fun WeatherLocationHeading(title: String, subtitle: String?, weather: Weather) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GapRow)) {
        WeatherGlyph(weather.condition, weather.isDay, com.bloo.uicommon.IconSize.Inline, describe = false)
        com.bloo.uicommon.DsLabel(title)
        if (!subtitle.isNullOrBlank()) {
            DsText(subtitle, role = DsTextRole.Secondary, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The big current-conditions hero: condition icon, display temperature, condition and feels-like. */
@Composable
private fun CurrentConditions(weather: Weather, fahrenheit: Boolean, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GapSection)) {
        com.bloo.uicommon.BlooIcon(weatherIcon(weather.condition, weather.isDay), size = com.bloo.uicommon.BlooSize.WeatherGlyphHero, tint = tint, description = weather.condition.label)
        Column(Modifier.weight(1f)) {
            RollingNumber(
                text = weather.tempLabel(fahrenheit),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            com.bloo.uicommon.DsLabel(weather.condition.label)
        }
    }
}

/** The next several hours as a horizontal strip (hour, icon, temperature, precip %), nearest hours first. */
@Composable
private fun WeatherHourlyStrip(weather: Weather, fahrenheit: Boolean) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val hours = weather.upcomingHours().take(12)
    if (hours.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        DsSubtle(strings.nextHours)
        val scroll = rememberScrollState()
        val viewportPx = remember { androidx.compose.runtime.mutableIntStateOf(0) }
        val blurOk = canBlurBackdrops()
        // The strip runs to the pebble's edges, so cards melt out at the card's true edge, not the inset text column.
        Row(
            Modifier.fillMaxWidth().bleedHorizontally(PebbleContentInset)
                .onSizeChanged { viewportPx.intValue = it.width }
                .horizontalScroll(scroll)
                .padding(horizontal = PebbleContentInset),
            horizontalArrangement = Arrangement.spacedBy(GapRow),
        ) {
            hours.forEachIndexed { i, h ->
                HourCell(
                    hour = h, fahrenheit = fahrenheit, label = if (i == 0) strings.nowLabel else hourLabel(h.hour, strings),
                    modifier = Modifier.scrollEdgeBlur(scroll, viewportPx, blurOk),
                )
            }
        }
    }
}

/** A 12-hour wall-clock label ("2 PM") from a 0..23 [hour], or empty when unknown. */
private fun hourLabel(hour: Int?, strings: com.bloo.bluelink.ui.strings.BlooStrings): String {
    if (hour == null) return ""
    val normalized = (hour % 12).let { if (it == 0) 12 else it }
    return "$normalized ${if (hour < 12) strings.amMarker else strings.pmMarker}"
}

@Composable
private fun HourCell(hour: HourPoint, fahrenheit: Boolean, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.width(com.bloo.uicommon.BlooSize.WeatherHourCell).outlinedPanel(com.bloo.uicommon.BlooShape.Thumbnail),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GapHairline),
    ) {
        DsText(label, role = DsTextRole.Secondary, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        WeatherGlyph(hour.condition, true, com.bloo.uicommon.BlooSize.WeatherGlyphHour)
        // Bare degrees on one line, as the week rows show them: "39°F" broke the unit onto its own line in the cell.
        com.bloo.uicommon.DsLabel(weatherDegrees(hour.tempC, fahrenheit),
            maxLines = 1,
        )
        DsText(
            hour.precipProbability?.takeIf { it > 0 }?.let { "$it%" } ?: " ",
            role = DsTextRole.Secondary,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

/** Feels-like / humidity / wind rows and the day's high-low, as compact [StatusRow]s. */
@Composable
private fun WeatherDetailRows(weather: Weather, fahrenheit: Boolean, metric: Boolean) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(GapHairline)) {
        StatusRow(strings.feelsLikeRow, weather.feelsLikeLabel(fahrenheit))
        weather.highLowLabel(fahrenheit)?.let { StatusRow(strings.highLowRow, it) }
        weather.humidity?.let { StatusRow(strings.humidityRow, "$it%") }
        StatusRow(strings.windRow, formatSpeed(weather.windKph, metric))
    }
}

/**
 * The multi-day forecast: one row per day with a range bar scaled across the whole week, so outliers stand out at a
 * glance. Limited to [MAX_FORECAST_DAYS] rows.
 */
@Composable
private fun WeatherForecastRow(weather: Weather, fahrenheit: Boolean) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val days = weather.daily.take(MAX_FORECAST_DAYS)
    if (days.isEmpty()) return
    // The week's own extremes: every bar is drawn against these, so the rows compare directly.
    val weekLow = days.mapNotNull { dayTemp(it.lowC, fahrenheit) }.minOrNull()
    val weekHigh = days.mapNotNull { dayTemp(it.highC, fahrenheit) }.maxOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        DsSubtle(strings.thisWeek)
        days.forEachIndexed { i, day ->
            val hi = dayTemp(day.highC, fahrenheit)
            val lo = dayTemp(day.lowC, fahrenheit)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GapRow),
            ) {
                DsText(
                    if (i == 0) strings.todayLabel else weekdayName(day.date),
                    role = DsTextRole.Secondary,
                    weight = if (i == 0) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.width(com.bloo.uicommon.BlooSize.WeatherDayLabel),
                    maxLines = 1,
                )
                WeatherGlyph(day.condition, true, com.bloo.uicommon.IconSize.Row)
                DayRangeBar(low = lo, high = hi, weekLow = weekLow, weekHigh = weekHigh, modifier = Modifier.weight(1f))
                DsText(
                    buildString {
                        if (hi != null) append("$hi°")
                        if (hi != null && lo != null) append(" / ")
                        if (lo != null) append("$lo°")
                    },
                    role = DsTextRole.Secondary,
                    weight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

/** A day's temperature in the display unit, rounded; null when the source is unknown. */
private fun dayTemp(c: Double?, fahrenheit: Boolean): Int? =
    c?.let { (if (fahrenheit) cToF(it) else it).roundToInt() }

/** One day's low-to-high on a shared track scaled to the week's extremes, so rows compare at a glance. */
@Composable
private fun DayRangeBar(low: Int?, high: Int?, weekLow: Int?, weekHigh: Int?, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = com.bloo.uicommon.BlooAlpha.Track)
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier.height(com.bloo.uicommon.BlooSize.DayRangeBarHeight)) {
        val r = size.height / 2f
        drawRoundRect(color = track, size = size, cornerRadius = CornerRadius(r))
        if (low == null || high == null || weekLow == null || weekHigh == null) return@Canvas
        val span = (weekHigh - weekLow).coerceAtLeast(1)
        val start = ((low - weekLow).toFloat() / span).coerceIn(0f, 1f) * size.width
        val end = ((high - weekLow).toFloat() / span).coerceIn(0f, 1f) * size.width
        // A minimum, so a single-degree day still shows a mark rather than a hairline.
        val w = (end - start).coerceAtLeast(r * 2f).coerceAtMost(size.width - start)
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(accent.copy(alpha = com.bloo.uicommon.BlooAlpha.FadeFrom), accent)),
            topLeft = Offset(start, 0f),
            size = Size(w, size.height),
            cornerRadius = CornerRadius(r),
        )
    }
}

/** "Thu" for an ISO date, falling back to the raw string when it can't be parsed. */
private fun weekdayName(date: String): String {
    val parsed = runCatching { java.time.LocalDate.parse(date) }.getOrNull() ?: return date
    return parsed.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
}

/** How close (miles) phone and car must be for one merged "Here & at the car" weather block: roughly the same neighbourhood. */
private const val WEATHER_MERGE_MILES = 7.0

/** How many day rows the multi-day forecast draws. */
private const val MAX_FORECAST_DAYS = 5

/** Whether the car's and phone's weather merge into one block: false with no phone fix or beyond [WEATHER_MERGE_MILES]. */
internal fun weatherLocationsMerge(phone: Weather?, milesApart: Double?): Boolean =
    phone != null && milesApart != null && milesApart <= WEATHER_MERGE_MILES

/**
 * The Location pebble's weather: car and (with a fix) phone, as one merged block within [WEATHER_MERGE_MILES], else
 * two labelled blocks.
 */
@Composable
internal fun WeatherLocations(
    car: Weather,
    phone: Weather?,
    place: String?,
    devicePlace: String?,
    milesApart: Double?,
    fahrenheit: Boolean,
    metric: Boolean,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val merged = weatherLocationsMerge(phone, milesApart)
    Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
        if (merged) {
            WeatherLocationHeading(
                title = strings.hereAndAtTheCar,
                // The car's address is the pebble's own header; say only where the phone is, when that is somewhere else.
                subtitle = if (place == null) devicePlace else devicePlace?.takeIf { it != place },
                weather = car,
            )
            WeatherBlock(car, fahrenheit, metric, title = strings.hereAndAtTheCar, merged = true)
        } else {
            WeatherBlock(car, fahrenheit, metric, title = strings.atTheCar, subtitle = if (place == null) strings.carLocationSubtitle else null)
            if (phone != null) WeatherBlock(phone, fahrenheit, metric, title = strings.yourLocation, subtitle = devicePlace)
        }
    }
}
