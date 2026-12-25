package com.bloo.uicommon

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.pebbleCardEdge
import com.bloo.uicommon.PebbleHeaderRow
import com.bloo.uicommon.PebbleHeaderAction
import com.bloo.uicommon.SplitExpandButton
import com.bloo.uicommon.StaggeredRevealColumn
import com.bloo.uicommon.PebbleCloseDamping
import com.bloo.uicommon.pebbleOpenSizeSpec
import com.bloo.uicommon.LocalForceExpanded
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.Vehicle
import com.bloo.uicommon.lowPowerSoft
import com.bloo.uicommon.lowPowerBounce
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.lowPowerAwareSpring
import com.bloo.uicommon.content

/**
 * The expand/collapse pebble shell; takes [expanded]/[onToggle] directly so non-section cards (the
 * update tile) can reuse it.
 */
@Composable
fun PebbleShell(
    expanded: Boolean,
    onToggle: () -> Unit,
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    /**
     * Trailing content on the TITLE row -- a headline stat that would otherwise need a third row of
     * its own. Null for every other pebble. A composable slot rather than a string: the hero puts a
     * styled, derived readout here ([ChargeStatsLine]), not a caption.
     */
    titleTrailing: (@Composable () -> Unit)? = null,
    /**
     * Pushes [titleTrailing] to the far end of the title row (for inline controls) instead of
     * beside the name.
     */
    titleTrailingAtEnd: Boolean = false,
    /**
     * Overrides the colour of [title] and the leading [icon] together so they never mismatch.
     * [Color.Unspecified] inherits; the hero sets it to stay legible over its photo.
     */
    titleColor: Color = Color.Unspecified,
    /** Whether the card draws its rim and shadow. The hero turns it off for a floating photo. */
    edge: Boolean = true,
    /** Whether the card draws its glass backdrop. A cut-out car photo turns it off, so the page shows through the photo. */
    glass: Boolean = true,
    /** Draws the glass backing; the app supplies its haze-backed one. */
    glassBackdrop: @Composable BoxScope.(Shape, Color) -> Unit = { _, _ -> },
    /** One line of perf tracing when the pebble starts opening. */
    traceExpand: (String) -> Unit = {},
    /**
     * Extra header content under the title and [summary] (the hero's collapsed charge readout).
     * Renders inside the header's text column. Null for other pebbles.
     */
    headerContent: (@Composable () -> Unit)? = null,
    /**
     * Whether the TITLE grows on expand. Hero only: the growth lerps a real font size, re-laying the text
     * every frame.
     */
    largeHeader: Boolean = false,
    growTitleOnExpand: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    headerAction: PebbleHeaderAction? = null,
    forceExpanded: Boolean = false,
    /** If false, the chevron is hidden and onToggle is not called. */
    canToggle: Boolean = true,
    /**
     * Drawn BEHIND the header and collapsing body, inside the card's clip; the hero's photo runs up
     * under its header row.
     */
    background: (@Composable BoxScope.() -> Unit)? = null,
    /**
     * Drawn on top of the header and body, in the same coordinate space as [background] (the hero's
     * travelling charge numbers cross the header buttons). Null for other pebbles.
     */
    foreground: (@Composable BoxScope.() -> Unit)? = null,
    /**
     * Vertical gap between [content]'s top-level rows; pass BlooSize.Zero if the content spaces itself with
     * [Spacer]s.
     */
    contentGap: Dp = GapRow,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Frames while a pebble opens or closes are filed under it ("Garage/pebble-Trips"), not under the screen alone; not the first composition.
    var seenOnce by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (seenOnce) traceExpand(title)
        seenOnce = true
    }
    // Collapsed = pill-soft corners; expanded = tighter rounded square. Direction picks the same
    // springs collapseEnter/collapseExit use for height so corners and height read as one card.
    var headerRowHeightPx by remember { mutableIntStateOf(0) }
    // Row width from onSizeChanged (not BoxWithConstraints: a SubcomposeLayout's deferred pass is
    // costly per pebble header). Default the wide guess, not zero: it caps SplitExpandButton, so a low
    // default would force compact on the first frame.
    var headerRowWidthDp by remember { mutableStateOf(BlooSize.WideMeasureGuess) }
    val density = LocalDensity.current
    // Collapsed, the card is a true pill: half the HEADER ROW's height, not the card's (a closing card starts at
    // its expanded height, which made the corners jump).
    val collapsedCorner = if (headerRowHeightPx > 0) {
        with(density) { (headerRowHeightPx / 2f).toDp() }
    } else {
        (BlooSize.Control / 2)
    }
    // True while the chevron is held; the whole card squares off with it, targeting
    // BlooShape.CardCorner (the shape expanding lands on) so hold and expand agree.
    var chevronPressed by remember { mutableStateOf(false) }
    val cornerTarget = when {
        chevronPressed || expanded -> BlooShape.CardCorner
        else -> collapsedCorner
    }
    val cornerSpec = if (expanded || chevronPressed) {
        lowPowerBounce<Dp>(stiffness = Spring.StiffnessLow)
    } else {
        lowPowerAwareSpring<Dp>(dampingRatio = PebbleCloseDamping, stiffness = Spring.StiffnessLow)
    }
    // Animated only on user changes (open, close, hold); measurement-driven targets snap, so first fill doesn't
    // rebuild the card every frame.
    val cornerAnim = remember { androidx.compose.animation.core.Animatable(cornerTarget, Dp.VectorConverter) }
    val mode = expanded || chevronPressed
    val lastMode = remember { booleanArrayOf(mode) }
    LaunchedEffect(cornerTarget, mode) {
        if (mode == lastMode[0] && !cornerAnim.isRunning) {
            cornerAnim.snapTo(cornerTarget)
        } else {
            lastMode[0] = mode
            cornerAnim.animateTo(cornerTarget, cornerSpec)
        }
    }
    // Read when drawn, so the open/close spring reshapes the card without recomposing it every frame.
    val pebbleShape = remember { AnimatedCornerShape(cornerAnim.asState()) }
    // Test switch: a clip that changes every frame makes the card's layer re-record its whole
    // display list every frame, so this keeps the card at the target corner and lets only the
    // edge follow the spring.
    val cardShape = if (com.bloo.uicommon.PerfOverrides.staticCardClip) {
        remember(cornerTarget) { androidx.compose.foundation.shape.RoundedCornerShape(cornerTarget) }
    } else {
        pebbleShape
    }
    Box(Modifier.fillMaxWidth()) {
        Card(
            Modifier.fillMaxWidth()
                // The card's bounding box is glass (GlassCardBackdrop, its first child below, so the blur
                // can be skipped while the pager moves); its own panels stay solid.
                .then(if (edge) Modifier.pebbleCardEdge(cardShape) else Modifier),
            shape = cardShape,
            // No shadow elevation: the card is scaled in a graphicsLayer (drag lift, intro), so a baked spot shadow
            // would re-rasterize on every frame of the lift.
            elevation = CardDefaults.cardElevation(defaultElevation = BlooSize.Zero),
            colors = CardDefaults.cardColors(
                // Slightly translucent so the aurora reads faintly through; 0.9 keeps text
                // contrast.
                containerColor = Color.Transparent,
                contentColor = contentColorFor(containerColor),
            ),
        ) {
            // Box, so `background` can draw behind the header and body. Its own layer (inside the card's clip, so the shadow and rim
            // around it are untouched): a card that only moves, as every card does while a page scrolls or swipes, reaches the screen
            // as its kept image, instead of every fill, rim and line of text in it being drawn again on every frame.
            Box(Modifier.fillMaxWidth().then(if (((com.bloo.uicommon.CardLayers || com.bloo.uicommon.PerfOverrides.cardLayers) && LocalPowerPolicy.current.cardLayers && !com.bloo.uicommon.PerfOverrides.noCardLayers)) Modifier.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen } else Modifier)) {
                if (glass) glassBackdrop(pebbleShape, containerColor)
                background?.invoke(this)
                // No animateContentSize: the body's AnimatedVisibility already animates the height,
                // and a second spring compounds and rubber-bands.
                Column {
                    PebbleHeaderRow(
                        icon = icon,
                        title = title,
                        summary = summary,
                        expanded = expanded,
                        forceExpanded = forceExpanded,
                        canToggle = canToggle,
                        onToggle = onToggle,
                        modifier = modifier,
                        titleColor = titleColor,
                        growTitleOnExpand = growTitleOnExpand,
                        titleTrailing = titleTrailing,
                        titleTrailingAtEnd = titleTrailingAtEnd,
                        headerContent = headerContent,
                        headerAction = headerAction,
                        rowWidthDp = headerRowWidthDp,
                        onMeasured = { h, w -> headerRowHeightPx = h; headerRowWidthDp = w },
                        onChevronPressChange = { chevronPressed = it },
                        largeHeader = largeHeader,
                    )
                    // The body only GROWS: each row pops in as the growing card reaches it (StaggeredRevealColumn, same spring).
                    AnimatedVisibility(
                        visible = expanded,
                        // Grow DOWNWARD from under the header so rows pop in place instead of sliding out from behind it.
                        enter = expandVertically(
                            animationSpec = pebbleOpenSizeSpec(),
                            expandFrom = Alignment.Top,
                            clip = false,
                        ),
                        // No whole-body fade on close: it would wash out the per-row cascade. Same spring as the open.
                        exit = shrinkVertically(
                            animationSpec = pebbleOpenSizeSpec(),
                            shrinkTowards = Alignment.Top,
                            clip = false,
                        ),
                    ) {
                        // `transition` is this AnimatedVisibilityScope's, so the card cannot finish closing before its rows do.
                        // Only once the open/close animation has settled: while it runs, the
                        // AnimatedVisibility is already animating the height and a second spring
                        // compounds with it (the Pixel measured 40 ms anim + 32 ms draw per frame).
                        val bodySettled = remember(transition) {
                            androidx.compose.runtime.derivedStateOf {
                                transition.currentState == androidx.compose.animation.EnterExitState.Visible
                            }
                        }.value
                        StaggeredRevealColumn(
                            transition = transition,
                            // Also animates height changes WHILE expanded (an install step arriving, notes loading).
                            modifier = Modifier.then(
                                if (bodySettled) Modifier.animateContentHeight(lowPowerSoft(Spring.StiffnessMediumLow)) else Modifier,
                            ).padding(start = GapSection, end = GapSection, bottom = GapSection, top = GapHairline),
                            verticalGap = contentGap,
                            content = content,
                        )
                    }
                }
                // Drawn last, on top of the header and body (see foreground).
                foreground?.invoke(this)
            }
        }
    }
}

