package com.bloo.bluelink.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.data.Battery12V
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.DoorOpen
import com.bloo.bluelink.data.Dte
import com.bloo.bluelink.data.EvStatus
import com.bloo.bluelink.data.EvTrip
import com.bloo.bluelink.data.GeoLocation
import com.bloo.bluelink.data.HERO_PHOTO_SECTION
import com.bloo.bluelink.data.RemainTime2
import com.bloo.bluelink.data.ReservChargeInfos
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.SeatHeaterVentState
import com.bloo.bluelink.data.TargetSOC
import com.bloo.bluelink.data.TempValue
import com.bloo.bluelink.data.TimeValue
import com.bloo.bluelink.data.TirePressureLamp
import com.bloo.bluelink.data.TripMeasure
import com.bloo.bluelink.data.UiState
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.Weather
import com.bloo.bluelink.data.WindowOpen
import com.bloo.bluelink.testing.LayoutAudit
import com.bloo.bluelink.ui.strings.BlooStrings
import com.bloo.bluelink.ui.strings.LocalBlooStrings
import com.bloo.bluelink.ui.strings.StringsAr
import com.bloo.bluelink.ui.strings.StringsEn
import com.bloo.bluelink.ui.strings.StringsEs
import com.bloo.bluelink.ui.strings.StringsFr
import com.bloo.bluelink.ui.strings.StringsHi
import com.bloo.bluelink.ui.strings.StringsPt
import com.bloo.bluelink.ui.strings.StringsZh
import java.io.File
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Lays the pebble headers, the lock control, the charge card and the climate card (seats, wheel, smart climate, presets) out in windows from 240 to 411 dp wide, at the normal, large and largest text
 * sizes and in every language, and asserts that no word is broken or cut off (see [LayoutAudit]).
 *
 * `FIT_OUT=/some/dir` also draws each case as a PNG, to look at.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w500dp-h6000dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PebbleFitTest(private val case: String) {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private data class Look(val width: Int, val font: Float, val language: String)

    private val languages: Map<String, BlooStrings> = linkedMapOf(
        "en" to StringsEn, "fr" to StringsFr, "es" to StringsEs, "pt" to StringsPt, "ar" to StringsAr, "hi" to StringsHi, "zh" to StringsZh,
    )

    private val car = Vehicle(
        vin = "SAMPLEVIN00000003", regId = "sample", name = "Roadtrip Car", model = "IONIQ 9", generation = "3",
        brandIndicator = "H", isEv = true, odometer = "128,204 mi",
    )
    private val request = ClimateRequest(tempF = 72, defrost = true, durationMinutes = 10)
    private val idle = VehicleStatus(
        doorLock = true, airCtrlOn = false, engine = false, acc = true, trunkOpen = true, hoodOpen = true, defrost = false,
        doorOpen = DoorOpen(1, 0, 1, 1), windowOpen = WindowOpen(1, 1, 0, 1),
        tirePressureLamp = TirePressureLamp(1, tirePressureLampFL = 1, tirePressureLampFR = 0, tirePressureLampRL = 0, tirePressureLampRR = 1),
        dte = Dte(value = 1214.0, unit = 1), airTemp = TempValue(value = "21", unit = 0), battery = Battery12V(batSoc = 48, batState = 0),
        evStatus = EvStatus(batteryCharge = false, batteryStatus = 100, batteryPlugin = 0),
        steerWheelHeat = 1, sideBackWindowHeat = 1, sideMirrorHeat = 1, seatHeaterVentState = SeatHeaterVentState(8, 4, 6, 6),
        washerFluidStatus = true, breakOilStatus = true, smartKeyBatteryWarning = true,
        reported = mapOf("tire pressure front left" to "36", "tire pressure rear right" to "250", "battery soh" to "100", "charging power" to "350", "next service distance" to "12000"),
    )
    private val charging = idle.copy(
        doorLock = false,
        evStatus = EvStatus(
            batteryCharge = true, batteryStatus = 64, batteryPlugin = 1, remainTime2 = RemainTime2(atc = TimeValue(655.0)),
            reservChargeInfos = ReservChargeInfos(listOf(TargetSOC(0, 100), TargetSOC(1, 90))),
        ),
    )

    /** The case's page: which card, in which state of the car. */
    private fun statusFor(): VehicleStatus = when {
        "charging" in case -> charging
        "running" in case -> idle.copy(airCtrlOn = true)
        else -> idle
    }

    private fun viewModel(): AppViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        lateinit var vm: AppViewModel
        rule.runOnUiThread {
            vm = AppViewModel(app)
            vm._statuses.value = mapOf(car.vin to statusFor())
            vm._vehicles.value = listOf(car)
            vm._locations.value = mapOf(car.vin to GeoLocation(43.6710, -79.3800))
            vm._placeNames.value = mapOf(car.vin to "1600 Amphitheatre Parkway, Mountain View, California")
            vm._seatConfigs.value = mapOf(car.vin to SeatConfig(true, true, true, true, true, true, true, true, steeringWheel = true))
            vm._weather.value = Weather(tempC = -12.0, feelsLikeC = -18.0, highC = -5.0, lowC = -20.0, windKph = 20.0, humidity = 40, isDay = true, code = 73)
                .let { WeatherSlices(home = it, car = mapOf(car.vin to it), phone = it) }
            vm._climatePresets.value = mapOf(car.vin to listOf(ClimatePreset("a", "Winter morning commute", request), ClimatePreset("b", "Hot", request)))
            vm._serviceInfo.value = ServiceInfo(plates = mapOf(car.vin to "CARPLATE 123"), lastService = mapOf(car.vin to 120_000), interval = mapOf(car.vin to 8_000))
            vm._ai.value = AiSlices(summaries = mapOf(car.vin to "* The battery is at 64% and will be full in about 11 hours.\n* Everything else looks fine."))
            vm._lastFetched.value = mapOf(car.vin to System.currentTimeMillis() - 7_200_000L)
        }
        return vm
    }

    private fun uiState() = UiState(
        vehicles = listOf(car), statuses = mapOf(car.vin to statusFor()), settingsMode = "advanced",
        collapsedPebbles = if ("closed" in case) (Sections + HERO_PHOTO_SECTION).mapTo(mutableSetOf()) { "${car.vin}:$it" } else emptySet(),
        trips = mapOf(
            car.vin to List(2) {
                EvTrip(
                    startdate = "2026-12-21 08:15:00", distance = 1218.4, totalused = 62000.0, regen = 13000.0, mileagetime = TripMeasure(42100.0),
                    duration = TripMeasure(50400.0), avgspeed = TripMeasure(31.0), maxspeed = TripMeasure(102.0),
                )
            },
        ),
    )

    @Composable
    private fun Page(vm: AppViewModel, state: UiState) {
        val source = remember { mutableStateOf(state) }
        val strings = LocalBlooStrings.current
        when (case.substringBefore(' ')) {
            "all" -> Sections.filter { it != "location" }.forEach { SinglePebble(it, car, source, vm, Modifier) }
            else -> SinglePebble(case.substringBefore(' '), car, source, vm, Modifier)
        }
    }

    @Test
    fun fits() {
        var look by mutableStateOf(Look(411, 1f, "en"))
        val vm = viewModel()
        val state = uiState()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val density = LocalDensity.current
            val rtl = look.language == "ar"
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, look.font),
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                LocalBlooStrings provides languages.getValue(look.language),
            ) {
                BlooTheme(themeMode = ThemeMode.DARK) {
                    Box(Modifier.wrapContentHeight(Alignment.Top, unbounded = true).background(MaterialTheme.colorScheme.background)) {
                        Column(
                            Modifier.requiredWidth(look.width.dp).testTag("page").padding(horizontal = com.bloo.uicommon.BlooSize.ScreenGutter),
                            verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.GapGroup),
                        ) { Page(vm, state) }
                    }
                }
            }
        }
        settle()
        // What opens in place: the seat sliders, and a preset's editor. Opened once, then re-laid out at every look.
        if ("seats" in case) rule.onNodeWithText(StringsEn.seatTemperatures, useUnmergedTree = true).performClick()
        if ("editor" in case) rule.onNodeWithContentDescription(StringsEn.editTpl.replace("%1\$s", "Hot")).performClick()
        settle()
        val problems = linkedMapOf<String, MutableList<Look>>()
        for (width in Widths) for (font in Fonts) for (language in languages.keys) {
            look = Look(width, font, language)
            settle()
            val page = rule.onNodeWithTag("page", useUnmergedTree = true)
            LayoutAudit.problems(page.fetchSemanticsNode(), mayShorten = setOf("Winter morning commute", car.name))
                // Broken and cut words only. Under 320 dp at large text a single long word has no room, and the hero's range
                // stat (which morphs into the open card, so it cannot wrap) none at 320 dp with the largest text.
                .filter { ("breaks inside a word" in it || "is cut off" in it) && !(width < 320 && (font > 1f || " mi" in it)) && !(" mi" in it && width <= 320 && font >= 2f) }
                .forEach { problems.getOrPut(it) { mutableListOf() } += look }
            draw(look)
        }
        assertTrue(problems.isEmpty(), "$case:\n" + problems.entries.joinToString("\n") { (what, looks) -> "  $what  @ ${looks.map { "${it.width}x${it.font} ${it.language}" }}" })
    }

    private fun settle() {
        repeat(3) {
            rule.mainClock.advanceTimeBy(700)
            org.robolectric.shadows.ShadowLooper.idleMainLooper(700, java.util.concurrent.TimeUnit.MILLISECONDS)
        }
    }

    private fun draw(look: Look) {
        val dir = File(System.getenv("FIT_OUT") ?: return).apply { mkdirs() }
        val name = "${case.replace(' ', '-')}_${look.width}_${look.font}_${look.language}.png"
        val image = rule.onNodeWithTag("page", useUnmergedTree = true).captureToImage().asAndroidBitmap()
        File(dir, name).outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    companion object {
        private val Sections = listOf("summary", "controls", "charge", "climate", "ai", "info", "location", "trips", "diagnostics")
        private val Widths = listOf(411, 360, 320, 280, 240)
        private val Fonts = listOf(1f, 1.3f, 2f)

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun cases(): List<Array<Any>> = (System.getenv("FIT")?.split(',') ?: listOf(
            "all closed", "all closed charging", "controls", "charge", "charge charging", "climate", "climate running", "climate seats", "climate editor",
        )).map { arrayOf(it) }
    }
}
