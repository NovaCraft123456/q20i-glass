package com.nova.q20iglass.bluetooth

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundcoreFrameParserTest {
    private fun rx(category: Int, type: Int, vararg payload: Int): ByteArray =
        SoundcoreProtocol.encodeRxFrame(
            category.toByte(),
            type.toByte(),
            ByteArray(payload.size) { payload[it].toByte() }
        )

    @Test
    fun `parses frame delivered one byte at a time`() {
        val parser = SoundcoreFrameParser()
        val frame = rx(0x06, 0x81, 0x02)
        val out = mutableListOf<ParsedSoundcoreFrame>()
        for (byte in frame) {
            out += parser.feed(byteArrayOf(byte))
        }
        assertEquals(1, out.size)
        assertEquals(0x06.toByte(), out[0].category)
        assertEquals(0x81.toByte(), out[0].type)
        assertArrayEquals(byteArrayOf(0x02), out[0].payload)
        assertEquals(0, parser.pendingByteCount())
    }

    @Test
    fun `parses frame split in three byte chunks`() {
        val parser = SoundcoreFrameParser()
        val frame = rx(0x06, 0x81, 0x00, 0x50, 0x01)
        val out = mutableListOf<ParsedSoundcoreFrame>()
        var index = 0
        while (index < frame.size) {
            val end = minOf(index + 3, frame.size)
            out += parser.feed(frame, index, end - index)
            index = end
        }
        assertEquals(1, out.size)
        assertArrayEquals(byteArrayOf(0x00, 0x50, 0x01), out[0].payload)
    }

    @Test
    fun `parses multiple coalesced frames with garbage between them`() {
        val parser = SoundcoreFrameParser()
        val a = rx(0x06, 0x81, 0x00)
        val b = rx(0x06, 0x81, 0x02, 0x51)
        val c = rx(0x01, 0x02, 0x10, 0x20, 0x30)
        val garbage = byteArrayOf(0x00, 0x7F, 0x09, 0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77, 0x12)
        val buffer = byteArrayOf(0x55, 0x66) + a + garbage + b + byteArrayOf(0x09, 0xFF.toByte()) + c
        val out = parser.feed(buffer)
        assertEquals(3, out.size)
        assertArrayEquals(byteArrayOf(0x00), out[0].payload)
        assertArrayEquals(byteArrayOf(0x02, 0x51), out[1].payload)
        assertArrayEquals(byteArrayOf(0x10, 0x20, 0x30), out[2].payload)
        assertEquals(0, parser.pendingByteCount())
    }

    @Test
    fun `skips bad checksum frame and recovers next valid frame`() {
        val parser = SoundcoreFrameParser()
        val bad = rx(0x06, 0x81, 0x02)
        bad[bad.lastIndex] = (bad.last().toInt() xor 0x40).toByte()
        val good = rx(0x06, 0x81, 0x01)
        val out = parser.feed(bad + good)
        assertEquals(1, out.size)
        assertArrayEquals(byteArrayOf(0x01), out.first().payload)
        assertEquals(0, parser.pendingByteCount())
    }

    @Test
    fun `preserves trailing incomplete frame across feeds`() {
        val parser = SoundcoreFrameParser()
        val frame = rx(0x06, 0x81, 0x02)
        val first = parser.feed(frame.copyOfRange(0, 5))
        assertTrue(first.isEmpty())
        assertEquals(5, parser.pendingByteCount())

        val second = parser.feed(frame.copyOfRange(5, frame.size - 2))
        assertTrue(second.isEmpty())
        assertEquals(frame.size - 2, parser.pendingByteCount())

        val third = parser.feed(frame.copyOfRange(frame.size - 2, frame.size))
        assertEquals(1, third.size)
        assertArrayEquals(byteArrayOf(0x02), third.first().payload)
        assertEquals(0, parser.pendingByteCount())
    }

    @Test
    fun `multiple frames plus trailing incomplete keeps remainder`() {
        val parser = SoundcoreFrameParser()
        val first = rx(0x06, 0x81, 0x00)
        val second = rx(0x06, 0x81, 0x02)
        val third = rx(0x01, 0x02, 0xAA.toByte().toInt(), 0xBB.toByte().toInt())
        val part = third.copyOfRange(0, 6)
        val out = parser.feed(first + second + part)
        assertEquals(2, out.size)
        assertEquals(0x00.toByte(), out[0].payload[0])
        assertEquals(0x02.toByte(), out[1].payload[0])
        assertEquals(6, parser.pendingByteCount())
        val tail = parser.feed(third.copyOfRange(6, third.size))
        assertEquals(1, tail.size)
        assertArrayEquals(byteArrayOf(0xAA.toByte(), 0xBB.toByte()), tail[0].payload)
    }

    @Test
    fun `oversized announced payload is treated as noise`() {
        val parser = SoundcoreFrameParser()
        val bogus = byteArrayOf(0x09, 0xFF.toByte(), 0x00, 0x00, 0x01, 0x06, 0x81.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00)
        val valid = rx(0x06, 0x81, 0x02)
        val out = parser.feed(bogus + valid)
        assertEquals(1, out.size)
        assertArrayEquals(byteArrayOf(0x02), out.first().payload)
    }

    @Test
    fun `empty feed and reset behave predictably`() {
        val parser = SoundcoreFrameParser()
        val frame = rx(0x06, 0x81, 0x02)
        assertTrue(parser.feed(ByteArray(0)).isEmpty())
        parser.feed(frame.copyOfRange(0, 7))
        assertEquals(7, parser.pendingByteCount())
        parser.reset()
        assertEquals(0, parser.pendingByteCount())
        val out = parser.feed(frame)
        assertEquals(1, out.size)
    }

    @Test
    fun `frame equality compares payload contents`() {
        val a = ParsedSoundcoreFrame(0x06.toByte(), 0x81.toByte(), byteArrayOf(1, 2))
        val b = ParsedSoundcoreFrame(0x06.toByte(), 0x81.toByte(), byteArrayOf(1, 2))
        val c = ParsedSoundcoreFrame(0x06.toByte(), 0x81.toByte(), byteArrayOf(1, 3))
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertTrue(a != c)
    }
}
