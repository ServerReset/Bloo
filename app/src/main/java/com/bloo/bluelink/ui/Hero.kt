package com.bloo.bluelink.ui

import com.bloo.uicommon.PebbleShell

import com.bloo.uicommon.PebbleHeaderAction

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.lerp
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.uicommon.calmSpring
import com.bloo.bluelink.data.HERO_PHOTO_SECTION
import com.bloo.uicommon.AppIcons

/**
 * The car's hero card: photo/visual on top, [ChargeFuelBar] below. Corner radius eases 24dp-40dp
 * with `charging`; fades and slides up on first composition.
 */
@Composable
internal fun HeroHeader(
    v: Vehicle,
    status: VehicleStatus?,
    imageUrl: String?,
    hasBattery: Boolean,
    hasFuel: Boolean,
    vm: AppViewModel,
    modifier: Modifier = Modifier,
    drivingLabel: String? = null,
    height: Dp = com.bloo.uicommon.BlooSize.HeroDefaultHeight,
    metric: Boolean = false,
    /** The stored choice for [text clear of the photo][setTextClearPhoto]; null leaves it to the photo (a cut-out is clear by default). */
    textClear: Boolean? = null,
    /** Whether the photo box is showing; passed in, not collected, so the hero does not recompose on unrelated state. */
    photoExpanded: Boolean = true,
    /** The hero's trailing header control; when set (the grid's full-screen button) it replaces the expand chevron. */
    headerAction: PebbleHeaderAction? = null,
) {
    // The hero is a pebble on PebbleShell; its body collapses with the shared transition, so no photo collapse logic here.
    val readout = chargeReadoutOf(status, hasBattery, hasFuel, drivingLabel, metric)
    // 0 collapsed, 1 expanded: what the readout morph lerps on. Critically damped, since it drives a size.
    // The hero's body is open when the user's own choice says so.
    val heroShown = photoExpanded
    val heroTState = animateFloatAsState(
        targetValue = if (heroShown) 1f else 0f,
        animationSpec = calmSpring(Spring.StiffnessMediumLow),
        label = "heroMorph",
    )
    // Not read in this body: each slot reads heroTState itself, so a morph frame recomposes only those slots. Thresholds
    // change once, not per frame.
    val trailingGone by remember { androidx.compose.runtime.derivedStateOf { heroTState.value > com.bloo.uicommon.MotionHeroTrailingStart } }

    // Delayed only going in; collapsing fades at once. A wall-clock delay, since heroT is a spring with no fixed duration.
    fun statusAlpha(heroT: Float): Float {
        val t = ((heroT - 0.15f) / 0.5f).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    // ---- The travelling numbers -------------------------------------------
    // One instance of percentage and range, positioned by measuring both anchors in the card's space, so it is a plain lerp.
    val cardCoords = remember { mutableStateOf<LayoutCoordinates?>(null) }
    // Position AND width: the overlay needs the width to space percentage and range apart.
    val collapsedNumbers = remember { mutableStateOf<Rect?>(null) }
    val expandedNumbers = remember { mutableStateOf<Rect?>(null) }
    // Until both ends are measured the anchors paint themselves. Derived, since the rects change every frame and only
    // whether all three exist matters.
    val hoisted by remember {
        androidx.compose.runtime.derivedStateOf {
            cardCoords.value != null && collapsedNumbers.value != null && expandedNumbers.value != null
        }
    }
    fun report(into: androidx.compose.runtime.MutableState<Rect?>) =
        { coords: LayoutCoordinates ->
            val card = cardCoords.value
            if (card != null && coords.isAttached) {
                val origin = card.localPositionOf(coords, Offset.Zero)
                into.value = Rect(
                    origin,
                    androidx.compose.ui.geometry.Size(
                        coords.size.width.toFloat(),
                        coords.size.height.toFloat(),
                    ),
                )
            }
        }

    // The name's colour follows the morph from surface to the scrim's light tone (snapping flashes white on white), in
    // eighths, so the card recomposes eight times, not every frame.
    val titleStep by remember { androidx.compose.runtime.derivedStateOf { (heroTState.value * 8f).roundToInt() / 8f } }
    // The photo behind title and readout decides their colours, judging each band's worst part.
    val photoTone by rememberHeroPhotoTone(imageUrl, MaterialTheme.colorScheme.background)
    // A cut-out car photo starts out floating (see clearOfText below) unless the car's own choice says otherwise.
    val cutout = imageUrl != null && isCutoutPhoto(imageUrl)
    val clearOfText = textClear ?: cutout
    // A floating photo (name and charge on the page around it) has no edge and no glass; everything else is a card.
    val floating = clearOfText && heroShown
    // A screen reader's actions menu on the readout: the three things most wanted of a car, without hunting for the buttons.
    val doorLocked = status?.doorLock
    val spokenActions = remember(v.vin, v.name, doorLocked) {
        listOf(
            CustomAccessibilityAction("Refresh ${v.name}") { vm.refreshStatus(v); true },
            CustomAccessibilityAction(if (doorLocked == true) "Unlock ${v.name}" else "Lock ${v.name}") {
                if (doorLocked == true) vm.unlock(v) else vm.lock(v)
                true
            },
        )
    }
    // Clear of the photo, the title and readout sit on the page, so they take the page's colour, not the photo's.
    val tone = if (clearOfText) pageTone(MaterialTheme.colorScheme.background) else photoTone
    val heroTitleColorNow = heroTitleColor(tone, titleStep)
    // The car's name is one of the big things: its title step takes the display face, which is the serif when that is on.
    val type = MaterialTheme.typography
    val heroType = remember(type) { type.copy(titleMedium = type.titleMedium.copy(fontFamily = type.displayMedium.fontFamily)) }
    CompositionLocalProvider(LocalHeroTone provides tone) {
        MaterialTheme(typography = heroType) {
        PebbleShell(
            expanded = heroShown,
            // A collapsed card always has its edge. The setting and a cut-out only take the edge off the open card.
            edge = !floating,
            // The photo fills the card, so there is no glass to see.
            glass = false,
            onToggle = { vm.togglePebble(v, HERO_PHOTO_SECTION) },
            icon = AppIcons.DirectionsCar,
            title = v.name,
            modifier = modifier,
            titleColor = heroTitleColorNow,
            // The hero's chevron, unless a header control (the full-screen button) takes the slot.
            headerAction = headerAction,
            canToggle = headerAction == null,
            // The only pebble that grows its title: here it is the car's name, so it reads as the card taking over.
            growTitleOnExpand = true,
            // A floating photo has the name and the icon on the page: they are the chevron's height, so they read as the card's name.
            largeHeader = floating,
            // No `summary`: the bar is the summary. The photo is the background behind the header row.
            background = {
                val t = heroTState.value
                HeroBackground(cardCoords, v, imageUrl, heroShown, height, t, false, readout, hoisted, statusAlpha(t), report(expandedNumbers), clearOfText)
            },
            // The travelling numbers, as `foreground` so they cross the header above its buttons.
            foreground = {
                val t = heroTState.value
                HeroForeground(collapsedNumbers, expandedNumbers, hoisted, t, readout, statusAlpha(t), actions = spokenActions)
            },
            // Collapsed: name, percentage and range on one row over the bar. No SharedTransitionLayout: its lookahead pass costs
            // swipe frames.
            titleTrailing = if (trailingGone && !hoisted) null else {
                {
                    HeroCollapsedNumbers(readout, heroTState.value, onPositioned = report(collapsedNumbers), hoisted = hoisted)
                }
            },
            summary = null,
            headerContent = {
                // A reservation, not content, keeping header text off the readout; derived from the readout's tokens.
                val collapsedReadoutHeight = com.bloo.uicommon.BlooSize.MicroGap + com.bloo.uicommon.BlooSize.ChargeBar
                // Plus the readout's bottom inset, or the reservation is one gap short and the readout crosses the title row.
                val full = collapsedReadoutHeight + com.bloo.uicommon.BlooSize.HeroReadoutBottom
                // Shrinks in the layout phase, so the header is re-measured per frame but never recomposed. No graphicsLayer: an
                // alpha on an empty Box allocates a layer per frame.
                Spacer(
                    Modifier.fillMaxWidth().layout { measurable, constraints ->
                        val h = lerp(full, com.bloo.uicommon.BlooSize.Zero, heroTState.value).roundToPx().coerceAtLeast(0)
                        val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                        layout(p.width, h) { p.place(0, 0) }
                    },
                )
            },
        ) {
            // Empty by design: the expanded photo and readout are in `background`, positioned against the image.
            Spacer(Modifier.height(com.bloo.uicommon.BlooSize.Zero))
        }
    }
        }
    }
