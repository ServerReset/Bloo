package com.bloo.bluelink.ui

import com.bloo.uicommon.GlassSurface
import com.bloo.uicommon.ambientRing

import com.bloo.uicommon.appHazeEffect
import com.bloo.uicommon.LocalBackdropHaze


import com.bloo.uicommon.lowPowerBounce
import com.bloo.uicommon.segmentsOf
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.SettingsStore
import dev.chrisbanes.haze.HazeState
import com.bloo.uicommon.ButtonTargetHeight
import com.bloo.uicommon.ButtonLabelStyle
import com.bloo.uicommon.blurCapable
import com.bloo.uicommon.canBlurBackdrops
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.glassTint
import com.bloo.uicommon.MorphSegmented
import com.bloo.bluelink.MainActivity
import com.bloo.uicommon.ambientRing

/**
 * True while the Activity is in multi-window/split-screen/freeform mode. Set from
 * [MainActivity].
 */
internal var inMultiWindowMode by mutableStateOf(false)

/**
 * The strip's own tint, over the backdrop. Heavier than a glass surface's own tint, because this is a
 * thin band the system icons have to read against, and the backdrop under it (the aurora's own top,
 * which is its faintest part) is dark: at the shared glass weight the band simply read as black.
 */

/**
 * Whether the status strip may be drawn: only when the app owns the window's top edge (not in
 * multi-window, freeform or split screen) and there is a status bar inset (not immersive full screen).
 */
@Composable
private fun statusStripAllowed(): Boolean =
    !inMultiWindowMode && WindowInsets.statusBars.asPaddingValues().calculateTopPadding() > com.bloo.uicommon.BlooSize.Zero

/**
 * The status bar: clear, with the app running behind it, frosted most at the top edge and tapering to nothing at the bottom,
 * so the system icons sit on a calm pane while the cards and the aurora show through, and the pane has no edge where it ends.
 * The blur and the faint tint both fall to zero over the bar's own height, so it ends softly at the bar's bottom edge and
 * never reaches the content below it. It blurs [haze], which carries the content AND the
 * backdrop (see Screens), so what scrolls under the strip is what frosts. Skipped whenever the app does not own the top of
 * its window -- see [statusStripAllowed].
 */
@Composable
internal fun StatusBarScrim(haze: HazeState? = LocalBackdropHaze.current, mapOpen: Boolean = false) {
    if (!statusStripAllowed()) return
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val dark = appIsDarkTheme()
    val tint = if (dark) Color.White else MaterialTheme.colorScheme.surfaceContainer
    val topAlpha = if (dark) com.bloo.uicommon.BlooGlass.StatusStripTint else com.bloo.uicommon.BlooGlass.StatusStripTint * 2f
    // While the big map is open the whole app is blurred evenly (MapBlurLayer), so the strip cross-fades from its tapering frost to the
    // same even blur over the map's own duration: the status bar then continues the blur with no seam.
    val mapAmount = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (mapOpen) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(com.bloo.uicommon.MotionMedium),
        label = "statusMapBlur",
    )
    // Each blur is composed only while it can be seen: one at alpha 0 still cost a blur pass every frame on devices that draw it anyway.
    // Read as two flags, so the strip recomposes when a layer comes or goes, not on every frame of the cross-fade.
    val evenShown by remember { androidx.compose.runtime.derivedStateOf { mapAmount.value > 0f } }
    Box(Modifier.fillMaxWidth().height(topInset).clipToBounds()) {
        if (haze != null && canBlurBackdrops() && !com.bloo.uicommon.PerfOverrides.noStatusBlur) {
            // Strongest at the very top, none at the bar's bottom edge.
            // The frost blur behind the clock is NOT drawn: measured on the Pixel it cost ~6% of an
            // expand's GPU sum with a maximum channel difference of 2/255 across the strip (the
            // aurora behind it is already smooth) -- five captures per side, every run with the
            // blur above every run without. The map's own cross-fade blur below stays.
            if (evenShown) Box(Modifier.matchParentSize().graphicsLayer { alpha = mapAmount.value }.appHazeEffect(haze))
        }
        // Eased in steps, so the tint leaves as smoothly as the blur does rather than as a straight ramp. Made once per tint.
        val stripTint = remember(tint, topAlpha) {
            Brush.verticalGradient(
                0f to tint.copy(alpha = topAlpha),
                0.45f to tint.copy(alpha = topAlpha * 0.55f),
                0.8f to tint.copy(alpha = topAlpha * 0.12f),
                1f to Color.Transparent,
            )
        }
        Box(Modifier.matchParentSize().background(stripTint))
    }
}

/**
 * Settings mode (Simple/Advanced) toggle: the bottom-left half of the settings page's floating bottom row, level with the
 * search bubble on the right. [maxWidth] is what the row leaves it; it shrinks below its natural width to fit.
 */
