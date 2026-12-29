package com.bloo.uicommon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import dev.chrisbanes.haze.HazeState

/** The pill every search result is drawn in: rounded enough to read as a pill, with room for a control inside. */
val SearchPillShape = RoundedCornerShape(com.bloo.uicommon.BlooShape.SearchPill)

/**
 * The fill of floating glass where nothing is blurred (low power, a hot phone, Android below 12): the same see-through grey the
 * frost ends up as, only without the frost and refraction. A near-solid dark surface here read as a black slab.
 */
@Composable
fun unfrostedGlass(): Color {
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    val tone = if (LocalIsDarkTheme.current) androidx.compose.ui.graphics.lerp(surface.liftedGlass(), Color.White, BlooGlass.UnfrostedLift) else surface
    return tone.copy(alpha = BlooGlass.SearchSolidTint)
}

/** The fill of the floating search pill, mode tab and banner (see [BlooGlass.ChromeFrostTint]); [unfrostedGlass] with no blur behind. */
@Composable
fun chromeFrostTint(blurred: Boolean): Color =
    if (blurred) MaterialTheme.colorScheme.surfaceContainerHigh.liftedGlass().copy(alpha = BlooGlass.ChromeFrostTint) else unfrostedGlass()

/** One glass pill. The page behind search is already frosted, so a pill is a near-solid glass with an edge and a shadow, not a second refraction. */
@Composable
fun SearchGlassPill(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    val blurred = hazeState != null && canBlurBackdrops()
    GlassSurface(
        shape = SearchPillShape,
        modifier = modifier.fillMaxWidth(),
        hazeState = hazeState,
        tint = if (blurred) MaterialTheme.colorScheme.surfaceContainerHigh.liftedGlass().copy(alpha = com.bloo.uicommon.BlooGlass.SearchPillTint) else unfrostedGlass(),
        onClick = onClick,
        contentDescription = contentDescription,
        contentAlignment = Alignment.CenterStart,
        content = content,
    )
}

/** The inside of a pill: an optional round icon, then the text [content] taking the width, then an optional [trailing] mark. */
@Composable
fun DsPillBody(
    icon: ImageVector?,
    tint: Color,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = GapSection, vertical = GapGroup), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            IconBadge(icon, tint = tint, badge = com.bloo.uicommon.BadgeSize.Standard)
            Spacer(Modifier.width(GapGroup))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GapHairline), content = content)
        trailing?.invoke()
    }
}

/** A command (or an example to try): tapping the pill does it, or fills the search box. */
@Composable
fun ActionPill(icon: ImageVector, title: String, description: String?, tint: Color, hazeState: HazeState?, onClick: () -> Unit) {
    SearchGlassPill(hazeState, onClick = onClick, contentDescription = title) {
        DsPillBody(icon, tint, trailing = { ButtonIcon(AppIcons.ArrowForward) }) {
            DsText(title, role = DsTextRole.Title, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            description?.let { DsText(it, role = DsTextRole.Subtle, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        }
    }
}

/** A setting's own control (a switch, a slider, a picker) in a pill, with the car it belongs to above it when it is per-car. */
@Composable
fun ControlPill(caption: String?, hazeState: HazeState?, content: @Composable () -> Unit) {
    SearchGlassPill(hazeState) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = GapSection, vertical = GapGroup),
            verticalArrangement = Arrangement.spacedBy(GapHairline),
        ) {
            caption?.let { DsText(it, role = DsTextRole.Subtle) }
            content()
        }
    }
}

/** A short plain message in a pill ("No matches", "Ask for anything"). */
@Composable
fun MessagePill(title: String, body: String?, hazeState: HazeState?) {
    SearchGlassPill(hazeState) {
        DsPillBody(null, Color.Unspecified) {
            DsText(title, role = DsTextRole.Body, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            body?.let { DsSubtle(it) }
        }
    }
}

/** A small heading chip that sits between runs of pills ("Your cars", "Actions", "Settings"). */
@Composable
fun SearchHeading(text: String, hazeState: HazeState?) {
    GlassSurface(
        shape = CircleShape,
        hazeState = hazeState,
        shadow = false,
        tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = com.bloo.uicommon.BlooGlass.ChipTint),
    ) {
        DsText(
            text,
            role = DsTextRole.Secondary,
            weight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = GapSection, vertical = GapRow),
        )
    }
}

@Composable
fun DsResultCard(hazeState: dev.chrisbanes.haze.HazeState?, content: @Composable () -> Unit) {
    EnterOnce {
        SearchGlassPill(hazeState) { content() }
    }
}

/** The inside of a result card: a glyph and [title] on top, then [content], all on the shared card padding and row gap. */
@Composable
fun DsResultCardColumn(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(GapSection), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ButtonIcon(icon)
            Spacer(Modifier.width(GapRow))
            TitleSmallText(title)
        }
        content()
    }
}

