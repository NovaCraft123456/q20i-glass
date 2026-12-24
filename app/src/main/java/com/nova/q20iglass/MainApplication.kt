package com.nova.q20iglass

import android.app.Application
import android.content.Context
import com.nova.q20iglass.bluetooth.Q20iBluetoothManager
import com.nova.q20iglass.data.SettingsRepository
import com.nova.q20iglass.services.Q20iNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MainApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Q20iNotifications.ensureChannels(this)
    }
}

/** Process-wide singletons; deliberately tiny to keep startup and idle work low. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val bluetoothManager: Q20iBluetoothManager =
        Q20iBluetoothManager(appContext, settingsRepository, appScope)
}
