package com.bloo.uicommon

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * EVERY VALUE THAT DECIDES HOW BLOO LOOKS AND MOVES, in one file, for the phone, the watch and the widget alike. Change a value here
 * and it changes everywhere it is used; no screen keeps a number of its own.
 *
 *   Colour      the base palette is com.bloo.bluelink.data.BlooColors (in :shared, so the widget and notifications read it too);
 *               the theme palettes' own colours are in BlooPalette below.
 *   Look        BlooAlpha (how see-through), BlooGlass (blur, veil, rims, sheen), BlooShadow, BlooShape (corners),
 *               BlooRefraction (the search pill's liquid glass), BlooWatch, BlooChargeBar.
 *   Motion      dampings and springs, Motion* durations, effect timings, pacing, the aurora's tick.
 *   Spacing     SpaceUnit and the Gap* steps.
 *   Sizes       IconSize, BadgeSize, BlooSize (the app's shared control and bar sizes).
 *   Type        BlooTypography.kt (the type scale, with the fonts it loads).
 */

// ======================================================================================================================
// Look: transparency, glass and blur, shadows, shapes, the watch, the charge bar, refraction
// ======================================================================================================================

/*
 * The values that set Bloo's look, in one place, for the phone and the watch. Colours are in :shared's BlooColors (the widget and the
 * notifications read them too), motion is in BlooMotion, spacing in Spacing. Everything else that decides how a surface looks
 * (how see-through, how round, how much glass and shadow) is here, so the look is tuned by changing a value here, not in each screen.
 */

/** How see-through things are, as the alpha a colour is drawn at. One scale, so the same kind of thing looks the same everywhere. */
object BlooAlpha {
    /** A hairline border on a control or a field (outline colour). */
    const val Hairline = 0.18f

    /** A climate tile's tint blended toward the surface (cool and heat alike). */
    const val ClimateTintBlend = 0.45f

    /** The tinted disc behind an icon badge (the badge's own colour). */
    const val BadgeFill = 0.15f

    /** The unfilled track of a progress bar or a gauge (on-surface colour). */
    const val Track = 0.12f

    /** A tinted panel inside a card (a container colour; see the app's PanelTone). */
    const val Panel = 0.5f

    /** How far a hovered button fill lightens toward white (mouse/trackpad hover on desktop-class windows; see MorphChrome). */
    const val HoverTint = 0.12f

    /** The faintest panel: a breath of the content colour, so a group reads as one without a visible box. */
    const val Faint = 0.06f

    /** A secondary icon beside text, and a heading a step below body text. */
    const val MutedIcon = 0.7f
    const val Heading = 0.85f

    /** A page dot that is not the current one. */
    const val InactiveDot = 0.3f

    /** Secondary text, a step below body text: strong enough to read on busy glass, still a step below so a value stands out beside its label. */
    const val SecondaryText = 0.88f

    /** The soft halo behind text on glass (surface colour), so it reads over any backdrop. */
    const val TextHalo = 0.65f

    /** A faint wash of the raised surface colour behind a group of controls inside a card. */
    const val Wash = 0.36f

    /** The ticks along a slider: on its filled part, and on its empty track. Also a scroll bar's thumb. */
    const val TickOnFill = 0.7f
    const val TickOnTrack = 0.5f

    /** The edge round the panel that is chosen (a picked climate preset). */
    const val SelectedRim = 0.45f

    /** Something shown but not the one in focus: another car's marker on the map. */
    const val NotFocused = 0.7f

    /** A coloured end of a track (the heat and cool ends of a two-way seat slider), and a bar that fades in to its colour. */
    const val TrackTint = 0.30f
    const val DividerFaint = 0.35f
    const val PulsePeak = 0.35f
    const val DeckAccentWash = 0.12f
    const val WearMutedText = 0.72f
    const val FadeFrom = 0.45f

    /** A drop target's edge before it lights (it blends to the primary colour as a dragged row nears). */
    const val DropTargetRim = 0.5f

    /** A drag handle, the edge round a photo, and the soft halo round a dot on the map. */
    const val Handle = 0.55f
    const val PhotoEdge = 0.85f
    const val MarkerHalo = 0.22f

    /** An icon drawn straight on a filled colour (the car stand-in on the widget picker's tile), and the dim over a photo behind a choice. */
    const val IconOnFill = 0.8f
    const val PhotoDim = 0.6f

    /** The open map's backing in the dark theme, under its tiles. */
    const val MapBacking = 0.3f
}

/** One drop shadow: how dark ([alpha], of black), how soft ([blur]) and how far it falls ([dropY]). */
data class ShadowSpec(val alpha: Float, val blur: androidx.compose.ui.unit.Dp, val dropY: androidx.compose.ui.unit.Dp)

/** Every shadow the app casts. Dark themes carry a real shadow; light ones a soft contact shadow, as heavy black smudges a pale page. */
/** The glass: how much it blurs, how much tint it keeps, and the light along its edge. */

object BlooGlass {
    /** The tint the status-bar strip lays over the page. */
    const val StatusStripTint = 0.18f

    // The moving sheen on a liquid rim (GlassChrome): peaks, half-widths, slant and reach.
    const val SheenGlowPeak = 0.40f
    const val SheenCorePeak = 0.85f
    const val SheenGlowHalfWidth = 0.40f
    const val SheenCoreHalfWidth = 0.13f
    const val SheenSlant = 0.45f
    const val SheenReach = 0.15f
    /** How far a glass surface blurs what is behind it, and a card's slightly softer blur. */
    val BlurRadius = androidx.compose.ui.unit.Dp(20f)
    val CardBlurRadius = androidx.compose.ui.unit.Dp(22f)

    /** The soft blur on content scrolling out under the screen's edge: a horizontal strip's, and a page's rows near top or bottom. */
    val EdgeBlurStrip = androidx.compose.ui.unit.Dp(3f)
    val EdgeBlurRows = androidx.compose.ui.unit.Dp(4f)
    /** How far before the edge a row starts to fade and soften. */
    val EdgeFadeRows = androidx.compose.ui.unit.Dp(48f)

    /** The app behind the lock screen, blurred (dp). */
    const val LockBlurDp = 22f

    /** The faint frost over a control that cannot be pressed yet, and the watch backdrop's blur. */
    val InertBlur = androidx.compose.ui.unit.Dp(1.2f)
    val WatchBlur = androidx.compose.ui.unit.Dp(10f)

    /** The halo behind secondary text on glass, in px. */
    const val TextHaloBlurPx = 9f

    /** The widget preview's photo blur for the "soft" and "strong" choices (the light choice is sharp). */
    val WidgetPhotoBlurSoft = androidx.compose.ui.unit.Dp(2f)
    val WidgetPhotoBlurStrong = androidx.compose.ui.unit.Dp(8f)

    /** The tint a glass card keeps over the page: enough to read text on, little enough to look frosted. */
    const val CardVeil = 0.34f

    /**
     * The tint over a dialog's blurred backdrop. Dense enough that the page behind it (only lightly frosted, see [InertBlur]) cannot show
     * through a dialog's text and fight it, still translucent so it reads as glass.
     */
    const val DialogVeil = 0.86f

    /** A card's fill where there is no blur: solid enough to read, and see-through while a card is picked up. */
    const val CardFillNoBlur = 0.82f

    /**
     * How solid a surface is where there is no backdrop to blur (an XR spatial panel floating over
     * the environment): a thin blur tint would leave nothing to read against.
     */
    const val NoBackdropFill = 0.92f
    const val CardFillLifted = 0.30f

    /** The frosted rim on chrome: brightest at the top, faintest midway. */
    const val RimTop = 0.24f
    const val RimMiddle = 0.10f
    const val RimBottom = 0.16f

    /** The liquid rim's line width, in dp, and its light: top-left, two midpoints, bottom-right, for the dark and the light theme. */
    const val LiquidLineDp = 1.25f
    val LiquidRimDark = floatArrayOf(0.62f, 0.22f, 0.14f, 0.28f)
    val LiquidRimLight = floatArrayOf(0.9f, 0.20f, 0.16f, 0.55f)

    /** How much of the tilt sheen along a pebble's edge the light theme shows (the dark theme shows all of it). */
    const val SheenLightSoften = 0.8f

    /** The glow along a card's top lip, and how far down it reaches (dp). */
    const val LipDark = 0.14f
    const val LipLight = 0.35f
    const val LipReachDp = 28f

    /** The lit pill of a segmented control: a sheen from the top, a little shade at the foot, and a rim brightest at the top. */
    const val PillSheen = 0.30f
    const val PillShade = 0.10f
    const val PillRimTop = 0.55f
    const val PillRimBottom = 0.12f

    /** A slider's fill fading in toward its thumb, and the glow under the thumb while it is held. */
    const val SliderFillTail = 0.82f
    const val SliderGlow = 0.38f

    /** The app backdrop's two soft theme glows, where the aurora is off (primary at the top left, tertiary at the bottom right). */
    const val BackdropGlowPrimary = 0.22f
    const val BackdropGlowTertiary = 0.18f

    /** The search pill's glow, from its top (brighter while open) to its foot. */
    const val SearchGlowOpen = 0.65f
    const val SearchGlowRest = 0.4f
    const val SearchGlowFoot = 0.05f

    /** The tint of a glass chip (the search pills) and of the nearly solid settings tab. */
    const val ChipTint = 0.5f
    const val TabTint = 0.97f

    /** The floating search pill and mode tab: enough of the theme's surface over the blur that page text behind them cannot be read. */
    const val ChromeFrostTint = 0.62f

    /** The search surfaces' own fills: the result pill and the panel over a blurred page, and either one without blur. */
    const val SearchPillTint = 0.66f
    const val SearchPanelTint = 0.6f
    const val SearchSolidTint = 0.96f

    /** The scrim behind the open search layer: frosted over a blurred page, nearly solid without. */
    const val SearchScrimFrosted = 0.46f
    const val SearchScrimSolid = 0.9f

    /** The sheen laid across glass: light at the top-left, almost none mid-way, a little at the far corner. */
    const val SheenStart = 0.09f
    const val SheenMiddle = 0.01f
    const val SheenEnd = 0.04f

    // Watch-specific glass values, under the same roof as the phone ones.
    object Watch {
    /** A control's fill (a stat row, a pebble, a cancel button). */
    const val ControlFill = 0.55f

    /** An icon badge's disc and the face's ring track. */
    const val BadgeFill = 0.2f
    const val RingTrack = 0.16f

    /** The dark veil under a caption over a photo, and the pull-to-refresh disc's glass fill and rim. */
    const val PhotoScrim = 0.35f
    const val DiscFill = 0.10f
    const val DiscRim = 0.35f
    }

    // The optical refraction values (GlassRefraction).
    object Refraction {
    /** The milky backing at the frostiest clarity (none at the clearest), and the blur from frosty to clear (dp). */
    const val BackingMax = 0.9f
    const val BlurFrosty = 18f
    const val BlurClear = 1.5f

    const val Strength = 0.85f
    const val HeightFraction = 0.35f
    const val DisplacementDp = 18f
    const val UltraDisplacementDp = 36f
    const val DetailIntensity = 0.7f
    const val EdgeDp = 16f
    const val UltraEdgeDp = 30f
    const val ColourFringe = 0.4f
    const val Specular = 0.7f
    const val AmbientResponse = 0.45f
    const val WhitePoint = 0.05f
    const val ChromaMultiplier = 1.1f
    const val Contrast = 0.04f
    }

    // Every shadow the app casts, under the same roof as the glass that casts them.
    object Shadow {
    /** A card or a floating surface in the dark theme (also [dropShadow]'s default). */
    val Dark = ShadowSpec(alpha = 0.38f, blur = androidx.compose.ui.unit.Dp(14f), dropY = androidx.compose.ui.unit.Dp(5f))

    /** A card raised by [themedDropShadow]-style helpers: the dark one, a little closer to the page. */
    val DarkRaised = ShadowSpec(alpha = 0.38f, blur = androidx.compose.ui.unit.Dp(14f), dropY = androidx.compose.ui.unit.Dp(4f))

    /** The light theme's contact shadow under floating glass. */
    val LightContact = ShadowSpec(alpha = 0.06f, blur = androidx.compose.ui.unit.Dp(8f), dropY = androidx.compose.ui.unit.Dp(1f))

    /** The halo round chrome over a photo or the map, so it holds its edge on any background (dark, then light). */
    val HaloDark = ShadowSpec(alpha = 0.30f, blur = androidx.compose.ui.unit.Dp(10f), dropY = androidx.compose.ui.unit.Dp(0f))
    val HaloLight = ShadowSpec(alpha = 0.05f, blur = androidx.compose.ui.unit.Dp(6f), dropY = androidx.compose.ui.unit.Dp(0f))
    }
}

/** The watch's own strengths: its screen is black, so fills and tracks sit a step stronger than the phone's to read at all. */
/** The charge bar's tracks, which must read on a plain card (collapsed) and on the hero photo's scrim (open). */
object BlooChargeBar {
    const val TrackOnCard = 0.30f
    const val TrackOnPhoto = 0.42f

    /** The part past the charge limit, over a dark and over a light card. */
    const val PastLimitOnDark = 0.30f
    const val PastLimitOnLight = 0.24f
    const val DimOnDark = 0.13f
    const val DimOnLight = 0.14f

    /** The glint that runs along a charging bar. */
    const val Glint = 0.38f
}

/** The search pill's liquid glass (see GlassRefraction): the normal look, then Ultra glass, which pushes every part to its ceiling. */
/**
 * Corners, nested concentric: an open card's corner, and one step less for every surface inside it (a panel, a tile, a notice), so an
 * inner corner never bulges against the card around it.
 */
object BlooShape {
    /**
     * THE corner radius. Every corner step in the app derives from this one value (the nested
     * concentric steps below, BlooSize's Corner* steps, the seam corners), so retuning the
     * app's roundness - or softening it for accessibility - is a one-line change here.
     */
    val Radius = androidx.compose.ui.unit.Dp(16f)

    val CardCorner = Radius + androidx.compose.ui.unit.Dp(8f)
    val InnerCorner = Radius

    /** A text field (the segmented control's track is a full pill, see MorphSegmented). */
    val Field = Radius
    val Segment = Radius - androidx.compose.ui.unit.Dp(4f)

    /** The floating search pill, a search result's card, and the widget picker's preview card. */
    val SearchPill = Radius + androidx.compose.ui.unit.Dp(14f)
    val SearchResult = Radius + androidx.compose.ui.unit.Dp(8f)
    val WidgetPreview = Radius + androidx.compose.ui.unit.Dp(8f)

    /** A photo thumbnail, the map bar's car thumbnail, its drag handle, and a caption over a watch photo. */
    val Photo = Radius - androidx.compose.ui.unit.Dp(8f)
    val Thumbnail = Radius - androidx.compose.ui.unit.Dp(6f)
    val Handle = Radius - androidx.compose.ui.unit.Dp(14f)
    val WatchCaption = Radius + androidx.compose.ui.unit.Dp(2f)
}

// ======================================================================================================================
// Motion: dampings, springs, durations, effect timings, pacing
// ======================================================================================================================

/**
 * The standard damping for most transitions: slightly overdamped so motions settle without oscillation.
 */
const val SoftDamping = 0.82f

/**
 * The one bounce in the app (the search bar's): with [Spring.StiffnessLow] it stretches a little past
 * rest and settles slowly. Drags, fades and sizes use non-bouncy springs instead.
 */
const val BounceDamping = 0.6f

/** A value landing with a small overshoot: a slider thumb settling, a toast arriving, a segment sliding over. */
const val SettleDamping = 0.75f

/** Slightly underdamped (0.95) for a smoother pebble close that isn't stiff. */
const val PebbleCloseDamping = 0.95f

/** The stiffness a pebble's body opens with (its staggered rows run on the same spring). */
val PebbleOpenStiffness = Spring.StiffnessMediumLow

/** Damping for the press spring: high enough not to ring. */
const val PressDamping = 0.88f

/** A calm, almost-critically damped spring: the default for settles that must not wobble. */
const val GentleDamping = 0.9f

/** A playful wobble: a dropped row landing, a stretched disc snapping back, a car marker crossing the map's edge. */
const val WobbleDamping = 0.4f

/**
 * The stiffness for things that pop up and float: pop-ups, toasts and the badge on a card. Fast enough to rise quickly, and with
 * [FloatingDamping] it carries a couple of small swings before it settles, roughly a second in all.
 */
const val FloatingStiffness = 200f

/**
 * The damping for pop-ups, toasts and badges. Keep it low: higher values lose the second swing and read as a snap.
 */
const val FloatingDamping = 0.6f

/**
 * The morph button's two corner states, as a percentage of the shorter side: a pill at rest, a
 * rounded rectangle while active or pressed.
 */
const val PillCornerPercent = 50f
const val MorphedCornerPercent = 28f

/**
 * The app's bounce as a spring: [BounceDamping] at [stiffness]. For coroutines and top-level values, where no composable can run.
 */
fun <T> bounceSpring(stiffness: Float = Spring.StiffnessLow): SpringSpec<T> = spring(dampingRatio = BounceDamping, stiffness = stiffness)

/** The same bounce, leaning to a plain tween under battery saver (see [lowPowerAwareSpring]). For composables. */
@Composable
fun <T> lowPowerBounce(stiffness: Float = Spring.StiffnessLow) = lowPowerAwareSpring<T>(dampingRatio = BounceDamping, stiffness = stiffness)

/**
 * A spring that settles without overshoot: the fades, sizes and drags that must not bounce. [stiffness] is one of Spring's own constants.
 * For coroutines and top-level values.
 */
fun <T> calmSpring(stiffness: Float): SpringSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffness)

/** The same calm spring, leaning to a plain tween under battery saver (see [lowPowerAwareSpring]). For composables. */
@Composable
fun <T> lowPowerCalm(stiffness: Float) = lowPowerAwareSpring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffness)

