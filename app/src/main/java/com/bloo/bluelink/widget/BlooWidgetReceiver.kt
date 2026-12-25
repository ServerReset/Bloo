package com.bloo.bluelink.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** Tells the updater about the draws the system asks for itself, which it would otherwise not know of. */
abstract class BlooGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        BlooWidgetUpdater.forget(context, appWidgetIds)
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        BlooWidgetUpdater.forget(context, intArrayOf(appWidgetId))
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        BlooWidgetUpdater.forget(context, appWidgetIds)
        super.onDeleted(context, appWidgetIds)
    }
}

/** The system's entry point for the homescreen widget. */
class BlooWidgetReceiver : BlooGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BlooWidget()
}
