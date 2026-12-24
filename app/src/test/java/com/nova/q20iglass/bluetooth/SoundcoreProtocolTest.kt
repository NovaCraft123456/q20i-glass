package com.nova.q20iglass.bluetooth

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SoundcoreProtocolTest {
    private fun ByteArray.hex(): String = joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    @Test
    fun `tx header and checksum follow supplied framing`() {
        val frame = SoundcoreProtocol.buildFrame(0x02, 0x03, byteArrayOf(0xAA.toByte(), 0xBB.toByte()))
        assertEquals("08 EE 00 00 00 02 03 02 00 AA BB", frame.copyOfRange(0, 11).hex())
        assertEquals(12, frame.size)
        val sum = frame.copyOfRange(0, 11).sumOf { it.toInt() and 0xFF } and 0xFF
        assertEquals(sum.toByte(), frame.last())
    }

    @Test
    fun `device info query has empty payload and known checksum`() {
        val frame = SoundcoreProtocol.deviceInfoQuery()
        assertEquals("08 EE 00 00 00 01 01 00 00 F8", frame.hex())
        assertEquals(10, frame.size)
    }

    @Test
    fun `payload length uses little endian two bytes`() {
        val payload = ByteArray(260) { (it and 0xFF).toByte() }
        val frame = SoundcoreProtocol.buildFrame(0x01, 0x02, payload)
        assertEquals(10 + 260, frame.size)
        assertEquals(0x04.toByte(), frame[7])
        assertEquals(0x01.toByte(), frame[8])
        assertEquals(SoundcoreProtocol.checksum(frame.copyOfRange(0, 269)), frame.last())
    }

    @Test
    fun `oversized payload is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            SoundcoreProtocol.buildFrame(0x01, 0x01, ByteArray(SoundcoreProtocol.MAX_PAYLOAD_LENGTH + 1))
        }
    }

    @Test
    fun `ambient command encodes wire code and options`() {
        val anc = SoundcoreProtocol.ambientModeCommand(AmbientMode.ANC)
        assertEquals("08 EE 00 00 00 06 81 07 00 00 50 01 00 00 00 03", anc.copyOfRange(0, 16).hex())
        assertEquals(17, anc.size)
        assertEquals(SoundcoreProtocol.checksum(anc.copyOfRange(0, 16)), anc.last())
        assertEquals(AmbientMode.ANC.code, anc[9])

        val normal = SoundcoreProtocol.ambientModeCommand(AmbientMode.NORMAL)
        assertEquals(AmbientMode.NORMAL.code, normal[9])

        val transparency = SoundcoreProtocol.ambientModeCommand(
            mode = AmbientMode.TRANSPARENCY,
            ancSubMode = 2,
            transparencySubMode = 1,
            windReduction = true
        )
        assertEquals(AmbientMode.TRANSPARENCY.code, transparency[9])
        assertEquals(0x21.toByte(), transparency[10])
        assertEquals(0x01.toByte(), transparency[13])
        assertEquals(SoundcoreProtocol.checksum(transparency.copyOfRange(0, 16)), transparency.last())
    }

    @Test
    fun `custom eq frame uses supplied eight band encoding`() {
        val bands = intArrayOf(-120, -60, 0, 60, 120, 135, 12, -1)
        val frame = SoundcoreProtocol.customEqCommand(bands)
        assertEquals(18, frame.size)
        assertEquals(SoundcoreProtocol.CATEGORY_CUSTOM_EQ, frame[5])
        assertEquals(SoundcoreProtocol.TYPE_CUSTOM_EQ, frame[6])
        assertEquals(8, frame[7].toInt())
        assertEquals(0, frame[8].toInt())
        val expectedPayload = byteArrayOf(0, 60, 120, 180.toByte(), 240.toByte(), 255.toByte(), 132.toByte(), 119)
        assertArrayEquals(expectedPayload, frame.copyOfRange(9, 17))
        assertEquals(SoundcoreProtocol.checksum(frame.copyOfRange(0, 17)), frame.last())
    }

    @Test
    fun `custom eq rejects wrong count and out of range bands`() {
        assertThrows(IllegalArgumentException::class.java) {
            SoundcoreProtocol.customEqCommand(intArrayOf(0, 0, 0))
        }
        assertThrows(IllegalArgumentException::class.java) {
            SoundcoreProtocol.customEqCommand(intArrayOf(0, 0, 0, 0, 0, 0, 0, 136))
        }
        assertThrows(IllegalArgumentException::class.java) {
            SoundcoreProtocol.customEqCommand(intArrayOf(0, 0, 0, 0, 0, 0, 0, -121))
        }
    }

    @Test
    fun `rx encoder uses rx header`() {
        val frame = SoundcoreProtocol.encodeRxFrame(0x06.toByte(), 0x81.toByte(), byteArrayOf(0x02))
        assertEquals("09 FF 00 00 01 06 81 01 00 02", frame.copyOfRange(0, 10).hex())
        assertEquals(11, frame.size)
        assertEquals(SoundcoreProtocol.checksum(frame.copyOfRange(0, 10)), frame.last())
    }
}
