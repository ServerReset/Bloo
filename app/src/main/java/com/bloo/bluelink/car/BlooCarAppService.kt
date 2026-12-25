package com.bloo.bluelink.car

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator
import com.bloo.bluelink.BuildConfig

/**
 * The Android Auto / Automotive entry point: Bloo appears in the car app launcher and shows the
 * garage as car templates.
 */
class BlooCarAppService : CarAppService() {
    // Only Google's own hosts (Android Auto, Android Automotive), known by their signing certificates: the service has to be
    // exported, and whoever is accepted as a host is shown the cars. Debug builds take any, for the desktop head unit and tests.
    override fun createHostValidator(): HostValidator =
        if (BuildConfig.DEBUG) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext).addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()
        }

    override fun onCreateSession(): Session = BlooCarSession()
}
