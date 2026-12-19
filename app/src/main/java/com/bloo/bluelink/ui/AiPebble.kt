package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.PebbleHeaderAction

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.onClick
import com.bloo.bluelink.data.Vehicle
import com.bloo.uicommon.RevealText
import com.bloo.bluelink.design.DsPebble
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.LocalIsDarkTheme
import com.bloo.uicommon.SecondaryTextStyle

/** Optional on-device Gemini Nano summary of the car's last-refreshed status. */
@Composable
internal fun AiPebble(v: Vehicle, state: UiState, vm: AppViewModel, modifier: Modifier) {
    val aiNow by vm.aiSlices.collectAsStateWithLifecycle()
    val busy = v.vin in aiNow.busy
    val summary = aiNow.summaries[v.vin]
    val scheme = MaterialTheme.colorScheme
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val dark = LocalIsDarkTheme.current
    // Ink chosen for the tile's own colour, not a theme role (a "tertiary container" pair went dim purple on purple).
    val ink = if (dark) Color(com.bloo.bluelink.data.BlooColors.aiInkDark) else Color(com.bloo.bluelink.data.BlooColors.aiInkLight)
    CompositionLocalProvider(LocalContentColor provides ink) {
    DsPebble(
        v, "ai", com.bloo.bluelink.ui.strings.LocalBlooStrings.current.pebbleAi, AppIcons.AutoAwesome, state, onToggle = { vm.togglePebble(v, "ai") }, modifier,
        // What the tile tells you, not what engine it runs on; the engine is named in the body copy.
        summary = when {
            busy -> strings.aiSummarizing
            summary != null -> strings.aiSummaryReady
            else -> strings.aiOnDemand
        },
        containerColor = aiTone(scheme.tertiaryContainer, dark, 0.45f),
        // The one pebble whose subject is not part of the car: a gradient marks "generated" rather than measured.
        background = {
            val brush = remember(scheme.tertiaryContainer, scheme.primaryContainer, scheme.secondaryContainer, dark) {
                // Lightened on a light theme, darkened on a dark one, so the theme's text stays readable. Opaque: a see-through stop
                // let the dark page mute the text.
                Brush.linearGradient(
                    // Diagonal: a collapsed pebble is wide and short, so a vertical sweep would read as a slightly-off solid fill.
                    0f to aiTone(scheme.tertiaryContainer, dark, 0.45f),
                    0.55f to aiTone(scheme.primaryContainer, dark, 0.5f),
                    1f to aiTone(scheme.secondaryContainer, dark, 0.4f),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                )
            }
            Spacer(Modifier.matchParentSize().background(brush))
        },
        headerAction = PebbleHeaderAction(
            label = strings.summarize,
            icon = AppIcons.AutoAwesome,
            onClick = { vm.summarizeCar(v) },
            pending = busy,
        ),
    ) {
        // The summary is the point of the tile, so it leads (no repeated title/subtitle hero).
        if (summary != null) {
            // Bulleted: the prompt asks for "* " per fact, and drawn raw the asterisk showed as literal text.
            Column(verticalArrangement = Arrangement.spacedBy(GapHairline)) {
                summary.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                    val bulleted = line.startsWith("* ") || line.startsWith("- ")
                    Row(horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                        if (bulleted) DsText("•", role = DsTextRole.Muted)
                        DsText(if (bulleted) line.substring(2) else line, role = DsTextRole.Body)
                    }
                }
            }
        } else {
            DsText(strings.aiBody, role = DsTextRole.Muted)
        }
        DsText(strings.aiReflectsTpl.replace("%1\$s", strings.summarize), role = DsTextRole.Muted)
    }
    }
}

/** [c] moved [amount] of the way toward black in a dark theme, toward white in a light one: the tile's own surface. */
private fun aiTone(c: Color, dark: Boolean, amount: Float): Color = if (dark) lerp(c, Color.Black, amount) else lerp(c, Color.White, amount)
