package com.bloo.bluelink.data

import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import com.bloo.bluelink.suspendRunCatching

/** Current conditions for a point from Open-Meteo, in Celsius (the UI converts). */
data class Weather(
    val tempC: Double,
    val feelsLikeC: Double,
    val highC: Double?,
    val lowC: Double?,
    val windKph: Double,
    val humidity: Int?,
    val isDay: Boolean,
    /** WMO weather interpretation code (see [WeatherCode]). */
    val code: Int,
    /** Empty when the hourly block is absent; the strip then doesn't render. */
    val hourly: List<HourPoint> = emptyList(),
    /** The daily forecast, today first ([highC]/[lowC] are its first element). */
    val daily: List<DayPoint> = emptyList(),
    val fetchedAt: Long = System.currentTimeMillis(),
    /** Local time at the forecast's place ("2024-06-01T14:15"), on the hourly points' clock; "now" for [upcomingHours]. */
    val localTime: String? = null,
) {
    /**
     * Hourly points from the current hour on (the list starts at midnight). Judged on the place's clock ([localTime]),
     * falling back to the phone's hour.
     */
    fun upcomingHours(phoneHour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): List<HourPoint> {
        val now = localTime?.takeIf { it.length >= 13 }?.take(13)
        if (now != null) return hourly.filter { it.time.take(13) >= now }
        val start = hourly.indexOfFirst { (it.hour ?: 0) >= phoneHour }
        return if (start < 0) emptyList() else hourly.drop(start)
    }

    fun feelsLikeF(): Double = cToF(feelsLikeC)
    // Null propagates, so a missing reading never becomes 32°F.
    fun highF(): Double? = highC?.let(::cToF)
    fun lowF(): Double? = lowC?.let(::cToF)

    /** Temperature as a rounded, unit-suffixed string (see [weatherTemp]). */
    fun tempLabel(fahrenheit: Boolean): String = weatherTemp(tempC, fahrenheit)

    // Bare degree glyph: shown next to the primary temp, which carries the unit.
    fun feelsLikeLabel(fahrenheit: Boolean): String =
        if (fahrenheit) "${feelsLikeF().roundToInt()}°" else "${feelsLikeC.roundToInt()}°"

    /** "H:hi°  L:lo°" for the day, or null if either bound is missing. */
    fun highLowLabel(fahrenheit: Boolean): String? {
        val hi = (if (fahrenheit) highF() else highC)?.roundToInt() ?: return null
        val lo = (if (fahrenheit) lowF() else lowC)?.roundToInt() ?: return null
        return "H:$hi°  L:$lo°"
    }

    /** Maps the raw WMO [code] to the coarser [WeatherCode] bucket used by the UI. */
    val condition: WeatherCode get() = WeatherCode.from(code)
}

/** One forecast hour, labelled with Open-Meteo's raw ISO-local timestamp ("2024-06-01T14:00"). */
data class HourPoint(
    val time: String,
    val tempC: Double,
    val code: Int,
    val precipProbability: Int?,
) {
    /** The hour-of-day (0..23) parsed off [time]'s "…THH:00" tail, or null if unparseable. */
    val hour: Int? get() = time.substringAfter('T', "").substringBefore(':').toIntOrNull()
    val condition: WeatherCode get() = WeatherCode.from(code)
}

/**
 * One day of the forecast: the ISO-local date ("2024-06-01"), the max/min temperature in Celsius,
 * and the WMO code representative of the day.
 */
data class DayPoint(
    val date: String,
    val highC: Double?,
    val lowC: Double?,
    val code: Int,
) {
    val condition: WeatherCode get() = WeatherCode.from(code)
}

/**
 * The WMO weather codes Open-Meteo returns, grouped into the handful of conditions worth
 * distinguishing in the UI, each with a short label.
 */
enum class WeatherCode(val label: String) {
    CLEAR("Clear"),
    PARTLY_CLOUDY("Partly cloudy"),
    CLOUDY("Cloudy"),
    FOG("Fog"),
    DRIZZLE("Drizzle"),
    RAIN("Rain"),
    SNOW("Snow"),
    SHOWERS("Showers"),
    THUNDERSTORM("Thunderstorm"),
    UNKNOWN("-");

