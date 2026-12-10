package com.bloo.bluelink.ui

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.HERO_PHOTO_SECTION

/**
 * The built-in pebble registrations. Each entry is the branch that used to live in SinglePebble's
 * `when`, moved here so a section is a declaration ("the AI pebble goes here") rather than a case
 * buried in a growing switch.
 */
internal fun registerCorePebbles() {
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
    PebbleRegistry.register("update") { ctx ->
        val updateState = stateSlice(ctx.state, ctx.v) { s ->
            listOf(
                s.updateAvailable, s.updateTileDismissed, s.shizukuAvailable,
                s.updateInstalling, s.updateDownloading, s.updateApkReady,
            )
        }
        UpdateAvailableTile(updateState, ctx.vm, ctx.modifier)
    }
    PebbleRegistry.register("trips") { ctx ->
        val tripsState = stateSlice(ctx.state, ctx.v) { s ->
            listOf(s.trips[ctx.v.vin], s.isPebbleExpanded(ctx.v.vin, "trips"))
        }
        TripsPebble(ctx.v, tripsState, ctx.vm, ctx.modifier)
    }
    PebbleRegistry.register("summary") { ctx ->
        val v = ctx.v
        val state = ctx.state
        val vm = ctx.vm
        val modifier = ctx.modifier
        val status = ctx.status
        val powerNow by vm.powertrains.collectAsStateWithLifecycle()
        val metric = LocalAppearance.current.metricDistance
            val heroState = stateSlice(state, v) { s ->
                listOf(
                    s.statuses[v.vin],
                    s.isPebbleExpanded(v.vin, HERO_PHOTO_SECTION),
                )
            }
            HeroHeader(
                v, status, vm.imageUrls.collectAsStateWithLifecycle().value[v.vin], heroState.hasBattery(v, powerNow), heroState.hasFuel(v, powerNow), vm,
                modifier = modifier,
                drivingLabel = heroState.drivingLabel(v), metric = metric,
                textClear = vm.textClearPhotos.collectAsStateWithLifecycle().value[v.vin],
                photoExpanded = heroState.isPebbleExpanded(v.vin, HERO_PHOTO_SECTION),
            )
    }
    PebbleRegistry.register("controls") { ctx ->
        val v = ctx.v
        val state = ctx.state
        val vm = ctx.vm
        val modifier = ctx.modifier
        val status = ctx.status
            val controlsState = stateSlice(state, v) { s ->
                // The history too: ControlsPebble draws it, and a slice only sees what its key lists.
                listOf(s.statuses[v.vin])
            }
            ControlsPebble(v, controlsState, vm, modifier)
    }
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
}
