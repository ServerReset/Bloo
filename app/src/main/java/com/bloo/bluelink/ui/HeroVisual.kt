package com.bloo.bluelink.ui

import androidx.compose.foundation.layout.padding
import kotlin.math.roundToInt
import com.bloo.bluelink.data.StartupTrace
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import coil.imageLoader
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.decode.DataSource
import coil.request.ImageRequest
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import kotlinx.coroutines.delay
import com.bloo.bluelink.perf.TrackRecompositions
import com.bloo.uicommon.MotionLong

/** The hero's car-photo rendering: tonal fallback, photo backdrop, and the shared charge/fuel bar (also on the Charge pebble). */

/**
 * The hero's no-photo backdrop from the app palette: a diagonal primary-tertiary-secondary sweep (opposite the card
 * text's tone) with soft pooled lights in two corners, so it reads as a lit surface. Drawn, so it follows the theme.
 */
@Composable
internal fun Modifier.carTonalBackground(scheme: ColorScheme): Modifier {
    val dark = appIsDarkTheme()
    val toward = if (dark) Color.White else Color.Black
    val tone = { c: Color -> lerp(c, toward, if (dark) 0.62f else 0.5f) }
    val glow = { c: Color -> lerp(c, if (dark) Color.White else Color.White, if (dark) 0.8f else 0.35f) }
    val base = tone(scheme.primary); val mid = tone(scheme.tertiary); val end = tone(scheme.secondary)
    val glowPrimary = glow(scheme.primary).copy(alpha = if (dark) 0.34f else 0.30f)
    val glowTertiary = glow(scheme.tertiary).copy(alpha = if (dark) 0.30f else 0.26f)
    // Cached: gradients built once per size and blends once per composition, not on every swipe or morph frame.
    return this.drawWithCache {
        val sweep = Brush.linearGradient(
            0f to base, 0.55f to mid, 1f to end,
            start = androidx.compose.ui.geometry.Offset(0f, 0f),
            end = androidx.compose.ui.geometry.Offset(size.width, size.height),
        )
        val r = size.maxDimension * 0.85f
        val topLight = Brush.radialGradient(
            listOf(glowPrimary, Color.Transparent),
            center = androidx.compose.ui.geometry.Offset(size.width * 0.12f, size.height * 0.05f), radius = r,
        )
        val bottomLight = Brush.radialGradient(
            listOf(glowTertiary, Color.Transparent),
            center = androidx.compose.ui.geometry.Offset(size.width * 0.92f, size.height * 0.98f), radius = r * 0.9f,
        )
        onDrawBehind {
            drawRect(sweep)
            drawRect(topLight)
            drawRect(bottomLight)
        }
    }
}

/** Coil model for a stored car photo: a [java.io.File] for a cropped local path, else the raw URL. */
@Composable
internal fun rememberPhotoModel(url: String): Any = remember(url) { photoModelOf(url) }

/** [rememberPhotoModel] outside composition. */
internal fun photoModelOf(url: String): Any = if (url.startsWith("/")) java.io.File(url) else url

/**
 * Hero photos already decoded this session. A page showing one skips the stagger and fade-in, since it is in the
 * memory cache and draws on the first frame.
 */
internal object HeroPhotoReady {
    private val keys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    fun has(key: String) = key in keys
    fun add(key: String) { keys.add(key) }
}

/** The one request for a hero photo, so the page and the prefetch share a memory-cache entry. */
internal fun heroImageRequest(context: android.content.Context, model: Any): ImageRequest =
    ImageRequest.Builder(context)
        .data(model)
        // Explicit 1080px decode cap: older or synced photos may be larger than the crop export, and large decodes stall the
        // main thread. Always cap the output.
        .size(1080, 1080)
        .build()

/**
 * Warms every car's hero photo before its page is reached: decodes into Coil's memory cache and measures its text tone,
 * one at a time off the main thread, so a page draws photo and text colours on the first frame.
 */
@Composable
internal fun PrefetchHeroPhotos(imageUrls: androidx.compose.runtime.State<Map<String, String>>) {
    val context = LocalContext.current
    // Read here, in this small scope, so a change to the photo list recomposes this and not the screen that hosts it.
    val urls = remember(imageUrls.value) { imageUrls.value.values.filter { it.isNotBlank() }.distinct().sorted() }
    // Read in composition: a theme change re-measures the cut-outs against the new page colour.
    val page = MaterialTheme.colorScheme.background
    LaunchedEffect(urls, page) {
        val loader = context.imageLoader
        for (url in urls) {
            val model = photoModelOf(url)
            val key = model.toString()
            if (!HeroPhotoReady.has(key)) {
                val result = loader.execute(heroImageRequest(context, model))
                if (result is coil.request.SuccessResult) HeroPhotoReady.add(key)
            }
            measureHeroToneCached(context, model, toneBackdropFor(url, page))
        }
    }
}

// collapseEnter / collapseExit (the app's one collapse spec) live in UiTokens.kt.

