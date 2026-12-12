package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus

/**
 * What a pebble gets when it is built: the car, the state source, the view model and the slot it
 * draws in.
 */
internal class PebbleContext(
    val v: Vehicle,
    val state: State<UiState>,
    val vm: AppViewModel,
    val modifier: Modifier,
    val status: VehicleStatus?,
)

/**
 * The modular pebble table: a section name maps to the composable that draws it, registered with
 * one call instead of being hard-coded in a single giant `when`.
 *
 * This is the seam the modular rebuild grows along: a feature adds its pebble by calling
 * [register], and [content] draws it. Unregistered sections fall through to the legacy branch, so
 * the two coexist while sections move over one at a time.
 */
internal object PebbleRegistry {
    private val builders = LinkedHashMap<String, @Composable (PebbleContext) -> Unit>()

    private val defaultsLoaded = java.util.concurrent.atomic.AtomicBoolean(false)

    fun register(section: String, builder: @Composable (PebbleContext) -> Unit) {
        builders[section] = builder
    }

    /** Registers the built-in pebbles once, before the first lookup. */
    fun ensureDefaults() {
        if (defaultsLoaded.compareAndSet(false, true)) registerCorePebbles()
    }

    /** True when [section] has a registered pebble. */
    fun has(section: String): Boolean = section in builders

    /**
     * Draws [section] from the registry. Returns false when nothing is registered for it, so the
     * caller can fall back.
     */
    @Composable
    fun content(section: String, ctx: PebbleContext): Boolean {
        val builder = builders[section] ?: return false
        builder(ctx)
        return true
    }
}
