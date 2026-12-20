package com.bloo.bluelink.ui

import com.bloo.bluelink.data.RemoteAction

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.SectionDivider

import com.bloo.uicommon.RevealMutedText

import com.bloo.uicommon.Dot
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.SecondaryTextStyle
import androidx.compose.ui.text.style.TextDecoration


/** Color for an action status badge, mapped from the status string. */
@Composable
private fun statusColor(status: String) = when (status.lowercase()) {
    "success" -> MaterialTheme.colorScheme.primary
    "failed" -> MaterialTheme.colorScheme.error
    "pending" -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.secondary
}

/**
 * One action on one line: a status dot, the name, and the time. Deliberately flat: this list sits
 * inside the lock pebble, so status is the only thing worth colour.
 */
@Composable
private fun RemoteActionItem(action: RemoteAction, use24Hour: Boolean) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = GapHairline), verticalAlignment = Alignment.CenterVertically) {
        // A failed command is recorded under what it would have done ("Unlocked"), so it is struck through and its reason is in the
        // error colour: next to a card that says "Locked", a plain "Unlocked" read as the car's state rather than an attempt that failed.
        val failed = action.status == "Failed"
        Dot(statusColor(action.status), 6.dp)
        Spacer(Modifier.width(GapRow))
        DsText(
            text = action.action, role = DsTextRole.Secondary,
            color = if (failed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            textDecoration = if (failed) TextDecoration.LineThrough else null,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        // Details ride on the SAME line, muted, and give up their space first -- a failure reason
        // is worth showing but never worth a row of its own here.
        // Held in a local: a property from another module cannot be smart-cast.
        val details = action.details
        if (details != null) {
            Spacer(Modifier.width(GapRow))
            DsText(
                // The one stored detail sentence is canonical English data; its display is localized here.
                text = if (details == "The server took it, but the car never did it") strings.commandNotDoneDetail else details, role = DsTextRole.Secondary,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.width(GapRow))
        DsText(text = shortTime(action.timestamp, use24Hour), role = DsTextRole.Muted, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The action's recorded instant as a wall-clock time ("14:32"), with the date too if not today. */
// Cached per (pattern, locale), not just per pattern: ofPattern() captures the default locale at construction,
// so a plain file-scope cache would keep a stale month name and AM/PM after a device language change.
private val timeFormats = java.util.concurrent.ConcurrentHashMap<Pair<String, java.util.Locale>, java.time.format.DateTimeFormatter>()

private fun timeFormat(pattern: String): java.time.format.DateTimeFormatter {
    val locale = java.util.Locale.getDefault()
    return timeFormats.getOrPut(pattern to locale) { java.time.format.DateTimeFormatter.ofPattern(pattern, locale) }
}

private fun shortTime(iso: String, use24Hour: Boolean): String = runCatching {
    val at = java.time.Instant.parse(iso).atZone(java.time.ZoneId.systemDefault())
    val today = java.time.LocalDate.now(java.time.ZoneId.systemDefault())
    // Clock style follows the device's 12/24h setting.
    val clock = if (use24Hour) "HH:mm" else "h:mm a"
    val fmt = if (at.toLocalDate() == today) clock else "d MMM $clock"
    at.format(timeFormat(fmt))
}.getOrDefault(iso)

/**
 * Recent remote commands for one car, rendered inline with no card, header or disclosure control
 * (it is revealed inside the lock pebble). A plain Column avoids a nested lazy list's
 * infinite-constraint crash.
 */
@Composable
internal fun RemoteActionsInline(actions: List<RemoteAction>, max: Int = 6) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // The panel owns its insets: the pebble's content inset on the sides and real bottom clearance
    // for the corner radius.
    Column(Modifier.fillMaxWidth().padding(start = PebbleContentInset, end = PebbleContentInset, bottom = GapSection)) {
        // A hairline separating the controls from the history.
        SectionDivider(alpha = 0.35f, modifier = Modifier.padding(bottom = GapRow))
        if (actions.isEmpty()) {
            // An empty state, not nothing: the press that reveals this has no chrome, so a blank looked like a dead gesture.
            DsText(
                text = strings.noRemoteActionsYet, role = DsTextRole.Secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = GapHairline),
            )
            return@Column
        }
        // Resolved once here, not per row: is24HourFormat reads a system setting, and every row in
        // the list would otherwise ask the same question again.
        val use24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
        actions.take(max).forEach { RemoteActionItem(it, use24Hour) }
        if (actions.size > max) {
            DsText(
                text = strings.moreInLastDaysTpl.replace("%1\$s", (actions.size - max).toString()).replace("%2\$s", REMOTE_ACTION_HISTORY_DAYS.toString()),
                role = DsTextRole.Secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
