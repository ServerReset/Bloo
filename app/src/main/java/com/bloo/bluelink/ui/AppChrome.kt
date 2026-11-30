package com.bloo.bluelink.ui

import com.bloo.uicommon.bounceSpring
import com.bloo.uicommon.IconBadge
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.PrimaryTextStyle
import kotlin.math.sin
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.coroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bloo.bluelink.data.SettingsStore
import kotlin.math.max
import kotlinx.coroutines.delay
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.LocalPowerPolicy
import com.bloo.uicommon.MotionMedium
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.GapBlock
import com.bloo.uicommon.content
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Shared app-wide chrome: the glass dialog shell and the animated aurora background. */

/**
 * The shared dialog shell: one elevated card per the M3 basic-dialog layout, not AlertDialog's slots, which render as
 * disconnected clipped boxes.
 */
@Composable
internal fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: @Composable ColumnScope.() -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
    // Optional leading icon in a 48dp primaryContainer circle; omitted entirely when null.
    icon: ImageVector? = null,
    // Optional trailing action in the title row (e.g. a delete button).
    titleTrailing: (@Composable () -> Unit)? = null,
) {
    val host = LocalDialogHost.current
    val card: @Composable () -> Unit = { DialogCard(icon, title, titleTrailing, text, buttons) }
    if (host != null) {
        // Drawn by the app's dialog layer (DialogMotion.kt): glass over the live app.
        val entry = remember { DialogEntry() }
        SideEffect {
            entry.onDismiss = onDismissRequest
            entry.content = card
        }
        DisposableEffect(entry) {
            host.entries.add(entry)
            onDispose { entry.leaving = true }
        }
        return
    }
    // No layer to draw into (a preview, a secondary window): an ordinary platform dialog.
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        GlassSurface(
            shape = ExtraLargeShape,
            // Fills the screen: a small inset on a phone, a wider card on a tablet.
            modifier = Modifier.padding(horizontal = GapGroup).widthIn(max = 640.dp).fillMaxWidth(),
            tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f),
        ) { card() }
    }
}

/** One full-width button in a dialog's button stack: every dialog's buttons are these, one under the next. */
@Composable
internal fun DialogButton(
    label: String,
    onClick: () -> Unit,
    emphasis: ButtonEmphasis = ButtonEmphasis.Tonal,
    enabled: Boolean = true,
) {
    MorphTextButton(label, onClick = onClick, enabled = enabled, emphasis = emphasis, modifier = Modifier.fillMaxWidth())
}

/** The dialog's usual two buttons, stacked: the action (a Confirm button unless [confirmEmphasis] says otherwise) over its way out. */
@Composable
internal fun ConfirmCancelButtons(
    confirm: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    enabled: Boolean = true,
    confirmEmphasis: ButtonEmphasis = ButtonEmphasis.Confirm,
    cancel: String = "Cancel",
) {
    DialogButton(confirm, onConfirm, confirmEmphasis, enabled)
    DialogButton(cancel, onCancel)
}

/** The inside of every dialog: optional icon badge, title row, scrolling body, then the buttons. */
@Composable
private fun DialogCard(
    icon: ImageVector?,
    title: String,
    titleTrailing: (@Composable () -> Unit)?,
    text: @Composable ColumnScope.() -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // The card grows to fit, up to the screen; past that the body scrolls and shows a scrollbar.
    val screenHDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val bodyScroll = rememberScrollState()
    // Animating size so a body that changes grows or shrinks smoothly instead of snapping.
    Column(
        Modifier
            .animateContentSize(spring(dampingRatio = GentleDamping, stiffness = Spring.StiffnessMediumLow))
            .heightIn(max = (screenHDp * 0.9f))
            .padding(GapBlock),
    ) {
        if (icon != null) {
            IconBadge(icon, tint = scheme.onPrimaryContainer, containerColor = scheme.primaryContainer, size = 48.dp)
            Spacer(Modifier.height(GapSection))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RevealText(title, style = PrimaryTextStyle(), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (titleTrailing != null) {
                Spacer(Modifier.width(GapRow))
                titleTrailing()
            }
        }
        Spacer(Modifier.height(GapRow))
        Column(
            // fill = false: wrap the body while it fits, take only the leftover (and scroll) once capped.
            Modifier.weight(1f, fill = false).verticalScroll(bodyScroll).dialogScrollbar(bodyScroll),
            verticalArrangement = Arrangement.spacedBy(GapGroup),
            content = text,
        )
        Spacer(Modifier.height(GapSection))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapHairline), content = buttons)
    }
}

