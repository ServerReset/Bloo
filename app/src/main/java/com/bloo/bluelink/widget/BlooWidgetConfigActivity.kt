package com.bloo.bluelink.widget

import com.bloo.uicommon.DsActionList

import com.bloo.uicommon.DsGroup
import com.bloo.uicommon.DsToggle

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole



import com.bloo.uicommon.SettingsGroup


import com.bloo.uicommon.SettingsCaption

import com.bloo.uicommon.ToggleRow

import com.bloo.uicommon.ActionButtons
import com.bloo.uicommon.UiAction
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.IconBadge
import com.bloo.uicommon.segmentsOf
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.bloo.uicommon.ActionRow
import com.bloo.bluelink.ui.BlooTheme
import com.bloo.bluelink.ui.ScreenGutter
import com.bloo.bluelink.ui.SettingsSegmentedRow
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.SegmentOption
import com.bloo.bluelink.data.BootGate
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.imageUrl
import com.bloo.bluelink.suspendRunCatching
import kotlinx.coroutines.flow.first

/**
 * The widget's settings: a live preview at the top that changes as you choose, then the car (as photo cards),
 * the look (photo background and how soft it is, the charge bar and chips, compact spacing) and the controls
 * (as chips you switch on and off). Runs when a widget is added and again from the launcher's "reconfigure".
 *
 * Never a dead end: with no cars (or sealed after a restart) it still offers "Add widget", which places the
 * widget showing its own empty state, rather than a message and a back button that silently cancels.
 */
class BlooWidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Cancelled unless the user finishes, so backing out does not place a widget by accident.
        setResult(RESULT_CANCELED, resultIntent(widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        setContent {
            val context = LocalContext.current
            // The app's own theme, like every other screen, instead of a hand-rolled dynamic-colour scheme.
            BlooTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    val loaded by produceState<Loaded?>(null) {
                        // Debug only: the screenshot run asks for the strip's settings, which otherwise need a strip placed on a home screen.
                        val forceStrip = com.bloo.bluelink.BuildConfig.DEBUG && intent?.getBooleanExtra("debug_strip", false) == true
                        value = runCatching { loadConfig(context, widgetId, forceStrip) }.getOrDefault(Loaded.empty())
                    }
                    val l = loaded
                    if (l == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularWavyProgressIndicator() }
                    } else {
                        key(l) {
                            // BlooTheme does not provide the strings local (the app root does); this is a separate
                            // activity, so provide it here from the loaded preference.
                            androidx.compose.runtime.CompositionLocalProvider(
                                com.bloo.bluelink.ui.strings.LocalBlooStrings provides
                                    com.bloo.bluelink.ui.strings.stringsFor(
                                        com.bloo.bluelink.ui.strings.resolveLanguage(
                                            l.language,
                                            androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language ?: "",
                                        ),
                                    ),
                            ) {
                                ConfigScreen(l, widgetId) { resultCode -> setResult(resultCode, resultIntent(widgetId)); finish() }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun resultIntent(widgetId: Int) =
    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

/** Everything the screen folds in one load: the cars (with their photos), and the widget's existing options. */
private data class Loaded(
    val sealed: Boolean,
    /** This widget is the slim strip: it gets a shape and an ordered choice of controls instead of the full widget's options. */
    val strip: Boolean,
    val cars: List<VehicleSnapshot>,
    val photos: Map<String, String>,
    val choice: Choice,
    /** The in-app language preference, so this separate activity follows the app's language like every other screen. */
    val language: String,
) {
    companion object {
        fun empty() = Loaded(false, false, emptyList(), emptyMap(), Choice(), "system")
    }
}

/** What the user is choosing; one value so the preview and the save read the same thing. */
internal data class Choice(
    val vin: String? = null,
    val climate: Boolean = true,
    val charge: Boolean = true,
    val flash: Boolean = true,
    val refresh: Boolean = true,
    val compact: Boolean = false,
    val photo: Boolean = true,
    val blur: Int = WidgetPhoto.BLUR_MEDIUM,
    val extras: Boolean = true,
    val corner: WidgetCorner = WidgetCorner.MEDIUM,
    val textSize: WidgetTextSize = WidgetTextSize.NORMAL,
    val levelTint: Boolean = false,
    val stripShape: StripShape = StripShape.PILL,
    /** The strip's buttons, most important first: a narrower strip keeps the front of this list. */
    val stripControls: List<StripControl> = StripControl.entries,
)

private suspend fun loadConfig(context: Context, widgetId: Int, forceStrip: Boolean = false): Loaded {
    val sealed = BootGate.isLocked(context)
    val cars = when {
        sealed -> emptyList()
        // The screenshot run's sample cars (debug only), so this screen's preview shows a car rather than its empty state.
        com.bloo.bluelink.BuildConfig.DEBUG && com.bloo.bluelink.ui.DebugSampleGarage.enabled(context) ->
            com.bloo.bluelink.ui.DebugSampleGarage.apply(UiState(), locked = false, full = true)
                .let { st -> st.vehicles.map { com.bloo.bluelink.ui.snapshotOf(it, st.statuses[it.vin], st) } }
        else -> suspendRunCatching { SnapshotStore(context).current().vehicles }.getOrDefault(emptyList())
    }
    val settings = SettingsStore(context)
    val photos = cars.mapNotNull { car ->
        suspendRunCatching { settings.imageUrl(car.vin) }.getOrNull()?.takeIf { it.isNotBlank() }?.let { car.vin to it }
    }.toMap()
    // Existing options (a reconfigure), or the defaults when the widget is not bound yet.
    val prefs: Preferences = suspendRunCatching {
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(widgetId)
        getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
    }.getOrDefault(emptyPreferences())
    val strip = forceStrip || suspendRunCatching {
        AppWidgetManager.getInstance(context).getAppWidgetInfo(widgetId)?.provider?.className == BlooStripWidgetReceiver::class.java.name
    }.getOrDefault(false)
    return Loaded(
        sealed = sealed,
        language = suspendRunCatching { settings.appearance.first().language }.getOrDefault("system"),
        strip = strip,
        cars = cars,
        photos = photos,
        choice = WidgetOptions.of(prefs).let { o ->
            // The same reading of the stored options the widget itself uses ([WidgetOptions.of]), so this screen and the
            // widget can never disagree about what is stored.
            Choice(
                vin = prefs[WidgetKeys.VIN] ?: cars.firstOrNull()?.vin,
                climate = o.climate, charge = o.charge, flash = o.flash, refresh = o.refresh,
                compact = o.compact, photo = o.photo, blur = o.blur, extras = o.extras,
                corner = o.corner, textSize = o.textSize, levelTint = o.levelTint,
                stripShape = StripShape.entries.getOrElse(prefs[WidgetKeys.STRIP_SHAPE] ?: 0) { StripShape.PILL },
                stripControls = StripControl.of(prefs, o),
            )
        },
    )
}

@Composable
private fun ConfigScreen(loaded: Loaded, widgetId: Int, finish: (Int) -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choice by remember { mutableStateOf(loaded.choice) }
    val car = loaded.cars.firstOrNull { it.vin == choice.vin } ?: loaded.cars.firstOrNull()
    val photoUrl = car?.let { loaded.photos[it.vin] }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenGutter),
            verticalArrangement = Arrangement.spacedBy(GapSection),
        ) {
            Spacer(Modifier.height(GapRow))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GapGroup)) {
                IconBadge(icon = Icons.Filled.Widgets, tint = MaterialTheme.colorScheme.primary, badge = com.bloo.uicommon.BadgeSize.Large)
                Column {
                    DsText(strings.yourBlooWidget, role = DsTextRole.PageTitle, weight = FontWeight.Bold)
                    SettingsCaption(strings.widgetMakeItYours, bottomGap = 0.dp)
                }
            }

            // The live preview: every choice below shows up here as you make it.
            // The preview at a chosen size, from the widget's own plan: tall and narrow shows what a tall and narrow
            // widget does, not just a medium one.
            if (loaded.strip) {
                // Buttons per width: the strip keeps the front of the list and drops the rest as it narrows.
                var stripWidth by remember { mutableIntStateOf(330) }
                SettingsSegmentedRow(
                    label = strings.widgetPreviewWidth,
                    options = segmentsOf("250" to strings.widgetSizeNarrow, "330" to strings.widgetSizeMedium, "410" to strings.widgetSizeWide),
                    selectedKey = stripWidth.toString(),
                ) { stripWidth = it.toInt() }
                StripPreview(car, photoUrl, choice, planStrip(stripWidth.toFloat(), 72f, 1f).controlCount)
            } else {
                var previewSize by remember { mutableStateOf(PreviewSize.TALL) }
                SettingsSegmentedRow(
                    label = strings.widgetPreviewSize,
                    options = PreviewSize.entries.map { SegmentOption(it.name, previewSizeWord(strings, it)) },
                    selectedKey = previewSize.name,
                ) { previewSize = PreviewSize.valueOf(it) }
                WidgetPreview(car, photoUrl, choice, previewSize)
            }

            when {
                loaded.sealed -> NoteGroup(strings.widgetSignInToSeeCar)
                loaded.cars.isEmpty() -> NoteGroup(strings.widgetNoCarsYet)
                else -> DsGroup(strings.widgetCarGroup) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(GapGroup)) {
                        items(loaded.cars, key = { it.vin }) { c ->
                            CarCard(c, loaded.photos[c.vin], selected = c.vin == car?.vin) { choice = choice.copy(vin = c.vin) }
                        }
                    }
                }
            }

            if (loaded.strip) {
                DsGroup(strings.widgetShapeGroup) {
                    SettingsSegmentedRow(
                        label = strings.widgetCornersLabel,
                        options = StripShape.entries.map { SegmentOption(it.name, stripShapeWord(strings, it)) },
                        selectedKey = choice.stripShape.name,
                    ) { choice = choice.copy(stripShape = StripShape.valueOf(it)) }
                }
            }

            DsGroup(strings.widgetBackgroundGroup) {
                DsToggle(
                    strings.widgetCarPhotoToggle,
                    choice.photo,
                    description = if (photoUrl == null && car != null) strings.widgetAddPhotoTpl.replace("%1\$s", car.name) else strings.widgetPhotoDesc,
                ) { choice = choice.copy(photo = it) }
            }

            DsGroup(strings.widgetControlsGroup) {
                if (loaded.strip) {
                    SettingsCaption(strings.widgetStripControlsHint, bottomGap = 0.dp)
                    DsActionList(actions = StripControl.entries.map { c ->
                        val index = choice.stripControls.indexOf(c)
                        UiAction(if (index >= 0) "${index + 1} ${stripControlWord(strings, c)}" else stripControlWord(strings, c), stripControlIcon(c), active = index >= 0) {
                            val now = choice.stripControls
                            // Never empty: a strip with no button is just a label.
                            choice = choice.copy(stripControls = if (c in now) (now - c).ifEmpty { now } else now + c)
                        }
                    })
                } else {
                    SettingsCaption(strings.widgetControlsHint, bottomGap = 0.dp)
                    DsActionList(actions = 
                        listOf(
                            UiAction(strings.lockAction, Icons.Filled.Lock, active = true) {},
                            UiAction(strings.widgetClimateWord, Icons.Filled.AcUnit, active = choice.climate) { choice = choice.copy(climate = !choice.climate) },
                            UiAction(strings.widgetChargeWord, Icons.Filled.Bolt, active = choice.charge) { choice = choice.copy(charge = !choice.charge) },
                            UiAction(strings.widgetFlashWord, AppIcons.Flash, active = choice.flash) { choice = choice.copy(flash = !choice.flash) },
                            UiAction(strings.widgetRefreshWord, Icons.Filled.Refresh, active = choice.refresh) { choice = choice.copy(refresh = !choice.refresh) },
                        ),
                    )
                }
            }
            Spacer(Modifier.height(GapRow))
        }
        DsActionList(actions = 
            listOf(
                UiAction(strings.cancel) { finish(Activity.RESULT_CANCELED) },
                UiAction(if (loaded.cars.isEmpty()) strings.addWidgetButton else strings.doneWord, emphasis = ButtonEmphasis.Confirm) { saveAndFinish(context, scope, widgetId, choice, finish) },
            ),
            modifier = Modifier.padding(horizontal = ScreenGutter, vertical = GapGroup),
        )
    }
}

