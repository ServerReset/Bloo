package com.bloo.bluelink.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.bloo.bluelink.MainActivity
import com.bloo.bluelink.R
import com.bloo.bluelink.data.BootGate
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.CarCommand
import com.bloo.bluelink.data.CarCommandGate
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.withDefaultStart
import com.bloo.bluelink.suspendRunCatching
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The Quick Settings lock tile: one tap locks the first car; unlocking asks for a confirming
 * second tap (a pocket brush must not open the car), mirroring the widget's arm.
 * Runs through the same [com.bloo.bluelink.data.CarCommandRunner] gates as the widget and watch.
 */
class LockTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onStartListening() {
        super.onStartListening()
        scope.launch { refresh() }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val tile = qsTile ?: return@launch
            if (BootGate.isLocked(this@LockTileService)) {
                openApp()
                return@launch
            }
            val car = SnapshotStore(this@LockTileService).current().vehicles.firstOrNull()
            if (car == null) {
                openApp()
                return@launch
            }
            val vin = car.vin
            if (CarCommandGate.busy(CarCommandGate.keyFor(vin, CarAction.TOGGLE_LOCK))) return@launch
            if (car.locked == true) {
                val now = System.currentTimeMillis()
                if (armedAtMs == 0L || now - armedAtMs > UNLOCK_CONFIRM_MS) {
                    armedAtMs = now
                    applyTile(tile, car.name, locked = true, armed = true)
                    delay(UNLOCK_CONFIRM_MS + 300)
                    if (armedAtMs == now) {
                        armedAtMs = 0
                        refresh()
                    }
                    return@launch
                }
                armedAtMs = 0
            }
            suspendRunCatching { com.bloo.bluelink.data.CarCommandRunner.execute(this@LockTileService, CarCommand(vin, CarAction.TOGGLE_LOCK).withDefaultStart(this@LockTileService)) }
            refresh()
        }
    }

    private suspend fun refresh() {
        val tile = qsTile ?: return
        if (BootGate.isLocked(this)) {
            applyTile(tile, name = null, locked = null, armed = false)
            return
        }
        // The selected car, not just the first: the tile is the app's lock in the shade.
        val car = SnapshotStore(this).current().selected
        applyTile(tile, car?.name, car?.locked, armed = false)
    }

    private fun applyTile(tile: Tile, name: String?, locked: Boolean?, armed: Boolean) {
        tile.icon = android.graphics.drawable.Icon.createWithResource(
            this,
            if (locked == true) R.drawable.ic_widget_lock else R.drawable.ic_widget_unlock,
        )
        tile.state = when {
            locked == null -> Tile.STATE_UNAVAILABLE
            locked -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        if (Build.VERSION.SDK_INT >= 30) {
            // Spoken by TalkBack when the tile is focused, without crowding the visible subtitle.
            tile.stateDescription = when {
                locked == null -> null
                armed -> getString(R.string.qs_tile_tap_again)
                else -> getString(if (locked) R.string.qs_tile_locked else R.string.qs_tile_unlocked)
            }
        }
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = when {
                locked == null -> null
                armed -> getString(R.string.qs_tile_tap_again)
                name.isNullOrBlank() -> getString(if (locked) R.string.qs_tile_locked else R.string.qs_tile_unlocked)
                else -> "$name · ${getString(if (locked) R.string.qs_tile_locked else R.string.qs_tile_unlocked)}"
            }
        }
        tile.updateTile()
    }

    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = PendingIntent.getActivity(
                this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            startActivityAndCollapse(intent)
        }
    }

    private companion object {
        /** How long the "tap again to unlock" prompt stays live (matches the widget's). */
        const val UNLOCK_CONFIRM_MS = 6_000L

        @Volatile
        var armedAtMs = 0L
    }
}
