package com.bloo.bluelink.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session

/** One session = one car screen; it reads the same on-device garage snapshot as the phone app. */
class BlooCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = GarageCarScreen(carContext)
}
