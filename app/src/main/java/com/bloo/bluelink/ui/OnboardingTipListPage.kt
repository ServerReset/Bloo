package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.IconLeadRow

import com.bloo.uicommon.innerGlassPanel


import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapSection

/**
 * The shared shape of the tip-list pages; they differ only in copy, [titleStyle] and their tips.
 */
@Composable
internal fun OnboardingTipListPage(tips: List<Triple<ImageVector, String, String>>) {
    tips.forEachIndexed { index, (icon, cardTitle, body) ->
        OnboardingStagger(index) { OnboardingTipCard(icon, cardTitle, body) }
    }
}

/**
 * Second-to-last step: a quick tip list covering the app's core gestures. Followed by
 * [OnboardingFeaturesPage], the actual final step.
 */
@Composable
internal fun OnboardingTipsPage() {
    // A real, tappable pebble first, then the written tips.
    OnboardingPebbleDemo()
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    OnboardingTipListPage(
        tips = listOf(
            Triple(Icons.Filled.SwapHoriz, strings.tipSwipeTitle, strings.tipSwipeDesc),
            Triple(Icons.Filled.DragHandle, strings.tipTapTitle, strings.tipTapDesc),
            Triple(Icons.Filled.Refresh, strings.tipRefreshTitle, strings.tipRefreshDesc),
            Triple(Icons.Filled.Keyboard, strings.tipKeyboardTitle, strings.tipKeyboardDesc),
            Triple(Icons.Filled.Tune, strings.tipTuneTitle, strings.tipTuneDesc),
        ),
    )
}

/**
 * The final step, right before "Enter Bloo": the one screen every new user is guaranteed to see.
 */
@Composable
internal fun OnboardingFeaturesPage(state: UiState) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val tips = buildList<Triple<ImageVector, String, String>> {
        add(Triple(AppIcons.Lock, strings.autolockTitle, strings.featureAutolockDesc))
        add(Triple(AppIcons.Bolt, strings.alertsLiveTitle, strings.featureLiveDesc))
        add(Triple(AppIcons.Search, strings.justAskTitle, strings.justAskDesc))
        add(Triple(Icons.Filled.CloudSync, strings.syncDriveTitle, strings.syncDriveDesc))
        add(Triple(Icons.Filled.Security, strings.passwordStaysTitle, strings.passwordStaysDesc))
        if (state.aiSupported) {
            add(Triple(AppIcons.AutoAwesome, strings.aiSummariesTitle, strings.aiSummariesDesc))
        }
    }
    OnboardingTipListPage(tips = tips)
}

/**
 * A single "tip" row: a primary-tinted icon beside a bold title and a muted one-line body, with a
 * hairline edge on the glass card. The welcome, tips and features cards each render a list of
 * these.
 */
@Composable
internal fun OnboardingTipCard(icon: ImageVector, title: String, body: String) {
    val scheme = MaterialTheme.colorScheme
    // The app's one inner glass panel (innerGlassPanel), like the settings groups and onboarding items.
    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().innerGlassPanel(com.bloo.uicommon.BlooSize.Zero)) {
        // Same leading-circle icon badge as search results, the update pebble and the settings hero
        // stats.
        IconLeadRow(
            icon,
            tint = scheme.primary,
            title = title,
            subtitle = body,
            badgeSize = com.bloo.uicommon.BadgeSize.Small.disc,
            modifier = Modifier.padding(GapSection),
        )
    }
}
