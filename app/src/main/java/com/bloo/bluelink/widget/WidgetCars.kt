package com.bloo.bluelink.widget

import android.content.Context
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.bloo.bluelink.data.BootGate
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.metricDistance
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.suspendRunCatching
import kotlinx.coroutines.flow.first

/** What a home-screen widget draws from: the saved cars, and whether the app is sealed after a restart (then there are none to show). */
internal data class WidgetCars(
    val sealed: Boolean,
    val cars: List<VehicleSnapshot>,
    val metric: Boolean = false,
    val language: String = "system",
    /** The car the app has selected, so a widget with no car of its own shows the same one. */
    val selectedVin: String? = null,
)

/** Whether the widget shows distances in kilometres: the app's own unit setting, provided once at the widget's root. */
internal val LocalWidgetMetric = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Reads the widgets' cars. Both widgets load the same way, so the sealed check and the snapshot read live here once. */
internal suspend fun loadWidgetCars(context: Context): WidgetCars {
    val sealed = BootGate.isLocked(context)
    val snapshot = if (sealed) null else suspendRunCatching { SnapshotStore(context).current() }.getOrNull()
    val cars = snapshot?.vehicles.orEmpty()
    val metric = suspendRunCatching { com.bloo.bluelink.data.SettingsStore(context).metricDistance() }.getOrDefault(false)
    val language = suspendRunCatching { com.bloo.bluelink.data.SettingsStore(context).appearance.first().language }.getOrDefault("system")
    return WidgetCars(sealed, cars, metric, language, selectedVin = snapshot?.selectedVin)
}

/**
 * The base of the app's home-screen widgets: one size mode and one state definition, so each widget only says what it draws. EXACT, not
 * Responsive: Responsive renders the largest of a fixed set of nominal sizes that fits, and the nominal cell sizes are far smaller than a
 * modern launcher's real cells. Exact hands the layout the real size.
 */
abstract class BlooGlanceWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    /** What this widget draws, from the cars [provideGlance] loaded: inside the app's theme and distance unit. */
    @androidx.compose.runtime.Composable
    internal abstract fun Content(data: WidgetCars)

    final override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val data = loadWidgetCars(context)
        provideContent {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalWidgetMetric provides data.metric,
                LocalWidgetStrings provides com.bloo.bluelink.ui.strings.stringsFor(
                    com.bloo.bluelink.ui.strings.resolveLanguage(data.language, context.resources.configuration.locales[0]?.language ?: ""),
                ),
            ) {
                androidx.glance.GlanceTheme { Content(data) }
            }
        }
    }
}
