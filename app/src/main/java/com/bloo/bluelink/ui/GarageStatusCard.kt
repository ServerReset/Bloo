package com.bloo.bluelink.ui

import androidx.compose.foundation.layout.asPaddingValues
import com.bloo.uicommon.blooScrollbar
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import com.bloo.uicommon.safeBottomInsets
import com.bloo.uicommon.safeTopInsets
import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.searchBarClearance
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsButtonTone

import com.bloo.uicommon.GlassSurface
import com.bloo.uicommon.announcesChanges

import com.bloo.uicommon.RollingNumber


import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.bounceSpring
import com.bloo.uicommon.IconBadge
import dev.chrisbanes.haze.HazeState
import kotlin.math.max
import kotlinx.coroutines.launch
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.MotionLong
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.GapPage
import com.bloo.uicommon.GapHero
import com.bloo.uicommon.ExpressiveShapes

// --- Garage status card -----------------------------------------------

/** The garage pager's page shown in place of a car when there are none, like Settings after it. */
@Composable
internal fun GarageStatusCard(state: State<UiState>, vm: AppViewModel, hazeState: HazeState? = null) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // Derived reads of the fields it draws, so other UiState emissions do not recompose this page.
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val garageLoadError by remember { derivedStateOf { state.value.garageLoadError } }
    val garageLoadOffline by remember { derivedStateOf { state.value.garageLoadOffline } }
    val loading by remember { derivedStateOf { state.value.loading } }
    val scheme = MaterialTheme.colorScheme

    // A true connectivity failure (garageLoadOffline) gets plain "no connection" copy; an error while online (auth, a
    // server 500) keeps its specific message, which might help.
    val loadFailed = accounts.isNotEmpty() && garageLoadError != null
    val offline = loadFailed && garageLoadOffline
    val (icon, headline, body) = when {
        accounts.isEmpty() -> Triple(
            Icons.Filled.CloudOff,
            strings.notSignedIn,
            strings.garageNotSignedInBody,
        )
        offline -> Triple(
            Icons.Filled.WifiOff,
            strings.garageNoConnectionTitle,
            strings.garageNoConnectionBody,
        )
        loadFailed -> Triple(
            Icons.Filled.WifiOff,
            strings.garageLoadFailedTitle,
            strings.pullToRetryTpl.replace("%1\$s", garageLoadError.orEmpty()),
        )
        else -> Triple(
            AppIcons.DirectionsCar,
            strings.garageNoCarsTitle,
            strings.garageNoCarsBody,
        )
    }

    // Fade + slide up on first composition, like other first-paint cards.
    val contentAlpha = remember { Animatable(0f) }
    val contentOffset = remember { Animatable(16f) }
    LaunchedEffect(Unit) {
        launch { contentAlpha.animateTo(1f, tween(MotionLong)) }
        launch { contentOffset.animateTo(0f, bounceSpring(stiffness = Spring.StiffnessLow)) }
    }

    // loadGarage() sets state.loading (state.refreshing covers only one car's fetch), so that is what this pull tracks.
    Refreshable(refreshing = loading, onRefresh = { vm.loadGarage() }) {
        val statusScroll = androidx.compose.foundation.rememberScrollState()
        Box(
            Modifier.fillMaxSize()
                // Scrollable so the pull reaches the Refreshable: PullToRefreshBox only sees the drag through a scrollable child.
                .blooScrollbar(statusScroll).verticalScroll(statusScroll)
                .pullPage()
                .windowInsetsPadding(safeTopInsets.only(androidx.compose.foundation.layout.WindowInsetsSides.Top))
                .windowInsetsPadding(safeBottomInsets.only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom))
                .padding(start = GapPage, end = GapPage, bottom = searchBarClearance(fallback = com.bloo.uicommon.BlooSize.SearchClearanceFallback)),
            contentAlignment = Alignment.Center,
        ) {
            PullLockup(nodeTop = safeTopInsets.asPaddingValues().calculateTopPadding(), modifier = Modifier.align(Alignment.TopCenter))
            // The shared GlassSurface card shell, blurring the real Aurora behind it.
            GlassSurface(
                shape = ExpressiveShapes.extraLarge,
                modifier = Modifier.widthIn(max = com.bloo.uicommon.BlooSize.StatusCardMaxWidth).fillMaxWidth()
                    .graphicsLayer {
                        alpha = contentAlpha.value
                        // .dp.toPx(): translationY is in pixels, not dp.
                        translationY = contentOffset.value.dp.toPx()
                    },
                hazeState = hazeState,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(GapSection),
                    modifier = Modifier.padding(horizontal = com.bloo.uicommon.BlooSize.StatusCardPad, vertical = GapHero),
                ) {
                    // The tonal icon badge shared with SettingsCard headers.
                    val badgeTint = if (loadFailed) scheme.error else scheme.onSurfaceVariant
                    IconBadge(
                        icon,
                        tint = badgeTint,
                        containerColor = badgeTint.copy(alpha = com.bloo.uicommon.BlooAlpha.BadgeFill),
                        size = com.bloo.uicommon.BadgeSize.XLarge.disc,
                        iconSize = com.bloo.uicommon.BadgeSize.XLarge.glyph,
                    )
                    // One spoken message (headline and body together), announced when it changes (loading, then failed).
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(GapSection),
                        modifier = Modifier.announcesChanges(mergeDescendants = true),
                    ) {
                        RollingNumber(
                            headline,
                            style = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
                            fontWeight = FontWeight.SemiBold,
                        )
                        DsText(
                            body,
                            role = DsTextRole.Secondary,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    // The body says "pull down to try again"; this makes the retry a visible control too.
                    if (loadFailed) {
                        DsButton(
                            strings.tryAgainButton,
                            onClick = { vm.loadGarage() },
                            tone = DsButtonTone.Confirm,
                        )
                    }
                }
            }
        }
    }
}