/** The car photo as it is; overlaid text takes whichever colour reads best on it (see PhotoContrast), with no scrim. */
@Composable
internal fun HeroPhotoBackdrop(
    v: Vehicle,
    imageUrl: String?,
    height: Dp,
    aspectRatio: Float? = null,
    corner: Dp = PebbleCornerExpanded,
    /**
     * How far the name and charge have moved off the photo, 0..1; the photo is inset by that share of the gap. The caller
     * animates it.
     */
    clearT: androidx.compose.runtime.State<Float>,
    /** True while the photo is inside the card (not floating): a cut-out is then clipped to the card like any other photo. */
    contained: Boolean = false,
) {
    // The inset is read in layout, not composition, so the per-frame value does not recompose the photo.
    Box(
        Modifier.fillMaxWidth().layout { measurable, constraints ->
            val top = (HeroTextClearTop.toPx() * clearT.value).roundToInt()
            val bottom = (HeroTextClearBottom.toPx() * clearT.value).roundToInt()
            val inset = top + bottom
            val p = measurable.measure(
                constraints.copy(
                    minHeight = (constraints.minHeight - inset).coerceAtLeast(0),
                    maxHeight = if (constraints.hasBoundedHeight) (constraints.maxHeight - inset).coerceAtLeast(0) else constraints.maxHeight,
                ),
            )
            layout(p.width, p.height + top + bottom) { p.place(0, top) }
        },
    ) {
        HeroVisual(v, imageUrl, height, corner, aspectRatio = aspectRatio, contained = contained)
    }
}

/** The space above the photo for the header, and below it for the charge readout, when the text sits clear of the car. Tuned by eye. */
private val HeroTextClearTop = 60.dp
private val HeroTextClearBottom = 72.dp

/**
 * Spaces out hero photo loads that start close together so several bitmaps are not decoded and uploaded in one frame
 * (the `.size()` cap bounds each decode, not simultaneous ones).
 */
private object HeroLoadStagger {
    private const val COALESCE_WINDOW_MS = 80L
    private const val STAGGER_STEP_MS = 220L
    private val lock = Any()
    private var lastClaimAtMs = 0L
    private var burstSlot = 0

    /** Call once per load attempt (inside `remember(model) {}`), never from a plain composable body. */
    fun claimDelayMs(): Long = synchronized(lock) {
        val now = android.os.SystemClock.uptimeMillis()
        burstSlot = if (now - lastClaimAtMs < COALESCE_WINDOW_MS) burstSlot + 1 else 0
        lastClaimAtMs = now
        burstSlot * STAGGER_STEP_MS
    }
}