/** Widget-size segment names in the active language; the enum's own label stays the canonical word. */
private fun previewSizeWord(strings: com.bloo.bluelink.ui.strings.BlooStrings, size: PreviewSize): String = when (size) {
    PreviewSize.SMALL -> strings.widgetSizeSmall
    PreviewSize.TALL -> strings.widgetSizeTall
    PreviewSize.WIDE -> strings.widgetSizeWide
    PreviewSize.LARGE -> strings.widgetSizeLarge
    PreviewSize.HUGE -> strings.widgetSizeHuge
}

/** Strip corner-shape names in the active language. */
private fun stripShapeWord(strings: com.bloo.bluelink.ui.strings.BlooStrings, shape: StripShape): String = when (shape) {
    StripShape.PILL -> strings.stripShapePill
    StripShape.SQUARE -> strings.stripShapeSquare
}

/** Strip control names in the active language; the enum's label stays canonical for stored-data display elsewhere. */
private fun stripControlWord(strings: com.bloo.bluelink.ui.strings.BlooStrings, control: StripControl): String = when (control) {
    StripControl.LOCK -> strings.lockAction
    StripControl.CLIMATE -> strings.widgetClimateWord
    StripControl.CHARGE -> strings.widgetChargeWord
    StripControl.FLASH -> strings.widgetFlashWord
}
