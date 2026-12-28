package com.bloo.bluelink.ui

import com.bloo.uicommon.BlooMotion
import com.bloo.uicommon.pillItem
import com.bloo.uicommon.SearchPillList
import com.bloo.uicommon.SearchHeading
import com.bloo.uicommon.MessagePill
import com.bloo.uicommon.ActionPill
import com.bloo.uicommon.GlassSurface

import com.bloo.uicommon.LocalGlassSettings

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole


import com.bloo.uicommon.appGlassEffect



import com.bloo.uicommon.MorphIconButton
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import com.bloo.bluelink.data.SettingsCatalog
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.canBlurBackdrops

/** The search bar itself (SearchPill) and its suggestions list (SearchSuggestions). */

/**
 * The pill: one Surface at the [width]/[height] [SearchLayer] animates it to, with its content
 * chosen by [form]. Caller-sized (not a width fraction) so circle-in-corner and bottom bar are the
 * same element and can morph.
 */
@Composable
internal fun SearchPill(
    query: String,
    focused: Boolean,
    form: SearchForm,
    width: () -> Dp,
    height: () -> Dp,
    onQueryChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    onDrag: ((Dp, Dp) -> Unit)?,
    onDragStart: () -> Unit = {},
    onDragEnd: () -> Unit = {},
    hazeState: HazeState? = null,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val scheme = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    val expanded = focused || query.isNotEmpty()
    val density = LocalDensity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // Focus is driven by `focused` both ways: clearing it here releases the keyboard on dismiss,
    // which reacting to a blur event could not do safely (blur fires before the field is ready).
    LaunchedEffect(focused) {
        if (focused) {
            runCatching { focusRequester.requestFocus() }
        } else {
            focusManager.clearFocus(force = true)
            keyboard?.hide()
        }
    }
    val interaction = remember { MutableInteractionSource() }
    // No entrance scale: scaling this box re-rasterized the glass blur every frame; the size/position springs
    // carry the arrival.
    val latestDrag = androidx.compose.runtime.rememberUpdatedState(onDrag)
    val latestDragStart = androidx.compose.runtime.rememberUpdatedState(onDragStart)
    val latestDragEnd = androidx.compose.runtime.rememberUpdatedState(onDragEnd)
    Box(
        modifier.layout { measurable, _ ->
            val w = width().roundToPx()
            val h = height().roundToPx()
            val placeable = measurable.measure(Constraints.fixed(w, h))
            layout(w, h) { placeable.place(0, 0) }
        },
    ) {
        // canBlur/pillShape are hoisted so the fill and the blur layer agree.
        val pillShape = CircleShape
        val canBlur = hazeState != null && canBlurBackdrops() && !com.bloo.uicommon.PerfOverrides.noSearchBlur
        if (canBlur) {
            // The glass, on its own layer under the pill, drawn in EVERY state: the 2% white fill only reads with the
            // blur behind it, so skipping the blur while moving made the control see-through during scrolls.
            // No .clip(pillShape): appGlassEffect's GlassStyle carries the shape and Haze clips to it.
            Box(
                // Native backdrop where the phone has it: on the owner's Pixel the pill's glass cost about 2 ms a scroll frame drawing the
                // whole page into its own layer; the pixels behind it on screen are the same page and aurora, read directly.
                Modifier.matchParentSize().appGlassEffect(hazeState, pillShape, backdrop = true, ultraGlass = LocalGlassSettings.current.ultraGlass, glassClarity = LocalGlassSettings.current.clarity),
            )
        }
        GlassSurface(
            onClick = { if (!expanded) onFocusChange(true) },
            shape = pillShape,
            // shadow = !expanded: a full-width shadow on the expanded bar darkens the whole backdrop.
            shadow = !expanded,
            tint = com.bloo.uicommon.chromeFrostTint(blurred = canBlur),
            contentColor = scheme.onSurface,
            // Static: this is composition scope, so multiplying in glowPulse would recompose the whole pill and text field on every
            // tick. Made once per state, not on every recomposition of the pill.
            border = remember(expanded, scheme.primary) {
                BorderStroke(
                    if (expanded) com.bloo.uicommon.BlooSize.SearchPillExpandedStroke else com.bloo.uicommon.BlooSize.HairlineStroke,
                    Brush.verticalGradient(
                        listOf(
                            scheme.primary.copy(alpha = if (expanded) com.bloo.uicommon.BlooGlass.SearchGlowOpen else com.bloo.uicommon.BlooGlass.SearchGlowRest),
                            scheme.primary.copy(alpha = com.bloo.uicommon.BlooGlass.SearchGlowFoot),
                        ),
                    ),
                )
            },
            interactionSource = interaction,
            modifier = Modifier.fillMaxSize()
                .then(
                    if (onDrag != null) {
                        // Callbacks read via rememberUpdatedState: pointerInput(key) keeps the
                        // installing composition's lambda, so direct reads see stale dock, position
                        // and form.
                        Modifier.pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { latestDragStart.value() },
                                onDragEnd = { latestDragEnd.value() },
                                onDragCancel = { latestDragEnd.value() },
                            ) { change, amount ->
                                change.consume()
                                with(density) { latestDrag.value?.invoke(amount.x.toDp(), amount.y.toDp()) }
                            }
                        }
                    } else Modifier,
                ),
        ) {
            val motion = BlooMotion.current
            AnimatedContent(
                targetState = form to expanded,
                transitionSpec = {
                    // Cross-fade only, fast, not delayed: the container's spring carries the
                    // motion, so a second scale or delay on the content would fight it.
                    fadeIn(motion.appear()) togetherWith fadeOut(motion.vanish())
                },
                label = "searchContentMorph",
            ) { (shape, isOpen) ->
                when {
                    isOpen -> Row(
                        Modifier.fillMaxSize().padding(horizontal = GapSection),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        com.bloo.uicommon.BlooIcon(AppIcons.Search, size = com.bloo.uicommon.IconSize.Row)
                        Spacer(Modifier.width(GapGroup))
                        Box(Modifier.weight(1f)) {
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                                cursorBrush = SolidColor(scheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                // Submitting puts the keyboard away so the answer panel above the
                                // bar is visible.
                                keyboardActions = KeyboardActions(onSearch = { onSubmit(); keyboard?.hide() }),
                                // No auto-collapse on blur: onFocusChanged fires isFocused = false
                                // as the field composes, before requestFocus lands, and would close
                                // the bar as it opens.
                                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                                decorationBox = { inner ->
                                    if (query.isEmpty()) {
                                        SearchPlaceholder(strings.searchPlaceholder, strings.searchWord, scheme.onSurfaceVariant)
                                    }
                                    inner()
                                },
                            )
                        }
                        MorphIconButton(
                            onClick = { if (query.isNotEmpty()) onQueryChange("") else onFocusChange(false) },
                            description = if (query.isNotEmpty()) strings.clearDesc else strings.close,
                        ) {
                            com.bloo.uicommon.BlooIcon(AppIcons.Close, size = com.bloo.uicommon.IconSize.Standard, description = if (query.isNotEmpty()) strings.clearDesc else strings.close)
                        }
                    }
                    // Closed PILL (middle dock, and Settings): the icon plus the word, centred.
                    // Squeezed to a circle (a narrow Settings row), it is the glyph alone.
                    shape == SearchForm.PILL -> androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                        val word = maxWidth > com.bloo.uicommon.BlooSize.ChromeBar
                        Row(
                            Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            com.bloo.uicommon.BlooIcon(AppIcons.Search, size = com.bloo.uicommon.IconSize.Row, description = strings.searchWord.takeUnless { word })
                            if (word) {
                                Spacer(Modifier.width(GapGroup))
                                DsText(strings.searchWord, role = DsTextRole.Body, maxLines = 1)
                            }
                        }
                    }
                    // Closed BAR (the default form): the icon plus the placeholder hint; tapping
                    // the surface focuses the field.
                    shape == SearchForm.BAR -> Row(
                        Modifier.fillMaxSize().padding(horizontal = GapSection),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        com.bloo.uicommon.BlooIcon(AppIcons.Search, size = com.bloo.uicommon.IconSize.Row)
                        Spacer(Modifier.width(GapGroup))
                        SearchPlaceholder(strings.searchPlaceholder, strings.searchWord, scheme.onSurfaceVariant)
                    }
                    // Closed BUBBLE: the glyph alone; contentDescription is on the icon since there
                    // is no label.
                    else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        // 18dp in a 40dp circle left an oversized empty ring.
                        com.bloo.uicommon.BlooIcon(AppIcons.Search, size = com.bloo.uicommon.IconSize.Feature, description = strings.searchWord)
                    }
                }
            }
        }
    }
}