/**
 * A soft spring: [SoftDamping], slightly overdamped, so a value settles without ringing. For coroutines and top-level values.
 */
fun <T> softSpring(stiffness: Float): SpringSpec<T> = spring(dampingRatio = SoftDamping, stiffness = stiffness)

/** The same soft spring, leaning to a plain tween under battery saver (see [lowPowerAwareSpring]). For composables. */
@Composable
fun <T> lowPowerSoft(stiffness: Float) = lowPowerAwareSpring<T>(dampingRatio = SoftDamping, stiffness = stiffness)

/** A pop-up's spring: [FloatingDamping] at [FloatingStiffness]. For coroutines and top-level values. */
fun <T> floatingSpring(): SpringSpec<T> = spring(dampingRatio = FloatingDamping, stiffness = FloatingStiffness)

/** A pop-up's spring, leaning to a plain tween under battery saver. For composables. */
@Composable
fun <T> lowPowerFloating() = lowPowerAwareSpring<T>(dampingRatio = FloatingDamping, stiffness = FloatingStiffness)

/**
 * The ease for anything that charges (slow start, fast middle, slow finish), shared by phone and watch so
 * every part of a charge animation moves the same way.
 */
val ChargeRampEasing: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

// ---- Durations (ms) -----------------------------------------------------------------------------------------------------------
//
// Every tween length the apps use, so the same kind of transition takes the same time everywhere. Springs above set their own timing.

