package com.bloo.bluelink.ui

import com.bloo.uicommon.cullOffscreenDraw

import android.content.Context
import androidx.collection.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.bloo.bluelink.data.MapTiles
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Every map tile the app has drawn recently, as bitmaps, shared by every map on screen (the pebbles' small maps and the full-screen one
 * look at the same tiles). Tiles come through Coil, so its disk cache still holds them across launches; this keeps the decoded bitmaps a
 * map draws from, and fetches each one at most once at a time. [version] ticks when a tile arrives, which is what redraws the maps.
 */
internal object MapTileCache {
    private const val MAX_TILES = 192
    private val bitmaps = LruCache<Long, ImageBitmap>(MAX_TILES)
    private val inFlight = HashMap<Long, Job>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var version by mutableIntStateOf(0)
        private set

    fun key(z: Int, x: Int, y: Int): Long = (z.toLong() shl 48) or (x.toLong() shl 24) or y.toLong()

    fun get(z: Int, x: Int, y: Int): ImageBitmap? = bitmaps[key(z, x, y)]

    /**
     * Fetches tile [z]/[x]/[y] (x already wrapped) unless it is here or on its way. A failed fetch (no signal yet, a timeout) tries
     * again, waiting longer each time, for as long as a map still wants the tile: a map that is not moving never asks again, so
     * without this one bad moment left a card's map blank until it was panned.
     */
    fun request(context: Context, z: Int, x: Int, y: Int) {
        val k = key(z, x, y)
        if (bitmaps[k] != null || inFlight.containsKey(k)) return
        inFlight[k] = scope.launch {
            try {
                var wait = RETRY_FIRST_MS
                while (true) {
                    val result = context.imageLoader.execute(mapTileRequest(context, z, x, y))
                    // The drawable -> bitmap conversion can allocate and draw: keep it off the main
                    // thread, then publish the finished bitmap back on Main (the LruCache is not
                    // thread-safe and the draw phase reads it).
                    val bitmap = withContext(Dispatchers.IO) {
                        (result as? SuccessResult)?.drawable?.toBitmap()?.asImageBitmap()
                    }
                    if (bitmap != null) {
                        withContext(Dispatchers.Main.immediate) {
                            bitmaps.put(k, bitmap)
                            version++
                        }
                        break
                    }
                    delay(wait)
                    wait = (wait * 2).coerceAtMost(RETRY_MAX_MS)
                    // Gone from every map while waiting: cancelUnwanted only reaches fetches still listed, so check here too.
                    if (wantedBy.values.none { k in it }) break
                }
            } finally {
                // Only its own entry: a cancelled fetch finishing late must not unlist a newer fetch of the same tile.
                inFlight.remove(k, coroutineContext[Job])
            }
        }
    }

    private const val RETRY_FIRST_MS = 2_000L
    private const val RETRY_MAX_MS = 30_000L

    /**
     * Fetches, ahead of time, the tiles a map of [size] centred on ([lat], [lon]) at [zoom] will show, held for [owner] until
     * [release]: a card's map is built only on screen, and fetching then left it blank for a moment on a slow connection.
     */
    fun prefetch(owner: Any, context: Context, lat: Double, lon: Double, zoom: Int, size: IntSize) {
        val view = MapCamera(zoom, MapTiles.tileX(lon, zoom), MapTiles.tileY(lat, zoom), 0f, 0f, 1f)
        val keys = HashSet<Long>()
        view.forEachTile(size) { x, y ->
            val wx = MapTiles.wrapX(x, zoom)
            request(context, zoom, wx, y)
            keys += key(zoom, wx, y)
        }
        want(owner, keys)
    }

    /** What each map on screen wants now, by map: a fetch is only dropped once no map wants it. */
    private val wantedBy = HashMap<Any, Set<Long>>()

    /**
     * [owner]'s tiles are now [wanted]; fetches no map wants any more stop (a fast pan or pinch leaves a trail of them). Per map, because
     * several draw at once (the cards' small maps and the open one): one map's list cancelled every other map's fetches, and while the map
     * opened none of its tiles arrived until it settled.
     */
    fun want(owner: Any, wanted: Set<Long>) {
        wantedBy[owner]?.forEach(::unwant)
        wantedBy[owner] = wanted
        wanted.forEach { k -> wantedCounts[k] = (wantedCounts[k] ?: 0) + 1 }
        cancelUnwanted()
    }

    /** [owner] has left the screen: its fetches stop unless another map wants them. */
    fun release(owner: Any) {
        val old = wantedBy.remove(owner) ?: return
        old.forEach(::unwant)
        cancelUnwanted()
    }

    /** How many maps want each tile: a fetch stops at zero, without rebuilding a set of every want. */
    private val wantedCounts = HashMap<Long, Int>()

    private fun unwant(k: Long) {
        val n = (wantedCounts[k] ?: 1) - 1
        if (n <= 0) wantedCounts.remove(k) else wantedCounts[k] = n
    }

