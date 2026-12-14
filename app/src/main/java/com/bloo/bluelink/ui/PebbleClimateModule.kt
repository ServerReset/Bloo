package com.bloo.bluelink.ui

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The climate pebbles, registered as one feature group. */
internal fun registerClimatePebbles() {
    PebbleRegistry.register("climate") { ctx ->
        val v = ctx.v
        val state = ctx.state
        val vm = ctx.vm
        val modifier = ctx.modifier
        val status = ctx.status
            val seatMap by vm.seatConfigs.collectAsStateWithLifecycle()
            val seats = seatMap[v.vin] ?: com.bloo.bluelink.data.SeatConfig()
            val climateState = stateSlice(state, v) { s ->
                listOf(
                    s.statuses[v.vin],
                    s.isPebbleExpanded(v.vin, "climate"),

                )
            }
            ClimatePebble(v, status, seats, climateState, vm, modifier)
    }

    PebbleRegistry.register("charge") { ctx ->
        val v = ctx.v
        val state = ctx.state
        val vm = ctx.vm
        val modifier = ctx.modifier
        val status = ctx.status
            val powerNow by vm.powertrains.collectAsStateWithLifecycle()
            val hasBattery = state.value.hasBattery(v, powerNow)
            if (hasBattery) {
                val loadingNow by vm.loading.collectAsStateWithLifecycle()
                val enabled = !loadingNow
                val chargeState = stateSlice(state, v) { s ->
                    listOf(
                        s.statuses[v.vin],
                        s.hasBattery(v), s.hasFuel(v), s.locations[v.vin],
                        s.isPebbleExpanded(v.vin, "charge"),
                    )
                }
                ChargePebble(v, status, enabled, chargeState, vm, modifier)
            } else {
                val fuelState = stateSlice(state, v) { s ->
                    listOf(s.statuses[v.vin], s.isPebbleExpanded(v.vin, "charge"))
                }
                FuelPebble(v, status, fuelState, vm, modifier)
            }
    }

}
