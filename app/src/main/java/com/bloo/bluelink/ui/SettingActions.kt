package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.GlassStops
import com.bloo.uicommon.nearestGlassStop

import com.bloo.bluelink.data.FontChoice
import com.bloo.bluelink.data.AiSettingResolver
import com.bloo.bluelink.data.AiSettingResolver.Option
import com.bloo.bluelink.data.AlertKeys
import com.bloo.bluelink.data.SettingsCatalog
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.setDistanceUnit
import com.bloo.bluelink.data.setDoorOpenMinutes
import com.bloo.bluelink.data.setFontChoice
import com.bloo.bluelink.data.setRunningMinutes
import com.bloo.bluelink.data.setTempUnit
import com.bloo.bluelink.data.setUnitSystem
import com.bloo.bluelink.data.DEFAULT_SECTIONS
import com.bloo.bluelink.data.setUnlockedMinutes

/** Everything a setting's current value is read from: the same three sources search draws its controls from. */
internal class SettingContext(
    val appearance: SettingsStore.Appearance,
    val notif: SettingsStore.NotificationPrefs,
    val state: UiState,
    val settingsMode: String = "simple",
)

/**
 * One app-wide setting in the form natural-language search needs: how to read it, what values are
 * legal for it, and how to write one. A switch has no [options] and no bounds; a picker has
 * [options]; a range has [min] and [max]. Values travel as text ("on"/"off", an option key, a
 * number) and are validated by [AiSettingResolver] before [write] is ever called.
 */
internal class SettingAction(
    val id: String,
    val title: String,
    val hint: String,
    val visible: (UiState) -> Boolean = { true },
    val options: List<Option> = emptyList(),
    val min: Double? = null,
    val max: Double? = null,
    /** A free-text value (a place name) rather than a switch, option or number. */
    val text: Boolean = false,
    /** A one-shot action (reset, clear, collapse all): a picker with a single "run" option. */
    val isAction: Boolean = false,
    /** The action needs the location permission first; the card asks for it, then runs [write]. */
    val needsLocationPermission: Boolean = false,
    val read: (SettingContext) -> String,
    val write: (AppViewModel, String) -> Unit,
) {
    fun candidate(ctx: SettingContext) =
        AiSettingResolver.Candidate(id, title, read(ctx), hint, options, min, max, text)

    /** How a resolved value reads to a person ("on", "Metric", "1.2"). */
    fun describe(value: String): String = options.firstOrNull { it.key == value }?.label ?: value
}

/**
 * One setting's title and the words that find it both come from [SettingsCatalog] by [key]; the
 * [phrases] here are the sentence forms that are only useful to the resolver.
 */
private fun hintOf(key: String, phrases: String): String = "${SettingsCatalog.keywordsOf(key)} $phrases".trim()

private fun choice(
    id: String,
    key: String,
    phrases: String,
    options: List<Option>,
    read: (SettingContext) -> String,
    write: (AppViewModel, String) -> Unit,
) = SettingAction(id, SettingsCatalog.titleOf(key) ?: key, hintOf(key, phrases), options = options, read = read, write = write)

/** A one-shot action the request can run: it has no value, only "run". */
private fun action(id: String, title: String, hint: String, run: (AppViewModel) -> Unit) = SettingAction(
    id, title, hint, options = listOf(Option("run", title)), isAction = true,
    read = { "" }, write = { vm, _ -> run(vm) },
)

private fun range(
    id: String,
    key: String,
    phrases: String,
    min: Double,
    max: Double,
    read: (SettingContext) -> String,
    write: (AppViewModel, String) -> Unit,
) = SettingAction(id, SettingsCatalog.titleOf(key) ?: key, hintOf(key, phrases), min = min, max = max, read = read, write = write)

/**
 * Every app-wide switch, picker and range a plain-language request can change. The switches are
 * [ToggleSettings] itself (so a new toggle is reachable by voice with no extra code); the pickers and
 * ranges mirror [ChoiceSettings] and [RangeSettings], which draw the controls for the same settings.
 */
