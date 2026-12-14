package com.bloo.bluelink.ui

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.HERO_PHOTO_SECTION

/** The dashboard pebbles, registered as one feature group. */
internal fun registerDashboardPebbles() {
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

    PebbleRegistry.register("update") { ctx ->
        val updateState = stateSlice(ctx.state, ctx.v) { s ->
            listOf(
                s.updateAvailable, s.updateTileDismissed, s.shizukuAvailable,
                s.updateInstalling, s.updateDownloading, s.updateApkReady,
            )
        }
        UpdateAvailableTile(updateState, ctx.vm, ctx.modifier)
    }

}
