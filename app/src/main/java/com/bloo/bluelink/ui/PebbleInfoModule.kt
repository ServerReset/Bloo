package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.HERO_PHOTO_SECTION

/** The info pebbles, registered as one feature group. */
internal fun registerInfoPebbles() {
    PebbleRegistry.register("info") { ctx ->
        val v = ctx.v
        val state = ctx.state
        val vm = ctx.vm
        val modifier = ctx.modifier
        val status = ctx.status
            val infoState = stateSlice(state, v) { s ->
                listOf(
                    s.hasBattery(v),
                    s.isPebbleExpanded(v.vin, "info"),
                )
            }
            InfoPebble(v, status, infoState, vm, modifier)
    }

    PebbleRegistry.register("location") { ctx ->
        val v = ctx.v
        val state = ctx.state
        val vm = ctx.vm
        val modifier = ctx.modifier
        val status = ctx.status
            val locationState = stateSlice(state, v) { s ->
                listOf(s.isPebbleExpanded(v.vin, "location"))
            }
            // Its own flow now, like currentIndex: a GPS fix no longer re-emits the whole UiState.
            val deviceLocation by vm.deviceLocation.collectAsStateWithLifecycle()
            LocationPebble(v, locationState, vm, modifier, deviceLocation = deviceLocation)
    }

    PebbleRegistry.register("trips") { ctx ->
        val tripsState = stateSlice(ctx.state, ctx.v) { s ->
            listOf(s.trips[ctx.v.vin], s.isPebbleExpanded(ctx.v.vin, "trips"))
        }
        TripsPebble(ctx.v, tripsState, ctx.vm, ctx.modifier)
    }

    PebbleRegistry.register("diagnostics") { ctx ->
        val diagnosticsState = stateSlice(ctx.state, ctx.v) { s ->
            listOf(s.statuses[ctx.v.vin], s.hasBattery(ctx.v), s.isPebbleExpanded(ctx.v.vin, "diagnostics"))
        }
        DiagnosticsPebble(ctx.v, ctx.status, diagnosticsState, ctx.vm, ctx.modifier)
    }

    PebbleRegistry.register("ai") { ctx ->
        val aiState = stateSlice(ctx.state, ctx.v) { s ->
            listOf(s.isPebbleExpanded(ctx.v.vin, "ai"))
        }
        AiPebble(ctx.v, aiState, ctx.vm, ctx.modifier)
    }

}
