package com.nova.q20iglass.bluetooth

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.nova.q20iglass.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Event-driven coordinator between Android Bluetooth, the RFCOMM link and UI.
 * Nothing in this class polls: refreshes happen on UI resume, ACL broadcasts,
 * service start and explicit mode requests only.
 */
class Q20iBluetoothManager(
    context: Context,
    @Suppress("unused") private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val systemManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
    private val adapter: BluetoothAdapter? get() = systemManager?.adapter
    private val connection = Q20iConnection(appContext)
    private val _state = MutableStateFlow(DeviceState())
    val state: StateFlow<DeviceState> = _state.asStateFlow()

    private var confirmJob: Job? = null

    init {
        scope.launch { connection.events.collect(::handleEvent) }
    }

    fun hasBluetoothPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    fun isTargetName(name: String?): Boolean {
        val normalized = name?.lowercase(Locale.ROOT) ?: return false
        return normalized.contains("q20i") ||
            (normalized.contains("soundcore") && normalized.contains("q20"))
    }

    fun isTargetDevice(device: BluetoothDevice): Boolean {
        if (!hasBluetoothPermission()) return false
        val names = listOfNotNull(
            runCatching { device.name }.getOrNull(),
            runCatching { device.alias }.getOrNull()
        )
        return names.any(::isTargetName)
    }

    fun isTargetAddress(address: String?): Boolean {
        if (address == null) return false
        return _state.value.address == address || findBondedTarget()?.address == address
    }

    fun isAudioProfileConnected(device: BluetoothDevice): Boolean {
        if (!hasBluetoothPermission()) return false
        val btManager = systemManager ?: return false
        return runCatching {
            val connected = buildSet {
                addAll(btManager.getConnectedDevices(BluetoothProfile.A2DP).map { it.address })
                addAll(btManager.getConnectedDevices(BluetoothProfile.HEADSET).map { it.address })
            }
            connected.contains(device.address)
        }.getOrDefault(false)
    }

    /** Called when the popup resumes or the monitor service starts. */
    fun refreshConnection() {
        if (!hasBluetoothPermission()) {
            dropConnection("Bluetooth permission required.", phase = ConnectionPhase.PERMISSION_REQUIRED)
            _state.update {
                it.copy(
                    statusMessage = "Bluetooth permission is required to talk to the Q20i.",
                    targetBonded = false
                )
            }
            return
        }
        val bluetoothAdapter = adapter
        if (bluetoothAdapter == null) {
            dropConnection("Bluetooth is not available on this device.", phase = ConnectionPhase.FAILED)
            return
        }
        val bondedTarget = findBondedTarget()
        if (!bluetoothAdapter.isEnabled) {
            dropConnection("Bluetooth is off.", phase = ConnectionPhase.DISCONNECTED, keepTarget = bondedTarget)
            _state.update {
                it.copy(
                    statusMessage = "Bluetooth is off. Turn it on and connect your Q20i.",
                    targetBonded = bondedTarget != null
                )
            }
            return
        }
        if (bondedTarget == null) {
            dropConnection("No paired Soundcore Q20i found.", phase = ConnectionPhase.TARGET_NOT_FOUND)
            _state.update {
                it.copy(
                    deviceName = DEFAULT_NAME,
                    address = null,
                    targetBonded = false,
                    statusMessage = "No paired Soundcore Q20i found. Pair it in Bluetooth settings first."
                )
            }
            return
        }
        val current = _state.value
        if (current.address == bondedTarget.address &&
            (current.phase == ConnectionPhase.CONNECTING || current.phase == ConnectionPhase.CONNECTED)
        ) {
            // Link is already open or opening; no polling/reconnect needed.
            return
        }
        connectToDevice(bondedTarget)
    }

    fun onAclConnected(device: BluetoothDevice) {
        if (!hasBluetoothPermission() || !isTargetDevice(device)) return
        val current = _state.value
        if (current.address == device.address &&
            (current.phase == ConnectionPhase.CONNECTING || current.phase == ConnectionPhase.CONNECTED)
        ) return
        connectToDevice(device)
    }

    fun onAclDisconnected(address: String) {
        val current = _state.value
        if (current.address != address) return
        confirmJob?.cancel()
        connection.disconnect("Q20i disconnected.")
        _state.update {
            it.copy(
                isConnected = false,
                phase = ConnectionPhase.DISCONNECTED,
                confirmedMode = null,
                requestedMode = null,
                commandState = ConfirmationState.IDLE,
                batteryPercent = null,
                estimatedMinutesRemaining = null,
                sdpUuids = emptyList(),
                statusMessage = "Q20i disconnected."
            )
        }
    }

    fun connectToDevice(device: BluetoothDevice) {
        if (!hasBluetoothPermission()) {
            _state.update {
                it.copy(
                    isConnected = false,
                    phase = ConnectionPhase.PERMISSION_REQUIRED,
                    statusMessage = "Bluetooth permission is required to talk to the Q20i."
                )
            }
            return
        }
        val name = listOfNotNull(
            runCatching { device.name }.getOrNull(),
            runCatching { device.alias }.getOrNull()
        ).firstOrNull { !it.isNullOrBlank() } ?: DEFAULT_NAME
        confirmJob?.cancel()
        _state.update {
            it.copy(
                isConnected = false,
                deviceName = name,
                address = device.address,
                targetBonded = true,
                batteryPercent = null,
                estimatedMinutesRemaining = null,
                confirmedMode = null,
                requestedMode = null,
                commandState = ConfirmationState.IDLE,
                lastRawResponseHex = null,
                firmwareInfo = null,
                sdpUuids = emptyList(),
                phase = ConnectionPhase.CONNECTING,
                statusMessage = "Opening RFCOMM link…"
            )
        }
        connection.connect(device)
    }

    fun requestAmbientMode(mode: AmbientMode) {
        val snapshot = _state.value
        if (!snapshot.isConnected) {
            _state.update {
                it.copy(
                    requestedMode = it.confirmedMode,
                    commandState = ConfirmationState.FAILED,
                    statusMessage = "Not connected — ${mode.label} was not sent."
                )
            }
            return
        }
        if (snapshot.commandState == ConfirmationState.CONFIRMED && snapshot.confirmedMode == mode) return
        confirmJob?.cancel()
        _state.update {
            it.copy(
                requestedMode = mode,
                commandState = ConfirmationState.PENDING,
                statusMessage = "Requesting ${mode.label}…"
            )
        }
        scope.launch {
            val sent = connection.writeFrame(SoundcoreProtocol.ambientModeCommand(mode))
            if (!sent) {
                _state.update { st ->
                    if (st.requestedMode == mode && st.commandState == ConfirmationState.PENDING) {
                        st.copy(
                            requestedMode = st.confirmedMode,
                            commandState = ConfirmationState.FAILED,
                            statusMessage = "${mode.label} was not sent: the RFCOMM link is unavailable."
                        )
                    } else st
                }
                return@launch
            }
            confirmJob = scope.launch {
                delay(CONFIRM_TIMEOUT_MS)
                _state.update { st ->
                    if (st.requestedMode == mode && st.commandState == ConfirmationState.PENDING) {
                        st.copy(
                            requestedMode = st.confirmedMode,
                            commandState = ConfirmationState.FAILED,
                            statusMessage = "${mode.label} not confirmed — no matching reply within 3 s."
                        )
                    } else st
                }
            }
        }
    }

    /** Low Idle Activity closes an on-demand link once the popup goes away. */
    fun onPopupClosed(lowIdleActivity: Boolean) {
        if (!lowIdleActivity) return
        val current = _state.value
        if (current.phase == ConnectionPhase.CONNECTED || current.phase == ConnectionPhase.CONNECTING) {
            confirmJob?.cancel()
            connection.disconnect("Popup closed (Low Idle Activity).")
        }
    }

    private fun handleEvent(event: Q20iConnectionEvent) {
        when (event) {
            is Q20iConnectionEvent.Connecting -> {
                if (_state.value.address != event.address) return
                _state.update {
                    it.copy(
                        deviceName = event.name,
                        address = event.address,
                        phase = ConnectionPhase.CONNECTING,
                        isConnected = false
                    )
                }
            }

            is Q20iConnectionEvent.Connected -> {
                if (_state.value.address != null && _state.value.address != event.address) return
                confirmJob?.cancel()
                _state.update {
                    it.copy(
                        isConnected = true,
                        deviceName = event.name,
                        address = event.address,
                        targetBonded = true,
                        sdpUuids = event.sdpUuids,
                        phase = ConnectionPhase.CONNECTED,
                        commandState = ConfirmationState.IDLE,
                        statusMessage = "Link open. Requesting device info…"
                    )
                }
                scope.launch {
                    val sent = connection.writeFrame(SoundcoreProtocol.deviceInfoQuery())
                    _state.update { st ->
                        if (st.isConnected && st.address == event.address) {
                            st.copy(
                                statusMessage = if (sent) {
                                    "Link open. Tap or drag the ambient control to send a command."
                                } else {
                                    "Link open, but the device-info query could not be sent."
                                }
                            )
                        } else st
                    }
                }
            }

            is Q20iConnectionEvent.Disconnected -> {
                val current = _state.value
                if (event.address != null && current.address != null && event.address != current.address) return
                // A deliberate permission/target drop already set a more specific phase.
                if (current.phase == ConnectionPhase.PERMISSION_REQUIRED ||
                    current.phase == ConnectionPhase.TARGET_NOT_FOUND
                ) return
                confirmJob?.cancel()
                _state.update {
                    it.copy(
                        isConnected = false,
                        phase = ConnectionPhase.DISCONNECTED,
                        confirmedMode = null,
                        requestedMode = null,
                        commandState = ConfirmationState.IDLE,
                        batteryPercent = null,
                        estimatedMinutesRemaining = null,
                        sdpUuids = emptyList(),
                        statusMessage = event.reason
                    )
                }
            }

            is Q20iConnectionEvent.ConnectionFailed -> {
                if (_state.value.address != null && _state.value.address != event.address) return
                confirmJob?.cancel()
                _state.update {
                    it.copy(
                        isConnected = false,
                        phase = ConnectionPhase.FAILED,
                        confirmedMode = null,
                        requestedMode = null,
                        commandState = ConfirmationState.IDLE,
                        batteryPercent = null,
                        estimatedMinutesRemaining = null,
                        sdpUuids = emptyList(),
                        statusMessage = event.message
                    )
                }
            }

            is Q20iConnectionEvent.FrameReceived -> handleFrame(event)
        }
    }

    private fun handleFrame(event: Q20iConnectionEvent.FrameReceived) {
        val frame = event.frame
        _state.update { it.copy(lastRawResponseHex = event.rawHex) }
        if (frame.category != SoundcoreProtocol.CATEGORY_AMBIENT || frame.payload.isEmpty()) return
        val reported = AmbientMode.fromCode(frame.payload[0]) ?: return
        val pending = _state.value.commandState == ConfirmationState.PENDING
        val requested = _state.value.requestedMode
        if (pending && requested != null) {
            confirmJob?.cancel()
            if (reported == requested) {
                _state.update {
                    it.copy(
                        confirmedMode = reported,
                        requestedMode = reported,
                        commandState = ConfirmationState.CONFIRMED,
                        statusMessage = "${reported.label} confirmed by Q20i."
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        confirmedMode = reported,
                        requestedMode = reported,
                        commandState = ConfirmationState.FAILED,
                        statusMessage = "Q20i reported ${reported.label}; ${requested.label} was not confirmed."
                    )
                }
            }
        } else {
            _state.update {
                it.copy(
                    confirmedMode = reported,
                    requestedMode = reported,
                    commandState = ConfirmationState.CONFIRMED,
                    statusMessage = "${reported.label} reported by Q20i."
                )
            }
        }
    }

    private fun dropConnection(
        reason: String,
        phase: ConnectionPhase,
        keepTarget: BluetoothDevice? = null
    ) {
        confirmJob?.cancel()
        val current = _state.value
        if (current.phase == ConnectionPhase.CONNECTED || current.phase == ConnectionPhase.CONNECTING) {
            connection.disconnect(reason)
        }
        _state.update {
            it.copy(
                isConnected = false,
                phase = phase,
                confirmedMode = null,
                requestedMode = null,
                commandState = ConfirmationState.IDLE,
                batteryPercent = null,
                estimatedMinutesRemaining = null,
                sdpUuids = emptyList(),
                address = keepTarget?.address ?: it.address,
                deviceName = keepTarget?.let { device ->
                    runCatching { device.name }.getOrNull()
                } ?: it.deviceName,
                targetBonded = keepTarget != null || it.targetBonded,
                statusMessage = reason
            )
        }
    }

    private fun findBondedTarget(): BluetoothDevice? {
        if (!hasBluetoothPermission()) return null
        val devices = runCatching { adapter?.bondedDevices?.toList() }.getOrNull().orEmpty()
        return devices.firstOrNull { isTargetDevice(it) }
    }

    companion object {
        const val DEFAULT_NAME = "Anker Soundcore Q20i"
        const val CONFIRM_TIMEOUT_MS = 3000L
    }
}
