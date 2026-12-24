package com.nova.q20iglass.services

import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import com.nova.q20iglass.MainApplication
import com.nova.q20iglass.R
import com.nova.q20iglass.bluetooth.ConnectionPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Foreground connected-device service. It is started by BtConnectReceiver only
 * when the Q20i connects and Low Idle Activity is off. No polling occurs; the
 * service observes the shared DeviceState and stops itself after the link ends.
 */
class BluetoothMonitorService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app: MainApplication get() = application as MainApplication
    private val manager get() = app.container.bluetoothManager
    private var stopJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Q20iNotifications.ensureChannels(this)
        observeState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notification = Q20iNotifications.monitorNotification(
            this,
            getString(R.string.app_name),
            "Starting Q20i link…"
        )
        try {
            startForeground(NOTIFICATION_ID, notification)
        } catch (error: Exception) {
            // Missing runtime Bluetooth permission or an OS background-start restriction.
            stopSelf()
            return START_NOT_STICKY
        }
        manager.refreshConnection()
        return START_NOT_STICKY
    }

    private fun observeState() {
        serviceScope.launch {
            manager.state.collect { state ->
                val title = when {
                    state.isConnected -> getString(R.string.monitor_notification_title)
                    state.phase == ConnectionPhase.CONNECTING -> "Linking Q20i…"
                    else -> getString(R.string.app_name)
                }
                val text = when {
                    state.isConnected -> state.statusMessage ?: getString(R.string.connected)
                    state.phase == ConnectionPhase.CONNECTING -> "Opening RFCOMM link"
                    else -> state.statusMessage ?: "Idle"
                }
                runCatching {
                    NotificationManagerCompat.from(this@BluetoothMonitorService)
                        .notify(NOTIFICATION_ID, Q20iNotifications.monitorNotification(this@BluetoothMonitorService, title, text))
                }
                if (state.isConnected || state.phase == ConnectionPhase.CONNECTING) {
                    stopJob?.cancel()
                    stopJob = null
                } else if (stopJob?.isActive != true) {
                    stopJob = serviceScope.launch {
                        delay(STOP_DELAY_MS)
                        val now = manager.state.value
                        if (!now.isConnected && now.phase != ConnectionPhase.CONNECTING) {
                            stopSelf()
                        }
                    }
                }
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!manager.state.value.isConnected) stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.nova.q20iglass.action.STOP_MONITOR"
        const val NOTIFICATION_ID = 2001
        private const val STOP_DELAY_MS = 4500L
    }
}