    companion object {
        /** Buckets a raw WMO code into a [WeatherCode]. */
        fun from(code: Int): WeatherCode = when (code) {
            0 -> CLEAR
            1, 2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            51, 53, 55, 56, 57 -> DRIZZLE
            61, 63, 65, 66, 67 -> RAIN
            71, 73, 75, 77, 85, 86 -> SNOW
            80, 81, 82 -> SHOWERS
            95, 96, 99 -> THUNDERSTORM
            else -> UNKNOWN
        }
    }
}

/**
 * Free, key-less weather from Open-Meteo (https://open-meteo.com). Used both for a user-set "home"
 * location and for the live position of each car.
 */
object WeatherApi {
    private val json = BlooLenientJson

    // Bounded timeouts: weather is a nice-to-have and must not hang a caller.
    private val client: OkHttpClient = ApiHttp.shortTimeoutClient()

    @Serializable
    private data class Response(
        val current: Current? = null,
        val daily: Daily? = null,
        val hourly: Hourly? = null,
    )

    @Serializable
    private data class Current(
        @SerialName("temperature_2m") val temperature: Double? = null,
        @SerialName("apparent_temperature") val apparent: Double? = null,
        @SerialName("relative_humidity_2m") val humidity: Int? = null,
        @SerialName("wind_speed_10m") val windKph: Double? = null,
        @SerialName("is_day") val isDay: Int? = null,
        @SerialName("weather_code") val weatherCode: Int? = null,
        /** The time at the place, on its own clock (timezone=auto). */
        val time: String? = null,
    )

    @Serializable
    private data class Daily(
        val time: List<String>? = null,
        @SerialName("temperature_2m_max") val max: List<Double?>? = null,
        @SerialName("temperature_2m_min") val min: List<Double?>? = null,
        @SerialName("weather_code") val weatherCode: List<Int?>? = null,
    )

    @Serializable
    private data class Hourly(
        val time: List<String>? = null,
        @SerialName("temperature_2m") val temperature: List<Double?>? = null,
        @SerialName("weather_code") val weatherCode: List<Int?>? = null,
        @SerialName("precipitation_probability") val precipProbability: List<Int?>? = null,
    )

    /** Fetch conditions for [lat]/[lon], or null on any failure. */
    suspend fun fetch(lat: Double, lon: Double): Weather? = withContext(Dispatchers.IO) {
        suspendRunCatching {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,apparent_temperature,relative_humidity_2m," +
                "wind_speed_10m,is_day,weather_code" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                "&hourly=temperature_2m,weather_code,precipitation_probability" +
                "&wind_speed_unit=kmh&forecast_days=7&timezone=auto"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body.string()
                val parsed = json.decodeFromString(Response.serializer(), body)
                val c = parsed.current ?: return@use null
                val temp = c.temperature ?: return@use null
                Weather(
                    tempC = temp, feelsLikeC = c.apparent ?: temp, highC = parsed.daily?.max?.firstOrNull(),
                    lowC = parsed.daily?.min?.firstOrNull(), windKph = c.windKph ?: 0.0, humidity = c.humidity,
                    isDay = (c.isDay ?: 1) == 1, code = c.weatherCode ?: -1,
                    hourly = parsed.hourly?.toPoints().orEmpty(), daily = parsed.daily?.toPoints().orEmpty(),
                    localTime = c.time,
                )
            }
        }.getOrNull()
    }

    /** Zips the hourly arrays into [HourPoint]s, dropping hours missing a time or temperature. */
    private fun Hourly.toPoints(): List<HourPoint> {
        val times = time ?: return emptyList()
        val temps = temperature ?: return emptyList()
        return times.indices.mapNotNull { i ->
            val t = times.getOrNull(i) ?: return@mapNotNull null
            val temp = temps.getOrNull(i) ?: return@mapNotNull null
            HourPoint(
                time = t, tempC = temp, code = weatherCode?.getOrNull(i) ?: -1,
                precipProbability = precipProbability?.getOrNull(i),
            )
        }
    }

    /** Zips the daily arrays into [DayPoint]s. */
    private fun Daily.toPoints(): List<DayPoint> {
        val days = time ?: return emptyList()
        return days.mapIndexed { i, d ->
            DayPoint(date = d, highC = max?.getOrNull(i), lowC = min?.getOrNull(i), code = weatherCode?.getOrNull(i) ?: -1)
        }
    }
}