@Composable
internal fun SettingsModeTab(
    settingsMode: String,
    onSettingsModeChange: (String) -> Unit,
    maxWidth: Dp,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val haptics = LocalHaptics.current
    // Wider with the phone's text size: at a fixed width, large text pushed "Advanced" out of the pill.
    val natural = settingsModeTabNaturalWidth()
    GlassSurface(
        // The same full pill and the same glass fill as the search pill beside it.
        shape = androidx.compose.foundation.shape.CircleShape,
        modifier = modifier.width(minOf(natural, maxWidth)).height(com.bloo.uicommon.BlooSize.ChromeBar),
        hazeState = hazeState,
        // The shared glass tint, same as the search pill beside it: real blur behind, clarity from the slider.
        tint = com.bloo.uicommon.glassTint(blurred = hazeState != null && com.bloo.uicommon.canBlurBackdrops()),
    ) {
        // On a tab narrower than the labels need (a cover screen, very large text), the text steps down rather than being cut.
        val density = androidx.compose.ui.platform.LocalDensity.current
        val fitScale = ((minOf(natural, maxWidth).value - 12f) / SettingsModeLabelsWidth).coerceAtLeast(0.75f)
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, minOf(density.fontScale, fitScale)),
        ) {
        Box(Modifier.fillMaxSize().padding(com.bloo.uicommon.BlooSize.MicroGap6), contentAlignment = Alignment.Center) {
            MorphSegmented(
                options = segmentsOf("simple" to strings.simpleModeWord, "advanced" to strings.advancedModeWord),
                selectedKey = settingsMode,
                onSelect = onSettingsModeChange,
                containerColor = Color.Transparent,
                textStyle = ButtonLabelStyle,
                onTick = { haptics?.tick() },
                trackHeight = com.bloo.uicommon.BlooSize.ChromeBar - com.bloo.uicommon.GapGroup,
                segmentShape = androidx.compose.foundation.shape.RoundedCornerShape(percent = com.bloo.uicommon.PillCornerPercent.toInt()),
                borderColor = null,
            )
        }
        }
    }
}

/** The dp both mode labels and their margins take at text size 1. */
private const val SettingsModeLabelsWidth = 170f

/** The tab's natural width at the phone's text size: wider with it, so large text never pushes "Advanced" out. */
@Composable
internal fun settingsModeTabNaturalWidth(): Dp {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    return com.bloo.uicommon.BlooSize.SettingsModeTabWidth * fontScale + ((fontScale - 1f) * 40f).dp
}

/** The Simple/Advanced tab's width at normal text size: both labels with their margins, and room for the chosen one to widen. */

/** The shared gap below the status bar that free-floating header elements align to. */

/**
 * The one shared size every free-floating header BUTTON -- [FloatingIcon]'s circle, and anything
 * meant to sit in the same row as one -- is drawn at. The app's one button height.
 */
internal val HeaderButtonSize = ButtonTargetHeight

/**
 * A small translucent circular icon button used as a floating overlay control, with
 * [HeaderCornerGap] of breathing room around the [HeaderButtonSize] circle.
 */
@Composable
internal fun FloatingIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    // Overrides for surfaces over a dark scrim (the lock overlay's back arrow uses plain white, not
    // the glass fill).
    containerColor: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    /**
     * The screen's [HazeState] for a real backdrop blur; null keeps a plain glass tint with no
     * blur.
     */
    hazeState: HazeState? = null,
    /**
     * Swaps [icon] for a spinning [LoadingIndicator] and ignores taps while the action is in
     * flight.
     */
    busy: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = lowPowerBounce(stiffness = Spring.StiffnessLow),
        label = "floatIconScale",
    )
    // GlassSurface supplies the shared fill/blur/rim/shadow.
    GlassSurface(
        shape = CircleShape,
        modifier = modifier
            .padding(com.bloo.uicommon.BlooSize.HeaderCornerGap)
            .size(HeaderButtonSize)
            // Lambda form: the press spring is read at DRAW time, so the animation never recomposes this button.
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .ambientRing(CircleShape),
        hazeState = hazeState,
        tint = containerColor ?: glassTint(hazeState != null && blurCapable()),
        contentColor = contentColor,
        contentDescription = description,
        interactionSource = interaction,
        onClick = { if (!busy) { haptics?.click(); onClick() } },
    ) {
        if (busy) {
            LoadingIndicator(Modifier.size(com.bloo.uicommon.BlooSize.LoadingIndicator))
        } else {
            com.bloo.uicommon.BlooIcon(icon, size = com.bloo.uicommon.IconSize.Standard)
        }
    }
}

/**
 * The current [SettingsStore.Appearance], provided once at the app root so pebbles read it instead
 * of each collecting the flow. The default degrades gracefully outside the provider.
 */
internal val LocalAppearance = staticCompositionLocalOf { SettingsStore.Appearance() }

/**
 * When true (pinned pebbles and full-screen/car-glance contexts), pebbles render permanently open
 * with no collapse chevron or drag handle.
 */

/**
 * The live pull-to-refresh distance (0..1+), published by [Refreshable] so the floating overlays in
 * [GarageScreen] (settings/back buttons) can track the pull in real time instead of only
 * animating once refresh starts.
 */
internal val LocalPullFraction =

    staticCompositionLocalOf<MutableState<Float>> { mutableFloatStateOf(0f) }
