package com.bloo.bluelink.widget

/**
 * The readouts a full widget can show, in the order they are placed. Which ones show, and their order, are chosen per widget
 * and stored with its own options ([WidgetKeys.MODULES]); the widget's content is built from them ([widgetModel]) and the
 * layout engine places it. A module that is not in the list is off.
 */
internal enum class WidgetModule(val key: String) {
    /** The lock: its word in the status line, and the big value when no charge figure is shown. */
    LOCK("lock"),
    /** The charge figure in the big value, with the charging words and time left in the status line. */
    CHARGE("charge"),
    /** The driving range in the status line. */
    RANGE("range"),
    /** The climate status chip. */
    CLIMATE("climate"),
    /** The charge limit chip and its part of the detail line. */
    CHARGE_LIMIT("limit"),
    /** The refresh button in the header. */
    REFRESH("refresh");

    companion object {
        /** What a widget placed without configuring shows, in the order it is placed. */
        val DEFAULT: List<WidgetModule> = entries.toList()

        /**
         * The stored list as comma separated keys, or null when nothing is stored (a widget configured before modules
         * existed). Unknown and repeated keys are dropped; an empty string is a valid, empty choice.
         */
        fun parse(raw: String?): List<WidgetModule>? = raw?.split(',')?.mapNotNull { key ->
            entries.firstOrNull { it.key == key.trim() }
        }?.distinct()

        fun encode(modules: List<WidgetModule>): String = modules.joinToString(",") { it.key }

        /**
         * The list a widget configured before modules existed shows: its refresh switch was the one readout it could turn
         * off, and every other readout was always on. Its order is the default one.
         */
        fun migrated(refresh: Boolean): List<WidgetModule> = DEFAULT.filter { it != REFRESH || refresh }
    }
}

/** The list with [module] shown if it is hidden, or hidden if it is shown. A module shown again goes to the end of the order. */
internal fun List<WidgetModule>.toggled(module: WidgetModule): List<WidgetModule> =
    if (module in this) this - module else this + module

/**
 * The list with [module] moved one place later. The last one goes back to the front, so a single tap cycles through every
 * place. A module that is not in the list leaves it as it is.
 */
internal fun List<WidgetModule>.movedLater(module: WidgetModule): List<WidgetModule> {
    val at = indexOf(module)
    if (at < 0 || size < 2) return this
    // Where it lands once it is taken out: the place after its own, wrapping past the end.
    val landing = (at + 1) % size
    return toMutableList().apply {
        removeAt(at)
        add(landing, module)
    }
}
