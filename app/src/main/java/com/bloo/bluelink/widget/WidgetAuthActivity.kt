package com.bloo.bluelink.widget

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.bloo.bluelink.data.BootGate
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.ui.awaitBiometricPrompt
import kotlinx.coroutines.launch

/**
 * The unlock or start button of a widget while the app lock is on: nothing but the app's own authentication prompt over the
 * home screen, then the command. A widget's broadcast cannot show a prompt, so the button opens this instead.
 */
class WidgetAuthActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(EXTRA_WIDGET, 0)
        val vin = intent.getStringExtra(EXTRA_VIN)
        val button = intent.getStringExtra(EXTRA_BUTTON)
        // Recreated after the process was killed: the prompt's answer is gone, so nothing is sent.
        if (savedInstanceState != null || vin == null || button == null || BootGate.isLocked(this)) return finish()
        lifecycleScope.launch {
            val car = SnapshotStore(this@WidgetAuthActivity).current().vehicles.firstOrNull { it.vin == vin }
            if (car != null) {
                val command = widgetCommandFor(car, button)
                val strings = widgetStrings(this@WidgetAuthActivity)
                val passed = !isSensitive(command) ||
                    !(appLockArmed(this@WidgetAuthActivity) || phoneLocked(this@WidgetAuthActivity)) ||
                    awaitBiometricPrompt(
                        this@WidgetAuthActivity,
                        title = if (command == CarAction.UNLOCK) strings.unlockAction else strings.cmdStartClimate,
                        subtitle = car.name,
                    )
                if (passed) sendWidgetCommand(applicationContext, id, vin, button, command)
            }
            finish()
        }
    }

    internal companion object {
        private const val EXTRA_WIDGET = "widget"
        private const val EXTRA_VIN = "vin"
        private const val EXTRA_BUTTON = "button"

        /** The data uri keeps each button's PendingIntent its own. */
        fun intent(context: Context, appWidgetId: Int, vin: String, button: String): Intent =
            Intent(context, WidgetAuthActivity::class.java)
                .setData("bloo://widget/$appWidgetId/${android.net.Uri.encode(vin)}/$button".toUri())
                .putExtra(EXTRA_WIDGET, appWidgetId)
                .putExtra(EXTRA_VIN, vin)
                .putExtra(EXTRA_BUTTON, button)
    }
}
