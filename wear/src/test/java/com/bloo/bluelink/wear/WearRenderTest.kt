package com.bloo.bluelink.wear

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.uicommon.AppIcons
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A tool, not a check: draws the watch's screens on small round faces so they can be looked at without a device.
 * RENDER_WEAR="192@1.3 240/square 227/de" picks face size (dp), font scale, and optionally "square" and a language (ar draws
 * right to left), RENDER_OUT the folder. One sheet per entry: a row per screen,
 * a column per scroll step down to its end, each cut to the round display.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WearRenderTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    private val car = VehicleSnapshot(
        vin = "DEMOWATCH0000001", name = "Ioniq 5", model = "IONIQ 5", isEv = true, percent = 72, rangeMi = 181,
        locked = true, charging = false, climateOn = true, chargeLimitPct = 80, engineOn = false, fetchedAt = System.currentTimeMillis(),
        odometer = "12,480 mi", licensePlate = "DEMO EV",
    )

    @Test
    fun renders() {
        val spec = System.getenv("RENDER_WEAR").orEmpty()
        assumeTrue(spec.isNotBlank())
        val out = File(System.getenv("RENDER_OUT") ?: "build/wear-render").apply { mkdirs() }
        val only = System.getenv("RENDER_SCREENS").orEmpty().split(",").filter { it.isNotBlank() }
        spec.split(" ").filter { it.isNotBlank() }.forEach { entry ->
            val parts = entry.split("/")
            val (size, scale) = parts[0].split("@").let { it[0].toInt() to it.getOrElse(1) { "1.0" }.toFloat() }
            val square = "square" in parts
            val lang = parts.drop(1).firstOrNull { it != "square" } ?: "en"
            strings = wearStringsFor(lang)
            val direction = if (lang == "ar") "ldrtl" else "ldltr"
            val shape = if (square) "notround" else "round"
            RuntimeEnvironment.setQualifiers("$lang-$direction-w${size}dp-h${size}dp-small-notlong-$shape-watch-xhdpi")
            RuntimeEnvironment.setFontScale(scale)
            val rows = screens().filter { only.isEmpty() || it.first in only }.map { (name, content) -> name to shoot(content) }
            sheet(rows, File(out, "wear_${size}_${scale}_${lang}${if (square) "_square" else ""}.png"), square)
        }
    }

    private var strings: WearStrings = WearStringsEn

    private fun screens(): List<Pair<String, @Composable () -> Unit>> {
        val repo = WearSnapshotRepository(ApplicationProvider.getApplicationContext())
        fun ui() = WearCarUi(repo, car, listOf(car), false, true, false, emptySet(), null, { it() }, false)
        val slots = WearFaceControls.all(strings).take(4).map { it.key }
        fun section(section: CarSection): @Composable () -> Unit = { WearCarSection(ui(), rememberWearUpdateState(), section) }
        return listOf<Pair<String, @Composable () -> Unit>>(
            "hub" to { WearApp(repo, demoCar = true) },
        ) + CarSection.entries.map { it.name.lowercase() to section(it) } + listOf<Pair<String, @Composable () -> Unit>>(
            "editor" to { WearFaceEditor(car, slots, {}, {}) },
            "picker" to { WearControlPicker("Top left", slots[0], car, {}, {}) },
            "climatelist" to { WearClimateList(car, strings.whichClimateTitle, {}, {}) },
            "confirm" to {
                WearConfirmScreen(
                    AppIcons.LockOpen, strings.unlockConfirmTitleTpl.replace("%1\$s", car.name), strings.unlockConfirmDetail,
                    strings.unlockWord, destructive = true, onConfirm = {}, onCancel = {},
                )
            },
        )
    }

    /** The screen at rest, then after each swipe up until it stops moving (the hub does not scroll). */
    private fun shoot(content: @Composable () -> Unit): List<Bitmap> {
        val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        scenario.onActivity { activity ->
            activity.setContent {
                CompositionLocalProvider(LocalWearStrings provides strings) {
                    WearTheme { Surface(Modifier.fillMaxSize(), color = Color.Black) { content() } }
                }
            }
        }
        fun frame(): Bitmap {
            rule.mainClock.advanceTimeBy(1_500)
            return rule.onRoot().captureToImage().asAndroidBitmap()
        }
        val frames = mutableListOf(frame())
        while (frames.size < MaxSteps) {
            rule.onRoot().performTouchInput { swipe(center.copy(y = height * 0.75f), center.copy(y = height * 0.3f), 600) }
            val next = frame()
            if (next.sameAs(frames.last())) break
            frames += next
        }
        scenario.close()
        return frames
    }

    private fun sheet(rows: List<Pair<String, List<Bitmap>>>, file: File, square: Boolean) {
        val cell = rows.first().second.first().width
        val columns = rows.maxOf { it.second.size }
        val sheet = Bitmap.createBitmap(columns * (cell + Gap), rows.size * (cell + Gap), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(android.graphics.Color.DKGRAY)
        val label = Paint().apply { color = android.graphics.Color.YELLOW; textSize = 22f }
        rows.forEachIndexed { row, (name, frames) ->
            frames.forEachIndexed { column, bitmap ->
                val x = column * (cell + Gap).toFloat()
                val y = row * (cell + Gap).toFloat()
                canvas.save()
                if (!square) canvas.clipPath(Path().apply { addCircle(x + cell / 2f, y + cell / 2f, cell / 2f, Path.Direction.CW) })
                canvas.drawBitmap(bitmap, x, y, null)
                canvas.restore()
                if (column == 0) canvas.drawText(name, x, y + 20f, label)
            }
        }
        file.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val MaxSteps = 24
        const val Gap = 8
    }
}
