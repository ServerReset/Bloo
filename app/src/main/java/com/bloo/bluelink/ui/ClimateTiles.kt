package com.bloo.bluelink.ui

import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import com.bloo.bluelink.data.WheelHeatLevel
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import com.bloo.bluelink.data.CLIMATE_TEMP_RANGE_F
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.bloo.bluelink.data.CHARGE_LIMIT_RANGE
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.SeatLevel
import com.bloo.bluelink.data.cToF
import com.bloo.bluelink.data.climatePresetTemp
import com.bloo.bluelink.data.fToC
import com.bloo.uicommon.lowPowerCalm
import com.bloo.uicommon.BlooSlider
import com.bloo.uicommon.ButtonIcon
import com.bloo.uicommon.PrimaryTextStyle
import com.bloo.uicommon.ReorderableRows
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.MorphIconButton
import com.bloo.uicommon.ButtonLabelStyle
import com.bloo.uicommon.SecondaryTextStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.ButtonTargetHeight
import com.bloo.uicommon.ButtonIconSize
import com.bloo.uicommon.ButtonIconGap
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.ButtonPaddingH
import com.bloo.uicommon.ChipPaddingH
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.content
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity

/** A feature in the tile grid: what it is, whether it is on, and a line of detail under its name. */
internal class ClimateTile(val label: String, val icon: ImageVector, val active: Boolean, val detail: String?, val onTap: () -> Unit)

/** The feature tiles, two to a row, each the same height; an odd one out takes the row's full width. */
@Composable
internal fun ClimateTileGrid(tiles: List<ClimateTile>) {
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                row.forEach { tile -> ClimateTileCell(tile, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ClimateTileCell(tile: ClimateTile, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    // Read in the draw phase, not here: the fill's animation then repaints the tile without recomposing it every frame.
    val fill = animateColorAsState(
        targetValue = if (tile.active) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.5f),
        animationSpec = lowPowerCalm(Spring.StiffnessMediumLow),
        label = "climateTileFill",
    )
    val ink = if (tile.active) scheme.onPrimaryContainer else scheme.onSurfaceVariant
    Column(
        modifier
            .heightIn(min = 76.dp)
            .clip(PanelShape)
            .drawBehind { drawRect(fill.value) }
            .clickable(role = Role.Button, onClickLabel = tile.label, onClick = tile.onTap)
            .padding(GapGroup),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tile.icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(GapHairline))
        RevealText(tile.label, style = SecondaryTextStyle(), color = ink, textAlign = TextAlign.Center, maxLines = 2)
        tile.detail?.let { BodySmallText(it, color = ink) }
    }
}
