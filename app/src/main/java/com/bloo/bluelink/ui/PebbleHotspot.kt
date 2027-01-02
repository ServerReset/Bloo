package com.bloo.bluelink.ui

import androidx.compose.animation.AnimatedVisibility
import com.bloo.uicommon.windowRect
import com.bloo.uicommon.carryHandle
import com.bloo.uicommon.carryCard
import com.bloo.uicommon.CarryDropZone
import com.bloo.uicommon.LocalCardCarry
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.Alignment
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import com.bloo.uicommon.BlooMotion
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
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
 * picking a card up by its header and putting it down here (see [com.bloo.uicommon.CardCarry]); carried back to the stack it is
 * unpinned. The pinned card is always open.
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
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // No spacedBy: it still inserts gaps around a zero-height child. The pinned card carries its own gap instead.
    val carry = LocalCardCarry.current
    val motion = BlooMotion.current
    // A card in the air over this column opens its place under the controls; the one pinned now makes way for it.
    val carried = carry?.key
    val zoneOpen = carry != null && carried != null && carry.overPinned && carried != primary
    var zoneCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    if (carry != null) carry.pinnedZone = { zoneCoords?.windowRect() }
    val density = androidx.compose.ui.platform.LocalDensity.current
    Column(Modifier.fillMaxWidth().onGloballyPositioned { carry?.pinnedColumn = it }) {
        CompositionLocalProvider(LocalForceExpanded provides true) {
            SinglePebble(primary, v, stateSource, vm, Modifier)
        }
        AnimatedVisibility(
            visible = zoneOpen,
            enter = fadeIn(motion.appear()) + expandVertically(calmSpring(Spring.StiffnessMedium), expandFrom = Alignment.Top),
            // Gone at once when the card lands in it: the card is there.
            exit = if (carry?.landed != null) ExitTransition.None else fadeOut(motion.vanish()) + shrinkVertically(calmSpring(Spring.StiffnessMedium), shrinkTowards = Alignment.Top),
        ) {
            Column {
                Spacer(Modifier.height(GapGroup))
                CarryDropZone(
                    Modifier.fillMaxWidth().height(with(density) { (carry?.cardSize?.height ?: 0).toDp() })
                        .onGloballyPositioned { zoneCoords = it },
                )
            }
        }
        AnimatedContent(
            targetState = pinned,
            transitionSpec = {
                // Carried in by hand it is already there.
                if (carry?.landed != null) (EnterTransition.None togetherWith ExitTransition.None).using(SizeTransform(clip = false))
                else (fadeIn(motion.appear()) + scaleIn(calmSpring(Spring.StiffnessMediumLow), initialScale = 0.96f))
                    .togetherWith(fadeOut(motion.vanish()))
                    .using(SizeTransform(clip = false) { _, _ -> calmSpring(Spring.StiffnessMedium) })
            },
            label = "pinnedPebble",
        ) { section ->
            if (section == null) {
                Box(Modifier.fillMaxWidth())
            } else {
                // Takes no room while it is in the air or another card is over its place; it stays composed, so the copy carried is it.
                val away = carry != null && (carry.key == section || zoneOpen)
                Column(
                    Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, if (away) 0 else placeable.height) { placeable.place(0, 0) }
                    }.graphicsLayer { alpha = if (away) 0f else 1f },
                ) {
                    Spacer(Modifier.height(GapGroup))
                    CompositionLocalProvider(LocalForceExpanded provides true) {
                        val handle = if (carry == null) Modifier else Modifier
                            .carryHandle(carry, section, fromPinned = true)
                            .semantics {
                                customActions = listOf(CustomAccessibilityAction(strings.unpinWord) { vm.setHotspot(v, section); true })
                            }
                        Box(if (carry != null) Modifier.carryCard(carry, section, pinned = true) else Modifier) {
                            SinglePebble(section, v, stateSource, vm, handle)
                        }
                    }
                }
            }
        }
    }
}
