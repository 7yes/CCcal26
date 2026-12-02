package com.syes.mcal3.tile

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.syes.mcal3.MainActivity

/** Quick Settings tile: opens the calculator from the notification shade. */
class CalculatorTileService : TileService() {

    override fun onStartListening() {
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        // Works from the lock screen too: the user unlocks, then the app opens.
        unlockAndRun { startActivityAndCollapse(pending) }
    }
}