const val MotionImmediate = 1    // reduced-motion stand-in: effectively instant
const val MotionInstant = 90   // a leaving element that should just be gone
const val MotionQuick = 120    // the briefest fade (map chrome, plain-motion stand-ins)
const val MotionFast = 140     // micro feedback, hints leaving
const val MotionPlain = 160    // what a spring becomes under reduced motion or power saving
const val MotionShort = 180    // fades and small slides
const val MotionIntro = 260    // a list row's first entrance
const val MotionMedium = 320   // panels, cards, colour sweeps
const val MotionLong = 400     // large or emphasised moves

// ---- Effects: each one-off animation's own timing, named here so every motion in the app is set in this file (ms) ----
const val MotionScreenSwitch = 480   // one whole screen giving way to another
const val MotionRevealIn = 360       // a card's content arriving as it opens, after MotionRevealDelay
const val MotionRevealDelay = 150
const val MotionRevealOut = 220      // and leaving as it closes
const val MotionScrim = 300          // hero photo scrims easing between tones

// Animation scale factors (the springs' companions): pops start small and settle at 1, exits shrink away.
const val MotionPopScale = 0.85f            // a card/title settling in from a slight shrink
const val MotionExitScale = 0.9f            // a card shrinking away as it leaves
const val MotionBadgePopScale = 0.6f        // the update badge's pop in and out
const val MotionPillRestScale = 0.92f       // the centred pill at rest, before it grows on open
const val MotionPillGrowDelta = 0.08f       // ...and the grow to full size (rest + delta = 1)
const val MotionCascadeStartScale = 0.82f   // a cascading row's first frame
const val MotionCascadeGrowDelta = 0.18f    // ...and its grow to full size (start + delta = 1)
const val MotionRevealStretch = 1.04f       // a revealed line's slight horizontal stretch as it lands
const val MotionSelectRestScale = 0.94f     // an unselected car card in the widget picker, held slightly small
const val MotionPressScale = 0.98f          // a watch face quadrant while pressed
const val MotionPressBlend = 0.5f           // a pressed watch quadrant's fill halfway to its pressed colour
const val MotionScreenAwayDim = 0.4f        // a screen leaving sideways dims by this much at full travel
const val MotionEdgeFadeDim = 0.5f          // a row fading at a horizontal scroll edge (vertical: the stronger pair below)
const val MotionEdgeFadeDimStrong = 0.55f   // a row fading at a vertical scroll edge
const val MotionInertDimBlur = 0.08f        // an inert (blurred) control's dim: the blur already says it, so barely
const val MotionInertDimFlat = 0.4f         // ...and without blur, the dim has to carry the meaning alone
const val MotionSearchListDim = 0.7f        // a search result row at the list's edge, before it scrolls away
const val MotionTabSlideFraction = 0.25f    // how far the settings mode tab travels in from its edge
const val MotionVisibleEpsilon = 0.01f      // "barely on": an animation amount above this counts as visible
const val MotionLiveEpsilon = 0.001f        // "barely started": above this an animation is live, not at rest
const val MotionMidpoint = 0.5f             // halfway through an animation: expanded or not, folded or not
const val MotionHalfPixel = 0.5f            // a sub-pixel guard: below half a pixel, nothing draws
const val MotionHeroTrailingStart = 0.35f   // hero collapse fraction where the trailing actions are gone
const val MotionEdgeBlurGate = 0.03f        // edge-fade amount where the row's blur kicks in
const val MotionEditNearEnd = 0.999f        // watch face edit not quite finished
const val MotionHapticBrightGate = 0.7f     // surface luminance above which a switch answers with a click, not a tick
const val MotionSearchDockLeftGate = 0.34f  // dock anchor fractions either side of centre
const val MotionSearchDockRightGate = 0.66f
const val MotionWidgetPreviewScale = 1.15f  // the widget preview's photo, zoomed a touch past the frame

