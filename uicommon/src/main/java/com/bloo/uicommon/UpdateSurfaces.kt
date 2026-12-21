package com.bloo.uicommon

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.bloo.bluelink.data.NoteSection
import com.bloo.bluelink.data.ReleaseNotes
import com.bloo.bluelink.data.UpdateInfo

/**
 * A full-width glass panel nested inside an already-elevated card: `shadow = false` so it does not
 * draw a second drop shadow inside the card (see glassEdge's own doc). Shared by every nested panel
 * on the update surfaces.
 */
@Composable
fun NestedGlassPanel(hazeState: dev.chrisbanes.haze.HazeState?, content: @Composable () -> Unit) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(BlooSize.CornerSmall), hazeState = hazeState, shadow = false,
        content = content,
    )
}
/**
 * What this update changes, in sections (see [ReleaseNotes]): each area of the app the build touched under its own heading, its changes
 * as a list. A long section shows its first few, with the rest a tap away. The release page's install guide is not shown here: the card
 * itself is how this copy updates.
 */
@Composable
fun UpdateReleaseNotes(info: UpdateInfo, hazeState: dev.chrisbanes.haze.HazeState? = null, flat: Boolean = false, whatsNewTitle: String, showLessLabel: String, showMoreTpl: String) {
    val sections = remember(info.run.releaseNotes) { ReleaseNotes.sections(info.run.releaseNotes) }
    if (sections.isEmpty()) return
    NotesBlock(flat, hazeState) {
        Column(Modifier.padding(GapGroup), verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            DsText(whatsNewTitle, role = DsTextRole.Section, weight = FontWeight.SemiBold)
            sections.forEach { NoteSectionBlock(it, showLessLabel, showMoreTpl) }
        }
    }
}

/** How many of a section's changes show before "Show N more". */
private const val NotesShownPerSection = 4

@Composable
private fun NoteSectionBlock(section: NoteSection, showLessLabel: String, showMoreTpl: String) {
    var showAll by rememberSaveable(section.title) { mutableStateOf(false) }
    val shown = if (showAll) section.items else section.items.take(NotesShownPerSection)
    val hidden = section.items.size - shown.size
    Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(GapRow / 2)) {
        DsText(section.title, role = DsTextRole.Secondary, weight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        shown.forEach { item ->
            Row(horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                DsText(BulletGlyph, role = DsTextRole.Secondary, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DsText(item, role = DsTextRole.Secondary, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            }
        }
        if (hidden > 0 || showAll && section.items.size > NotesShownPerSection) {
            MorphTextButton(
                if (showAll) showLessLabel else showMoreTpl.replace("%1\$s", hidden.toString()),
                onClick = { showAll = !showAll },
                emphasis = ButtonEmphasis.Tonal,
            )
        }
    }
}

/** A block of notes: its own glass panel, or, inside an update card, just its content (one surface for the whole card). */
@Composable
private fun NotesBlock(flat: Boolean, hazeState: dev.chrisbanes.haze.HazeState?, content: @Composable () -> Unit) {
    if (flat) content() else NestedGlassPanel(hazeState, content)
}
/** The update surfaces' one status card, the same on both tracks: the shared [StatusCard] on the app's glass panel. */
@Composable
fun UpdateStatusCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String?,
    hazeState: dev.chrisbanes.haze.HazeState?,
) {
    StatusCard(icon, tint, title, subtitle, panel = { content -> NestedGlassPanel(hazeState, content) })
}