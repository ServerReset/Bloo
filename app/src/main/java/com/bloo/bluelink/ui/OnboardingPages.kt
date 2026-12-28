package com.bloo.bluelink.ui

import com.bloo.uicommon.DsSubtle
import androidx.compose.foundation.layout.FlowRow

import com.bloo.uicommon.DsToggle
import com.bloo.uicommon.DsCaption

import com.bloo.bluelink.data.UiState


import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsButtonTone

import com.bloo.uicommon.GlassSurface
import com.bloo.uicommon.LocalBackdropHaze





import com.bloo.uicommon.innerGlassPanel

import com.bloo.uicommon.StandardShape




import com.bloo.uicommon.ExpandChevronIcon
import com.bloo.uicommon.rememberChevronSpin

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Map
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onClick
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.setBiometricLock
import com.bloo.bluelink.data.setNotifyDoor
import com.bloo.bluelink.data.setNotifyService
import com.bloo.bluelink.data.setNotifyUnlocked
import com.bloo.bluelink.data.setSyncUri
import com.bloo.bluelink.data.syncUri
import com.bloo.uicommon.IconBadge
import kotlinx.coroutines.launch
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphActionButton
import com.bloo.uicommon.content

/**
 * Step 1, first things first: the language, so the whole setup (and app) can follow it. The
 * hero is centred like the lock screen's; the picker is the same one Settings uses.
 */
