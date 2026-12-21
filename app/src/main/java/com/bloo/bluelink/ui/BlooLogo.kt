package com.bloo.bluelink.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.R
import com.bloo.uicommon.LocalReduceMotion
import com.bloo.uicommon.bounceSpring

/**
 * The app's own logo, the launcher icon's white car on its blue, in a circle: the mark on the sign-in, fingerprint and lock screens.
 * It springs in when it first appears and, with [alive], breathes slowly with a soft halo round it. Still under reduced motion.
 */
@Composable
internal fun BlooLogo(modifier: Modifier = Modifier, size: Dp = com.bloo.uicommon.BlooSize.BlooLogoDefaultSize, alive: Boolean = true) {
    val blue = colorResource(R.color.ic_launcher_background)
    val still = LocalReduceMotion.current || !alive
    // The arrival: from small and clear to full size, with the app's bounce.
    val arrive = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) arrive.animateTo(1f, bounceSpring()) }
    val breath = if (still) null else rememberInfiniteTransition(label = "logoBreath").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(com.bloo.uicommon.MotionLogoBreath, easing = LinearEasing), RepeatMode.Reverse),
        label = "logoBreathT",
    )
    val halo = remember(blue) { Brush.radialGradient(listOf(blue, Color.Transparent)) }
    Box(
        modifier
            .size(size * 1.5f)
            // The halo: the logo's blue fading out round it, swelling a little with each breath. Drawn, not blurred.
            .drawBehind {
                val t = breath?.value ?: 0.5f
                val r = this.size.minDimension / 2f * (0.82f + 0.12f * t) * arrive.value
                // The gradient spans the circle's own bounds, so it is kept and only the
                // animated alpha changes -- no Brush per frame.
                drawCircle(halo, radius = r, alpha = (0.38f * arrive.value).coerceIn(0f, 1f))
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size)
                .graphicsLayer {
                    val t = breath?.value ?: 0.5f
                    val s = arrive.value * (0.985f + 0.03f * t)
                    scaleX = s; scaleY = s
                    alpha = arrive.value.coerceIn(0f, 1f)
                }
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            // The adaptive icon's foreground is drawn on a 108 dp canvas with its art in the middle 66: scaled so the art fills the circle
            // as it does on the home screen.
            Box(Modifier.size(size).drawBehind { drawRect(blue) })
            Image(
                painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = "Bloo",
                modifier = Modifier.requiredSize(size * (108f / 72f)),
            )
        }
    }
}
