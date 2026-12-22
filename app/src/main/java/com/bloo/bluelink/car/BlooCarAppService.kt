package com.bloo.bluelink.car

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/**
 * The Android Auto / Automotive entry point: Bloo appears in the car app launcher and shows the
 * garage as car templates.
 */
class BlooCarAppService : CarAppService() {
    // Any host may connect for now: the projected host and the Automotive template host are system
    // images whose package names differ between images, and neither is this app's security boundary.
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = BlooCarSession()
}
