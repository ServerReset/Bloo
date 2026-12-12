package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.GlassCardBackdrop

import com.bloo.uicommon.PebbleShell
import com.bloo.uicommon.AnimatedCornerShape

import com.bloo.uicommon.pebbleCardEdge

import com.bloo.uicommon.PebbleHeaderRow

import com.bloo.uicommon.PebbleHeaderAction
import com.bloo.uicommon.SplitExpandButton

import com.bloo.uicommon.StaggeredRevealColumn

import com.bloo.uicommon.PebbleCloseDamping
import com.bloo.uicommon.pebbleOpenSizeSpec

import com.bloo.uicommon.LocalForceExpanded

/**
 * The collapsible pebble shell family: [Pebble], [PebbleShell], [PebbleHeaderAction] and
 * [SplitExpandButton].
 */

import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.Vehicle
import com.bloo.uicommon.lowPowerSoft
import com.bloo.uicommon.lowPowerBounce
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.lowPowerAwareSpring
import com.bloo.uicommon.content

/**
 * A collapsible "pebble" - a titled section that springs open/closed with a playful bounce.
 * Open/closed state lives in the ViewModel (per car + section), and the section order is
 * user-configurable in Settings.
 */
@Composable
internal fun Pebble(
    v: Vehicle,
    section: String,
    title: String,
    icon: ImageVector,
    state: UiState,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    headerAction: PebbleHeaderAction? = null,
    /** Drawn behind the header and body, clipped to the pebble's shape. */
    background: (@Composable BoxScope.() -> Unit)? = null,
    /**
     * For a pebble whose body is a single setting: in simple mode, render that control on the title
     * row (via `titleTrailing`) and skip the body/disclosure. Null leaves normal expand/collapse.
     */
    inlineSettingInSimpleMode: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val forceExpanded = LocalForceExpanded.current
    val settingsModeNow = state.settingsMode
    val simpleMode = settingsModeNow != "advanced"
    val inlineSimple = inlineSettingInSimpleMode != null && simpleMode
    // Body only ever opens via the user's own stored toggle unless simple mode is inlining the one
    // setting on the title row (which has nothing left to disclose).
    // From the collapse flow, not the aggregate: every pebble on every page reads this.
    val collapsedNow = state.collapsedPebbles
    val expanded = forceExpanded || (!inlineSimple && "${v.vin}:$section" !in collapsedNow)
    val canToggle = !inlineSimple
    // Explicitly typed: the if-expression's type is otherwise inferred as Any.
    val toggle: () -> Unit = if (canToggle) onToggle else ({})
    PebbleShell(
        expanded = expanded,
        onToggle = toggle,
        icon = icon,
        title = title,
        modifier = modifier,
        summary = summary,
        containerColor = containerColor,
        headerAction = headerAction,
        forceExpanded = forceExpanded,
        canToggle = canToggle,
        titleTrailing = if (inlineSimple) inlineSettingInSimpleMode else null,
        titleTrailingAtEnd = inlineSimple,
        background = background,
        glassBackdrop = { shape, tint -> GlassCardBackdrop(shape, tint, ultra = LocalAppearance.current.ultraGlass) },
        traceExpand = { com.bloo.bluelink.perf.PerfMonitor.scope("pebble-$it", 900) },
        content = content,
    )
}
