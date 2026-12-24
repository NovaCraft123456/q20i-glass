package com.nova.q20iglass.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmbientModeTest {
    @Test
    fun `wire codes match supplied protocol mapping`() {
        assertEquals(0x00.toByte(), AmbientMode.ANC.code)
        assertEquals(0x01.toByte(), AmbientMode.TRANSPARENCY.code)
        assertEquals(0x02.toByte(), AmbientMode.NORMAL.code)
        assertEquals(AmbientMode.ANC, AmbientMode.fromCode(0x00))
        assertEquals(AmbientMode.TRANSPARENCY, AmbientMode.fromCode(0x01))
        assertEquals(AmbientMode.NORMAL, AmbientMode.fromCode(0x02))
        assertNull(AmbientMode.fromCode(0x03))
        assertNull(AmbientMode.fromCode(0xFF.toByte()))
    }

    @Test
    fun `ui scrub order is ANC then Normal then Transparency`() {
        assertEquals(
            listOf(AmbientMode.ANC, AmbientMode.NORMAL, AmbientMode.TRANSPARENCY),
            AmbientMode.SCRUB_ORDER
        )
        assertEquals(listOf("ANC", "Normal", "Transparency"), AmbientMode.SCRUB_ORDER.map { it.label })
        assertEquals(listOf(0, 1, 2), AmbientMode.SCRUB_ORDER.map { it.scrubIndex })
    }

    @Test
    fun `fromScrubIndex clamps to valid stops`() {
        assertEquals(AmbientMode.ANC, AmbientMode.fromScrubIndex(-5))
        assertEquals(AmbientMode.ANC, AmbientMode.fromScrubIndex(0))
        assertEquals(AmbientMode.NORMAL, AmbientMode.fromScrubIndex(1))
        assertEquals(AmbientMode.TRANSPARENCY, AmbientMode.fromScrubIndex(2))
        assertEquals(AmbientMode.TRANSPARENCY, AmbientMode.fromScrubIndex(99))
    }
}
