package com.bloo.bluelink.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import com.bloo.uicommon.lowPowerSoft
import com.bloo.uicommon.ButtonIconOnlySize

/** How long the chevron's one-shot easter-egg spin runs. */
private const val ChevronSpinMs = 500

/** The chevron's flip: 0 when collapsed, 180 when expanded, springing between. [label] shows in the animation inspector. */
@Composable
internal fun rememberChevronRotation(expanded: Boolean, label: String): State<Float> =
    animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = lowPowerSoft(Spring.StiffnessLow),
        label = label,
    )

/** The chevron's 0/180 flip following `expanded`, plus a one-shot long-press spin; shared by both pebble header controls. */
internal class ChevronSpin(
    val rotation: State<Float>,
    val eggSpin: State<Float>,
    private val onSpin: () -> Unit,
) {
    /** Kicks the one-shot easter-egg spin (a long-press on the chevron). */
    fun spin() = onSpin()
}

/** Remembers the flip plus the easter-egg spin: two full turns over half a second, eased in and out. */
@Composable
internal fun rememberChevronSpin(expanded: Boolean, label: String): ChevronSpin {
    val rotation = rememberChevronRotation(expanded, label)
    val egg = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    return remember(rotation) {
        ChevronSpin(rotation, egg.asState()) {
            scope.launch {
                egg.snapTo(0f)
                egg.animateTo(720f, tween(durationMillis = ChevronSpinMs, easing = FastOutSlowInEasing))
                egg.snapTo(0f)
            }
        }
    }
}

/** The chevron glyph itself: a down-arrow that reads as "expand", flipped 180 when open, with the easter-egg spin riding on top. */
@Composable
internal fun ExpandChevronIcon(expanded: Boolean, spin: ChevronSpin, tint: androidx.compose.ui.graphics.Color = androidx.compose.material3.LocalContentColor.current) {
    com.bloo.uicommon.BlooIcon(Icons.Filled.KeyboardArrowDown, modifier = Modifier.size(ButtonIconOnlySize).graphicsLayer {
            rotationZ = spin.rotation.value + spin.eggSpin.value
        }, size = com.bloo.uicommon.IconSize.Standard, tint = tint, description = if (expanded) "Collapse" else "Expand")
}