/**
 * Example queries shown while the search bar is focused but empty, to show that search answers data questions and runs commands,
 * not just finds settings. Every example is a pill: tap to run an action or fill the box with a lookup.
 */
@Composable
internal fun SearchSuggestions(
    state: UiState,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    /** Almost no height (keyboard up in a tiny window): only things that can be tapped, from the first row. */
    tight: Boolean = false,
    hazeState: HazeState? = null,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(vertical = GapSection),
    onPick: (String, Boolean) -> Unit,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val scheme = MaterialTheme.colorScheme
    val actions = remember(state.vehicles, strings) {
        getAvailableCommands(state.vehicles, strings).filter { !it.requiresArg }.take(if (compact) 3 else 4)
    }
    val lookups = remember(state.vehicles) {
        buildList {
            add("Battery level" to AppIcons.Bolt)
            add("Range" to Icons.Filled.Speed)
            add("Odometer" to Icons.Filled.Speed)
            if (state.vehicles.size > 1) add("Where is my car" to Icons.Filled.Place)
        }.take(if (compact) 2 else 4)
    }
    val listState = rememberLazyListState()
    SearchPillList(modifier, listState, contentPadding = contentPadding) {
        if (!tight) pillItem("hello", listState) { MessagePill(strings.askAnything, null, hazeState) }
        if (actions.isNotEmpty()) {
            if (!tight) pillItem("head:actions", listState) { SearchHeading(strings.suggestionsActionsHeading, hazeState) }
            actions.forEach { cmd ->
                pillItem("cmd:${cmd.id}", listState) {
                    ActionPill(cmd.icon, cmd.title, if (compact) null else cmd.description, scheme.secondary, hazeState) { onPick(cmd.title, true) }
                }
            }
        }
        if (!tight) pillItem("head:lookup", listState) { SearchHeading(strings.suggestionsLookUpHeading, hazeState) }
        lookups.forEach { (label, icon) ->
            // Display localized; the picked text stays the canonical query the parser understands.
            val shown = when (label) {
                "Battery level" -> strings.suggestionBatteryLevel
                "Range" -> strings.suggestionRange
                "Odometer" -> strings.suggestionOdometer
                "Where is my car" -> strings.suggestionWhereIsMyCar
                else -> label
            }
            pillItem("look:$label", listState) { ActionPill(icon, shown, null, scheme.primary, hazeState) { onPick(label, true) } }
        }
        if (!compact) {
            pillItem("head:settings", listState) { SearchHeading(strings.suggestionsSettingsHeading, hazeState) }
            // Titles read from the catalog, never typed here, so each suggestion finds itself (a unit test checks every one).
            SuggestedSettingKeys.mapNotNull { key -> SettingsCatalog.titleOf(key)?.let { key to it } }.forEach { (key, label) ->
                pillItem("set:$key", listState) { ActionPill(AppIcons.Settings, label, null, scheme.primary, hazeState) { onPick(label, false) } }
            }
        }
    }
}

/** The settings offered as examples in the empty search: catalog keys, so each is a real, findable setting. */
internal val SuggestedSettingKeys = listOf("haptics_enabled", "font_choice", "glass_clarity")

/** The field's hint: the full sentence where it fits, the one word where it would be cut off (large text, a narrow window). */
@Composable
private fun SearchPlaceholder(full: String, short: String, color: androidx.compose.ui.graphics.Color) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyLarge
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fits = measurer.measure(full, style, maxLines = 1).size.width <= constraints.maxWidth
        DsText(if (fits) full else short, role = DsTextRole.Body, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