/**
 * animateContentSize for the height alone. A card changing width (a car opening to the whole window) is resized every frame by its
 * page already, and a spring chasing that width cut its rows off until it caught up.
 */
private fun Modifier.animateContentHeight(spec: AnimationSpec<Float>): Modifier = clipToBounds().then(ContentHeightElement(spec))

private data class ContentHeightElement(val spec: AnimationSpec<Float>) : ModifierNodeElement<ContentHeightNode>() {
    override fun create() = ContentHeightNode(spec)
    override fun update(node: ContentHeightNode) { node.spec = spec }
}

private class ContentHeightNode(var spec: AnimationSpec<Float>) : Modifier.Node(), LayoutModifierNode {
    private var height: Animatable<Float, AnimationVector1D>? = null
    private var width = 0
    private var target = 0
    private var run: Job? = null

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        val shown = height?.takeIf { placeable.width == width } ?: Animatable(placeable.height.toFloat()).also {
            run?.cancel()
            height = it
            target = placeable.height
        }
        width = placeable.width
        if (placeable.height != target) {
            target = placeable.height
            run?.cancel()
            run = coroutineScope.launch { shown.animateTo(placeable.height.toFloat(), spec) }
        }
        return layout(placeable.width, constraints.constrainHeight(shown.value.roundToInt())) { placeable.place(0, 0) }
    }

    override fun onReset() { height = null }
}

