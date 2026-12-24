package com.nova.q20iglass.services

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.nova.q20iglass.MainApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Manifest receiver for ACL connect/disconnect only. On a Q20i connect it
 * optionally starts the connected-device monitor and shows the control popup
 * (or a notification when overlay permission is unavailable). Low Idle Activity
 * skips both background actions. No periodic work is scheduled here.
 */
class BtConnectReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val app = context.applicationContext as? MainApplication ?: return
        @Suppress("DEPRECATION")
        val device: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        val manager = app.container.bluetoothManager

        when (action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                if (device == null) return
                val pending = goAsync()
                app.container.appScope.launch {
                    try {
                        val settings = app.container.settingsRepository.settings.first()
                        if (settings.lowIdleActivity) return@launch
                        if (!manager.hasBluetoothPermission()) return@launch
                        if (!manager.isTargetDevice(device)) return@launch
                        manager.onAclConnected(device)
                        val serviceIntent = Intent(context, BluetoothMonitorService::class.java)
                        runCatching { ContextCompat.startForegroundService(context, serviceIntent) }
                        if (settings.connectionPopup) {
                            Q20iNotifications.maybeShowConnectPopup(context)
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }

            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                if (device == null) return
                if (manager.isTargetAddress(device.address)) {
                    manager.onAclDisconnected(device.address)
                }
            }
        }
    }
}
