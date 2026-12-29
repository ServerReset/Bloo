package com.bloo.bluelink.widget

import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import com.bloo.uicommon.DsButtonTone
import com.bloo.uicommon.DsButton
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Image
import com.bloo.bluelink.ui.CarSectionTiles
import com.bloo.bluelink.ui.CarSection
import com.bloo.uicommon.blooScrollbar
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import com.bloo.uicommon.safeBottomInsets
import com.bloo.uicommon.safeTopInsets
import com.bloo.uicommon.DsActionList
import com.bloo.uicommon.ReorderableRows
import com.bloo.uicommon.innerGlassPanel

import com.bloo.uicommon.DsGroup
import com.bloo.uicommon.DsToggle

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole





import com.bloo.uicommon.SettingsCaption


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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.DragHandle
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.bloo.bluelink.ui.BlooTheme
import com.bloo.uicommon.BlooSize.ScreenGutter
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.SegmentOption
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.imageUrl
import com.bloo.bluelink.suspendRunCatching
import com.bloo.uicommon.SettingsSegmentedRow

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
                                            l.data.language,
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
internal data class Loaded(
    /** The stored cars, unit and language, read exactly as the widgets read them. */
    val data: WidgetCars,
    /** This widget is the slim strip: it gets a shape and an ordered choice of controls instead of the full widget's options. */
    val strip: Boolean,
    val photos: Map<String, String>,
    val options: WidgetOptions,
) {
    companion object {
        fun empty() = Loaded(WidgetCars(sealed = false, cars = emptyList()), false, emptyMap(), WidgetOptions())
    }
}