/**
 * A rounded rectangle whose corner is read when the outline is drawn, not when it is composed, so an animated
 * corner reshapes the clip without recomposing the card that wears it.
 */
class AnimatedCornerShape(private val corner: State<Dp>) : Shape {
    // One-entry cache: several consumers (the Card, its backdrop, its background) ask for the same
    // outline in the same frame, and during the corner spring every frame has a new radius anyway.
    private var atSize: Size? = null
    private var atCorner: Dp? = null
    private var cached: Outline? = null

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = corner.value
        val hit = cached
        if (hit != null && atSize == size && atCorner == c) return hit
        val fresh = RoundedCornerShape(c).createOutline(size, layoutDirection, density)
        atSize = size
        atCorner = c
        cached = fresh
        return fresh
    }
}
/**
 * A collapsible "pebble" - a titled section that springs open/closed with a playful bounce.
 * Open/closed state lives in the ViewModel (per car + section), and the section order is
 * user-configurable in Settings.
 */
@Composable
fun Pebble(
    v: Vehicle,
    section: String,
    title: String,
    icon: ImageVector,
    state: UiState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    headerAction: PebbleHeaderAction? = null,
    /** Drawn behind the header and body, clipped to the pebble's shape. */
    background: (@Composable BoxScope.() -> Unit)? = null,
    /**
     * For a pebble whose body is a single setting: in simple mode, render that control on the title
     * row (via `titleTrailing`) and skip the body/disclosure. Null leaves normal expand/collapse.
     */
    inlineSettingInSimpleMode: (@Composable () -> Unit)? = null,
    /** One line of perf tracing when the pebble starts opening; the app supplies its monitor. */
    traceExpand: (String) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val forceExpanded = LocalForceExpanded.current
    val settingsModeNow = state.settingsMode
    val simpleMode = settingsModeNow != "advanced"
    val inlineSimple = inlineSettingInSimpleMode != null && simpleMode
    // Body only ever opens via the user's own stored toggle unless simple mode is inlining the one
    // setting on the title row (which has nothing left to disclose).
    // From the collapse flow, not the aggregate: every pebble on every page reads this.
    val collapsedNow = state.collapsedPebbles
    val expanded = forceExpanded || (!inlineSimple && "${v.vin}:$section" !in collapsedNow)
    val canToggle = !inlineSimple
    // Explicitly typed: the if-expression's type is otherwise inferred as Any.
    val toggle: () -> Unit = if (canToggle) onToggle else ({})
    PebbleShell(
        expanded = expanded,
        onToggle = toggle,
        icon = icon,
        title = title,
        modifier = modifier,
        summary = summary,
        containerColor = containerColor,
        headerAction = headerAction,
        forceExpanded = forceExpanded,
        canToggle = canToggle,
        titleTrailing = if (inlineSimple) inlineSettingInSimpleMode else null,
        titleTrailingAtEnd = inlineSimple,
        background = background,
        glassBackdrop = { shape, tint -> GlassCardBackdrop(shape, tint, ultra = com.bloo.uicommon.LocalGlassSettings.current.ultraGlass) },
        traceExpand = traceExpand,
        content = content,
    )
}