/** The bullet glyph every list and masked field draws. */
const val BulletGlyph = "•"
const val MotionAmbientFade = 500    // the ambient backdrop fading in or out
const val MotionOnboardIn = 650      // an onboarding page arriving, after MotionOnboardDelay
const val MotionOnboardDelay = 350
const val MotionLogoBreath = 2600    // one slow breath of the logo (each way)
const val MotionUnlockPulse = 1800   // one ring of the lock screen's unlock button
const val MotionBloom = 900          // the update hero's bloom
const val MotionFireworks = 2600     // the celebration
const val MotionSpinStart = 850      // a refresh glyph's first turn, winding up
const val MotionSpin = 600           // each turn while it keeps going
const val MotionSpinSettle = 700     // the last turn, coming to rest
const val MotionWiggle = 620         // one wiggle of a waiting label
const val MotionLockStagger = 110L   // the lock screen's parts arriving one after another

// ---- Pacing: how long one step of an animation waits for the next (ms) ----
const val MotionDeleteOut = 240L      // a deleted row's fold before it is removed
const val MotionLoadingBeat = 560L    // between the haptic sweeps while loading
const val MotionHeroBeat = 200L       // the update hero's pop before its text arrives
const val MotionStaggerFirst = 60L    // the first onboarding card's wait, then MotionStaggerStep more for each after it
const val MotionStaggerStep = 70L
const val MotionCopiedShown = 1400L   // a "copied" tick before it turns back into the copy glyph
const val MotionRefreshHold = 700L    // the pull-to-refresh disc held when a refresh never reports
const val MotionChoiceHold = 1200L    // a dragged segment's choice held while the new selection arrives

