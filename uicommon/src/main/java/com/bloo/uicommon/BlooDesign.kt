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

    /** A tinted panel inside a card (a container colour), and the stronger one for something that needs attention. */
    const val Panel = 0.5f
    const val PanelStrong = 0.6f

    /** A secondary icon beside text, and a heading a step below body text. */
    const val MutedIcon = 0.7f
    const val Heading = 0.85f

    /** A page dot that is not the current one. */
    const val InactiveDot = 0.3f
}