@Composable
internal fun OnboardingLanguagePage(vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val appearance by vm.appearance.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GapSection),
    ) {
        // Where height is scarce the welcome gives way to the one thing to do here: pick a language.
        if (!com.bloo.uicommon.roomIsShort()) {
            LoginHero(large = true, logoSize = com.bloo.uicommon.BlooSize.HeroLogoMedium)
            DsText(strings.welcomeTitle, role = DsTextRole.Intro, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        com.bloo.bluelink.ui.strings.LanguagePicker(
            preference = appearance.language,
            onSelect = { vm.setLanguage(it) },
            layoutDirection = appearance.layoutDirection,
            onLayoutDirectionChange = { vm.setLayoutDirection(it) },
            collapsible = true,
        )
        UiScaleSlider(appearance, vm, label = strings.scaleLabel)
    }
}

/** One headline feature per swipe: a big badge under the card's title and summary, with specimen chips naming what it covers. */
@Composable
internal fun OnboardingFeaturePage(icon: ImageVector, chips: List<String> = emptyList()) {
    Column(
        Modifier.fillMaxWidth().padding(top = GapSection),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        com.bloo.uicommon.IconBadgeContainer(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            size = com.bloo.uicommon.BlooSize.FeatureBadge,
        ) {
            com.bloo.uicommon.BlooIcon(icon, tint = MaterialTheme.colorScheme.onPrimaryContainer, size = com.bloo.uicommon.BlooSize.FeatureBadgeGlyph)
        }
        if (chips.isNotEmpty()) {
            FlowRow(
                Modifier.padding(top = GapSection),
                horizontalArrangement = Arrangement.spacedBy(GapRow, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(GapHairline),
            ) {
                chips.forEach { com.bloo.uicommon.MetaChip(it) }
            }
        }
    }
}

/**
 * Step 2: set the app up to work. Notifications and the lock (the phone's own lock)
 * are required before Next unlocks; the lock card swaps to whichever the device supports.
 */
@Composable
internal fun OnboardingSetupPage(
    vm: AppViewModel,
    state: UiState,
    context: android.content.Context,
    canBio: Boolean,
    biometricLock: Boolean,
    notifGranted: Boolean,
    onNotifResult: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        // After a refusal the system dialog may never show again (a second denial, or "don't ask again", answers
        // instantly), and this step blocks Next: so the button then opens the app's notification settings, the one place
        // the permission can still be turned on. The resume re-check unblocks the step when it is.
        var denied by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        val notifLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted -> if (!granted) denied = true; onNotifResult(granted) }
        OnboardingStagger(0) {
        OnboardingSetupCard(
            icon = Icons.Filled.Notifications,
            title = strings.setupNotifTitle,
            body = strings.setupNotifBody,
            done = notifGranted,
            required = true,
        ) {
            MorphActionButton(
                label = if (denied) strings.setupNotifOpenSettings else strings.setupNotifTurnOn,
                icon = Icons.Filled.Notifications,
                onClick = {
                    if (denied) {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    } else {
                        notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                emphasis = ButtonEmphasis.Confirm,
            )
        }
        }
    }

    // One lock card, swapped to what this device can authenticate with.
    OnboardingStagger(1) {
    if (canBio) {
        val bioEnabled = biometricLock
        OnboardingSetupCard(
            icon = Icons.Filled.Fingerprint,
            title = strings.setupBioTitle,
            body = strings.setupBioBody,
            done = bioEnabled,
            required = true,
        ) {
            MorphActionButton(
                label = strings.setupBioTurnOn,
                icon = Icons.Filled.Fingerprint,
                onClick = {
                    context.findFragmentActivity()?.let { activity ->
                        showBiometricPrompt(
                            activity = activity,
                            title = strings.bioPromptTitle,
                            subtitle = strings.bioPromptSubtitle,
                            onSuccess = { vm.setBiometricLock(true) },
                            onError = {},
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                emphasis = ButtonEmphasis.Confirm,
            )
        }
    } else {
        // No screen lock on the phone: Bloo has nothing to unlock with, so this card says what to do
        // and does not block Next.
        OnboardingSetupCard(
            icon = AppIcons.Lock,
            title = strings.setupScreenLockTitle,
            body = strings.setupScreenLockBody,
            done = false,
            required = false,
        ) {}
    }
    }

    // --- Sync across devices (Google Drive or a plain file) ---
    var showDriveDialog by remember { mutableStateOf(false) }
    val driveSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let { vm.setSyncUri(it) } }
    val driveOpenLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { vm.importSettingsAndSync(context, it) } }
    if (showDriveDialog) {
        DriveSyncSetupDialog(
            onDismissRequest = { showDriveDialog = false },
            onSaveToDrive = { showDriveDialog = false; driveSaveLauncher.launch("bloo_settings.json") },
            onOpenFromDrive = { showDriveDialog = false; driveOpenLauncher.launch(arrayOf("application/json")) },
        )
    }
    val syncEnabled = state.syncUri != null
    OnboardingStagger(2) {
    OnboardingSetupCard(
        icon = Icons.Filled.CloudSync,
        title = strings.setupSyncTitle,
        body = if (syncEnabled) {
            strings.setupSyncBodyOn
        } else {
            strings.setupSyncBodyOff
        },
        done = syncEnabled,
    ) {
        MorphActionButton(
            label = strings.setupSyncButton,
            icon = Icons.Filled.Cloud,
            onClick = { showDriveDialog = true },
            modifier = Modifier.fillMaxWidth(),
            emphasis = ButtonEmphasis.Confirm,
        )
    }
    }
}

/**
 * First-run only: bring this device's setup in from another one. Picking a sync file joins it and
 * re-resolves where this device lands (straight to the app if the file already covered everything).
 */
@Composable
internal fun OnboardingRestorePage(vm: AppViewModel) {
    val context = LocalContext.current
    var restoring by remember { mutableStateOf(false) }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            restoring = true
            vm.restoreFromSyncThenContinue(context, uri)
        }
    }
    OnboardingSetupCard(
        icon = Icons.Filled.CloudSync,
        title = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.restoreTitle,
        body = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.restoreBody,
        done = false,
    ) {
        MorphActionButton(
            label = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.restoreButton,
            icon = Icons.Filled.Cloud,
            onClick = { restoreLauncher.launch(arrayOf("application/json")) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !restoring,
            pending = restoring,
        )
    }
    // This card is in the deck's button section, where the pager can't be swiped.
    DsSubtle(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.restoreNewHere)
}

/**
 * First-run only: bring this device's setup in from another one. Picking a sync file joins it and
 * re-resolves where this device lands (straight to the app if the file already covered everything).
 * Anyone starting fresh taps Next.
 */
@Composable
internal fun OnboardingLookPage(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    ThemeModeSegmentedRow(appearance) { vm.setThemeMode(it) }
    UnitSystemRow(appearance, vm)
    GlassClaritySlider(appearance, vm)
    DsSubtle(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.lookBothInSettings)
}

/**
 * Which alerts to get. The same switches as Settings → Notifications, the ones most people want
 * decided up front.
 */
@Composable
internal fun OnboardingAlertsPage(notif: SettingsStore.NotificationPrefs, vm: AppViewModel) {
    // No intro line: the card's own summary already says it.
    // innerGlassPanel(GapSection): the app's one inner-glass panel for groups in a card, so insets match the setup cards.
    Column(Modifier.fillMaxWidth().innerGlassPanel(GapSection), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
        DsToggle(strings.alertsLiveTitle, notif.charging, description = strings.alertsLiveDesc) { vm.setNotifyCharging(it) }
        DsToggle(strings.alertsChargeComplete, notif.chargeComplete) { vm.setNotifyChargeComplete(it) }
        DsToggle(strings.alertsLeftUnlocked, notif.unlocked) { vm.persist { setNotifyUnlocked(it) } }
        DsToggle(strings.alertsDoorOpen, notif.doorOpen) { vm.persist { setNotifyDoor(it) } }
        DsToggle(strings.alertsServiceDue, notif.service) { vm.persist { setNotifyService(it) } }
    }
}

/**
 * The watch: optional, so it is offered rather than required, with the same setup dialog Settings
 * uses.
 */
@Composable
internal fun OnboardingWatchPage() {
    var show by remember { mutableStateOf(false) }
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    DsCaption(strings.watchCaption)
    DsButton(strings.watchButton, onClick = { show = true }, icon = Icons.Filled.Watch, tone = DsButtonTone.Confirm)
    DsSubtle(strings.watchNoWatch)
    if (show) SetupWatchDialog(phoneName = strings.thisPhone, onDismiss = { show = false })
}

/**
 * A little live pebble the user can actually tap and expand, so "tap a pebble for details" is
 * something they do, not just read. Shown on the Getting around card.
 */
@Composable
internal fun OnboardingPebbleDemo() {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHaptics.current
    var open by remember { mutableStateOf(false) }
    GlassSurface(
        shape = StandardShape,
        shadow = false,
        // Nested in an already-glass card: the flat blur of the same backdrop, not a second refraction.
        hazeState = LocalBackdropHaze.current,
        liquid = false,
        onClick = {
            open = !open
            if (open) haptics?.click() else haptics?.tick()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().animateContentSize().padding(GapSection),
            verticalArrangement = Arrangement.spacedBy(GapRow),
        ) {
            com.bloo.uicommon.TitleRow(
                com.bloo.bluelink.ui.strings.LocalBlooStrings.current.demoChargeTitle,
                color = scheme.onSurface,
                leading = { IconBadge(AppIcons.Bolt, tint = scheme.primary, badge = com.bloo.uicommon.BadgeSize.Small) },
                // The app's one expand chevron, turning as the card opens.
                trailing = { ExpandChevronIcon(open, rememberChevronSpin(open, "onboardingPreviewChevron"), tint = scheme.onSurfaceVariant) },
            )
            AnimatedVisibility(visible = open) {
                DsText(
                    com.bloo.bluelink.ui.strings.LocalBlooStrings.current.tipTapDesc,
                    role = DsTextRole.Secondary,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}