/** The smallest a segmented control shrinks its words to fit a narrow window. */
const val MotionLabelMinScale = 0.4f
const val MotionUnlockBlur = 500L     // the app lock's blur clearing (450 ms) before the app takes touches

/**
 * Whether each card is drawn into its own kept layer, so a card that only moves (scrolling, swiping) is not redrawn piece by piece.
 * Costs one texture per card on screen.
 */
const val CardLayers = true

// ======================================================================================================================
// Spacing
// ======================================================================================================================

/**
 * The app's vertical rhythm: one base unit every gap and inset is a multiple of, scaled at half the
 * display scale. Provided by the theme, read through [LocalSpaceScale].
 */

val LocalSpaceScale = androidx.compose.runtime.compositionLocalOf { 1f }

/** Display scale → gap scale: gaps breathe with the app's display scale at half its swing. */
fun spaceScaleFor(scale: Float): Float = 1f + (scale - 1f) * 0.5f

const val MaxFontScale = 1.8f

/** The one spacing unit (4dp at 1.0 scale). Everything below is a multiple of it. */
val SpaceUnit: Dp @Composable get() = 4.dp * LocalSpaceScale.current
val GapHairline: Dp @Composable get() = SpaceUnit
val GapRow: Dp @Composable get() = SpaceUnit * 2
val GapGroup: Dp @Composable get() = SpaceUnit * 3
val GapSection: Dp @Composable get() = SpaceUnit * 4
val GapPage: Dp @Composable get() = SpaceUnit * 5
val GapBlock: Dp @Composable get() = SpaceUnit * 6
val GapHero: Dp @Composable get() = SpaceUnit * 8

val ButtonPaddingH = 18.dp
val ChipPaddingH = 16.dp

// ======================================================================================================================
// Sizes: icons and badges
// ======================================================================================================================

/** Every size an icon is drawn at, so the same kind of icon is the same size on every screen. */
object IconSize {
    /** Inside a small chip. */
    val Chip: Dp = 12.dp

    /** Beside a line of text. */
    val Inline: Dp = 16.dp

    /** Inside a button (the same as [ButtonIconSize]). */
    val Button: Dp = ButtonIconSize

    /** At the start of a row, a field or a pill. */
    val Row: Dp = 20.dp

    /** A control's or a card header's own glyph. */
    val Feature: Dp = 22.dp

    /** Material's own default, for an icon that sets no size of its own (a field's trailing toggle, a chip's mark). */
    val Standard: Dp = 24.dp

    /** A watch control's glyph, read at arm's length. */
    val Large: Dp = 26.dp

    /** The one big glyph of a screen or a tile. */
    val Hero: Dp = 36.dp
}

/** Every size a badge comes in: its disc and its glyph, so the same kind of badge is the same size everywhere. */
enum class BadgeSize(val disc: Dp, val glyph: Dp) {
    /** Inside a pill or a small preview card. */
    Small(28.dp, 16.dp),

    /** Beside a toast's or a compact row's text. */
    Medium(36.dp, 18.dp),

    /** A row's or a card's badge (the default). */
    Standard(40.dp, 20.dp),

    /** The head of a page or a watch screen. */
    Large(44.dp, 24.dp),

    /** The one badge of an empty or a welcome state. */
    Hero(48.dp, 24.dp),

    /** The garage status card's badge. */
    XLarge(64.dp, 32.dp),
}

// ======================================================================================================================
// Sizes: controls (every button, field and icon button builds from these)
// ======================================================================================================================

/** The gap between a button's glyph and its label. */
val ButtonIconGap = 8.dp

/** Every button in the app is this tall, so a row of them lines up whatever it contains. */
val ButtonTargetHeight = 56.dp

/** The glyph beside a label. One size for push buttons, chips and icon buttons alike. */
val ButtonIconSize = 18.dp

