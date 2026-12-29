package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole



import com.bloo.uicommon.expandEnterSized
import com.bloo.uicommon.expandExitSized

import com.bloo.uicommon.LocalBackdropBand
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.uicommon.calmSpring
import com.bloo.uicommon.bounceSpring
import kotlin.math.roundToInt
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapSection

/* The hero card's two layers: the photo with the readout over it, and the numbers flying between layouts. */

/** The hero's backdrop: the car photo (sliding and scaling in) and the readout sitting over it. */
@Composable
internal fun BoxScope.HeroBackground(
    cardCoords: MutableState<LayoutCoordinates?>,
    v: Vehicle,
    imageUrl: String?,
    photoExpanded: Boolean,
    height: Dp,
    heroT: Float,
    hasExpandAction: Boolean,
    readout: ChargeReadout,
    hoisted: Boolean,
    statusAlpha: Float,
    reportNumbers: (LayoutCoordinates) -> Unit,
    clearOfText: Boolean = false,
) {
    // The card's coordinate space, which both anchors convert into.
    Spacer(
        Modifier.matchParentSize()
            .onGloballyPositioned { cardCoords.value = it },
    )
    // The clear-text layout eases in and out; the photo's inset follows it. Critically damped, like the card's other sizes.
    val clearT = animateFloatAsState(
        targetValue = if (clearOfText) 1f else 0f,
        animationSpec = calmSpring(Spring.StiffnessMediumLow),
        label = "heroClear",
    )
    // Captured here: the slide transitions' offset lambdas run outside composition.
    val heroPhotoDensity = LocalDensity.current
    AnimatedVisibility(
        visible = photoExpanded,
        // Shared collapse spec plus a slide-and-settle, so the photo reads as an object arriving.
        enter = expandEnterSized() +
            slideInVertically(
                animationSpec = bounceSpring(stiffness = Spring.StiffnessLow),
            ) { with(heroPhotoDensity) { -com.bloo.uicommon.BlooSize.HeroPhotoSlideDistance.roundToPx() } } +
            scaleIn(
                initialScale = com.bloo.uicommon.MotionPopScale,
                animationSpec = bounceSpring(stiffness = Spring.StiffnessLow),
            ),
        exit = expandExitSized() +
            slideOutVertically(
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            ) { with(heroPhotoDensity) { -com.bloo.uicommon.BlooSize.HeroPhotoSlideDistance.roundToPx() } } +
            scaleOut(targetScale = com.bloo.uicommon.MotionExitScale, animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec())) {
        HeroPhotoBackdrop(v, imageUrl, height, aspectRatio = 16f / 9f, clearT = clearT, contained = !clearOfText)
    }
    // A soft, contrast-aware scrim behind the title and readout, only as strong as the photo needs: none on a calm photo, up to half
    // opacity where the text would otherwise sit on the same brightness. Drawn in the draw phase from animated values.
    if (photoExpanded && !clearOfText) {
        val scrimTone = LocalHeroTone.current
        val topA = animateFloatAsState(scrimTone.top?.scrimStrength() ?: 0f, tween(com.bloo.uicommon.MotionScrim), label = "heroScrimTop")
        val bottomA = animateFloatAsState(scrimTone.bottom?.scrimStrength() ?: 0f, tween(com.bloo.uicommon.MotionScrim), label = "heroScrimBottom")
        val topC = if (scrimTone.top?.darkText == true) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color.Black
        val bottomC = if (scrimTone.bottom?.darkText == true) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color.Black
        val topScrim = remember(topC) { androidx.compose.ui.graphics.Brush.verticalGradient(listOf(topC, Color.Transparent)) }
        val bottomScrim = remember(bottomC) { androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, bottomC)) }
        Spacer(
            Modifier.matchParentSize().drawBehind {
                val a = topA.value
                val b = bottomA.value
                // The gradient spans the rect it is drawn into, so the brushes can be kept and
                // the animated part applied as draw alpha instead of a new Brush every frame.
                if (a > com.bloo.uicommon.MotionVisibleEpsilon) drawRect(
                    topScrim, size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.38f), alpha = a,
                )
                if (b > com.bloo.uicommon.MotionVisibleEpsilon) drawRect(
                    bottomScrim,
                    topLeft = androidx.compose.ui.geometry.Offset(0f, size.height * 0.5f),
                    size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.5f),
                    alpha = b,
                )
            },
        )
    }
    // A sibling of the photo, not a child, so it does not inherit the photo's scale settle.
    Box(
        Modifier.align(Alignment.BottomStart).fillMaxWidth()
            // Insets derived from the header's geometry: `start` aligns under the header text, `end` clears the chevron (and expand
            // action), `bottom` sits on the reserved readout slot.
            .padding(
                // Clears the car icon only; the name offset belongs to the numbers Row (`numbersStart`).
                start = lerp(com.bloo.uicommon.BlooSize.HeroCollapsedPadStart, GapSection, heroT),
                // Clears the chevron (76dp), the expand action when present, and one more gap.
                end = lerp(if (hasExpandAction) com.bloo.uicommon.BlooSize.HeroCollapsedEndInset + HeaderButtonSize + GapRow else com.bloo.uicommon.BlooSize.HeroCollapsedEndInset, GapSection, heroT),
                bottom = lerp(com.bloo.uicommon.BlooSize.HeroReadoutBottom, GapSection, heroT),
            ),
    ) {
        // The readout reads LocalContentColor over the photo, so it needs this provider.
        val tone = LocalHeroTone.current
        CompositionLocalProvider(
            LocalContentColor provides heroReadoutColor(tone, heroT),
            LocalBackdropBand provides heroReadoutBand(tone, heroT),
        ) {
            HeroMorphReadout(
                readout,
                heroT,
                onNumbersPositioned = reportNumbers,
                numbersHoisted = hoisted,
                statusAlpha = statusAlpha,
                // Zero: this copy only shows expanded, where it owns the lower-left.
                numbersStart = com.bloo.uicommon.BlooSize.Zero,
            )
        }
    }
}