/** A thin scrollbar on a dialog body, shown only while there is more to scroll. */
@Composable
private fun Modifier.dialogScrollbar(state: ScrollState): Modifier {
    val thumb = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    return drawWithContent {
        drawContent()
        val max = state.maxValue
        if (max <= 0) return@drawWithContent
        val trackH = size.height
        val contentH = trackH + max
        val w = 4.dp.toPx()
        val thumbH = (trackH * (trackH / contentH)).coerceIn(24.dp.toPx().coerceAtMost(trackH), trackH)
        val y = (trackH - thumbH) * (state.value.toFloat() / max).coerceIn(0f, 1f)
        drawRoundRect(
            color = thumb,
            topLeft = Offset(size.width - w - 3.dp.toPx(), y),
            size = Size(w, thumbH),
            cornerRadius = CornerRadius(w / 2f),
        )
    }
}

/** Animated gradient-blob backdrop for login, onboarding and (optionally) the garage. */
@Composable
internal fun AuroraBackground(
    modifier: Modifier = Modifier,
    appearance: SettingsStore.Appearance? = null,
    refreshing: Boolean = false,
    /** Freezes drift and tilt while true; the search panel pauses it to spare blur redraws during the IME animation. */
    paused: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    // Pre-S (no glass): one flat fill. Under battery saver the aurora is drawn but stands still.
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) {
        Box(modifier.fillMaxSize().background(scheme.surface))
        return
    }
    // Lean (Battery Saver or a throttling phone): no drift, no tilt sensor. See PowerPolicy.ambientMotion.
    val saver = !LocalPowerPolicy.current.ambientMotion
    // Once the "app is in use" clock goes stale, drift and the tilt sensor stop entirely, so an idle phone runs nothing.
    val ambient = LocalAmbientActivity.current

    // Follows the phone's tilt via the app-wide tilt source; silent under battery saver and when idle.
    val tilt = LocalTilt.current
    // Live pause flag: the sensor callback and coroutines start once and must see the newest value.
    val currentPaused by rememberUpdatedState(paused)
    // The clock loop outlives a composition, so it must read the live saver state, not a value frozen at first composition.
    val currentSaver by rememberUpdatedState(saver)
    // Drift keeps moving while the pager is dragged (freezing read as a stall); it stops only when off screen.
    val lifecycleOwner = LocalLifecycleOwner.current

    // Keyed on what the derivation reads, so the HSV round-trips do not re-run on every explosion frame.
    val (basePrimary, baseTertiary, baseSecondary) = remember(scheme.tertiary, scheme.secondary, scheme.surface) {
        val primary = run {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(scheme.surface.toArgb(), hsv)
            hsv[0] = (hsv[0] + 180f) % 360f
            Color(android.graphics.Color.HSVToColor(hsv))
        }
        Triple(primary, scheme.tertiary, scheme.secondary)
    }

    // A guaranteed grow-then-shrink pulse, not a spring chasing `refreshing`: a quick refresh flipped back before the
    // spring visibly moved.
    val explosion = remember { Animatable(0f) }
    LaunchedEffect(refreshing) {
        if (refreshing) {
            explosion.animateTo(1f, bounceSpring(stiffness = Spring.StiffnessLow))
            delay(220)
        }
        explosion.animateTo(0f, bounceSpring(stiffness = Spring.StiffnessLow))
    }
    // Fades the blobs in on first frame; on a cold start that is the app's first painted frame.
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(MotionMedium)) }
    // Read inside drawBehind, not here, so the refresh spring never recomposes AuroraBackground.
    val explodeAlpha = { 1f + explosion.value * 2.5f }
    val explodeSize = { 1f + explosion.value * 0.8f }
    val explodeSpread = { 1f + explosion.value * 0.3f }
    // Clock in seconds of ACTIVE time (a pause never jumps it), ticked at ~9fps: the aurora is the Haze source behind
    // every glass card, so each tick re-blurs them all, and the slow blobs look identical at this rate.
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var seconds = 0f
        var last = System.nanoTime()
        fun idleNow() = ambient != null &&
            android.os.SystemClock.uptimeMillis() - ambient.lastTouchMs > AmbientIdleMs
        while (true) {
            val now = System.nanoTime()
            if (currentPaused || currentSaver ||
                !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            ) {
                last = now
                delay(120)
                continue
            }
            // Idle: suspend until the next touch rather than polling; the clock is not advanced, so blobs resume where they froze.
            if (idleNow()) {
                last = now
                androidx.compose.runtime.snapshotFlow { ambient!!.lastTouchMs }
                    .first { android.os.SystemClock.uptimeMillis() - it <= AmbientIdleMs }
                last = System.nanoTime()
                continue
            }
            seconds += ((now - last) / 1_000_000_000f).coerceAtMost(0.2f)
            last = now
            clock = seconds
            delay(110)
        }
    }

    // Touch: blobs swarm toward a finger and a faint glow follows it (observed, never consumed; see AuroraTouch).
    // The glow is published in steps, not read off its springs: every aurora change re-blurs every glass card.
    val touch = LocalAuroraTouch.current
    val glow = remember { mutableFloatStateOf(0f) }
    val glowAt = remember { mutableStateOf(Offset.Zero) }
    if (touch != null && !saver) {
        LaunchedEffect(touch) {
            val energy = Animatable(0f)
            val follow = Animatable(Offset.Zero, Offset.VectorConverter)
            launch {
                snapshotFlow { touch.pos.value }.collectLatest { p ->
                    if (p != null) {
                        if (energy.value < 0.02f) { follow.snapTo(p); glowAt.value = p }
                        coroutineScope {
                            launch { energy.animateTo(1f, tween(160)) }
                            launch { follow.animateTo(p, bounceSpring(stiffness = Spring.StiffnessLow)) }
                        }
                    } else {
                        energy.animateTo(0f, tween(1100))
                    }
                }
            }
            // The publisher: runs only while there is a glow to show (a finger down, or still fading).
            snapshotFlow { touch.pos.value != null || energy.value > 0.001f }.collectLatest { active ->
                if (!active) return@collectLatest
                while (true) {
                    delay(90)
                    val e = energy.value.coerceIn(0f, 1f)
                    if (kotlin.math.abs(e - glow.floatValue) >= 0.08f) glow.floatValue = e
                    val f = follow.value
                    if ((f - glowAt.value).getDistance() >= 22f) glowAt.value = f
                }
            }
        }
    }
    val auroraWhite = Color.White
    // Navigation reaction: one sprung pulse per app action (a page settling, a refresh). The lean is
    // read straight off the shared signals in the draw phase, so a page turn never recomposes this.
    val reactions = LocalAuroraReactions.current
    val kick = remember { Animatable(0f) }
    // The kick in steps, so its springs repaint the backdrop (and its glass) a handful of times, not every frame.
    val kickStep = remember { mutableFloatStateOf(0f) }
    if (reactions != null && !saver) {
        LaunchedEffect(kick) {
            snapshotFlow { kick.value }.collect { v ->
                if (kotlin.math.abs(v - kickStep.floatValue) >= 0.08f || (v == 0f && kickStep.floatValue != 0f)) kickStep.floatValue = v
            }
        }
        LaunchedEffect(reactions) {
            snapshotFlow { reactions.kick.intValue }.collect { k ->
                if (k > 0) {
                    kick.snapTo(0f)
                    kick.animateTo(1f, bounceSpring(stiffness = Spring.StiffnessLow))
                    kick.animateTo(0f, bounceSpring(stiffness = Spring.StiffnessLow))
                }
            }
        }
    }
    Box(
        modifier
            .fillMaxSize()
            // The static base tone is a background node drawn once, not a fill re-rasterized every tick.
            .background(scheme.surface)
            // No Modifier.blur: a full-screen blur per tick was the costliest draw; soft radial gradients look the same.
            .drawBehind {
                val t = clock
                val minDim = size.minDimension
                val a = appear.value
                val e = glow.floatValue
                val finger = glowAt.value
                // Navigation lean (-1..1) and action pulse (0..1), read in the draw phase; zero under battery saver.
                val leanX = if (saver) 0f else (reactions?.leanX?.floatValue ?: 0f)
                val leanY = if (saver) 0f else (reactions?.leanY?.floatValue ?: 0f)
                val k = if (saver) 0f else kickStep.floatValue
                // Five blobs on slow, uneven sine loops, each breathing in size and pulled a little toward a finger.
                fun blob(c: Color, bx: Float, by: Float, ax: Float, ay: Float, f1: Float, f2: Float, ph: Float, r: Float, alpha: Float) {
                    // The lean is opposite the gesture so the aurora answers it, added to the tilt parallax.
                    var cx = size.width * ((bx + ax * sin(t * f1 + ph) + (tilt?.x ?: 0f) * (if (ph > 2f) -1f else 1f)) * explodeSpread()) - size.width * leanX * 0.11f
                    var cy = size.height * ((by + ay * sin(t * f2 + ph * 1.3f) + (tilt?.y ?: 0f) * (if (ph > 2f) -1f else 1f)) * explodeSpread()) - size.height * leanY * 0.11f
                    if (e > 0.001f) {
                        val dx = finger.x - cx
                        val dy = finger.y - cy
                        val pull = e * 0.22f * kotlin.math.exp(-kotlin.math.sqrt(dx * dx + dy * dy) / (minDim * 0.9f))
                        cx += dx * pull
                        cy += dy * pull
                    }
                    val radius = minDim * r * (1f + 0.09f * sin(t * 0.55f + ph * 2f)) * explodeSize() * (1f + 0.18f * e) * (1f + 0.22f * k)
                    val col = c.copy(alpha = (alpha * (1f + 0.5f * e) * explodeAlpha() * a * (1f + 0.35f * k)).coerceIn(0f, 1f))
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(col, col.copy(alpha = col.alpha * 0.55f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = radius,
                        ),
                        radius = radius,
                        center = Offset(cx, cy),
                    )
                }
                blob(basePrimary, 0.50f, 0.42f, 0.30f, 0.20f, 0.34f, 0.27f, 0.0f, 0.56f, 0.66f)
                blob(baseTertiary, 0.50f, 0.52f, 0.28f, 0.22f, 0.29f, 0.41f, 1.7f, 0.48f, 0.58f)
                blob(baseSecondary, 0.50f, 0.46f, 0.30f, 0.24f, 0.38f, 0.31f, 3.1f, 0.46f, 0.52f)
                if (e > 0.001f) {
                    // A soft colour-shifting glow with a hot core under the finger, fading back into the drift on lift.
                    val mixT = 0.5f + 0.5f * sin(t * 1.3f)
                    val glow = lerp(basePrimary, baseTertiary, mixT)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(lerp(glow, auroraWhite, 0.3f).copy(alpha = 0.6f * e), glow.copy(alpha = 0.22f * e), Color.Transparent),
                            center = finger, radius = minDim * 0.34f,
                        ),
                        radius = minDim * 0.34f, center = finger,
                    )
                }
            },
    )
}

