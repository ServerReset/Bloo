package com.bloo.bluelink.ui

import com.bloo.uicommon.BlooMotion
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.UiState
import com.bloo.bluelink.data.Vehicle
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.LocalForceExpanded
import com.bloo.uicommon.calmSpring

/**
 * The car column's pinned cards, two columns only: the controls, always, and under them the one card the person pinned. Pinning is
 * swiping a card into this column (see PinSwipe); the card leaves the stack and grows in here, always open, and swiping it
 * out sends it back.
 */
@Composable
internal fun HotspotSlot(
    v: Vehicle,
    hotspots: List<String>,
    /** State SOURCE. Reading it here confines that to this slot. */
    stateSource: State<UiState>,
    vm: AppViewModel,
    /** Whether the pinned card's slot is there yet: it follows the controls once the page has its two columns. */
    open: Boolean = true,
) {
    val primary = hotspots.firstOrNull() ?: "controls"
    val pinned = hotspots.getOrNull(1)?.takeIf { open }
    var controlsHeight by remember { mutableIntStateOf(0) }
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // No spacedBy: it still inserts gaps around a zero-height child. The pinned card carries its own gap instead.
    val flight = LocalPinFlight.current
    val motion = BlooMotion.current
    Column(
        Modifier.fillMaxWidth().onGloballyPositioned {
            // The pinned place is the foot of the controls, where the card lands. Read live when a card is let go, so it is never stale.
            flight?.pinnedCoords = it
        },
    ) {
        CompositionLocalProvider(LocalForceExpanded provides true) {
            SinglePebble(primary, v, stateSource, vm, Modifier.onSizeChanged {
                controlsHeight = it.height
                flight?.pinnedFootPx = it.height.toFloat()
            })
        }
        AnimatedContent(
            targetState = pinned,
            transitionSpec = {
                // Flown in by hand it is already there.
                if (flight?.landed == true) (EnterTransition.None togetherWith ExitTransition.None).using(SizeTransform(clip = false))
                else (fadeIn(motion.appear()) + scaleIn(calmSpring(Spring.StiffnessMediumLow), initialScale = 0.96f))
                    .togetherWith(fadeOut(motion.vanish()))
                    .using(SizeTransform(clip = false) { _, _ -> calmSpring(Spring.StiffnessMedium) })
            },
            label = "pinnedPebble",
        ) { section ->
            if (section == null) {
                Box(Modifier.fillMaxWidth())
            } else {
                Column {
                    Spacer(Modifier.height(GapGroup))
                    val swipe = rememberPinSwipe(pinned = true, label = strings.unpinWord) { vm.setHotspot(v, section) }
                    CompositionLocalProvider(LocalForceExpanded provides true) {
                        Box(swipe?.card ?: Modifier) { SinglePebble(section, v, stateSource, vm, swipe?.handle ?: Modifier) }
                    }
                }
            }
        }
    }
}
