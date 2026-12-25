package com.bloo.uicommon

/**
 * Where the search bubble lives on the normal (phone) layout. Pick it up and fling it: a bottom
 * corner keeps it a bubble that only opens out into the search pill on the Settings page, the
 * bottom middle keeps it open as the pill everywhere.
 */
public enum class SearchDock {
    LEFT, CENTER, RIGHT;

    /** The persisted horizontal fraction: 0 = left corner, 0.5 = middle, 1 = right corner. */
    val xFrac: Float get() = when (this) { LEFT -> 0f; CENTER -> 0.5f; RIGHT -> 1f }

    /** The same side seen from a mirrored (right-to-left) layout, where start and end swap. */
    fun mirrored(): SearchDock = when (this) { LEFT -> RIGHT; RIGHT -> LEFT; CENTER -> CENTER }

    companion object {
        fun fromFrac(x: Float): SearchDock = when {
            x < LEFT_GATE -> LEFT
            x > RIGHT_GATE -> RIGHT
            else -> CENTER
        }

        /**
         * Where a drag that ended with its centre at [centerFrac] of the width, moving at [lastDx]
         * (dp per event), should dock.
         */
        fun landing(centerFrac: Float, lastDx: Float, current: SearchDock): SearchDock = when {
            lastDx > FLING_DP -> if (current == LEFT) CENTER.takeIf { centerFrac in LEFT_GATE..RIGHT_GATE } ?: RIGHT else RIGHT
            lastDx < -FLING_DP -> if (current == RIGHT) CENTER.takeIf { centerFrac in LEFT_GATE..RIGHT_GATE } ?: LEFT else LEFT
            else -> fromFrac(centerFrac)
        }

        /** Where the width divides into left, middle and right. */
        private const val LEFT_GATE = 0.34f
        private const val RIGHT_GATE = 0.66f

        private const val FLING_DP = 7f
    }
}
