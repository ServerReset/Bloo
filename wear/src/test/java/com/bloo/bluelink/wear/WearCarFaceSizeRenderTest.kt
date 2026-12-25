package com.bloo.bluelink.wear

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The car face at the sizes a watch shows it (192, 213 and 240 dp), at the normal and the large font, and right to left,
 * each compared with a committed golden. The face is sized by its modifier, so the same face is drawn at each size.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w384dp-h384dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WearCarFaceSizeRenderTest {
    @get:Rule
    val rule = createComposeRule()

    private fun render(name: String, faceDp: Int, fontScale: Float = 1f, rtl: Boolean = false) {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale),
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        WearCarFace(
                            value = "72%",
                            caption = "My Car",
                            progress = 0.72f,
                            limitPct = 80,
                            tint = Color(0xFF8AB4F8),
                            actions = listOf(
                                WearQuickAction(label = "Lock", detail = "Locked", onClick = {}),
                                WearQuickAction(label = "Climate", active = true, detail = "Running", onClick = {}),
                                WearQuickAction(label = "Charge", detail = "80%", onClick = {}),
                                WearQuickAction(label = "Flash", onClick = {}),
                            ),
                            modifier = Modifier.size(faceDp.dp),
                            carState = "Parked · Locked",
                            range = "181 mi",
                        )
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(300)
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        GoldenImages.check(name, bitmap, File("src/test/resources/wear-golden"))
    }

    @Test fun rendersA192Face() = render("face_192", 192)

    @Test fun rendersA192FaceAtTheLargeFont() = render("face_192_font130", 192, fontScale = 1.3f)

    @Test fun rendersA213Face() = render("face_213", 213)

    @Test fun rendersA213FaceAtTheLargeFont() = render("face_213_font130", 213, fontScale = 1.3f)

    @Test fun rendersA240Face() = render("face_240", 240)

    @Test fun rendersA240FaceAtTheLargeFont() = render("face_240_font130", 240, fontScale = 1.3f)

    @Test fun rendersA240FaceRightToLeft() = render("face_240_rtl", 240, rtl = true)
}
