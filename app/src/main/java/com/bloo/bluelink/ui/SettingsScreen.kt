package com.bloo.bluelink.ui

import com.bloo.uicommon.blooScrollbar
import com.bloo.uicommon.safeBottomInsets
import com.bloo.uicommon.safeTopInsets
import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole



import com.bloo.uicommon.expandEnterSized
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.bloo.uicommon.expandExitSized

import com.bloo.uicommon.searchBarClearance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.settingsMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.max
import com.bloo.uicommon.GapRow
import com.bloo.bluelink.BuildConfig
import com.bloo.bluelink.perf.TrackRecompositions
import com.bloo.uicommon.GapGroup

// --- Settings -------------------------------------------------------------

/**
 * The Settings screen: one scrolling list of [SettingsCard]s, with the search bar hoisted outside
 * the scroll. Advanced-only cards animate in staggered via staggeredAdvancedVisible; leaving
 * Advanced does not stagger.
 */

/**
 * Settings is a page inside the garage car pager, always the one after the last car. Swiping is how
 * you reach and leave it, so no back arrow or scrim; system back exits the app.
 */
@Composable
internal fun SettingsScreen(
    vm: AppViewModel,
    /** Shared with GarageScreen's car pages so the floating search bar gets one blur source. */
    hazeState: HazeState = remember { HazeState() },
) {
    TrackRecompositions("SettingsScreen")
    val appearance = LocalAppearance.current
    val notif by vm.notifications.collectAsStateWithLifecycle()
    // The app state is read inside each card's own item (see below), so a change recomposes the card that shows it, not this whole page.
    // The few values the page itself needs are derived, so the page only recomposes when one of those actually changes.
    val stateRef = vm.state.collectAsStateWithLifecycle()
    val settingsModeNow by vm.settingsMode.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val advancedMode = settingsModeNow == "advanced"
    val aiSupportedNow by remember { androidx.compose.runtime.derivedStateOf { stateRef.value.aiSupported } }
    val hasCars by remember { androidx.compose.runtime.derivedStateOf { stateRef.value.vehicles.isNotEmpty() } }
    // Keyed on the log's version counter: the snapshot (a list copy) is only taken when the log
    // actually changed, and only while this screen is collecting.
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    // LocalClipboard's set API is suspend; one scope for the two copy buttons below (Logs card's
    // Copy, Debug panel's report copy).
    val clipboardScope = rememberCoroutineScope()
    val canBio = remember { vm.canUseBiometrics() }
    // LazyColumn: many heavy collapsible sections, unlike a car page's pebble list.
    val settingsListState = rememberLazyListState()
  val topInset = safeTopInsets.asPaddingValues().calculateTopPadding()
  val bottomInset = safeBottomInsets.asPaddingValues().calculateBottomPadding()

  // Search is an app-root element (SearchLayer) that handles its own back. This is the last pager
  // page, so system back exits the app; no BackHandler needed.
  BackdropHost {
        // LazyColumn: Settings holds many heavy, independently collapsible sections, and composing them all on every
        // visit is avoidable work. Pull-to-refresh refreshes every car's status, like the car pages'.
        Refreshable(refreshing = refreshing, onRefresh = { vm.vehicles.value.forEach { vm.refreshStatus(it) } }) {
        Box(
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
        // Hoisted out of the list content (not a composable scope) so an advanced-only card is
        // skipped as an item: an empty item still keeps its slot and item spacing.
        val advVisible = rememberAdvancedVisibility(advancedMode, ADVANCED_CARD_COUNT)
        // remember() needs a composable scope, so the gated-card transitions are hoisted here.
        val advTransition0 = rememberGridItemVisibility(advVisible[0])
        val advTransition1 = rememberGridItemVisibility(advVisible[1])
        LazyColumn(
            state = settingsListState,
            modifier = Modifier.widthIn(max = com.bloo.uicommon.BlooSize.SettingsScreenMaxWidth).fillMaxWidth()
                .blooScrollbar(settingsListState, androidx.compose.foundation.layout.PaddingValues(top = topInset, bottom = bottomInset))
                // Rows scroll right up under the status bar and tab, clipped by the list; the status bar's own blur covers that edge.
                .hazeSource(hazeState)
                // Edge-to-edge disables adjustResize; imePadding shrinks the list so focused fields
                // scroll into view.
                .imePadding()
                .padding(horizontal = com.bloo.uicommon.BlooSize.ScreenGutter),
            verticalArrangement = Arrangement.spacedBy(GapGroup),
        ) {
            // Leading spacer, not a card.
            item {
                // The mode tab lives in the bottom row now, so the first card only clears the status bar.
                Spacer(Modifier.height(topInset + com.bloo.uicommon.BlooSize.HeaderCornerGap))
            }
            // Page hero: app identity, version and build.
            item {
                SettingsHeroCard(stateRef.value, vm)
            }
            run {
                val advanced = advancedMode
            // Advanced-only cards open and close with the shared expand, paced by staggeredAdvancedVisible so
            // revealing many cascades instead of overshooting in lockstep.
            item {
            // Accounts (one per brand; Hyundai + Genesis can both be signed in).
                AccountsCardContent(stateRef.value, vm)
            }
            item {
            // Backup / Sync
            BackupSyncCardContent(stateRef.value, vm, context, advanced)
            }
            // Gates the item itself: an empty item still holds a slot and spacing.
            // Gates the item: with no cars yet it would still hold a slot and gap.
            if (hasCars) item {
            // Cars: drag to reorder, tap to expand setup + photo. Shown in Simple and Advanced;
            // power-user groups gate themselves.
            CarsCardContent(
                state = stateRef.value,
                vm = vm,
                pick = { vin -> vm.requestPhotoPick(vin) },
            )
            }
            if (advTransition1.targetState || !advTransition1.isIdle) item {
            // Debug -- device info and the activity log together, for support troubleshooting. A
            // power-user card, so it only exists in Advanced mode.
            AnimatedVisibility(visibleState = advTransition1, enter = fadeIn() + slideInVertically { it / 8 }, exit = fadeOut() + slideOutVertically { it / 8 }) {
            DebugCardContent(vm, clipboardScope, clipboard, stateRef.value.aiAvailability)
            }
            }
            item {
            // Visuals: theme, colour, font, units, size
            VisualsCardContent(appearance, advanced, vm)
            }
            item {
            // Location: "My location" also sets Appearance.weatherFollowsDevice, re-synced to the live fix on every refresh
            // (see WeatherController.refreshDeviceLocationForWeather).
            LocationCardContent(appearance, vm)
            }
            if (aiSupportedNow) item {
            // Only when the device supports Gemini Nano; always shown, not advanced-only.
            run {
                AiCardContent(stateRef.value, vm, advanced)
            }
            }
            if (advTransition0.targetState || !advTransition0.isIdle) item {
            // App-icon shortcuts (long-press the launcher icon)
            AnimatedVisibility(visibleState = advTransition0, enter = fadeIn() + slideInVertically { it / 8 }, exit = fadeOut() + slideOutVertically { it / 8 }) {
                AppShortcutsCardContent(stateRef.value, vm)
            }
            }
            item {
            // Notifications
            NotificationsCardContent(notif, stateRef.value, advanced, vm)
            }
            item {
            // Sounds & vibration One switch, rendered as a single row (SettingsCard inlineSetting).
            SoundsVibrationCardContent(appearance, vm)
            }
            item {
            // Security
            SecurityCardContent(vm, canBio, context, appearance, advanced)
            }
        }
            item {
                // Credits for third-party projects/APIs; OpenStreetMap's tile policy expects
                // visible attribution.
                CreditsCardContent(vm)
            }
          // Trailing footer, not a card.
          item {
          Column {
          // Installed build (the update tile shows the available one); buildLabel is the shared
          // formatter.
          Spacer(Modifier.height(GapRow))
          DsText(
              "Bloo · " + com.bloo.bluelink.data.buildLabel(vm.currentBuildNumber, BuildConfig.BUILD_BRANCH),
              role = DsTextRole.Secondary,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
          )
          // Reserve the floating search bar's measured height, not a flat guess.
          Spacer(Modifier.height(searchBarClearance(fallback = bottomInset + com.bloo.uicommon.BlooSize.SearchClearanceFallback)))
          }
          }
        }
        } // Box (wide-screen centering)
        } // Refreshable
        // No StatusBarScrim or back arrow: the garage pager already draws one over every page, and
        // leaving is a swipe. The Simple/Advanced tab lives in the floating bottom row (SearchLayer).
  }
}
