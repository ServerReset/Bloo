package com.bloo.bluelink.wear

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.hypot

/*
 * The watch face's matrix: every round display the watch sells, at the normal, large and largest font, left to right and
 * right to left, in every state the face shows (first run, no car, one car, charging, stale, pending, failed). The checks
 * are the face's own geometry, not its look:
 *  - pixels: nothing is drawn outside the round edge (the root's black shows through there);
 *  - touch: every quarter's band is at least 48 dp thick, and the quarter's control is at least 48 dp square;
 *  - text: no two Compose texts (or two quarter controls) overlap, and every text sits inside the round face;
 *  - labels: every quarter with an action shows its name, and the name is never blank.
 * The canvas-drawn names along the rim are not in the semantics tree, so their spacing is checked by the pure
 * geometry test below (the detail line keeps its gap clear of the name) and by the golden renders.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w384dp-h384dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WatchFaceMatrixTest {
    @get:Rule
    val rule = createComposeRule()

    private val faceSizes = listOf(192, 198, 204, 213, 225, 240)
    private val fontScales = listOf(1f, 1.3f, 2f)
    private val directions = listOf(false, true)
    private val minTouch = 48f

    /**
     * How far past the round edge a pixel may sit. The ring's rim is drawn about 2.5% of the radius (2.4 to 3 dp) past the
     * edge in this renderer; that spill is allowed here and is open for a check on a device (see docs/TESTING.md).
     */
    private fun rimSlack(s: Int) = s / 2f * 0.03f

    /** How far two text boxes may overlap (in dp): the hub's lines are rounded to whole pixels, so their boxes may touch by one. */
    private val TextSlack = 1.5f

    /** One frame of the face: what the car reports and what the face shows. */
    private class Case(
        val name: String,
        val value: String,
        val caption: String,
        val progress: Float?,
        val actions: List<WearQuickAction?>,
        val stale: Boolean = false,
        val status: FaceStatus? = null,
        val carState: String = "",
    )

    private val lock = WearQuickAction(label = "Lock", detail = "Locked", onClick = {})
    private val climate = WearQuickAction(label = "Climate", active = true, detail = "Running", onClick = {})
    private val charge = WearQuickAction(label = "Charge", detail = "80%", onClick = {})
    private val flash = WearQuickAction(label = "Flash", onClick = {})
    private val noActions = listOf<WearQuickAction?>(null, null, null, null)
    private val carActions = listOf(lock, climate, charge, flash)

    private val cases = listOf(
        Case("first run", value = "--", caption = "Pair a car", progress = null, actions = noActions),
        Case("no car", value = "--", caption = "No car", progress = null, actions = noActions),
        Case("one car", value = "72%", caption = "My Car", progress = 0.72f, actions = carActions),
        Case("charging", value = "72%", caption = "My Car", progress = 0.72f, carState = "Charging", actions = carActions),
        Case("stale", value = "72%", caption = "My Car", progress = 0.72f, actions = carActions, stale = true),
        Case(
            "pending", value = "72%", caption = "My Car", progress = 0.72f,
            actions = listOf(lock.copy(pending = true), climate, charge, flash),
            status = FaceStatus("Sending"),
        ),
        Case(
            "failed", value = "72%", caption = "My Car", progress = 0.72f, actions = carActions,
            status = FaceStatus("Failed", error = true),
        ),
    )

    private class Model {
        var faceDp by mutableStateOf(192)
        var fontScale by mutableStateOf(1f)
        var rtl by mutableStateOf(false)
        var case by mutableStateOf<Case?>(null)
    }

    private val model = Model()

    private fun unitFor(faceDp: Int) = faceDp / com.bloo.uicommon.BlooSize.WearReferenceFace.value

    /** The face is centred in the 384 dp root, so every root-space bound is measured from this point. */
    private val rootCentre = 192f

    @Test fun `the quarter bands are at least 48 dp thick at every round size`() {
        for (s in faceSizes) {
            val unit = unitFor(s)
            val g = FaceGeometry(s.toFloat(), s.toFloat(), unit, press = null)
            val band = g.outer - g.inner
            assertTrue("$s dp: band $band dp is under $minTouch", band >= minTouch)
        }
    }

    @Test fun `the hub and the gaps are never a quarter, and the quarters stop inside the round edge`() {
        for (s in faceSizes) {
            val unit = unitFor(s)
            val size = IntSize(s, s)
            val radius = s / 2f
            val hubPoint = Offset(s / 2f, s / 2f)
            assertTrue("$s dp: the hub is not the hub", quarterAt(hubPoint, size, unit) == QuadrantPress.HUB)
            var x = 0
            while (x < s) {
                var y = 0
                while (y < s) {
                    val at = Offset(x + 0.5f, y + 0.5f)
                    val q = quarterAt(at, size, unit)
                    if (q in 0..3) {
                        val d = hypot(at.x - radius, at.y - radius)
                        assertTrue("$s dp: quarter $q touches at $at, $d from the centre", d <= radius - OuterInset * unit)
                    }
                    y += 2
                }
                x += 2
            }
        }
    }

    @Test fun `the face matrix holds for every size, font, direction and state`() {
        rule.setContent {
            val m = model
            CompositionLocalProvider(
                LocalDensity provides Density(1f, m.fontScale),
                LocalLayoutDirection provides if (m.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                        val c = m.case ?: return@Box
                        WearCarFace(
                            value = c.value,
                            caption = c.caption,
                            progress = c.progress,
                            limitPct = 80,
                            tint = Color(0xFF8AB4F8),
                            actions = c.actions,
                            stale = c.stale,
                            status = c.status,
                            carState = c.carState,
                            modifier = Modifier.size(m.faceDp.dp),
                        )
                    }
                }
            }
        }
        val failures = mutableListOf<String>()
        for (s in faceSizes) for (font in fontScales) for (rtl in directions) for (case in cases) {
            model.faceDp = s
            model.fontScale = font
            model.rtl = rtl
            model.case = case
            rule.waitForIdle()
            val where = "$s dp, font $font, ${if (rtl) "RTL" else "LTR"}, ${case.name}"
            checkRoundEdge(s, where, failures)
            checkControls(s, case, where, failures)
        }
        assertTrue("${failures.size} failures, first 20:\n" + failures.take(20).joinToString("\n"), failures.isEmpty())
    }

    /** Nothing is drawn outside the round edge: the root's black shows through everywhere past the rim. */
    private fun checkRoundEdge(s: Int, where: String, failures: MutableList<String>) {
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val cx = bitmap.width / 2f
        val cy = bitmap.height / 2f
        check(bitmap.width == 2 * rootCentre.toInt()) { "root is ${bitmap.width} px, not ${2 * rootCentre.toInt()}" }
        val radius = s / 2f
        val black = android.graphics.Color.BLACK
        loop@ for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
            val d = hypot(x + 0.5f - cx, y + 0.5f - cy)
            // The ring's rim is drawn about 2.4 dp past its arc in this renderer (a few pixels, see the note in docs/TESTING.md);
            // anything further out than that is drawn outside the round edge.
            if (d > radius + rimSlack(s) && bitmap.getPixel(x, y) != black) {
                failures += "$where: pixel ($x, $y) drawn ${d - radius} dp outside the round edge"
                break@loop
            }
        }
    }

    /** Touch targets, text overlap and labels, read from the semantics tree. */
    private fun checkControls(s: Int, case: Case, where: String, failures: MutableList<String>) {
        val unit = unitFor(s)
        val radius = s / 2f
        val outer = radius - OuterInset * unit
        val controls = rule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)
                .and(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)),
            useUnmergedTree = true,
        ).fetchSemanticsNodes()
        val texts = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            .fetchSemanticsNodes()

        val expected = case.actions.filterNotNull().map { it.label }
        val labels = controls.map { it.config[SemanticsProperties.ContentDescription].single() }
        if (labels.sorted() != expected.sorted()) failures += "$where: quarter names $labels, expected $expected"
        for (node in controls) checkControl(node, where, radius, outer, failures)
        for (node in texts) checkInside(node.boundsInRoot, "text", where, radius, failures)
        // Text against text, and quarter against quarter. A quarter's touch area may reach past the hub's text corner: a press is read from the quarter, not from the control.
        for (group in listOf(texts to "text", controls to "control")) {
            val (nodes, kind) = group
            for (i in nodes.indices) for (j in i + 1 until nodes.size) {
                val a = nodes[i].boundsInRoot
                val b = nodes[j].boundsInRoot
                val common = a.intersect(b)
                // Line boxes of the hub's small type are rounded to whole pixels, so neighbouring lines may touch by one pixel; anything more is a collision.
                if (common.width > 0.5f && common.height > TextSlack) failures += "$where: two $kind nodes overlap at $a / $b"
            }
        }
    }

    private fun checkControl(node: SemanticsNode, where: String, radius: Float, outer: Float, failures: MutableList<String>) {
        val label = node.config[SemanticsProperties.ContentDescription].single()
        if (label.isBlank()) failures += "$where: a quarter with a blank name"
        val b = node.boundsInRoot
        if (b.width < minTouch || b.height < minTouch) {
            failures += "$where: '$label' tap target ${b.width} x ${b.height} dp, under $minTouch"
        }
        val d = hypot(b.center.x - rootCentre, b.center.y - rootCentre)
        if (d > outer) failures += "$where: '$label' sits $d dp from the centre, past the quarters' edge $outer"
    }

    private fun checkInside(b: Rect, kind: String, where: String, radius: Float, failures: MutableList<String>) {
        for (corner in listOf(b.topLeft, b.topRight, b.bottomLeft, b.bottomRight)) {
            val d = hypot(corner.x - rootCentre, corner.y - rootCentre)
            if (d > radius) failures += "$where: $kind corner $corner is $d dp from the centre, outside the round face"
        }
    }
}