/** The finger on the garage, observed (not consumed) so the aurora's glow can follow it: [pos] while pressed, else null. */
internal class AuroraTouch {
    val pos = mutableStateOf<Offset?>(null)
}

internal val LocalAuroraTouch = androidx.compose.runtime.staticCompositionLocalOf<AuroraTouch?> { null }

/**
 * How navigation nudges the aurora: a bounded lean (pager offset, page scroll) and a [kick] that springs it once on an
 * app action. Read in the draw phase, so a page turn never recomposes the aurora.
 */
internal class AuroraReactions {
    /** -1..1 horizontal lean (a page turn). */
    val leanX = mutableFloatStateOf(0f)
    /** -1..1 vertical lean (scrolling down a page). */
    val leanY = mutableFloatStateOf(0f)
    /** Bumped on an app action; each change springs one pulse. */
    val kick = mutableIntStateOf(0)
}

internal val LocalAuroraReactions = androidx.compose.runtime.staticCompositionLocalOf<AuroraReactions?> { null }

/**
 * How far the lean must move before it is written: it is read in the draw phase, so each write repaints the backdrop.
 * This step is invisible but cuts ~120 repaints per swipe to ~20.
 */
internal const val AuroraLeanStep = 0.05f

/**
 * When the user last touched anything (uptime millis). The drift freezes after [AmbientIdleMs] untouched to stop idle
 * redraws and heat; a touch resumes it from the same phase.
 */
internal class AmbientActivity {
    // Seeded to "now", so a fresh aurora drifts immediately rather than starting idle.
    var lastTouchMs by androidx.compose.runtime.mutableLongStateOf(android.os.SystemClock.uptimeMillis())
}

internal val LocalAmbientActivity = androidx.compose.runtime.staticCompositionLocalOf<AmbientActivity?> { null }

/** How long with no touch before the ambient drift stops, sparing the idle phone the redraw. */
internal const val AmbientIdleMs = 8_000L

/**
 * Sees every pointer event in the Initial pass without consuming it, so [AmbientActivity] knows the app is in use.
 * Writes are rate-limited.
 */
internal fun Modifier.observeUserActivity(activity: AmbientActivity?): Modifier =
    if (activity == null) this else this.pointerInput(activity) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                val now = android.os.SystemClock.uptimeMillis()
                if (now - activity.lastTouchMs > 250L) activity.lastTouchMs = now
            }
        }
    }
