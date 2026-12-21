package com.bloo.uicommon

import android.graphics.BlurMaskFilter
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A real drop shadow (an offset, blurred silhouette of [shape]) rather than M3's barely-there tonal
 * `shadowElevation`, so all floating chrome shares one technique. drawWithCache, so the Paint and
 * native BlurMaskFilter are reused across redraws (a per-frame rebuild made shadows pop during fades).
 */
fun Modifier.dropShadow(
    shape: Shape,
    color: Color = Color.Black.copy(alpha = BlooGlass.Shadow.Dark.alpha),
    blurRadius: Dp = BlooGlass.Shadow.Dark.blur,
    offsetY: Dp = BlooGlass.Shadow.Dark.dropY,
    offsetX: Dp = BlooSize.Zero,
): Modifier = this.drawWithCache {
    // Built only when a draw needs it: a rounded card's shadow comes from a tile and never touches the paint, and this block reruns on
    // every frame of a corner animation, so an eager paint (and its native blur filter) was allocated each time for nothing.
    val paint by lazy(LazyThreadSafetyMode.NONE) {
        android.graphics.Paint().apply {
            this.color = color.toArgb()
            isAntiAlias = true
            if (blurRadius > BlooSize.Zero) maskFilter = BlurMaskFilter(blurRadius.toPx(), BlurMaskFilter.Blur.NORMAL)
        }
    }
    val outline = shape.createOutline(size, layoutDirection, this)
    // Prefer drawRoundRect/drawRect over drawPath: Skia blurs round rects analytically, while a path
    // takes a mask cached by the current matrix, which misses every frame under the pager's per-frame scale.
    val rr = (outline as? Outline.Rounded)?.roundRect?.takeIf {
        it.topLeftCornerRadius == it.topRightCornerRadius &&
            it.topLeftCornerRadius == it.bottomLeftCornerRadius &&
            it.topLeftCornerRadius == it.bottomRightCornerRadius &&
            it.topLeftCornerRadius.x == it.topLeftCornerRadius.y
    }
    val rect = (outline as? Outline.Rectangle)?.rect
    // Only for shapes the fast paths can't express (non-uniform corners, Generic paths).
    val path = if (rr != null || rect != null) {
        null
    } else {
        when (outline) {
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Generic -> outline.path
        }.asAndroidPath()
    }
    // A rounded rectangle's shadow comes from a pre-blurred tile (see ShadowTiles): the pager scales pages every frame of a swipe,
    // and a blurred draw was re-blurred at each new scale. Null for shapes the tile cannot express; those keep the blurred draw.
    val tile = rr?.let { ShadowTiles.tile(color.toArgb(), if (blurRadius > BlooSize.Zero) blurRadius.toPx() else 0f, it.topLeftCornerRadius.x, it.width, it.height) }
    val offXPx = offsetX.toPx()
    val offYPx = offsetY.toPx()
    onDrawBehind {
        if (PerfOverrides.shadowsOff) return@onDrawBehind
        drawIntoCanvas { canvas ->
            canvas.save()
            canvas.translate(offXPx, offYPx)
            val native = canvas.nativeCanvas
            when {
                tile != null -> ShadowTiles.draw(native, tile, rr.left, rr.top, rr.right, rr.bottom)
                rr != null -> native.drawRoundRect(
                    rr.left, rr.top, rr.right, rr.bottom,
                    rr.topLeftCornerRadius.x, rr.topLeftCornerRadius.y, paint,
                )
                rect != null -> native.drawRect(rect.left, rect.top, rect.right, rect.bottom, paint)
                else -> native.drawPath(path!!, paint)
            }
            canvas.restore()
        }
    }
}
