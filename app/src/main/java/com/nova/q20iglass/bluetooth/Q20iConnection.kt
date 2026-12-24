package com.nova.q20iglass.bluetooth

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

sealed interface Q20iConnectionEvent {
    data class Connecting(val address: String, val name: String) : Q20iConnectionEvent
    data class Connected(
        val address: String,
        val name: String,
        val sdpUuids: List<String>
    ) : Q20iConnectionEvent

    data class Disconnected(val address: String?, val reason: String) : Q20iConnectionEvent
    data class ConnectionFailed(val address: String, val message: String) : Q20iConnectionEvent
    data class FrameReceived(
        val frame: ParsedSoundcoreFrame,
        val rawHex: String
    ) : Q20iConnectionEvent
}

/**
 * Owns one classic Bluetooth RFCOMM link to a bonded Q20i.
 *
 * Channel selection is delegated to Android's SDP client through
 * createRfcommSocketToServiceRecord(SPP_UUID). No hard-coded RFCOMM channel is
 * assumed; SDP UUIDs are requested first and included in diagnostics/events.
 */
class Q20iConnection(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val parser = SoundcoreFrameParser()
    private val writeMutex = Mutex()
    private val lock = Any()

    private val _events = MutableSharedFlow<Q20iConnectionEvent>(
        replay = 0,
        extraBufferCapacity = 64
    )
    val events: SharedFlow<Q20iConnectionEvent> = _events.asSharedFlow()

    @Volatile
    private var activeSocket: BluetoothSocket? = null
    @Volatile
    private var activeAddress: String? = null
    @Volatile
    private var outputStream: OutputStream? = null
    @Volatile
    private var intentionalClose = false
    private var generation = 0
    private var connectJob: Job? = null
    private var readJob: Job? = null

    fun connect(device: BluetoothDevice, sdpTimeoutMs: Long = 3500L) {
        val address = device.address
        val name = safeName(device)
        val myGeneration: Int
        synchronized(lock) {
            generation++
            myGeneration = generation
            cancelJobsLocked(closeSocket = true)
            intentionalClose = false
            activeAddress = address
            parser.reset()
        }
        emit(Q20iConnectionEvent.Connecting(address, name))
        connectJob = scope.launch {
            var socket: BluetoothSocket? = null
            try {
                val uuids = discoverServices(device, sdpTimeoutMs)
                if (!isCurrent(myGeneration)) return@launch
                emit(Q20iConnectionEvent.Connecting(address, name))
                socket = openRfcomm(device)
                if (socket == null) {
                    failIfCurrent(
                        myGeneration,
                        address,
                        "Could not open an RFCOMM link. Make sure the Q20i is on and nearby. SDP services: ${uuids.size}."
                    )
                    return@launch
                }
                val out = runCatching { socket.outputStream }.getOrNull()
                if (out == null) {
                    runCatching { socket.close() }
                    failIfCurrent(myGeneration, address, "RFCOMM socket opened without an output stream.")
                    return@launch
                }
                synchronized(lock) {
                    if (intentionalClose || generation != myGeneration) {
                        runCatching { socket.close() }
                        return@launch
                    }
                    activeSocket = socket
                    outputStream = out
                }
                emit(Q20iConnectionEvent.Connected(address, name, uuids))
                startReadLoop(socket, address, myGeneration)
            } catch (cancel: CancellationException) {
                runCatching { socket?.close() }
                throw cancel
            } catch (error: Exception) {
                runCatching { socket?.close() }
                val mapped = if (error is SecurityException) {
                    "Bluetooth permission was denied while opening the RFCOMM link."
                } else {
                    "RFCOMM link failed: ${error.message ?: error.javaClass.simpleName}"
                }
                failIfCurrent(myGeneration, address, mapped)
            }
        }
    }

    /** Writes one complete frame. Returns false when the link is gone. */
    suspend fun writeFrame(frame: ByteArray): Boolean = writeMutex.withLock {
        val out: OutputStream?
        val socket: BluetoothSocket?
        val gen: Int
        synchronized(lock) {
            out = outputStream
            socket = activeSocket
            gen = generation
        }
        if (out == null || socket == null || !socket.isConnected) return false
        try {
            withContext(Dispatchers.IO) {
                out.write(frame)
                out.flush()
            }
            true
        } catch (error: IOException) {
            closeInternal(
                address = activeAddress,
                reason = "RFCOMM write failed: ${error.message ?: "I/O error"}",
                expectedGeneration = gen,
                fromReadLoop = false
            )
            false
        } catch (error: SecurityException) {
            false
        }
    }

    fun disconnect(reason: String = "Disconnected") {
        val address: String?
        synchronized(lock) {
            address = activeAddress
            intentionalClose = true
            generation++
            cancelJobsLocked(closeSocket = true)
            activeAddress = null
        }
        if (address != null) emit(Q20iConnectionEvent.Disconnected(address, reason))
    }

    fun close() {
        synchronized(lock) {
            intentionalClose = true
            generation++
            cancelJobsLocked(closeSocket = true)
            activeAddress = null
        }
        scope.cancel()
    }

    private fun isCurrent(expectedGeneration: Int): Boolean = synchronized(lock) {
        !intentionalClose && generation == expectedGeneration
    }

    private fun failIfCurrent(expectedGeneration: Int, address: String, message: String) {
        val shouldEmit = synchronized(lock) {
            if (generation != expectedGeneration || intentionalClose) {
                false
            } else {
                activeAddress = null
                true
            }
        }
        if (shouldEmit) emit(Q20iConnectionEvent.ConnectionFailed(address, message))
    }

    private suspend fun discoverServices(device: BluetoothDevice, timeoutMs: Long): List<String> {
        val existing = runCatching { device.uuids?.map { it.uuid.toString() } ?: emptyList() }.getOrDefault(emptyList())
        val fetched = runCatching { device.fetchUuidsWithSdp() }.getOrDefault(false)
        if (!fetched) return existing

        val done = CompletableDeferred<Unit>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != BluetoothDevice.ACTION_UUID) return
                @Suppress("DEPRECATION")
                val extra: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                if (extra?.address == device.address) done.complete(Unit)
            }
        }
        val filter = IntentFilter(BluetoothDevice.ACTION_UUID)
        val registered = runCatching {
            ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }.isSuccess
        try {
            if (registered) withTimeoutOrNull(timeoutMs) { done.await() }
        } finally {
            if (registered) runCatching { appContext.unregisterReceiver(receiver) }
        }
        val refreshed = runCatching { device.uuids?.map { it.uuid.toString() } ?: emptyList() }.getOrDefault(emptyList())
        return if (refreshed.isNotEmpty()) refreshed else existing
    }

    private suspend fun openRfcomm(device: BluetoothDevice): BluetoothSocket? {
        val secure = runCatching { device.createRfcommSocketToServiceRecord(SPP_UUID) }.getOrNull()
        if (secure != null && connectWithTimeout(secure, 7000L)) return secure
        runCatching { secure?.close() }
        val insecure = runCatching { device.createInsecureRfcommSocketToServiceRecord(SPP_UUID) }.getOrNull()
        if (insecure != null && connectWithTimeout(insecure, 7000L)) return insecure
        runCatching { insecure?.close() }
        return null
    }

    private suspend fun connectWithTimeout(socket: BluetoothSocket, timeoutMs: Long): Boolean = coroutineScope {
        val attempt = async(Dispatchers.IO) {
            try {
                socket.connect()
                true
            } catch (error: Exception) {
                false
            }
        }
        val connected = withTimeoutOrNull(timeoutMs) { attempt.await() } ?: false
        if (!connected) {
            runCatching { socket.close() }
            attempt.cancel()
        }
        connected && socket.isConnected
    }

    private fun startReadLoop(socket: BluetoothSocket, address: String, expectedGeneration: Int) {
        readJob = scope.launch {
            var reason = "Q20i link closed."
            try {
                val input = socket.inputStream
                val buffer = ByteArray(512)
                while (isActive && socket.isConnected) {
                    val read = input.read(buffer)
                    if (read < 0) {
                        reason = "Headset closed the RFCOMM link."
                        break
                    }
                    if (read == 0) continue
                    val frames = parser.feed(buffer, 0, read)
                    for (frame in frames) {
                        val raw = SoundcoreProtocol.encodeRxFrame(frame.category, frame.type, frame.payload)
                        emit(Q20iConnectionEvent.FrameReceived(frame, SoundcoreProtocol.toHex(raw)))
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                reason = "RFCOMM read failed: ${error.message ?: error.javaClass.simpleName}"
            } finally {
                closeInternal(
                    address = address,
                    reason = reason,
                    expectedGeneration = expectedGeneration,
                    fromReadLoop = true
                )
            }
        }
    }

    private fun closeInternal(
        address: String?,
        reason: String,
        expectedGeneration: Int,
        fromReadLoop: Boolean
    ) {
        val shouldEmit: Boolean
        synchronized(lock) {
            if (generation != expectedGeneration) return
            val socket = activeSocket
            activeSocket = null
            outputStream = null
            if (fromReadLoop) {
                runCatching { socket?.close() }
            } else {
                cancelJobsLocked(closeSocket = true)
            }
            shouldEmit = !intentionalClose && address != null
            if (shouldEmit) activeAddress = null
        }
        if (shouldEmit) emit(Q20iConnectionEvent.Disconnected(address, reason))
    }

    private fun cancelJobsLocked(closeSocket: Boolean) {
        val socket = activeSocket
        if (readJob?.isActive == true && closeSocket) {
            // Closing the socket unblocks InputStream.read on Android.
            runCatching { socket?.close() }
        }
        connectJob?.cancel()
        readJob?.cancel()
        connectJob = null
        readJob = null
        if (closeSocket) {
            runCatching { socket?.close() }
            activeSocket = null
            outputStream = null
        }
    }

    private fun emit(event: Q20iConnectionEvent) {
        _events.tryEmit(event)
    }

    private fun safeName(device: BluetoothDevice): String =
        runCatching { device.name }.getOrNull().orEmpty().ifBlank { "Anker Soundcore Q20i" }

    private companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