private suspend fun loadConfig(context: Context, widgetId: Int, forceStrip: Boolean = false): Loaded {
    val stored = loadWidgetCars(context)
    // The screenshot run's sample cars (debug only), so this screen's preview shows a car rather than its empty state.
    val data = if (!stored.sealed && com.bloo.bluelink.BuildConfig.DEBUG && com.bloo.bluelink.ui.DebugSampleGarage.enabled(context)) {
        stored.copy(
            cars = com.bloo.bluelink.ui.DebugSampleGarage.apply(UiState(), locked = false, full = true)
                .let { st -> st.vehicles.map { com.bloo.bluelink.ui.snapshotOf(it, st.statuses[it.vin], st) } },
        )
    } else {
        stored
    }
    val settings = SettingsStore(context)
    val photos = data.cars.mapNotNull { car ->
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
    val options = WidgetOptions.of(prefs)
    return Loaded(
        data = data,
        strip = strip,
        photos = photos,
        // Unset, it starts on the car the widget is showing.
        options = options.copy(vin = options.vin ?: widgetCar(data.cars, null, data.selectedVin)?.vin),
    )
}

@Composable
internal fun ConfigScreen(loaded: Loaded, widgetId: Int, finish: (Int) -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choice by remember { mutableStateOf(loaded.options) }
    val cars = loaded.data.cars
    // The model the widget itself draws, rebuilt from the choices as they change.
    val model = remember(choice, strings) { widgetModel(loaded.data, choice, strings = strings) }
    val car = model as? WidgetModel.Car
    val photoUrl = car?.let { loaded.photos[it.vin] }

    // A short, wide preview where height is scarce, so the choices are not all below the fold.
    val shortScreen = com.bloo.uicommon.roomIsShort()
    var previewSize by remember { mutableStateOf(if (shortScreen) PreviewSize.WIDE else PreviewSize.LARGE) }
    // Buttons per width: the strip keeps the front of the list and drops the rest as it narrows.
    var stripWidth by remember { mutableIntStateOf(330) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }

    // The preview stays put while the choices scroll under it, so each one is seen as it is made; where it would take most of
    // the screen (a cover screen, landscape, the biggest sizes, large text) it scrolls with them instead.
    val windowHeight = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height.toDp() }
    val previewHeight = if (loaded.strip) com.bloo.uicommon.BlooSize.StripPreview else previewSize.height
    val pinned = !shortScreen && previewHeight <= windowHeight * PinnedPreviewShare

    // The live preview: every choice below shows up here as you make it, at a chosen size from the widget's own plan: tall and
    // narrow shows what a tall and narrow widget does, not just a medium one.
    val preview: @Composable () -> Unit = {
        androidx.compose.runtime.CompositionLocalProvider(LocalWidgetSerif provides loaded.data.serif) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(GapRow)) {
            if (loaded.strip) {
                StripPreview(model, photoUrl, choice, stripWidth.toFloat())
                // Which size to try is not worth a screenful where height is scarce.
                if (!shortScreen) SettingsSegmentedRow(
                    label = strings.widgetPreviewWidth,
                    options = segmentsOf("250" to strings.widgetSizeNarrow, "330" to strings.widgetSizeMedium, "410" to strings.widgetSizeWide),
                    selectedKey = stripWidth.toString(),
                ) { stripWidth = it.toInt() }
            } else {
                WidgetPreview(model, photoUrl, choice, previewSize)
                // Which size to try is not worth a screenful where height is scarce.
                if (!shortScreen) SettingsSegmentedRow(
                    label = strings.widgetPreviewSize,
                    options = PreviewSize.entries.map { SegmentOption(it.name, previewSizeWord(strings, it)) },
                    selectedKey = previewSize.name,
                ) { previewSize = PreviewSize.valueOf(it) }
            }
        }
        }
    }

    val tabs = buildList {
        add(ConfigTab.Car to CarSection(strings.widgetCarGroup, AppIcons.DirectionsCar))
        add(ConfigTab.Look to CarSection(strings.widgetBackgroundGroup, Icons.Filled.Image))
        add(ConfigTab.Buttons to CarSection(strings.widgetControlsGroup, Icons.Filled.TouchApp))
        if (!loaded.strip) add(ConfigTab.Details to CarSection(strings.widgetModulesGroup, Icons.Filled.ViewAgenda))
    }

    Column(
        Modifier.fillMaxSize()
            .windowInsetsPadding(safeTopInsets.only(androidx.compose.foundation.layout.WindowInsetsSides.Top))
            .windowInsetsPadding(safeBottomInsets.only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom)),
    ) {
        if (pinned) {
            Box(Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.ScreenGutter, vertical = GapRow)) { preview() }
        }
        val configScroll = androidx.compose.foundation.rememberScrollState()
        Column(
            Modifier.weight(1f).blooScrollbar(configScroll).verticalScroll(configScroll).padding(horizontal = com.bloo.uicommon.BlooSize.ScreenGutter),
            verticalArrangement = Arrangement.spacedBy(GapGroup),
        ) {
            if (!pinned) {
                Spacer(Modifier.height(GapRow))
                preview()
            }
            CarSectionTiles(tabs.map { it.second }, selected = tab.coerceIn(tabs.indices), onSelect = { tab = it })
            androidx.compose.runtime.CompositionLocalProvider(com.bloo.uicommon.LocalGroupsFold provides false) {
                when (tabs[tab.coerceIn(tabs.indices)].first) {
                    ConfigTab.Car -> when {
                        loaded.data.sealed -> NoteGroup(strings.widgetSignInToSeeCar)
                        cars.isEmpty() -> NoteGroup(strings.widgetNoCarsYet)
                        else -> DsGroup(strings.widgetCarGroup) {
                            LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GapGroup, Alignment.CenterHorizontally)) {
                                items(cars, key = { it.vin }) { c ->
                                    CarCard(c, loaded.photos[c.vin], selected = c.vin == car?.vin) { choice = choice.copy(vin = c.vin) }
                                }
                            }
                        }
                    }
                    ConfigTab.Look -> {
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
                    }
                    ConfigTab.Buttons -> {
                    DsGroup(strings.widgetControlsGroup) {
                        if (loaded.strip) {
                            SettingsCaption(strings.widgetStripControlsHint, bottomGap = com.bloo.uicommon.BlooSize.Zero)
                            DsActionList(actions = StripControl.entries.map { c ->
                                val index = choice.stripControls.indexOf(c)
                                UiAction(if (index >= 0) "${index + 1} ${stripControlWord(strings, c)}" else stripControlWord(strings, c), previewGlyph(c.action), active = index >= 0) {
                                    val now = choice.stripControls
                                    // Never empty: a strip with no button is just a label.
                                    choice = choice.copy(stripControls = if (c in now) (now - c).ifEmpty { now } else now + c)
                                }
                            })
                        } else {
                            SettingsCaption(strings.widgetControlsHint, bottomGap = com.bloo.uicommon.BlooSize.Zero)
                            DsActionList(actions = 
                                listOf(
                                    UiAction(strings.lockAction, Icons.Filled.Lock, active = true) {},
                                    UiAction(strings.widgetClimateWord, Icons.Filled.AcUnit, active = choice.climate) { choice = choice.copy(climate = !choice.climate) },
                                    UiAction(strings.widgetChargeWord, Icons.Filled.Bolt, active = choice.charge) { choice = choice.copy(charge = !choice.charge) },
                                    UiAction(strings.widgetFlashWord, AppIcons.Flash, active = choice.flash) { choice = choice.copy(flash = !choice.flash) },
                                ),
                            )
                        }
                    }
                    }
                    ConfigTab.Details -> {
                    DsGroup(strings.widgetModulesGroup) {
                        SettingsCaption(strings.widgetModulesHint, bottomGap = com.bloo.uicommon.BlooSize.Zero)
                        DsActionList(actions = WidgetModule.entries.map { m ->
                            UiAction(moduleWord(strings, m), moduleGlyph(m), active = m in choice.modules) { choice = choice.copy(modules = choice.modules.toggled(m)) }
                        })
                    }
                    if (choice.modules.size > 1) DsGroup(strings.widgetOrderGroup) {
                        SettingsCaption(strings.widgetOrderHint, bottomGap = com.bloo.uicommon.BlooSize.Zero)
                        // Drag a part by its handle to reorder it. Tapping the part still moves it one place later: the way without a drag.
                        ReorderableRows(
                            items = choice.modules,
                            keyOf = { it },
                            onReorder = { reordered -> choice = choice.copy(modules = reordered) },
                            spacing = GapRow,
                        ) { m, dragHandle, _ ->
                            OrderRow(
                                label = "${choice.modules.indexOf(m) + 1} ${moduleWord(strings, m)}",
                                glyph = moduleGlyph(m),
                                handle = dragHandle,
                                dragDescription = strings.dragToReorderDesc,
                                onMove = { choice = choice.copy(modules = choice.modules.movedLater(m)) },
                            )
                        }
                    }
                    }
                }
            }
            Spacer(Modifier.height(GapRow))
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.ScreenGutter, vertical = GapGroup),
            horizontalArrangement = Arrangement.spacedBy(GapGroup, Alignment.CenterHorizontally),
        ) {
            DsButton(strings.cancel, onClick = { finish(Activity.RESULT_CANCELED) }, icon = Icons.Filled.Close)
            DsButton(
                if (cars.isEmpty()) strings.addWidgetButton else strings.doneWord,
                onClick = { saveAndFinish(context, scope, widgetId, choice, finish) },
                icon = Icons.Filled.Check, tone = DsButtonTone.Confirm,
            )
        }
    }
}

