package com.nova.q20iglass.bluetooth

import java.io.ByteArrayOutputStream

data class ParsedSoundcoreFrame(
    val category: Byte,
    val type: Byte,
    val payload: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParsedSoundcoreFrame) return false
        return category == other.category && type == other.type && payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = category.hashCode()
        result = 31 * result + type.hashCode()
        result = 31 * result + payload.contentHashCode()
        return result
    }
}

/**
 * Incremental RX frame parser. Handles partial reads, coalesced frames, garbage
 * bytes, bad checksums and an incomplete trailing frame that must be preserved
 * until the next feed().
 */
class SoundcoreFrameParser {
    private val buffer = ByteArrayOutputStream()

    @Synchronized
    fun feed(chunk: ByteArray, offset: Int = 0, length: Int = chunk.size - offset): List<ParsedSoundcoreFrame> {
        require(offset >= 0 && length >= 0 && offset + length <= chunk.size) { "Invalid chunk slice" }
        if (length == 0) return emptyList()
        buffer.write(chunk, offset, length)
        val data = buffer.toByteArray()
        val results = mutableListOf<ParsedSoundcoreFrame>()
        var i = 0

        while (i + SoundcoreProtocol.FRAME_OVERHEAD <= data.size) {
            if (!matchesRxHeader(data, i)) {
                i++
                continue
            }
            val payloadLen = (data[i + 7].toInt() and 0xFF) or ((data[i + 8].toInt() and 0xFF) shl 8)
            val totalLen = SoundcoreProtocol.FRAME_OVERHEAD + payloadLen
            if (payloadLen > SoundcoreProtocol.MAX_PAYLOAD_LENGTH || totalLen > SoundcoreProtocol.MAX_FRAME_LENGTH) {
                // Cannot be a valid frame with this header; resynchronise after it.
                i++
                continue
            }
            if (i + totalLen > data.size) {
                // Incomplete trailing frame. Preserve from the header onward.
                break
            }
            val frame = data.copyOfRange(i, i + totalLen)
            val expectedChk = SoundcoreProtocol.checksum(frame.copyOfRange(0, totalLen - 1))
            if (frame[totalLen - 1] == expectedChk) {
                results.add(
                    ParsedSoundcoreFrame(
                        category = frame[5],
                        type = frame[6],
                        payload = frame.copyOfRange(9, totalLen - 1)
                    )
                )
                i += totalLen
            } else {
                // False header or corrupt frame: skip one byte and keep scanning.
                i++
            }
        }

        buffer.reset()
        if (i < data.size) {
            buffer.write(data, i, data.size - i)
        }
        return results
    }

    @Synchronized
    fun reset() {
        buffer.reset()
    }

    /** Number of bytes currently retained for a possibly incomplete frame. */
    @Synchronized
    fun pendingByteCount(): Int = buffer.size()

    private fun matchesRxHeader(data: ByteArray, offset: Int): Boolean {
        val h = SoundcoreProtocol.RX_HEADER
        for (k in h.indices) {
            if (data[offset + k] != h[k]) return false
        }
        return true
    }
}
