package com.bloo.uicommon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp

/** One option in a [MorphSegmented] control. [icon] is optional. */
data class SegmentOption(val key: String, val label: String, val icon: ImageVector? = null)

/** Icon-less segments from (key to label) pairs: `segmentsOf("imperial" to "Imperial", "metric" to "Metric")`. */
fun segmentsOf(vararg choices: Pair<String, String>): List<SegmentOption> = choices.map { SegmentOption(it.first, it.second, null) }

/**
 * The app's segmented selector: Material 3 Expressive's connected button group. The chosen button takes the accent and morphs
 * round, a pressed one squeezes, on the theme's own springs.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MorphSegmented(
    options: List<SegmentOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    /** Transparent for a picker that sits on glass: its unchosen buttons then draw no fill of their own. */
    containerColor: Color,
    textStyle: TextStyle,
    onTick: () -> Unit,
    modifier: Modifier = Modifier,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    selectedTextColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trackHeight: Dp = if (options.any { it.icon != null }) BlooSize.TrackWithIcon else BlooSize.TrackPlain,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val idle = if (containerColor == Color.Transparent) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHighest
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Where the words cannot all be read and every option has a symbol, the symbols stand for them.
        val wordsPx = remember(options, textStyle, density) {
            options.sumOf { measurer.measure(AnnotatedString(it.label), style = textStyle.copy(fontWeight = FontWeight.SemiBold)).size.width }
        }
        val spare = with(density) { (maxWidth - BlooSize.MicroGap24 * options.size).toPx() }
        val iconsOnly = options.all { it.icon != null } && wordsPx > spare - with(density) { (IconSize.Inline * options.size).toPx() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
            options.forEachIndexed { i, option ->
                val chosen = option.key == selectedKey
                ToggleButton(
                    checked = chosen,
                    onCheckedChange = { if (!chosen) { onTick(); onSelect(option.key) } },
                    modifier = Modifier.weight(1f).heightIn(min = trackHeight).semantics {
                        contentDescription = option.label
                        role = Role.Tab
                    },
                    shapes = when {
                        options.size == 1 -> ToggleButtonDefaults.shapesFor(trackHeight)
                        i == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        i == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    colors = ToggleButtonDefaults.colors(
                        containerColor = idle, contentColor = unselectedTextColor,
                        checkedContainerColor = indicatorColor, checkedContentColor = selectedTextColor,
                    ),
                    contentPadding = PaddingValues(horizontal = BlooSize.MicroGap4),
                ) {
                    val icon = option.icon
                    if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(IconSize.Inline))
                    if (icon != null && !iconsOnly) Spacer(Modifier.width(BlooSize.MicroGap6))
                    if (!iconsOnly) Text(option.label, style = textStyle, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