    private fun cancelUnwanted() {
        inFlight.keys.filter { it !in wantedCounts }.forEach { inFlight.remove(it)?.cancel() }
    }
}

/** The request for one map tile. OSM blocks clients whose User-Agent does not identify the app. */
internal fun mapTileRequest(context: Context, zoom: Int, x: Int, y: Int): ImageRequest =
    ImageRequest.Builder(context.applicationContext)
        .data(MapTiles.tileUrl(zoom, x, y))
        .setHeader("User-Agent", MapTiles.userAgent("Android"))
        // MapTileCache already owns every decoded tile. Left on, the same bitmap is also charged to Coil's
        // 80 MB memory cache, evicting car photos and everything else for no benefit (the disk cache still
        // serves a re-request after eviction).
        .memoryCachePolicy(CachePolicy.DISABLED)
        .build()

/**
 * Where the map is looking, in the terms every map in the app shares: the anchor's place as fractional tiles at [zoom], the pan in tile
 * pixels from it, and the pinch [scale] on top (see [CarMapState]). A point [w] tile pixels from the anchor is drawn at `(w + pan) * scale`
 * from the middle of the box.
 */
internal data class MapCamera(val zoom: Int, val anchorX: Double, val anchorY: Double, val panX: Float, val panY: Float, val scale: Float) {
    /** The tiles at [zoom] that cover a box of [size], plus [pad] all round: x unwrapped (it may run past either edge), y in range. */
    /**
     * Visits every tile covering a box of [size], plus [pad] all round, without building a list.
     * The draw path calls this every frame, so it must not allocate: the old List<Pair<Int, Int>>
     * version boxed two ints and a Pair per tile, 50-80 tiles per frame while panning.
     */
    inline fun forEachTile(size: IntSize, pad: Int = 0, block: (x: Int, y: Int) -> Unit) {
        if (size.width <= 0 || size.height <= 0) return
        val tile = MapTiles.TILE_PX.toDouble()
        val halfW = size.width / 2.0 / scale
        val halfH = size.height / 2.0 / scale
        val cx = anchorX * tile - panX
        val cy = anchorY * tile - panY
        val x0 = floor((cx - halfW) / tile).toInt() - pad
        val x1 = floor((cx + halfW) / tile).toInt() + pad
        val span = MapTiles.span(zoom)
        val y0 = (floor((cy - halfH) / tile).toInt() - pad).coerceAtLeast(0)
        val y1 = (floor((cy + halfH) / tile).toInt() + pad).coerceAtMost(span - 1)
        for (y in y0..y1) for (x in x0..x1) block(x, y)
    }

    /** Tile ([tx], [ty])'s left/top edge on screen, in px from the box's top left, for a box [w] by [h]. */
    fun tileLeft(tx: Int, w: Int): Double = ((tx - anchorX) * MapTiles.TILE_PX + panX) * scale + w / 2.0
    fun tileTop(ty: Int, h: Int): Double = ((ty - anchorY) * MapTiles.TILE_PX + panY) * scale + h / 2.0
}

/**
 * The map's tiles, drawn in one canvas from [MapTileCache]. A tile that has not arrived is drawn from the nearest level above it that has
 * (its quarter, sixteenth... of that tile, stretched), or from the four tiles of the level below, so a pan into new ground or a pinch
 * across a zoom step shows the place blurred for a moment rather than a blank square. Tiles still missing are requested; with [prefetch]
 * a ring one tile wide round the view is warmed as well, for the next pan.
 */
@Composable
internal fun MapTileCanvas(
    view: () -> MapCamera,
    colorFilter: ColorFilter?,
    prefetch: Boolean,
    modifier: Modifier = Modifier,
    /** The box this map may open out to (a card's map growing to full screen): its tiles are fetched ahead, so the opening is never blank. */
    growTo: IntSize? = null,
) {
    // A square with nothing loaded yet (no tile, no level above or below it cached) is the map's own land colour, not a hole: dark mode
    // showed a black band across a card's map on its first load.
    val placeholder = if (colorFilter != null) PlaceholderDark else PlaceholderLight
    val context = LocalContext.current.applicationContext
    val currentView by rememberUpdatedState(view)
    var size by remember { mutableStateOf(IntSize.Zero) }
    // This map's identity in the shared cache, so another map's list never cancels its fetches.
    val owner = remember { Any() }
    androidx.compose.runtime.DisposableEffect(owner) { onDispose { MapTileCache.release(owner) } }
    LaunchedEffect(prefetch) {
        snapshotFlow {
            val v = currentView()
            // Only what changes the set of tiles: the level, and which tile the middle of the view is on.
            val tile = MapTiles.TILE_PX
            listOf(v.zoom, floor(v.anchorX * tile - v.panX).toInt() / tile, floor(v.anchorY * tile - v.panY).toInt() / tile,
                (v.scale * 4).toInt(), size.width, size.height)
        }.distinctUntilChanged().collect {
            val v = currentView()
            val wanted = HashSet<Long>()
            val reach = growTo?.let { IntSize(maxOf(it.width, size.width), maxOf(it.height, size.height)) }?.takeIf { size != IntSize.Zero } ?: size
            // The reach rectangle already contains the visible one (pad only grows it), so the old
            // "visible + (reach - visible)" union was just reach, with two list allocations and a set on top.
            v.forEachTile(reach, pad = if (prefetch) 1 else 0) { x, y ->
                val wx = MapTiles.wrapX(x, v.zoom)
                wanted += MapTileCache.key(v.zoom, wx, y)
                MapTileCache.request(context, v.zoom, wx, y)
            }
            MapTileCache.want(owner, wanted)
        }
    }
    Canvas(modifier.onSizeChanged { size = it }.cullOffscreenDraw()) {
        // Read so a tile's arrival redraws (draw phase only: nothing recomposes).
        MapTileCache.version
        drawTiles(currentView(), colorFilter, placeholder)
    }
}

