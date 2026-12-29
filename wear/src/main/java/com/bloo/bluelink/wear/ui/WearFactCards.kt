package com.bloo.bluelink.wear

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Pin
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.LinearProgressIndicator
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight

/** How a fact's card is coloured: plain, something running, or something to look at. */
internal enum class FactTone { Plain, Active, Warning }

/** The one big figure of a page, in a tonal card of its own, with its level as a bar where it has one. */
@Composable
internal fun TransformingLazyColumnItemScope.WearHeroCard(
    value: String,
    caption: String?,
    percent: Int?,
    spec: TransformationSpec,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.WatchListInset).transformedHeight(this, spec).semantics(mergeDescendants = true) {},
        transformation = SurfaceTransformation(spec),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            // A long figure ("12,480 mi") steps down a size, or its unit falls off the card.
            val big = if (value.length > 6) MaterialTheme.typography.titleLarge else MaterialTheme.typography.displayMedium
            Text(value, style = big, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (!caption.isNullOrBlank()) Text(caption, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
            if (percent != null) {
                LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().padding(top = com.bloo.uicommon.BlooSize.MicroGap6))
            }
        }
    }
}

/** One fact: its symbol in a round badge, the value large and its name small. */
@Composable
internal fun TransformingLazyColumnItemScope.WearFactCard(
    icon: ImageVector,
    label: String,
    value: String,
    spec: TransformationSpec,
    tone: FactTone = FactTone.Plain,
) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (tone) {
        FactTone.Plain -> scheme.surfaceContainer to scheme.onSurface
        FactTone.Active -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        FactTone.Warning -> scheme.errorContainer to scheme.onErrorContainer
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.WatchListInset).transformedHeight(this, spec).semantics(mergeDescendants = true) {},
        transformation = SurfaceTransformation(spec),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        contentPadding = PaddingValues(horizontal = com.bloo.uicommon.BlooSize.MicroGap12, vertical = com.bloo.uicommon.BlooSize.MicroGap9),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.MicroGap9)) {
            Box(
                Modifier.size(com.bloo.uicommon.BlooSize.WearFactBadge).background(content.copy(alpha = FactBadgeAlpha), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, contentDescription = null, modifier = Modifier.size(com.bloo.uicommon.BlooSize.WearFactGlyph)) }
            Column {
                Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(label, style = MaterialTheme.typography.labelSmall, color = content.copy(alpha = 0.75f))
            }
        }
    }
}

private const val FactBadgeAlpha = 0.14f

/** The symbol a canonical fact key wears (the keys stay English for lookup). */
internal fun factIcon(key: String, locked: Boolean?): ImageVector = when (key) {
    "Doors" -> if (locked == false) Icons.Filled.LockOpen else Icons.Filled.Lock
    "Climate" -> Icons.Filled.AcUnit
    "Charging", "Charge limit" -> Icons.Filled.BatteryChargingFull
    "Service" -> Icons.Filled.Build
    "Odometer" -> Icons.Filled.Speed
    "Plate" -> Icons.Filled.Pin
    "Updated" -> Icons.Filled.Schedule
    else -> Icons.Filled.DirectionsCar
}
