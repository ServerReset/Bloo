package com.bloo.bluelink.wear

import android.content.ComponentName
import android.content.Context
import androidx.core.content.edit
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.isStale
import com.bloo.bluelink.data.privatePrefs
import com.bloo.bluelink.data.rangeLabel
import com.bloo.bluelink.data.staleLabel
import com.bloo.bluelink.ioScope
import com.bloo.bluelink.suspendRunCatching
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The one way the watch's glanceable surfaces (the tiles and complications) are asked to redraw. A sync changes several
 * things at once (cars, colours, controls), so asks are gathered into one, and none is made when what the surfaces would
 * draw is what they were last asked to draw: the system limits how often they may update, and each one wakes the watch.
 *
 * Nothing a surface does while drawing may call this, or the two would loop.
 */
internal object WearSurfaces {
    /** How long asks are gathered for before one request goes out. */
    const val COALESCE_MS = 400L

    private val scope = ioScope()
    private val flushing = Mutex()
    private var pending: Job? = null

    /** Makes the actual system requests; tests count them instead. */
    internal var request: (Context) -> Unit = ::requestAll

    /** Something the surfaces show may have changed: look, shortly. */
    @Synchronized
    fun refresh(context: Context) {
        if (pending != null) return
        val app = context.applicationContext
        pending = scope.launch {
            delay(COALESCE_MS)
            // Cleared before looking, so a change that lands during the look schedules another.
            synchronized(this@WearSurfaces) { pending = null }
            flush(app)
        }
    }

    /** [refresh] without the wait, done when it returns. */
    suspend fun flush(context: Context): Unit = flushing.withLock {
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        val prefs = app.privatePrefs("bloo_watch_surfaces")
        // Unreadable means unknown, and unknown redraws.
        val drawn = suspendRunCatching { drawn(app, now) }.getOrNull()
        if (drawn != null && prefs.getString("shown", null) == drawn.shown) {
            // The same figures, but a surface may have marked the old reading stale by itself since it was asked: a
            // newer reading has to take that mark off.
            val wentStale = drawn.readAt.indices.any { i ->
                val before = prefs.getLong("readAt$i", 0L)
                before != drawn.readAt[i] && before > 0L && VehicleSnapshot(vin = "", name = "", model = "", isEv = false, fetchedAt = before).isStale(now)
            }
            if (!wentStale) return@withLock
        }
        request(app)
        prefs.edit {
            putString("shown", drawn?.shown)
            drawn?.readAt?.forEachIndexed { i, at -> putLong("readAt$i", at) }
        }
    }

    /** Everything the surfaces would draw now, and when the two cars they draw were read. */
    private class Drawn(val shown: String, val readAt: List<Long>)

    private suspend fun drawn(app: Context, now: Long): Drawn {
        WearAccent.load(app)
        WearPresets.ensureLoaded(app)
        val snapshot = SnapshotStore(app).current()
        // The complications show the phone's selected car; the tiles the one last on screen.
        val selected = snapshot.selected
        val tiled = WearTileCar.pick(app, snapshot.vehicles) ?: selected
        val language = app.resources.configuration.locales[0]?.language
        val strings = wearStringsResolved(language)
        val metric = WearPresets.metricDistance
        val complications = selected?.let {
            listOf(
                it.name, it.percent, it.charging, it.locked, it.climateOn, it.localizedBigValue(strings),
                complicationLongLine(it, metric, strings), it.rangeLabel(metric), it.staleLabel(now),
            )
        }
        val tiles = tiled?.let {
            listOf(
                it.name,
                glanceOf(it, metric, now, strings),
                WearTileActions.forSlots(it, WearFacePrefs.load(app), strings),
                WearClimateTileRows.rows(it, WearPresets.presets.value[it.vin].orEmpty(), WearPresets::detail, strings),
            )
        }
        // The build is in there so an update that draws differently redraws.
        val shown = listOf(BuildConfig.BUILD_RUN_NUMBER, language, WearAccent.active, complications, tiles).joinToString("|")
        return Drawn(shown, listOf(selected?.fetchedAt ?: 0L, tiled?.fetchedAt ?: 0L))
    }

    private fun requestAll(app: Context) {
        listOf(BlooTileService::class.java, BlooClimateTileService::class.java).forEach { tile ->
            runCatching { TileService.getUpdater(app).requestUpdate(tile) }
        }
        listOf(
            BlooComplicationService::class.java, BlooLockComplicationService::class.java,
            BlooChargeComplicationService::class.java, BlooRangeComplicationService::class.java,
            BlooClimateComplicationService::class.java,
        ).forEach { service ->
            runCatching {
                ComplicationDataSourceUpdateRequester.create(app, ComponentName(app, service)).requestUpdateAll()
            }
        }
    }
}
