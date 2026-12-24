package com.nova.q20iglass.bluetooth

/**
 * Soundcore RFCOMM frame builder.
 *
 * TX frame: 08 EE 00 00 00 | CAT | TYPE | LEN_L | LEN_H | PAYLOAD... | CHECKSUM
 * RX frame: 09 FF 00 00 01 | CAT | TYPE | LEN_L | LEN_H | PAYLOAD... | CHECKSUM
 * CHECKSUM = (sum of all preceding bytes) & 0xFF, total = 10 + payload length.
 *
 * Only command layouts explicitly supplied for this project live here. No
 * factory EQ preset byte arrays are invented or embedded.
 */
object SoundcoreProtocol {
    val TX_HEADER: ByteArray = byteArrayOf(0x08, 0xEE.toByte(), 0x00, 0x00, 0x00)
    val RX_HEADER: ByteArray = byteArrayOf(0x09, 0xFF.toByte(), 0x00, 0x00, 0x01)

    const val HEADER_LENGTH = 5
    const val FRAME_OVERHEAD = 10
    const val MAX_PAYLOAD_LENGTH = 4086
    const val MAX_FRAME_LENGTH = FRAME_OVERHEAD + MAX_PAYLOAD_LENGTH

    const val CATEGORY_DEVICE_INFO: Byte = 0x01
    const val TYPE_DEVICE_INFO: Byte = 0x01
    const val CATEGORY_CUSTOM_EQ: Byte = 0x03
    val TYPE_CUSTOM_EQ: Byte = 0x87.toByte()
    const val CATEGORY_AMBIENT: Byte = 0x06
    val TYPE_AMBIENT: Byte = 0x81.toByte()

    fun checksum(frameWithoutChecksum: ByteArray): Byte {
        val sum = frameWithoutChecksum.fold(0) { acc, b -> acc + (b.toInt() and 0xFF) }
        return (sum and 0xFF).toByte()
    }

    fun buildFrame(category: Byte, type: Byte, payload: ByteArray = ByteArray(0)): ByteArray {
        val len = payload.size
        require(len <= MAX_PAYLOAD_LENGTH) { "Payload too large: $len bytes" }
        val lenLow = (len and 0xFF).toByte()
        val lenHigh = ((len ushr 8) and 0xFF).toByte()
        val body = ByteArray(5 + 1 + 1 + 2 + len)
        TX_HEADER.copyInto(body, 0)
        body[5] = category
        body[6] = type
        body[7] = lenLow
        body[8] = lenHigh
        payload.copyInto(body, 9)
        return body + checksum(body)
    }

    fun deviceInfoQuery(): ByteArray =
        buildFrame(CATEGORY_DEVICE_INFO, TYPE_DEVICE_INFO, ByteArray(0))

    fun ambientModeCommand(
        mode: AmbientMode,
        ancSubMode: Int = 5,
        transparencySubMode: Int = 0,
        windReduction: Boolean = false
    ): ByteArray {
        val sceneByte = (((ancSubMode and 0x0F) shl 4) or (transparencySubMode and 0x0F)).toByte()
        val windByte: Byte = if (windReduction) 0x01 else 0x00
        val payload = byteArrayOf(mode.code, sceneByte, 0x01, 0x00, windByte, 0x00, 0x03)
        return buildFrame(CATEGORY_AMBIENT, TYPE_AMBIENT, payload)
    }

    /**
     * Builds the supplied 8-band custom EQ write frame. Q20i Glass does not send
     * this automatically: hardware acknowledgement of this command is unverified.
     */
    fun customEqCommand(bandsDb: IntArray): ByteArray {
        require(bandsDb.size == 8) { "Soundcore 8-band EQ requires exactly 8 values" }
        require(bandsDb.all { it in -120..135 }) { "EQ band values must be in -120..135" }
        val payload = ByteArray(8) { i -> ((bandsDb[i] + 120) and 0xFF).toByte() }
        return buildFrame(CATEGORY_CUSTOM_EQ, TYPE_CUSTOM_EQ, payload)
    }

    /** Re-encodes a parsed response for diagnostics only (not sent to the headset). */
    fun encodeRxFrame(category: Byte, type: Byte, payload: ByteArray): ByteArray {
        val len = payload.size
        val body = ByteArray(RX_HEADER.size + 4 + len)
        RX_HEADER.copyInto(body, 0)
        body[5] = category
        body[6] = type
        body[7] = (len and 0xFF).toByte()
        body[8] = ((len ushr 8) and 0xFF).toByte()
        payload.copyInto(body, 9)
        return body + checksum(body)
    }

    fun toHex(bytes: ByteArray): String =
        bytes.joinToString(separator = " ") { "%02X".format(it.toInt() and 0xFF) }
}
