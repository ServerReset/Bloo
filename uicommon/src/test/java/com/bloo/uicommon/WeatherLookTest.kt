package com.bloo.uicommon

import androidx.compose.ui.graphics.Color
import com.bloo.bluelink.data.WeatherCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The weather glyph and tint: one icon per code, a colour per kind, and the neutral where there is nothing to say. */
class WeatherLookTest {
    private val neutral = Color(0xFF123456)

    @Test fun `every code has an icon, and a clear sky differs by day and night`() {
        for (code in WeatherCode.entries) {
            weatherIcon(code, isDay = true)
            weatherIcon(code, isDay = false)
        }
        assertNotEquals(weatherIcon(WeatherCode.CLEAR, isDay = true), weatherIcon(WeatherCode.CLEAR, isDay = false))
    }

    @Test fun `a clear sky reads differently at day and night`() {
        assertNotEquals(
            weatherTint(WeatherCode.CLEAR, isDay = true, neutral),
            weatherTint(WeatherCode.CLEAR, isDay = false, neutral),
        )
    }

    @Test fun `the rain family shares one colour`() {
        val rain = weatherTint(WeatherCode.RAIN, isDay = true, neutral)
        assertEquals(rain, weatherTint(WeatherCode.DRIZZLE, isDay = true, neutral))
        assertEquals(rain, weatherTint(WeatherCode.SHOWERS, isDay = true, neutral))
    }

    @Test fun `codes with nothing to say get the neutral colour`() {
        for (code in listOf(WeatherCode.CLOUDY, WeatherCode.FOG, WeatherCode.UNKNOWN)) {
            assertEquals(neutral, weatherTint(code, isDay = true, neutral), code.name)
            assertEquals(neutral, weatherTint(code, isDay = false, neutral), code.name)
        }
    }

    @Test fun `weather that says something does not read neutral`() {
        for (code in listOf(WeatherCode.RAIN, WeatherCode.SNOW, WeatherCode.THUNDERSTORM, WeatherCode.PARTLY_CLOUDY)) {
            assertNotEquals(neutral, weatherTint(code, isDay = true, neutral), code.name)
        }
    }
}
