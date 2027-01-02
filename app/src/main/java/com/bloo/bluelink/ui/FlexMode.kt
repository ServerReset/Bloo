package com.bloo.bluelink.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.UiState
import com.bloo.uicommon.BlooMotion
import com.bloo.uicommon.FireworksOverlay
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.LocalForceExpanded
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.safeBottomInsets
import com.bloo.uicommon.safeTopInsets
import androidx.compose.foundation.layout.asPaddingValues
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Flex mode: a clamshell held half open. The upright half is the car on show, the flat half is its controls, laid out around the hinge.
 *
 * Hidden in it: tap the car and it takes off to the right and comes back round from the left; hold it and fireworks go up. Neither
 * sends anything to the real car.
 */
@Composable
internal fun FlexMode(fold: FoldState, state: State<UiState>, vm: AppViewModel, modifier: Modifier = Modifier) {
    val vehicles by remember { androidx.compose.runtime.derivedStateOf { state.value.vehicles } }
    val index by vm.currentIndex.collectAsStateWithLifecycle()
    val v = vehicles.getOrNull(index) ?: vehicles.firstOrNull() ?: return
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    // The lap: 0 parked, 1 gone off to the right, then in again from -1.
    val lap = remember { Animatable(0f) }
    var fireworks by remember { mutableIntStateOf(0) }
    val spec = BlooMotion.current.arrive<Float>()
    val top = safeTopInsets.asPaddingValues().calculateTopPadding()
    val bottom = safeBottomInsets.asPaddingValues().calculateBottomPadding()
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).testTag("flex")) {
        Box(
            Modifier.fillMaxWidth().height(with(density) { fold.hingeTop.toDp() }).padding(top = top, start = GapGroup, end = GapGroup)
                .pointerInput(v.vin) {
                    detectTapGestures(
                        onTap = {
                            if (!lap.isRunning) {
                                scope.launch {
                                    haptics?.diceRoll()
                                    lap.animateTo(1f, spec)
                                    lap.snapTo(-1f)
                                    lap.animateTo(0f, spec)
                                    haptics?.tick()
                                }
                            }
                        },
                        onLongPress = { haptics?.heavy(); fireworks++ },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxWidth().graphicsLayer { translationX = lap.value * size.width * LapReach }) {
                CompositionLocalProvider(LocalHeroPhotoCap provides with(density) { (fold.hingeTop * FlexPhotoShare).roundToInt().toDp() }) {
                    CriticalContent(v, state, vm, heroAction = null)
                }
            }
            if (fireworks > 0) androidx.compose.runtime.key(fireworks) { FireworksOverlay(Modifier.fillMaxSize()) }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.height(with(density) { (fold.hingeBottom - fold.hingeTop).coerceAtLeast(0).toDp() }))
        // The flat half, under the fingers: the controls, climate and charging, always open.
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(start = GapGroup, end = GapGroup, top = GapGroup, bottom = bottom + 8.dp),
            verticalArrangement = Arrangement.spacedBy(GapGroup),
        ) {
            CompositionLocalProvider(LocalForceExpanded provides true) {
                for (section in listOf("controls", "climate", "charge")) {
                    if (state.value.isSectionAvailable(v, section)) SinglePebble(section, v, state, vm, Modifier)
                }
            }
        }
    }
}

/** How far off the car drives on its lap, in widths, and how much of the upright half its photo takes. */
private const val LapReach = 1.2f
private const val FlexPhotoShare = 0.45f
