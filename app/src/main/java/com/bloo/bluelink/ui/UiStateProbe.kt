package com.bloo.bluelink.ui

import com.bloo.bluelink.perf.PerfMonitor

/**
 * Counts which parts of [UiState] actually change, emission by emission, so splitting it into
 * per-domain StateFlows is driven by numbers instead of guesses.
 *
 * It runs only while advanced logging is on (the collector is started by AppViewModel.setLogLevel),
 * and appears in the performance report as `state.emit` plus `state.<slice>` counters: a slice that
 * changes on most emissions is the one worth moving out first.
 */
internal object UiStateProbe {
    private var last: UiState? = null

    fun onEmit(next: UiState) {
        val prev = last
        last = next
        if (prev == null || prev === next) return
        PerfMonitor.count("state.emit")
        fun hit(name: String, same: Boolean) {
            if (!same) PerfMonitor.count("state.$name")
        }
        hit("statuses", prev.statuses == next.statuses)
        hit("locations", prev.locations == next.locations)
        hit("lastFetched", prev.lastFetched == next.lastFetched)
        hit("placeNames", prev.placeNames == next.placeNames)
        hit("vehicles", prev.vehicles == next.vehicles)
        hit("pending", prev.pending == next.pending)
        hit("awaitingCar", prev.awaitingCar == next.awaitingCar)
        hit("message", prev.message == next.message && prev.messageType == next.messageType)
        hit("refreshing", prev.refreshing == next.refreshing)
        hit("loading", prev.loading == next.loading)
        hit("deviceLocation", prev.deviceLocation == next.deviceLocation)
        hit("collapsedPebbles", prev.collapsedPebbles == next.collapsedPebbles)
        hit("carWeather", prev.carWeather == next.carWeather)
        hit("climatePresets", prev.climatePresets == next.climatePresets)
        hit("climateSync", prev.climateSync == next.climateSync)
        hit("trips", prev.trips == next.trips)
        hit("updateAvailable", prev.updateAvailable == next.updateAvailable)
        hit("syncDevices", prev.syncDevices == next.syncDevices)
        hit("aiBusy", prev.aiBusy == next.aiBusy)
    }
}