private enum class ConfigTab { Car, Look, Buttons, Details }

/** The most of the window a pinned preview may take before it scrolls with the choices instead. */
private const val PinnedPreviewShare = 0.45f

/** One part in the order list: its drag handle, its glyph and name. A tap on the row moves it one place later. */
@Composable
private fun OrderRow(label: String, glyph: ImageVector?, handle: Modifier, dragDescription: String, onMove: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().innerGlassPanel(com.bloo.uicommon.GapSection).clickable(role = Role.Button, onClick = onMove),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.bloo.uicommon.BlooIcon(
            Icons.Filled.DragHandle, modifier = handle, size = com.bloo.uicommon.IconSize.Row,
            tint = scheme.onSurfaceVariant.copy(alpha = com.bloo.uicommon.BlooAlpha.MutedIcon), description = dragDescription,
        )
        Spacer(Modifier.width(GapGroup))
        glyph?.let { com.bloo.uicommon.BlooIcon(it, size = com.bloo.uicommon.IconSize.Row, tint = scheme.primary) }
        Spacer(Modifier.width(GapGroup))
        DsText(label, role = DsTextRole.Body, modifier = Modifier.weight(1f))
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

/** A readout's name in the active language. */
private fun moduleWord(strings: com.bloo.bluelink.ui.strings.BlooStrings, module: WidgetModule): String = when (module) {
    WidgetModule.LOCK -> strings.lockAction
    WidgetModule.CHARGE -> strings.widgetModuleCharge
    WidgetModule.RANGE -> strings.widgetModuleRange
    WidgetModule.CLIMATE -> strings.widgetClimateWord
    WidgetModule.CHARGE_LIMIT -> strings.widgetModuleLimit
    WidgetModule.REFRESH -> strings.widgetRefreshWord
}

/** A readout's icon, where one suits it. */
private fun moduleGlyph(module: WidgetModule): ImageVector? = when (module) {
    WidgetModule.LOCK -> Icons.Filled.Lock
    WidgetModule.CHARGE -> Icons.Filled.Bolt
    WidgetModule.CLIMATE -> Icons.Filled.AcUnit
    WidgetModule.REFRESH -> Icons.Filled.Refresh
    WidgetModule.RANGE, WidgetModule.CHARGE_LIMIT -> null
}
