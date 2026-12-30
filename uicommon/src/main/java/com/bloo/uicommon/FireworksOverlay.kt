package com.bloo.uicommon

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

internal class Burst(val x: Float, val y: Float, val start: Float, val life: Float, val hue: Float, val count: Int, val maxR: Float)

/** A lightweight Canvas fireworks animation: seven [Burst]s generated once with randomized timing, hue and size. */
@Composable
fun FireworksOverlay(modifier: Modifier = Modifier, bursts: Int = 7) {
    val burstList = remember(bursts) {
        val r = kotlin.random.Random(System.nanoTime())
        List(bursts) {
            Burst(
                x = r.nextFloat() * 0.8f + 0.1f, y = r.nextFloat() * 0.5f + 0.12f, start = r.nextFloat() * 0.55f,
                life = r.nextFloat() * 0.25f + 0.35f, hue = r.nextFloat() * 360f, count = 18 + r.nextInt(14),
                maxR = r.nextFloat() * 0.12f + 0.14f,
            )
        }
    }
    val t = remember { Animatable(0f) }
    // A decorative burst: not played at all under Reduce motion.
    LaunchedEffect(Unit) { if (!reduceMotionNow) t.animateTo(1f, tween(MotionFireworks)) }
    Canvas(modifier) {
        burstList.forEach { b ->
            val local = ((t.value - b.start) / b.life)
            if (local <= 0f || local >= 1f) return@forEach
            val cx = b.x * size.width
            val cy = b.y * size.height
            val r = local * b.maxR * size.height
            val alpha = (1f - local).coerceIn(0f, 1f)
            val color = Color.hsv(b.hue, 0.85f, 1f).copy(alpha = alpha)
            for (k in 0 until b.count) {
                val ang = (k.toFloat() / b.count) * (2f * Math.PI.toFloat())
                val px = cx + kotlin.math.cos(ang) * r
                val py = cy + kotlin.math.sin(ang) * r + local * local * size.height * 0.06f
                drawCircle(color, radius = 5f * alpha + 1.5f, center = Offset(px, py))
            }
        }
    }
}
