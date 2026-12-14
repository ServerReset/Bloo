package com.bloo.bluelink.ui

import com.bloo.uicommon.DsText
import com.bloo.uicommon.MetaChip
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.GlassSurface



import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.lowPowerFloating
import com.bloo.uicommon.SecondaryTextStyle
import com.bloo.uicommon.rememberRelativeTime
import dev.chrisbanes.haze.HazeState
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.content
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider

/**
 * Small status-chip widgets: MetaChip, StatusChip, the update-available chip/dot/badge family,
 * LastUpdatedLabel, and ReorderableRows.
 */

/**
 * Uses the floating-pill rim/shadow treatment, with a NEUTRAL fill (plain black/white by theme)
 * rather than a theme role like `surfaceContainerHighest`: dynamic palettes tint those with the
 * seed colour, and `surfaceContainerHigh` without a rim is invisible on the dark dual-car header.
 */
/**
 * A vertical list whose items reorder by long-pressing the [dragHandle] and dragging; the order is
 * committed via [onReorder] on drop. A plain Column, meant for an existing scroll container.
 */
