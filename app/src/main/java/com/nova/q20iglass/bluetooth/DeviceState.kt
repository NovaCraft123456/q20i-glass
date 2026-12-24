package com.nova.q20iglass.bluetooth

/**
 * Wire codes follow the supplied Soundcore RFCOMM framing notes.
 * The UI order is deliberately different from the wire-code order:
 * ANC (0), Normal (1), Transparency (2) from left to right.
 */
enum class AmbientMode(val code: Byte, val label: String) {
    ANC(0x00, "ANC"),
    TRANSPARENCY(0x01, "Transparency"),
    NORMAL(0x02, "Normal");

    /** Position on the three-stop UI scrubber. */
    val scrubIndex: Int
        get() = when (this) {
            ANC -> 0
            NORMAL -> 1
            TRANSPARENCY -> 2
        }

    companion object {
        val SCRUB_ORDER: List<AmbientMode> = listOf(ANC, NORMAL, TRANSPARENCY)

        fun fromCode(code: Byte): AmbientMode? = entries.firstOrNull { it.code == code }

        fun fromScrubIndex(index: Int): AmbientMode =
            SCRUB_ORDER[index.coerceIn(0, SCRUB_ORDER.lastIndex)]
    }
}

enum class ConfirmationState { IDLE, PENDING, CONFIRMED, FAILED }

enum class ConnectionPhase {
    DISCONNECTED,
    PERMISSION_REQUIRED,
    TARGET_NOT_FOUND,
    CONNECTING,
    CONNECTED,
    FAILED
}

data class DeviceState(
    val isConnected: Boolean = false,
    val deviceName: String = "Anker Soundcore Q20i",
    val address: String? = null,
    val batteryPercent: Int? = null,
    val estimatedMinutesRemaining: Int? = null,
    val confirmedMode: AmbientMode? = null,
    val requestedMode: AmbientMode? = null,
    val commandState: ConfirmationState = ConfirmationState.IDLE,
    val lastRawResponseHex: String? = null,
    val firmwareInfo: String? = null,
    val statusMessage: String? = null,
    val phase: ConnectionPhase = ConnectionPhase.DISCONNECTED,
    val targetBonded: Boolean = false,
    /** UUIDs reported by SDP for the selected Q20i. Null until queried. */
    val sdpUuids: List<String> = emptyList()
)