/** Clean brand gradient by default; the user's photo if set. */
@Composable
internal fun HeroVisual(
    v: Vehicle,
    imageUrl: String?,
    height: Dp,
    corner: Dp = 18.dp,
    /** When set, size by aspect ratio instead of [height] (16:9 on the phone hero). */
    aspectRatio: Float? = null,
    /** The photo sits inside the card (not floating), so even a cut-out is clipped to the card's corners. */
    contained: Boolean = false,
) {
    TrackRecompositions("HeroVisual")
    StartupTrace.once("hero-visual-${v.vin}", "HeroVisual composing for ${v.name}")
    // Debug: who composes each car's hero first (the second car's was built before the first frame though its page is off screen).
    if (com.bloo.bluelink.BuildConfig.DEBUG) androidx.compose.runtime.remember(v.vin) {
        val path = Throwable().stackTrace.map { it.className.substringAfterLast('.') }.filter { "Kt" in it || "$" in it }
            .filter { "Lambda" !in it && (it.startsWith("Garage") || it.startsWith("Expanded") || it.startsWith("CarPage") || it.startsWith("Screen") || it.startsWith("Pager") || it.startsWith("Wrap") || it.startsWith("Collapsed") || it.startsWith("Columns")) }
            .distinct().take(12)
        android.util.Log.i("BlooStartup", "HeroVisual ${v.name} composed from: ${path.joinToString(" < ")}")
        true
    }
    val density = LocalDensity.current
    val sizeModifier = when {
        // 16:9 but height-capped: a plain aspect ratio made a slab on wide columns, a fixed height cut the text on a phone.
        aspectRatio != null -> Modifier.fillMaxWidth().cappedAspect(aspectRatio, with(density) { MaxHeroPhotoHeight.toPx() })
        else -> Modifier.fillMaxWidth().height(height)
    }
    if (imageUrl.isNullOrBlank()) {
        val scheme = MaterialTheme.colorScheme
        Box(
            sizeModifier
                .clip(RoundedCornerShape(corner))
                .carTonalBackground(scheme),
        )
    } else {
        // A locally-cropped photo is an absolute path; a pasted one is a URL.
        val model: Any = rememberPhotoModel(imageUrl)
        // A transparent PNG renders edge to edge with fit, not crop, so the whole subject shows. A floating cut-out has no edge;
        // inside the card it is clipped to the corners.
        val cutout = isCutoutPhoto(imageUrl)
        val transparent = cutout && !contained
        // The photo arrives with a fade, slide and scale rather than popping.
        val photoKey = remember(model) { model.toString() }
        // Already decoded this session (see HeroPhotoReady): shown at once, no stagger, no fade.
        val warm = remember(model) { HeroPhotoReady.has(photoKey) }
        var loadedFrom by remember(model) { mutableStateOf<DataSource?>(null) }
        val entrance = remember(model) { Animatable(if (warm) 1f else 0f) }
        LaunchedEffect(loadedFrom) {
            when (loadedFrom) {
                null -> {} // still loading -- nothing to animate to yet.
                DataSource.MEMORY_CACHE -> entrance.snapTo(1f)
                else -> entrance.animateTo(1f, tween(MotionLong, easing = FastOutSlowInEasing))
            }
        }
        // Claimed once per model (see HeroLoadStagger); only delays when another hero load just started.
        var staggerReady by remember(model) { mutableStateOf(warm) }
        // Cold-start diagnostic: when AsyncImage starts, so Success can log the decode time.
        var loadStartedAtMs by remember(model) { mutableLongStateOf(0L) }
        LaunchedEffect(model) {
            if (warm) { loadStartedAtMs = System.currentTimeMillis(); return@LaunchedEffect }
            val delayMs = HeroLoadStagger.claimDelayMs()
            if (delayMs > 0) delay(delayMs)
            loadStartedAtMs = System.currentTimeMillis()
            staggerReady = true
        }
        // Memoized: a fresh ImageRequest per recomposition would reload and flicker.
        val context = LocalContext.current
        val imageRequest = remember(model) { heroImageRequest(context, model) }
        if (!staggerReady) {
            // The same tonal fallback as the no-photo branch, so a load held by the stagger looks like one not yet loaded.
            val scheme = MaterialTheme.colorScheme
            Box(
                sizeModifier
                    .clip(RoundedCornerShape(corner))
                    .carTonalBackground(scheme),
            )
        } else {
            AsyncImage(
                model = imageRequest,
                contentDescription = v.model,
                contentScale = if (cutout) ContentScale.Fit else ContentScale.Crop,
                onState = { state ->
                    if (state is AsyncImagePainter.State.Success) {
                        loadedFrom = state.result.dataSource
                        HeroPhotoReady.add(photoKey)
                        // Cold-start trace: per-VIN decode time and source size, to diagnose bitmap-decode memory.
                        val elapsedMs = if (loadStartedAtMs > 0) System.currentTimeMillis() - loadStartedAtMs else -1
                        val sourceSize = (model as? java.io.File)?.let {
                            runCatching { it.length() }.getOrNull()
                        }
                        StartupTrace.once(
                            "hero-photo-decoded-${v.vin}",
                            "hero photo decoded for ${v.name} (${state.result.dataSource}) in " +
                                "${elapsedMs}ms, source=${sourceSize?.let { "${it / 1024}KB local file" } ?: "remote/unknown"}",
                        )
                    }
                },
                modifier = sizeModifier
                    .then(if (transparent) Modifier else Modifier.clip(RoundedCornerShape(corner)))
                    .graphicsLayer {
                        alpha = entrance.value
                        // A short upward drift and 0.97-1 scale: settling into a place the photo already occupies.
                        translationY = (1f - entrance.value) * 10.dp.toPx()
                        val s = 0.97f + 0.03f * entrance.value
                        scaleX = s
                        scaleY = s
                    },
            )
        }
    }
}

/**
 * The battery/fuel readout: headline percent and range, a status line (charging > driving/parked > plain), and a
 * gradient bar with a limit marker when plugged in.
 */
@Composable
internal fun ChargeFuelBar(
    status: VehicleStatus?,
    hasBattery: Boolean,
    hasFuel: Boolean,
    drivingLabel: String? = null,
    metric: Boolean = false,
) {
    // [HeroMorphReadout] held expanded (`t = 1f`): the one readout implementation, shared with the Charge pebble.
    HeroMorphReadout(chargeReadoutOf(status, hasBattery, hasFuel, drivingLabel, metric), t = 1f)
}

/** Everything the readout says, derived once so both densities agree on percentage, priority and colour. */

// Shared colours, sizes and motion specs live in UiTokens.kt; the floating/card edge (glassRim) in GlassChrome.kt.

/** The tallest the hero photo may get, however wide its column is (a wide column must not make it a slab). */
private val MaxHeroPhotoHeight = 300.dp

/**
 * Lays content out at [ratio] to its width, but no taller than [maxHeightPx], so the photo stays a band on any width.
 * A plain [layout] modifier, not a SubcomposeLayout, so it is cheap.
 */
private fun Modifier.cappedAspect(ratio: Float, maxHeightPx: Float): Modifier = layout { measurable, constraints ->
    val w = constraints.maxWidth.coerceAtLeast(0)
    val h = (w / ratio).toInt().coerceIn(0, maxHeightPx.toInt().coerceAtLeast(0))
    val p = measurable.measure(Constraints.fixed(w, h))
    layout(w, h) { p.place(0, 0) }
}
