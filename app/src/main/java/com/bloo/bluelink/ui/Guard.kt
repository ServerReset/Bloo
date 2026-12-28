package com.bloo.bluelink.ui

import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import com.bloo.uicommon.safeTopInsets
import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton

import com.bloo.uicommon.noRippleClickable




import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import kotlin.math.max
import com.bloo.uicommon.MotionMedium
import com.bloo.uicommon.MotionLong
import com.bloo.uicommon.MorphButtonLabel
import com.bloo.uicommon.GapHero
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.GroupWeightProportional
import com.bloo.uicommon.content
import com.bloo.uicommon.MorphButton

@Composable
internal fun LockBlurLayer(locked: Boolean, content: @Composable () -> Unit) {
    // Both directions SNAP, neither animates the radius.
    val lockBlur = remember { Animatable(0f) }
    LaunchedEffect(locked) { lockBlur.snapTo(if (locked) com.bloo.uicommon.BlooGlass.LockBlurDp else 0f) }
    // Applied only while there is a blur: even blur(0) forces the whole app into its own graphicsLayer every frame.
    Box(Modifier.fillMaxSize().then(if (lockBlur.value > 0f) Modifier.blur(lockBlur.value.dp) else Modifier)) {
        content()
    }
}


@Composable
internal fun LockAlphaOverlay(locked: Boolean, vm: AppViewModel, opaqueBackdrop: Boolean = false) {
    val lockAlpha = animateFloatAsState(
        targetValue = if (locked) 1f else 0f,
        animationSpec = tween(MotionLong),
        label = "lockAlpha",
    )
    // Composition only sees the on/off threshold; the per-frame fade is read in the layer block.
    val visible by remember { androidx.compose.runtime.derivedStateOf { lockAlpha.value > com.bloo.uicommon.MotionVisibleEpsilon } }
    if (visible) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = lockAlpha.value }) {
            LockOverlay(vm, opaqueBackdrop)
        }
    }
}

/**
 * The app lock overlay on the blurred app. The phone's own lock is the unlock, so this is the name, logo and one
 * button, plus a back arrow to the login screen.
 */
@Composable
internal fun LockOverlay(vm: AppViewModel, opaqueBackdrop: Boolean = false) {
    val context = LocalContext.current
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val lockFg = MaterialTheme.colorScheme.onBackground
    val lockBg = MaterialTheme.colorScheme.background
    val haptics = LocalHaptics.current

    LaunchedEffect(Unit) { vm.promptBiometricUnlock(context) }

    // Fully opaque on a cold start's first frames (see LockBlurLayer), then the 45% scrim.
    val backdropAlpha by animateFloatAsState(
        targetValue = if (opaqueBackdrop) 1f else 0.30f,
        animationSpec = tween(MotionMedium),
        label = "lockBackdropAlpha",
    )
    Box(
        Modifier.fillMaxSize()
            // Darken the blur for legibility, and swallow taps to the app behind.
            .drawBehind { drawRect(lockBg.copy(alpha = backdropAlpha)) }
            .noRippleClickable {},
    ) {
        FloatingIcon(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            description = strings.backToSignIn,
            onClick = { haptics?.click(); vm.lockToLogin() },
            containerColor = lockFg.copy(alpha = com.bloo.uicommon.BlooAlpha.BadgeFill),
            contentColor = lockFg,
            modifier = Modifier.align(Alignment.TopStart).windowInsetsPadding(safeTopInsets.only(androidx.compose.foundation.layout.WindowInsetsSides.Top)),
        )

        // The logo, the name and what is going on, then one button: the lock screen is only a way back in. Each part arrives in turn.
        val reduce = com.bloo.uicommon.LocalReduceMotion.current
        val enter = remember { List(3) { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0f) } }
        LaunchedEffect(Unit) {
            if (!reduce) enter.forEachIndexed { i, a ->
                launch {
                    kotlinx.coroutines.delay(com.bloo.uicommon.BlooMotion.Full.staggerDelay(i))
                    a.animateTo(1f, com.bloo.uicommon.bounceSpring())
                }
            }
        }
        fun Modifier.arrive(i: Int) = graphicsLayer {
            val t = enter[i].value
            alpha = t.coerceIn(0f, 1f)
            translationY = (1f - t) * com.bloo.uicommon.BlooSize.MicroGap48.toPx()
        }
        Column(
            // Top-anchored under the status bar instead of centred: centred left a large empty
            // band above the logo, which read as unbalanced against the form below.
            Modifier.align(Alignment.TopCenter).windowInsetsPadding(safeTopInsets.only(androidx.compose.foundation.layout.WindowInsetsSides.Top)).widthIn(max = com.bloo.uicommon.BlooSize.FormColumnMaxWidth).padding(start = GapHero, end = GapHero, top = GapGroup),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(GapSection),
        ) {
            // Centred with the message and button below; the mark's halo is symmetric, so
            // centring the hero centres the visible circle too.
            LoginHero(
                Modifier.arrive(0),
                large = true,
            )
            DsText(
                strings.lockedMessage,
                role = DsTextRole.Secondary,
                color = lockFg.copy(alpha = com.bloo.uicommon.BlooAlpha.SecondaryText),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.arrive(1),
            )
            Spacer(Modifier.height(GapGroup))
            val unlockSource = remember { MutableInteractionSource() }
            // The button breathes a ring of its own colour while it waits to be pressed.
            val pulse = if (reduce) null else androidx.compose.animation.core.rememberInfiniteTransition(label = "unlockPulse").animateFloat(
                initialValue = 0f, targetValue = 1f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(com.bloo.uicommon.MotionUnlockPulse)),
                label = "unlockPulseT",
            )
            val ring = MaterialTheme.colorScheme.primary
            MorphButton(
                onClick = { vm.promptBiometricUnlock(context) },
                modifier = Modifier.fillMaxWidth().heightIn(min = com.bloo.uicommon.BlooSize.Control).arrive(2)
                    .drawBehind {
                        val t = pulse?.value ?: return@drawBehind
                        val grow = com.bloo.uicommon.BlooSize.MicroGap10.toPx() * t
                        drawRoundRect(
                            ring.copy(alpha = com.bloo.uicommon.BlooAlpha.PulsePeak * (1f - t)),
                            topLeft = androidx.compose.ui.geometry.Offset(-grow, -grow),
                            size = androidx.compose.ui.geometry.Size(size.width + 2 * grow, size.height + 2 * grow),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2 + grow),
                        )
                    },
                interactionSource = unlockSource,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                contentPadding = PaddingValues(horizontal = com.bloo.uicommon.BlooSize.MicroGap40, vertical = com.bloo.uicommon.BlooSize.MicroGap18),
                expressive = true, fillOnPress = true, groupWeight = GroupWeightProportional,
            ) {
                MorphButtonLabel(Icons.Filled.Fingerprint, strings.unlockAction, pending = false, iconSize = com.bloo.uicommon.IconSize.Standard)
            }
            DsButton(strings.backToSignIn, onClick = { haptics?.click(); vm.lockToLogin() })
        }
    }
}

/** Asks for the device's own unlock (fingerprint, face, PIN), and unlocks Bloo when it is given. Does nothing without an activity to show it in. */
internal fun AppViewModel.promptBiometricUnlock(context: android.content.Context) {
    context.findFragmentActivity()?.let { activity ->
        showBiometricPrompt(
            activity = activity,
            title = strings().unlockBlooTitle,
            subtitle = strings().unlockBlooSubtitle,
            onSuccess = { unlocked() },
            onError = { },
        )
    }
}