/** The glyph in a label-less button (the expand chevron); larger because the icon IS the button. */
val ButtonIconOnlySize = 24.dp

/**
 * A lone button never grows wider than this, even pressed to fill its row: wider reads as a slab.
 */
val MaxSingleButtonWidth = 480.dp

/**
 * The smallest standalone glyph control, in both axes, so it reads as a circle. A clustered button's
 * floor is the cluster's height instead (see ButtonCluster).
 */
val IconButtonMinWidth = 48.dp

/** The standard text-field corner, shared by every input in both apps. */
val FieldShape: RoundedCornerShape = RoundedCornerShape(BlooShape.Field)

/** The seam between the halves of a split pill: a soft nub at rest, opening to the morphed corner as it is pressed. */
val SeamCornerIdle = BlooShape.Radius - 6.dp
val SeamCornerMorphed = BlooShape.Radius

/** The app's shared control and bar sizes (the phone's tokens read these). */
/** Segmented/picker track heights: with icons, and plain text-only. */
object BlooSize {
    val TrackWithIcon = 48.dp
    val TrackPlain = 44.dp
    /** The widget strip's settings preview height. */
    val StripPreview = 64.dp
    /** Named component sizes: palette swatches, weather cells, car pictures, map thumbnails, badges and discs. */
    val SwatchSlot = 58.dp
    val SwatchDisc = 48.dp
    val SwatchEditButton = 32.dp
    val WeatherHourCell = 56.dp
    val WeatherDayLabel = 58.dp
    val CarPicturePager = 340.dp
    val CarPictureThumb = 70.dp
    val MapThumbWidth = 48.dp
    val MapThumbHeight = 36.dp
    val WidgetPreviewWidth = 150.dp
    val StripControlDisc = 38.dp
    val FeatureBadge = 112.dp
    val FeatureBadgeGlyph = 48.dp
    val LoadingIndicator = 22.dp
    val CrashIcon = 40.dp
    val WidgetButtonDisc = 32.dp
    val WidgetButtonGlyph = 18.dp
    val WidgetGlyphSmall = 16.dp
    val WidgetGlyphLarge = 28.dp
    val WidgetPreviewBar = 8.dp
    /** Wear content horizontal padding and tight row gap (the watch's denser spacing scale). */
    val WearContentPadH = 16.dp
    val WearTightGap = 2.dp
    val WearListVerticalPad = 28.dp
    val ProgressSegment = 5.dp
    val ProgressSegmentHit = 20.dp
    val PageDotHeight = 6.dp
    val UpdateBadge = 12.dp
    val HeaderIconSlot = 20.dp
    val HairlineStroke = 1.dp
    val RingStroke = 2.dp
    val MicroGap = 2.dp
    val MicroGap6 = 6.dp
    val MicroGap3 = 3.dp
    /** Assumed search-bar clearance before the bar first publishes its rect (see searchBarClearance fallbacks). */
    val SearchClearanceFallback = 132.dp
    val SearchEdge = 16.dp
    val SearchBarMaxWidth = 640.dp
    /** The widest the closed search pill floats: past this a wide window centres it with the mode tab. */
    val SearchRestMaxWidth = 360.dp
    val SliderTrackThickness = 14.dp
    val SliderThumbWidth = 6.dp
    val SliderThumbHeight = 44.dp
    val SliderDotRadius = 2.5.dp
    val SliderEdgePad = 14.dp
    /** Sign-in layout breakpoints and column widths. */
    val ShortScreenMaxHeight = 520.dp
    val WideLayoutMinWidth = 600.dp
    val LoginWideRowMaxWidth = 1040.dp
    val FormColumnMaxWidth = 420.dp
    val LoginWideFormMaxWidth = 480.dp
    val LoginPrivacyMaxWidth = 460.dp
    val LoginLogoMin = 40.dp
    val LoginLogoMax = 64.dp
    val HeroLogoLarge = 132.dp
    val HeroLogoMedium = 88.dp
    /** Map sheet drag geometry. */
    val MapHandleHeight = 22.dp
    val MapDragLineHeight = 60.dp
    val MapSlideDistance = 24.dp
    val MapBadgeWidth = 36.dp
    val MapBadgeHeight = 18.dp
    val MapHandleBarWidth = 24.dp
    val MapHandleBarHeight = 4.dp
    val MapMarkerDot = 16.dp
    val DayRangeBarHeight = 6.dp
    /** Component dimensions formerly declared file-private in their components. */
    val WidgetGap = 8.dp
    val HeroTextClearTop = 60.dp
    val HeroTextClearBottom = 72.dp
    val MaxHeroPhotoHeight = 300.dp
    val SettingsModeTabWidth = 200.dp
    val DetailsPanelCorner = BlooShape.Radius + 12.dp
    val PebbleMapCorner = BlooShape.Radius
    val SheetCorner = BlooShape.Radius + 12.dp
    val CarIconWidth = 72.dp
    val CarIconHeight = 48.dp
    val UnpinTravel = 88.dp
    val HeroPhotoSlideDistance = 28.dp
    val OnboardingCardMaxWidth = 600.dp
    val MinBesideWidth = 220.dp
    val DeviceMarkerSize = 40.dp
    val CompanionIndent = 14.dp
    val MapBarHandleWidth = 64.dp
    val ScrollEdgeFade = 40.dp
    val DismissDistance = 110.dp
    val IndicatorSize = 52.dp
    val SpinnerDp = 44.dp
    val BrandLockupLogoSize = 36.dp
    val PeekHeight = 9.dp
    val StackSwipe = 36.dp
    val PickerGuessInset = 72.dp
    val DiscDp = 46.dp
    val DiscRestDp = 40.dp
    val PullRefreshDistance = 56.dp
    val WearRingStroke = 8.dp
    val WearReferenceFace = 227.dp
    val CollapseReturnMargin = 24.dp
    val RestBelowStatusBar = 56.dp
    val HeaderCornerGap = 12.dp
    /** The last literals: draw-scope geometry, thresholds and one-off component sizes, pulled in wholesale. */
    val Zero = 0.dp
    val MicroGap4 = 4.dp
    val MicroGap7 = 7.dp
    val MicroGap8 = 8.dp
    val MicroGap9 = 9.dp
    val MicroGap10 = 10.dp
    val MicroGap11 = 11.dp
    val MicroGap12 = 12.dp
    val MicroGap14 = 14.dp
    val MicroGap16 = 16.dp
    val MicroGap18 = 18.dp
    val MicroGap20 = 20.dp
    val MicroGap24 = 24.dp
    val MicroGap28 = 28.dp
    val MicroGap32 = 32.dp
    val MicroGap36 = 36.dp
    val MicroGap40 = 40.dp
    val MicroGap48 = 48.dp
    val MicroGap64 = 64.dp
    val KeyboardUpThreshold = 80.dp
    val SearchFadeHeight = 36.dp
    val SearchPillWidth = 168.dp
    /** With the keyboard up, a window with less room than this above it drops the search layer's spacing to the minimum. */
    val SearchTightHeight = 240.dp
    val HeroDefaultHeight = 150.dp
    val HeroCollapsedPadStart = 46.dp
    val HeroCollapsedEndInset = 76.dp
    val ClimateTileMinH = 76.dp
    val LocationGlanceHeight = 130.dp
    val LocationFullHeight = 220.dp
    val BlooLogoDefaultSize = 96.dp
    val KeyboardShortcutsMaxHeight = 380.dp
    val DialogListMaxHeight = 300.dp
    val SettingsScreenMaxWidth = 1100.dp
    val PageColumnMaxWidth = 960.dp
    val StatusCardMaxWidth = 400.dp
    val SettingsMenuMaxWidth = 168.dp
    val MapEdgeInsetSides = 44.dp
    val MapEdgeMargin = 8.dp
    val MapPillGroupRadius = BlooShape.Radius + 12.dp
    val MapCoverTravel = 120.dp
    val MapDismissThreshold = 96.dp
    val MapFlingPx = 400.dp
    val WatchListInset = 18.dp
    val SwitchRoundTrackW = 36.dp
    val SwitchRoundTrackH = 22.dp
    val SwitchTrackW = 44.dp
    val SwitchTrackH = 26.dp
    val SwitchRoundInset = 2.dp
    val SwitchInset = 3.dp
    val SwitchRoundThumbOn = 16.dp
    val SwitchRoundThumbOff = 13.dp
    val SwitchThumbOn = 20.dp
    val SwitchThumbOff = 16.dp
    val PageDotActiveW = 18.dp
    val SliderGlowRadius = 30.dp
    val PaletteDotOuter = 11.dp
    val CameraDistance = 420.dp
    val PebbleActionsStartPad = 26.dp
    val PebbleActionsReserve = 120.dp
    /** The lock cluster compacted to glyphs: the narrowest it can ever be, so the row budget never overflows. */
    val ClusterCompactMinWidth = 160.dp
    val WideMeasureGuess = 1000.dp
    val SearchPillExpandedStroke = 1.5.dp
    val WeatherGlyphLarge = 30.dp
    val WeatherGlyphHero = 64.dp
    val WeatherGlyphHour = 22.dp
    val WearListTopPad = 44.dp
    val WearListBottomPad = 22.dp
    val WearControlsPadH = 22.dp
    val FaceUnitDivisor = 201.dp
    val OnboardingBarGuessHeight = 120.dp
    val PagerWindowBuffer = 800.dp
    val PagerDefaultEstimate = 220.dp
    val PhotoTileSize = androidx.compose.ui.unit.DpSize(44.dp, 32.dp)
    val MapPillPhotoSize = androidx.compose.ui.unit.DpSize(34.dp, 24.dp)
    val DialogMaxWidth = 560.dp
    val MicroGap5 = 5.dp
    val MicroGap30 = 30.dp
    val WidgetStripGlyphLarge = 26.dp
    val WidgetStripGlyphSmall = 22.dp
    val WidgetPreviewSmall = 110.dp
    val WidgetPreviewTall = 250.dp
    val WidgetPreviewHuge = 480.dp
    val StatusCardPad = 28.dp
    val PaletteSquareHeight = 180.dp
    val PaletteHueBarHeight = 34.dp
    val PalettePreviewHeight = 36.dp
    /** The wide sign-in's column divider height (a fixed rule segment, centred between the columns). */
    val SigninDividerHeight = 320.dp
    /** A collapsed pebble and the lock button: one height, so they line up. */
    val Control = 84.dp
    /** The bottom chrome: the search element, every toast that grows out of it, and the settings tab. */
    val ChromeBar = 62.dp
    /** The charge bar, and the gap either side of each of its segments. */
    val ChargeBar = 18.dp
    val ChargeSegmentGap = 5.dp
    /** The gap under the hero's collapsed readout, the inset a pebble's content sits at, and a page's side gutter. */
    val HeroReadoutBottom = 14.dp
    val ScreenGutter = 12.dp
    /** The seam between the two halves of a split button. */
    val SplitSeam = 3.dp
    /** The corner steps every other shape uses: inline targets, chips, buttons and most cards, modal dialogs. Derived from [BlooShape.Radius]. */
    val CornerTiny = BlooShape.Photo
    val CornerSmall = BlooShape.Segment
    val CornerStandard = BlooShape.Radius
    val CornerDialog = BlooShape.Radius + 12.dp
    /** Material's own shape slots (extra small is a cut corner, for the intentional contrast of mixed geometry). */
    val MaterialExtraSmallCut = BlooShape.Radius - 10.dp
}