/** The readout's numbers, hoisted out above the card and flown between the two layouts. */
@Composable
internal fun HeroForeground(
    collapsedNumbers: State<Rect?>,
    expandedNumbers: State<Rect?>,
    hoisted: Boolean,
    heroT: Float,
    readout: ChargeReadout,
    statusAlpha: Float,
    /** What a screen reader offers on the readout beyond reading it (refresh, lock or unlock). */
    actions: List<CustomAccessibilityAction> = emptyList(),
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val from = collapsedNumbers.value ?: expandedNumbers.value
    val to = expandedNumbers.value ?: collapsedNumbers.value
    if (hoisted && from != null && to != null) {
        val x = androidx.compose.ui.util.lerp(from.left, to.left, heroT)
        val y = androidx.compose.ui.util.lerp(from.top, to.top, heroT)
        val w = androidx.compose.ui.util.lerp(from.width, to.width, heroT)
        Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                // The one copy a screen reader hears, as a sentence.
                .clearAndSetSemantics { contentDescription = readout.spoken(strings); customActions = actions },
        ) {
            val tone = LocalHeroTone.current
            CompositionLocalProvider(
                LocalContentColor provides heroReadoutColor(tone, heroT),
                LocalBackdropBand provides heroReadoutBand(tone, heroT),
            ) {
                HeroNumbers(
                    readout, heroT,
                    width = with(LocalDensity.current) { w.toDp() },
                    statusAlpha = statusAlpha,
                )
            }
        }
    }
}

/** The hero as it will look with [imageUrl], for the settings preview: photo, name and readout in the hero's colours. */
@Composable
internal fun HeroPhotoPreview(
    state: UiState, v: Vehicle, imageUrl: String?, metric: Boolean,
    status: VehicleStatus?, clearOfText: Boolean = false,
) {
    val readout = chargeReadoutOf(status, state.hasBattery(v), state.hasFuel(v), state.drivingLabel(v, status), metric, state.placeNames[v.vin])
    val tone by rememberHeroPhotoTone(imageUrl, MaterialTheme.colorScheme.background)
    val cardCoords = remember { mutableStateOf<LayoutCoordinates?>(null) }
    // Clear of the photo, the text sits on the page, so it takes the page's own colour rather than the photo's.
    val textTone = if (clearOfText) pageTone(MaterialTheme.colorScheme.background) else tone
    CompositionLocalProvider(LocalHeroTone provides textTone) {
        Box(Modifier.fillMaxWidth()) {
            // The photo takes its own 16:9 height here, so the height passed is not used.
            HeroBackground(
                cardCoords = cardCoords,
                v = v,
                imageUrl = imageUrl,
                photoExpanded = true,
                height = com.bloo.uicommon.BlooSize.Zero,
                heroT = 1f,
                hasExpandAction = false,
                readout = readout,
                hoisted = false,
                statusAlpha = 1f,
                reportNumbers = {},
                clearOfText = clearOfText,
            )
            DsText(
                v.name,
                modifier = Modifier.align(Alignment.TopStart).padding(GapSection),
                // A headline step that takes the serif when it is on: the car's name is one of the big things.
                role = DsTextRole.PageTitle,
                weight = FontWeight.Bold,
                color = heroTitleOnPhoto(textTone),
            )
        }
    }
}
