package com.bloo.bluelink.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.core.content.edit
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.bloo.bluelink.BuildConfig
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.imageUrl
import com.bloo.bluelink.suspendRunCatching
import com.bloo.bluelink.ui.strings.resolveLanguage
import com.bloo.bluelink.ui.strings.stringsFor
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The placed widgets, as [WidgetUpdates] sees them. */
internal interface WidgetSink {
    /** Each placed widget (by app widget id) with a signature of everything it would show now. Empty when none is placed. */
    suspend fun placed(): Map<Int, String>

    suspend fun draw(id: Int)
}

/**
 * Draws the widgets whose signature differs from the one they were last drawn with. The signatures are kept in [drawn], so a new
 * process does not re-send every widget's images to the launcher for nothing.
 */
internal class WidgetUpdates(private val sink: WidgetSink, private val drawn: SharedPreferences) {
    private val asked = AtomicLong()
    private val passing = Mutex()
    private var covered = 0L

    /**
     * Returns once a pass that started after this call has finished. Passes never overlap, and every call made while one is running
     * shares the single next one.
     */
    suspend fun update() {
        val ticket = asked.incrementAndGet()
        passing.withLock {
            if (covered >= ticket) return
            val upTo = asked.get()
            for ((id, signature) in sink.placed()) {
                if (drawn.getString("$id", null) == signature) continue
                // Saved only after the draw, so a failed one (or a process killed here) is drawn again next time.
                suspendRunCatching {
                    sink.draw(id)
                    drawn.edit { putString("$id", signature) }
                }
            }
            covered = upTo
        }
    }

    /** The system drew (or removed) these itself, so what was saved for them no longer says what they show. */
    fun forget(ids: IntArray) = drawn.edit { ids.forEach { remove("$it") } }
}

/**
 * The one way the app redraws its widgets: the car snapshot and the language and units are followed here, and the buttons, the
 * settings screen, the restart sign-in and a theme change ask here. Nothing is drawn while no widget is placed.
 */
object BlooWidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var started = false
    @Volatile private var updates: WidgetUpdates? = null

    /** Bumped before a draw: a Glance session that is still alive reloads its cars on it (an update alone only re-reads its state). */
    internal val revision = MutableStateFlow(0)

    private fun updates(context: Context): WidgetUpdates = updates ?: synchronized(this) {
        val app = context.applicationContext
        updates ?: WidgetUpdates(GlanceWidgetSink(app), app.getSharedPreferences("widget_drawn", Context.MODE_PRIVATE)).also { updates = it }
    }

    /** Starts following the stores (once per process). */
    @OptIn(FlowPreview::class)
    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        scope.launch {
            combine(
                SnapshotStore(app).payload,
                SettingsStore(app).appearance.map { listOf(it.language, it.metricDistance, it.biometricLock, it.classicHeadings) },
                ::Pair,
            ).distinctUntilChanged().debounce(600).collect { update(app) }
        }
    }

    /** Redraws whichever placed widgets would now look different. */
    suspend fun update(context: Context) {
        suspendRunCatching { updates(context).update() }
    }

    /** [update] from code that is not suspending. */
    fun requestUpdate(context: Context) {
        val app = context.applicationContext
        scope.launch { update(app) }
    }

    /** See [WidgetUpdates.forget]; also has a live session reload for the system's own update. */
    internal fun forget(context: Context, ids: IntArray) {
        updates(context).forget(ids)
        revision.update { it + 1 }
    }
}

/** The real widgets of both kinds. */
private class GlanceWidgetSink(private val app: Context) : WidgetSink {
    private val manager get() = AppWidgetManager.getInstance(app)

    private fun ids(receiver: Class<*>): IntArray = manager?.getAppWidgetIds(ComponentName(app, receiver)) ?: IntArray(0)

    override suspend fun placed(): Map<Int, String> {
        val ids = ids(BlooWidgetReceiver::class.java) + ids(BlooStripWidgetReceiver::class.java)
        // Asked of the system first: with no widget placed, no store or Glance state is read at all.
        if (ids.isEmpty()) return emptyMap()
        val data = loadWidgetCars(app)
        return ids.toList().mapNotNull { id -> suspendRunCatching { id to signature(id, data) }.getOrNull() }.toMap()
    }

    override suspend fun draw(id: Int) {
        val widget: GlanceAppWidget = if (id in ids(BlooStripWidgetReceiver::class.java)) BlooStripWidget() else BlooWidget()
        BlooWidgetUpdater.revision.update { it + 1 }
        widget.update(app, GlanceAppWidgetManager(app).getGlanceIdBy(id))
    }

    /** The model, options, size and surroundings of one widget, reduced to a value that is the same in every process. */
    private suspend fun signature(id: Int, data: WidgetCars): String {
        val prefs = getAppWidgetState(app, PreferencesGlanceStateDefinition, GlanceAppWidgetManager(app).getGlanceIdBy(id))
        val options = WidgetOptions.of(prefs)
        val config = app.resources.configuration
        val language = resolveLanguage(data.language, config.locales[0]?.language ?: "")
        val strings = stringsFor(language)
        val model = widgetModel(data, options, prefs, strings, updatedLabel = { widgetUpdatedLabel(app, it, strings) })
        val photo = (model as? WidgetModel.Car)?.takeIf { options.photo }?.let { car ->
            SettingsStore(app).imageUrl(car.vin)?.let { url -> url to if (url.startsWith("/")) File(url).lastModified() else 0L }
        }
        val size = manager.getAppWidgetOptions(id).let { o ->
            listOf(
                AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
                AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
                AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,
                AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,
            ).map(o::getInt).toString() +
                @Suppress("DEPRECATION") if (Build.VERSION.SDK_INT >= 31) o.get(AppWidgetManager.OPTION_APPWIDGET_SIZES).toString() else ""
        }
        return listOf(
            model, options, photo, size, language, WidgetPhoto.isNight(app), config.fontScale, config.densityDpi, BuildConfig.VERSION_CODE,
        ).joinToString("|").hashCode().toString()
    }
}
