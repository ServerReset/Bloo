package com.bloo.uicommon

/*
 * The values that set Bloo's look, in one place, for the phone and the watch. Colours are in :shared's BlooColors (the widget and the
 * notifications read them too), motion is in BlooMotion, spacing in Spacing. Everything else that decides how a surface looks
 * (how see-through, how round, how much glass and shadow) is here, so the look is tuned by changing a value here, not in each screen.
 */

/** How see-through things are, as the alpha a colour is drawn at. One scale, so the same kind of thing looks the same everywhere. */
object BlooAlpha {
    /** A hairline border on a control or a field (outline colour). */
    const val Hairline = 0.18f

    /** The tinted disc behind an icon badge (the badge's own colour). */
    const val BadgeFill = 0.15f

    /** The unfilled track of a progress bar or a gauge (on-surface colour). */
    const val Track = 0.12f

    /** A tinted panel inside a card (a container colour; see the app's PanelTone). */
    const val Panel = 0.5f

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
}

/** One drop shadow: how dark ([alpha], of black), how soft ([blur]) and how far it falls ([dropY]). */
data class ShadowSpec(val alpha: Float, val blur: androidx.compose.ui.unit.Dp, val dropY: androidx.compose.ui.unit.Dp)

/** Every shadow the app casts. Dark themes carry a real shadow; light ones a soft contact shadow, as heavy black smudges a pale page. */
object BlooShadow {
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

/** The glass: how much it blurs, how much tint it keeps, and the light along its edge. */
object BlooGlass {
    /** How far a glass surface blurs what is behind it, and a card's slightly softer blur. */
    val BlurRadius = androidx.compose.ui.unit.Dp(20f)
    val CardBlurRadius = androidx.compose.ui.unit.Dp(22f)

    /** The tint a glass card keeps over the page: enough to read text on, little enough to look frosted. */
    const val CardVeil = 0.34f

    /** A card's fill where there is no blur: solid enough to read, and see-through while a card is picked up. */
    const val CardFillNoBlur = 0.82f
    const val CardFillLifted = 0.30f

    /** The frosted rim on chrome: brightest at the top, faintest midway. */
    const val RimTop = 0.24f
    const val RimMiddle = 0.10f
    const val RimBottom = 0.16f

    /** The liquid rim's line width, in dp, and its light: top-left, two midpoints, bottom-right, for the dark and the light theme. */
    const val LiquidLineDp = 1.25f
    val LiquidRimDark = floatArrayOf(0.62f, 0.22f, 0.14f, 0.28f)
    val LiquidRimLight = floatArrayOf(0.9f, 0.20f, 0.16f, 0.55f)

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

    /** The sheen laid across glass: light at the top-left, almost none mid-way, a little at the far corner. */
    const val SheenStart = 0.09f
    const val SheenMiddle = 0.01f
    const val SheenEnd = 0.04f
}

/** The watch's own strengths: its screen is black, so fills and tracks sit a step stronger than the phone's to read at all. */
object BlooWatch {
    /** A control's fill (a stat row, a pebble, a cancel button). */
    const val ControlFill = 0.55f

    /** An icon badge's disc, a slider's empty track, and the face's ring track. */
    const val BadgeFill = 0.2f
    const val SliderTrack = 0.2f
    const val RingTrack = 0.16f

    /** The dark veil under a caption over a photo, and the pull-to-refresh disc's glass fill and rim. */
    const val PhotoScrim = 0.35f
    const val DiscFill = 0.10f
    const val DiscRim = 0.35f
}
