package com.bloo.uicommon

import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * The machinery behind every filled pill/rounded-square button: a pill at rest, a rounded rectangle
 * while [active] or pressed, with [active] also driving the highlight colour. Container colours only
 * (foundation-only, no LocalContentColor). Corners animate as a percent of the short side
 * ([pillCornerPercent] to [morphedCornerPercent]); [shapeForCorner] gets the raw [morph] progress and
 * animated [cornerPercent]. Not an M3 `Button`, which cannot morph corner percent per frame.
 */
@Composable
fun MorphButtonCore(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    containerColor: Color,
    activeContainerColor: Color,
    contentPadding: PaddingValues = PaddingValues(horizontal = BlooSize.MicroGap12, vertical = BlooSize.MicroGap8),
    border: BorderStroke? = null,
    /**
     * When null, the disabled container keeps the idle/active fill ("only the label fades").
     */
    disabledContainerColor: Color? = null,
    /** Border used while disabled (overrides [border]). */
    disabledBorder: BorderStroke? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    /** Hold-to-act (the chevron's spin easter egg). Null means click-only. */
    onLongClick: (() -> Unit)? = null,
    pillCornerPercent: Float = PillCornerPercent,
    morphedCornerPercent: Float = MorphedCornerPercent,
    /** Asymmetric shapes get the raw morph progress and animated corner percent; null is the plain pill. */
    shapeForCorner: ((morph: Float, cornerPercent: Int) -> Shape)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val pressed by interactionSource.collectIsPressedAsState()
    // Desktop pointer hover (mouse/trackpad on ChromeOS and tablet windows): the same
    // interaction source the clickable reports presses to, so hover needs no extra listeners.
    // Touch never hovers, so this is inert on phones.
    val hovered by interactionSource.collectIsHoveredAsState()

    // The animated clickable half lives in `MorphChrome` (recomposes every morph frame); the content is a
    // stable sibling. Content decides the size and the chrome uses matchParentSize(): fillMaxSize()
    // children would leave the Box with no intrinsic size. Named apart from the semantics receiver's
    // own onClick/onLongClick.
    val activate = onClick
    val hold = onLongClick
    // A mouse shows the pointing hand over an enabled button.
    Box(
        modifier = modifier
            // The click lives on THIS node (the chrome is silenced) so label, role, disabled state and
            // action are one screen-reader item rather than an unlabelled clickable plus inert text.
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!enabled) {
                    disabled()
                } else {
                    this.onClick { activate(); true }
                    hold?.let { held -> this.onLongClick { held(); true } }
                }
            }
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        MorphChrome(
            pressed = pressed, hovered = hovered, active = active, interactionSource = interactionSource,
            pillCornerPercent = pillCornerPercent, morphedCornerPercent = morphedCornerPercent,
            shapeForCorner = shapeForCorner, activeContainerColor = activeContainerColor,
            containerColor = containerColor, disabledContainerColor = disabledContainerColor,
            disabledBorder = disabledBorder, border = border, enabled = enabled, onLongClick = onLongClick,
            onClick = onClick,
        )
        // Stable content drawn over the chrome; taps reach the chrome below. Wrap-content: gives the button its size.
        Row(
            modifier = Modifier.padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

/** The clickable animated half: shape, clip (ripple tracks it), sprung fill, press scale and click.
 *  The ONLY composable that recomposes per animation frame. */
@Composable
private fun BoxScope.MorphChrome(
    pressed: Boolean,
    hovered: Boolean,
    active: Boolean,
    interactionSource: MutableInteractionSource,
    pillCornerPercent: Float,
    morphedCornerPercent: Float,
    shapeForCorner: ((morph: Float, cornerPercent: Int) -> Shape)?,
    activeContainerColor: Color,
    containerColor: Color,
    disabledContainerColor: Color?,
    disabledBorder: BorderStroke?,
    border: BorderStroke?,
    enabled: Boolean,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
) {
    // `active` drives the morph only for a standalone button (shapeForCorner == null): connected halves
    // react to press only, or their seam corners would disagree with the neighbour's.
    val morph by animateFloatAsState(
        targetValue = if ((active && shapeForCorner == null) || pressed) 1f else 0f,
        animationSpec = softSpring(Spring.StiffnessLow),
        label = "morphProgress",
    )
    val cornerPercent = (pillCornerPercent + (morphedCornerPercent - pillCornerPercent) * morph).roundToInt()
    // At rest the shape never changes, so one instance is reused: a fresh RoundedCornerShape on
    // every recomposition kept the clip layer dirty when a pebble expanded and composed dozens of
    // buttons at once (the Pixel attributed 632 ms of one stall to layer matrix updates here).
    val restingShape = remember(pillCornerPercent) { RoundedCornerShape(percent = pillCornerPercent.roundToInt()) }
    val shape = shapeForCorner?.invoke(morph, cornerPercent)
        ?: if (morph == 0f) restingShape else RoundedCornerShape(percent = cornerPercent)
    // One animated fill for every state, disabled included, so toggling enabled eases instead of snapping.
    val fill by animateColorAsState(
        targetValue = when {
            !enabled && disabledContainerColor != null -> disabledContainerColor
            active -> activeContainerColor
            // Hover lightens the fill one token step (the Hand cursor is set on the parent).
            // Active fills keep theirs: connected halves must match at the seam.
            hovered && enabled -> hoverFill(containerColor)
            else -> containerColor
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "morphBg",
    )
    val resolvedBorder = if (!enabled) (disabledBorder ?: border) else border
    // The caller's BorderStroke is read here on every morph frame (cheap; same reference).
    Box(
        Modifier
            // matchParentSize(), NOT fillMaxSize(): fillMaxSize() would inflate un-weighted buttons in a
            // Row and collapse to zero height under an unbounded height.
            .matchParentSize()
            .clip(shape)
            .then(
                if (resolvedBorder != null) {
                    Modifier.background(color = fill, shape = shape).border(resolvedBorder, shape)
                } else {
                    Modifier.background(color = fill, shape = shape)
                },
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            // Pointer and keyboard still reach this node; what a screen reader hears is the parent's.
            .clearAndSetSemantics {},
    )
}

/** The fill of a hovered enabled button: [container] lightened toward white by [BlooAlpha.HoverTint]. */
internal fun hoverFill(container: Color): Color = lerp(container, Color.White, BlooAlpha.HoverTint)