internal fun settingActions(strings: com.bloo.bluelink.ui.strings.BlooStrings): List<SettingAction> = buildList {
    toggleSettings(strings).forEachIndexed { i, spec ->
        add(
            SettingAction(
                id = "t$i", title = spec.title, hint = "${spec.keywords} ${spec.phrases}".trim(),
                visible = spec.visible,
                read = { c -> if (spec.checked(c.appearance, c.notif, c.state)) "on" else "off" },
                write = { vm, v -> spec.onToggle(vm, v == "on") },
            ),
        )
    }
    add(
        choice(
            "c_theme", "theme_mode", "night black background follow the phone",
            listOf(Option("system", strings.followPhoneOption), Option("light", strings.themeLight), Option("dark", strings.themeDark)),
            { it.appearance.themeMode.name.lowercase() },
            { vm, v -> vm.setThemeMode(ThemeMode.valueOf(v.uppercase())) },
        ),
    )
    add(
        choice(
            "c_units", "unit_system", "kilometres miles celsius fahrenheit",
            listOf(Option("imperial", strings.imperialUnitsOption), Option("metric", strings.metricUnitsOption)),
            { it.appearance.unitSystem },
            { vm, v -> vm.persist { setUnitSystem(v) } },
        ),
    )
    add(
        choice(
            "c_temp", "temp_unit", "degrees",
            listOf(Option("auto", strings.followUnitsOption), Option("f", strings.fahrenheitOption), Option("c", strings.celsiusOption)),
            { it.appearance.tempUnit },
            { vm, v -> vm.persist { setTempUnit(v) } },
        ),
    )
    add(
        choice(
            "c_distance", "distance_unit", "mileage odometer range",
            listOf(Option("auto", strings.followUnitsOption), Option("mi", strings.milesOption), Option("km", strings.kilometresOption)),
            { it.appearance.distanceUnit },
            { vm, v -> vm.persist { setDistanceUnit(v) } },
        ),
    )
    add(
        choice(
            "c_font", "font_choice", "atkinson hyperlegible google sans dyslexia",
            FontChoice.entries.map { Option(it.name.lowercase(), fontChoiceLabel(it, strings)) },
            { it.appearance.fontChoice.name.lowercase() },
            { vm, v -> vm.persist { setFontChoice(FontChoice.valueOf(v.uppercase())) } },
        ),
    )
    add(
        choice(
            "c_palette", "color_palette", "",
            ColorPalette.entries.map { Option(it.name.lowercase(), paletteLabel(it, strings)) },
            { it.appearance.colorPalette.name.lowercase() },
            { vm, v -> vm.setColorPalette(ColorPalette.valueOf(v.uppercase())) },
        ),
    )
    add(
        choice(
            "c_mode", "settings_mode", "power user",
            listOf(Option("simple", strings.logLevelSimple), Option("advanced", strings.logLevelAdvanced)),
            { it.settingsMode },
            { vm, v -> vm.setSettingsMode(v) },
        ),
    )
    add(
        choice(
            "c_glass", "glass_clarity", "",
            GlassStops.map { Option(it.name.lowercase(), it.name) },
            { c -> (if (c.appearance.ultraGlass) GlassStops.last() else GlassStops[nearestGlassStop(c.appearance.glassClarity)]).name.lowercase() },
            { vm, v ->
                val stop = GlassStops.first { it.name.equals(v, ignoreCase = true) }
                vm.setGlassClaritySoon(stop.transparency)
                vm.setUltraGlass(stop.ultra)
            },
        ),
    )
    add(
        range(
            "r_scale", "ui_scale", "", 0.85, 1.3,
            { it.appearance.uiScale.toString() }, { vm, v -> vm.setUiScaleSoon(v.toFloat()) },
        ),
    )
    add(
        range(
            "r_vibrancy", "vibrancy", "", 0.5, 1.6,
            { it.appearance.vibrancy.toString() }, { vm, v -> vm.setVibrancySoon(v.toFloat()) },
        ),
    )
    add(
        range(
            "r_unlocked", AlertKeys.UNLOCKED_MINUTES, "", 1.0, 120.0,
            { it.notif.unlockedMinutes.toString() }, { vm, v -> vm.persist { setUnlockedMinutes(v.toDouble().toInt()) } },
        ),
    )
    add(
        range(
            "r_door", AlertKeys.DOOR_MINUTES, "", 1.0, 120.0,
            { it.notif.doorOpenMinutes.toString() }, { vm, v -> vm.persist { setDoorOpenMinutes(v.toDouble().toInt()) } },
        ),
    )
    add(
        range(
            "r_running", AlertKeys.RUNNING_MINUTES, "", 1.0, 120.0,
            { it.notif.runningMinutes.toString() }, { vm, v -> vm.persist { setRunningMinutes(v.toDouble().toInt()) } },
        ),
    )
}

/**
 * The settings that depend on what this person has: each car's pinned pebble, and their saved
 * palettes. Built from live state, so a request can name "the Ioniq's pinned pebble" or a palette
 * they made.
 */
