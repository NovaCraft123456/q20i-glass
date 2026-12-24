package com.nova.q20iglass.services

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.nova.q20iglass.MainApplication
import com.nova.q20iglass.R

/** Quick Settings tile: reflects link state and opens the glass popup on tap. */
class Q20iTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                startActivityAndCollapse(Q20iNotifications.popupPendingIntent(this))
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                startActivityAndCollapse(Q20iNotifications.popupIntent(this))
            }
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val app = application as? MainApplication
        val connected = app?.container?.bluetoothManager?.state?.value?.isConnected == true
        tile.state = if (connected) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.qs_tile_label)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            tile.subtitle = if (connected) getString(R.string.connected) else getString(R.string.disconnected)
        }
        tile.updateTile()
    }
}