// ======================================================================================================================
/** Glance widget text sizes (in sp, before the widget's scale factor): the one place widget type is tuned. */
object BlooWidgetText {
    const val Title = 15f
    const val Detail = 12f
    const val Updated = 11f
    const val Chip = 12f
    const val ValueLarge = 16f
    const val ValueSmall = 14f
}

// Colour: the theme palettes (the base colours shared with the widget and notifications are BlooColors, in :shared)
// ======================================================================================================================

/** The app's own colour schemes (when dynamic colour is off), the palette swatches a person can pick, and the watch's accents. */
object BlooPalette {
    /** Built-in palettes' hues (read by the ColorPalette enum in :app). */
    const val HueBlue = 217f
    const val HueViolet = 255f
    const val HueTeal = 184f
    const val HueForest = 107f
    const val HueAmber = 36f
    const val HueRose = 338f
    /** The expressive light and dark schemes: the vibrant default the built-in palettes are rotated from. */
    val Light = androidx.compose.material3.lightColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF005AC1),
        onPrimary = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        primaryContainer = androidx.compose.ui.graphics.Color(0xFFD8E2FF),
        onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF001A41),
        secondary = androidx.compose.ui.graphics.Color(0xFF7B4DFF),
        onSecondary = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        secondaryContainer = androidx.compose.ui.graphics.Color(0xFFE9DDFF),
        onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF21005D),
        tertiary = androidx.compose.ui.graphics.Color(0xFF00696E),
        onTertiary = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        tertiaryContainer = androidx.compose.ui.graphics.Color(0xFF6FF6FF),
        onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFF002022),
        background = androidx.compose.ui.graphics.Color(0xFFFAF8FF),
        onBackground = androidx.compose.ui.graphics.Color(0xFF1A1B20),
        surface = androidx.compose.ui.graphics.Color(0xFFFAF8FF),
        onSurface = androidx.compose.ui.graphics.Color(0xFF1A1B20),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFFE0E2EC),
        error = androidx.compose.ui.graphics.Color(0xFFBA1A1A),
    )

    val Dark = androidx.compose.material3.darkColorScheme(
        primary = androidx.compose.ui.graphics.Color(com.bloo.bluelink.data.BlooColors.brandAccent),
        onPrimary = androidx.compose.ui.graphics.Color(0xFF002E69),
        primaryContainer = androidx.compose.ui.graphics.Color(0xFF004494),
        onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFD8E2FF),
        secondary = androidx.compose.ui.graphics.Color(0xFFCFBCFF),
        onSecondary = androidx.compose.ui.graphics.Color(0xFF381E72),
        secondaryContainer = androidx.compose.ui.graphics.Color(0xFF4F378A),
        onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFE9DDFF),
        tertiary = androidx.compose.ui.graphics.Color(0xFF4CD9E0),
        onTertiary = androidx.compose.ui.graphics.Color(0xFF00373A),
        tertiaryContainer = androidx.compose.ui.graphics.Color(0xFF004F53),
        onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFF6FF6FF),
        background = androidx.compose.ui.graphics.Color(0xFF111318),
        onBackground = androidx.compose.ui.graphics.Color(0xFFE2E2E9),
        surface = androidx.compose.ui.graphics.Color(0xFF111318),
        onSurface = androidx.compose.ui.graphics.Color(0xFFE2E2E9),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFF44474F),
        error = androidx.compose.ui.graphics.Color(0xFFFFB4AB),
    )

    /** The built-in palettes' swatches (and their seed colours). */
    val SwatchBlue = Light.primary
    val SwatchViolet = Light.secondary
    val SwatchTeal = Light.tertiary
    val SwatchForest = androidx.compose.ui.graphics.Color(0xFF3A6A2E)
    val SwatchAmber = androidx.compose.ui.graphics.Color(0xFFB26A00)
    val SwatchRose = androidx.compose.ui.graphics.Color(0xFFB02E55)

    /** The dark theme's surface tiers on an OLED screen: true black, and a few steps just above it for raised surfaces. */
    val OledBlack = androidx.compose.ui.graphics.Color(0xFF000000)
    val OledLow = androidx.compose.ui.graphics.Color(0xFF0A0A0A)
    val OledContainer = androidx.compose.ui.graphics.Color(0xFF101012)
    val OledHigh = androidx.compose.ui.graphics.Color(0xFF161618)
    val OledHighest = androidx.compose.ui.graphics.Color(0xFF1D1D1F)

    /** The watch's secondary and tertiary accents: the phone palette's own dark secondary/tertiary,
     * so an unpaired watch wears the phone's colours. Its raised surface stays its own. */
    val WatchSecondary = Dark.secondary
    val WatchTertiary = Dark.tertiary
    val WatchSurfaceContainer = androidx.compose.ui.graphics.Color(0xFF1C1C22)
    /** The watch's secondary container: a neutral dark tone (deliberately not the phone's purple secondaryContainer). */
    val WatchSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF2A2A33)
}

/** True where a pebble is rendered in an always-open context (the hot seat, a glance). */
val LocalForceExpanded = androidx.compose.runtime.staticCompositionLocalOf { false }

/** The alpha a secondary/muted line is drawn at (the app's BlooAlpha.SecondaryText). */
const val MutedContentAlpha = BlooAlpha.SecondaryText

/** The standard component corner (buttons, most cards). */
val StandardShape = androidx.compose.foundation.shape.RoundedCornerShape(BlooSize.CornerStandard)

/** Anything inside a card: concentric with it. */
val PanelShape = androidx.compose.foundation.shape.RoundedCornerShape(BlooShape.InnerCorner)

/** Touches older than this do not wake the ambient effects (tilt, glow) again. */
const val AmbientIdleMs = 8_000L