private fun dynamicSettingActions(state: UiState, appearance: SettingsStore.Appearance, strings: com.bloo.bluelink.ui.strings.BlooStrings): List<SettingAction> = buildList {
    state.vehicles.forEachIndexed { i, v ->
        val pinnable = pinnablePebbles(v, state)
        if (pinnable.isEmpty()) return@forEachIndexed
        add(
            choice(
                "p$i", strings.pinnedPebbleForTpl.replace("%1\$s", v.name), "pin pebble hot seat full screen beside controls ${v.name}",
                listOf(Option("none", strings.nothingPinnedOption)) + pinnable.map { Option(it, sectionLabel(it, strings)) },
                { c -> c.state.hotspotSections[v.vin] ?: "none" },
                { vm, value ->
                    val current = vm._hotspotSections.value[v.vin]
                    // setHotspot toggles: unpin by naming the current one, pin by naming a different one.
                    if (value == "none") current?.let { vm.setHotspot(v, it) } else if (current != value) vm.setHotspot(v, value)
                },
            ),
        )
    }
    if (state.vehicles.size > 1) {
        add(
            choice(
                "o_first", strings.carOrderFirstTitle, "car order reorder sort first garage move",
                state.vehicles.map { Option(it.vin, it.name) },
                { c -> c.state.vehicles.firstOrNull()?.vin.orEmpty() },
                { vm, vin ->
                    val cars = vm._vehicles.value
                    cars.firstOrNull { it.vin == vin }?.let { first -> vm.reorderVehicles(listOf(first) + cars.filter { it.vin != vin }) }
                },
            ),
        )
    }
    state.vehicles.forEachIndexed { i, v ->
        add(
            action("a_order$i", strings.resetPebbleOrderForTpl.replace("%1\$s", v.name), "pebbles order reset default ${v.name}") {
                it.setSectionOrder(v, DEFAULT_SECTIONS)
            },
        )
        val sections = state.sectionsFor(v).filter { it != "summary" && state.isSectionAvailable(v, it) }
        add(
            action("a_collapse$i", strings.collapsePebblesForTpl.replace("%1\$s", v.name), "pebbles collapse close fold ${v.name}") { vm ->
                sections.filter { vm._state.value.isPebbleExpanded(v.vin, it) }.forEach { vm.togglePebble(v, it) }
            },
        )
        add(
            action("a_expand$i", strings.expandPebblesForTpl.replace("%1\$s", v.name), "pebbles expand open unfold ${v.name}") { vm ->
                sections.filter { !vm._state.value.isPebbleExpanded(v.vin, it) }.forEach { vm.togglePebble(v, it) }
            },
        )
        add(
            action("a_photopick$i", strings.chooseNewPhotoForTpl.replace("%1\$s", v.name), "photo picture image change choose set pick new ${v.name}") {
                it.requestPhotoPick(v.vin)
            },
        )
        if (!state.imageUrls[v.vin].isNullOrBlank()) {
            add(
                action("a_photo$i", strings.clearPhotoForTpl.replace("%1\$s", v.name), "photo picture image remove clear default ${v.name}") {
                    it.setVehicleImage(v.vin, "")
                },
            )
        }
    }
    add(
        SettingAction(
            "x_weather", SettingsCatalog.titleOf("weather_label") ?: strings.weatherLocationTitle, "weather place city location forecast",
            text = true,
            read = { c -> c.appearance.weatherLabel ?: "none" },
            write = { vm, place -> vm.setWeatherPlace(place) },
        ),
    )
    add(
        SettingAction(
            "a_weatherdevice", strings.useMyLocationWeather, "weather follow device location gps my location",
            options = listOf(Option("run", strings.useMyLocationWeather)), isAction = true, needsLocationPermission = true,
            read = { "" }, write = { vm, _ -> vm.useDeviceLocationForWeather() },
        ),
    )
    if (appearance.weatherLabel != null) {
        add(action("a_weatherclear", strings.clearWeatherLocationAction, "weather place city location clear follow device") { it.clearWeatherLocation() })
    }
    if (appearance.customPalettes.isNotEmpty()) {
        add(
            choice(
                "c_custom", "custom_palettes", "saved",
                listOf(Option("builtin", strings.builtinPaletteOption)) + appearance.customPalettes.map { Option(it.id, it.name) },
                { c -> c.appearance.activeCustomPaletteId ?: "builtin" },
                { vm, value -> vm.setActiveCustomPaletteId(value.takeIf { it != "builtin" }) },
            ),
        )
    }
}

/** The settings a request may change right now: visible in this mode and on this device. */
internal fun availableSettingActions(state: UiState, appearance: SettingsStore.Appearance, settingsMode: String = state.settingsMode, strings: com.bloo.bluelink.ui.strings.BlooStrings = com.bloo.bluelink.ui.strings.StringsEn): List<SettingAction> =
    (settingActions(strings) + dynamicSettingActions(state, appearance, strings))
        .filter { it.visible(state) && isSettingAvailableInMode(it.title, settingsMode) }
