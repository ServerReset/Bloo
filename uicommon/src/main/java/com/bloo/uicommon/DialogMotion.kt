package com.bloo.uicommon



import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.focusable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/** How dark the page behind a dialog gets once the dialog is fully up. */
public const val DialogScrimAlpha = 0.34f

/** One open dialog; [GlassAlertDialog] hands up its content on every recomposition, so it stays live. */
@Stable
public class DialogEntry {
    var content by mutableStateOf<@Composable () -> Unit>({})
    var onDismiss by mutableStateOf({})

    /** A full-screen sheet: it covers the window itself, with no scrim or card around it. */
    var fullScreen = false

    /** True once the caller has stopped showing it; the layer plays the exit, then drops it. */
    var leaving by mutableStateOf(false)
}

/** Where every dialog is drawn: one layer in the app's own window, above everything, not a platform window each. */
@Stable
public class DialogHost(val hazeState: HazeState) {
    val entries = mutableStateListOf<DialogEntry>()
    /** TalkBack label for the scrim tap; the app sets it from its strings (uicommon has none). */
    var closeLabel: String = "Close dialog"
}

public val LocalDialogHost = staticCompositionLocalOf<DialogHost?> { null }

/**
 * How a dialog is hosted when the app runs in a spatial UI (Android XR): the system draws it as a
 * spatial dialog instead of the app drawing it in its own window. Null everywhere else, so the
 * shared components stay free of any XR dependency; the app provides it.
 */
public val LocalSpatialDialogHost =
    staticCompositionLocalOf<(@Composable (onDismiss: () -> Unit, content: @Composable () -> Unit) -> Unit)?> { null }

/** Draws every open dialog, oldest first. Put it last in the app's root so it covers everything. */
@Composable
public fun DialogLayer(host: DialogHost) {
    host.entries.forEachIndexed { index, entry ->
        key(entry) {
            DialogEntryView(host, entry, isTop = index == host.entries.lastIndex)
        }
    }
}

@Composable
private fun DialogEntryView(host: DialogHost, entry: DialogEntry, isTop: Boolean) {
    val spatialHost = LocalSpatialDialogHost.current
    if (spatialHost != null) {
        // Spatial (XR): the system hosts the dialog, so there is no in-app scrim, card or pop.
        // A leaving entry is simply dropped once its caller stops showing it.
        LaunchedEffect(entry.leaving) { if (entry.leaving) host.entries.remove(entry) }
        spatialHost(entry.onDismiss) { entry.content() }
        return
    }
    val progress = rememberPop(entry.leaving) { host.entries.remove(entry) }
    BackHandler(enabled = isTop && !entry.leaving) { entry.onDismiss() }

    val scheme = MaterialTheme.colorScheme
    // Keyboard focus moves into the dialog as it opens, so Tab and Enter work on it and not on the page behind.
    val cardFocus = remember { FocusRequester() }
    // Only with a physical keyboard attached: on a touch-only phone it would take focus from a field that is about to autofocus.
    // LocalConfiguration, not the context's: it follows a keyboard attached or detached while the app is open.
    val hasKeyboard = androidx.compose.ui.platform.LocalConfiguration.current.keyboard != android.content.res.Configuration.KEYBOARD_NOKEYS
    LaunchedEffect(entry) { if (hasKeyboard) runCatching { cardFocus.requestFocus() } }
    val window = LocalWindowInfo.current.containerSize
    val screenHeightPx = window.height.toFloat()
    val tiny = with(LocalDensity.current) { isTinyWindow(window.width.toDp(), window.height.toDp()) }
    Box(
        Modifier.fillMaxSize()
            // A screen reader reads the dialog first, ahead of the page it covers.
            .semantics { isTraversalGroup = true; traversalIndex = -1f }
            // A leaving dialog swallows touches, so a second tap cannot land on what it covers.
            .then(
                if (entry.leaving) {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        if (entry.fullScreen) {
            Surface(
                color = scheme.background,
                modifier = Modifier.fillMaxSize()
                    .focusRequester(cardFocus)
                    .focusable()
                    // The same rise as a card, without the overshoot that would show the page under its foot.
                    .popGraphics({ progress.value.coerceAtMost(1f) }, fromY = { screenHeightPx }, minScale = 1f)
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                entry.content()
            }
            return@Box
        }
        // The page behind, dimmed in step with the card; tapping it dismisses.
        Box(
            Modifier.fillMaxSize()
                .drawBehind { drawRect(Color.Black, alpha = DialogScrimAlpha * progress.value.coerceIn(0f, 1f)) }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = host.closeLabel,
                    role = Role.Button,
                ) {
                    if (!entry.leaving) entry.onDismiss()
                },
        )
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            GlassSurface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(if (tiny) BlooSize.CornerDialogTiny else BlooSize.CornerDialog),
                hazeState = host.hazeState,
                // The same liquid glass as the search pill, as a thick pane; a plain see-through grey where blur is unavailable.
                pane = true,
                tint = if (blurCapable()) scheme.surfaceContainerHigh.liftedGlass().copy(alpha = com.bloo.uicommon.BlooGlass.DialogVeil) else unfrostedGlass(),
                modifier = (if (tiny) Modifier.fillMaxSize() else Modifier.padding(horizontal = GapBlock))
                    .widthIn(max = BlooSize.DialogMaxWidth).fillMaxWidth()
                    .focusRequester(cardFocus)
                    .focusable()
                    // Rises from below the screen.
                    .popGraphics({ progress.value }, fromY = { screenHeightPx })
                    // Swallows taps on the card so they do not fall through to the scrim.
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                CompositionLocalProvider(LocalDialogTiny provides tiny) { entry.content() }
            }
        }
    }
}

/** Puts [content] on [host]'s layer for as long as the caller composes this; leaving plays the exit. */
@Composable
internal fun HostedDialog(host: DialogHost, onDismiss: () -> Unit, fullScreen: Boolean, content: @Composable () -> Unit) {
    val entry = remember { DialogEntry().also { it.fullScreen = fullScreen } }
    SideEffect {
        entry.onDismiss = onDismiss
        entry.content = content
    }
    DisposableEffect(entry) {
        host.entries.add(entry)
        onDispose { entry.leaving = true }
    }
}