/** The levels above a missing tile it may be drawn from. Four is a 16x stretch: blurry, but the place is recognisable. */
private const val MaxFallbackLevels = 4

/** OSM's land colour, and the same through the dark filter: what a square shows before its tile arrives. */
private val PlaceholderLight = androidx.compose.ui.graphics.Color(com.bloo.bluelink.data.BlooColors.mapPlaceholderLight)
private val PlaceholderDark = androidx.compose.ui.graphics.Color(com.bloo.bluelink.data.BlooColors.mapPlaceholderDark)

private fun DrawScope.drawTiles(v: MapCamera, colorFilter: ColorFilter?, placeholder: androidx.compose.ui.graphics.Color) {
    val w = size.width.toInt()
    val h = size.height.toInt()
    v.forEachTile(IntSize(w, h)) { tx, ty ->
        val left = v.tileLeft(tx, w)
        val top = v.tileTop(ty, h)
        val right = v.tileLeft(tx + 1, w)
        val bottom = v.tileTop(ty + 1, h)
        // Whole pixels, rounded outwards, so neighbouring tiles meet without a hairline seam.
        val dst = IntOffset(floor(left).toInt(), floor(top).toInt())
        val dstSize = IntSize(ceil(right).toInt() - dst.x, ceil(bottom).toInt() - dst.y)
        val wx = MapTiles.wrapX(tx, v.zoom)
        val own = MapTileCache.get(v.zoom, wx, ty)
        if (own != null) {
            drawImage(own, dstOffset = dst, dstSize = dstSize, colorFilter = colorFilter)
            return@forEachTile
        }
        if (drawFromAbove(v.zoom, wx, ty, dst, dstSize, colorFilter)) return@forEachTile
        if (!drawFromBelow(v.zoom, wx, ty, dst, dstSize, colorFilter)) {
            drawRect(placeholder, topLeft = androidx.compose.ui.geometry.Offset(dst.x.toFloat(), dst.y.toFloat()),
                size = androidx.compose.ui.geometry.Size(dstSize.width.toFloat(), dstSize.height.toFloat()))
        }
    }
}

/** Draws the part of the nearest loaded ancestor tile that covers ([wx], [ty]) at [z]; false when none is loaded. */
private fun DrawScope.drawFromAbove(z: Int, wx: Int, ty: Int, dst: IntOffset, dstSize: IntSize, colorFilter: ColorFilter?): Boolean {
    for (up in 1..MaxFallbackLevels) {
        val pz = z - up
        if (pz < 0) return false
        val parent = MapTileCache.get(pz, wx shr up, ty shr up) ?: continue
        val sub = MapTiles.TILE_PX shr up
        val src = IntOffset((wx - ((wx shr up) shl up)) * sub, (ty - ((ty shr up) shl up)) * sub)
        drawImage(parent, srcOffset = src, srcSize = IntSize(sub, sub), dstOffset = dst, dstSize = dstSize, colorFilter = colorFilter)
        return true
    }
    return false
}

/** Draws whichever of ([wx], [ty])'s four child tiles at [z] + 1 are loaded, each into its quarter (zooming out over tiles seen closer). */
private fun DrawScope.drawFromBelow(z: Int, wx: Int, ty: Int, dst: IntOffset, dstSize: IntSize, colorFilter: ColorFilter?): Boolean {
    var drew = false
    val halfW = dstSize.width / 2
    val halfH = dstSize.height / 2
    for (dy in 0..1) for (dx in 0..1) {
        val child = MapTileCache.get(z + 1, wx * 2 + dx, ty * 2 + dy) ?: continue
        val qw = if (dx == 0) halfW else dstSize.width - halfW
        val qh = if (dy == 0) halfH else dstSize.height - halfH
        drawImage(child, dstOffset = IntOffset(dst.x + dx * halfW, dst.y + dy * halfH), dstSize = IntSize(qw, qh), colorFilter = colorFilter)
        drew = true
    }
    return drew
}
