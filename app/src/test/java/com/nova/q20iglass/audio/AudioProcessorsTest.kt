package com.nova.q20iglass.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class AudioProcessorsTest {
    @Test
    fun `stereo processor modes behave as specified`() {
        val left = floatArrayOf(1f, 0.4f)
        val right = floatArrayOf(-1f, 0.2f)

        StereoProcessor(StereoMode.MONO).processStereoInPlace(left, right, 2)
        assertArrayEquals(floatArrayOf(0f, 0.3f), left, 0.0001f)
        assertArrayEquals(floatArrayOf(0f, 0.3f), right, 0.0001f)

        val l2 = floatArrayOf(1f, 0.4f)
        val r2 = floatArrayOf(-1f, 0.2f)
        StereoProcessor(StereoMode.STEREO).processStereoInPlace(l2, r2, 2)
        assertArrayEquals(floatArrayOf(1f, 0.4f), l2, 0.0001f)
        assertArrayEquals(floatArrayOf(-1f, 0.2f), r2, 0.0001f)

        val l3 = floatArrayOf(1f, 0.4f)
        val r3 = floatArrayOf(-1f, 0.2f)
        StereoProcessor(StereoMode.WIDEN_STEREO).processStereoInPlace(l3, r3, 2)
        assertEquals(1.22f, l3[0], 0.0001f)
        assertEquals(-1.22f, r3[0], 0.0001f)
        // mid = 0.3, side = 0.5 * (0.4 - 0.2) * 1.22 = 0.122
        assertEquals(0.422f, l3[1], 0.0001f)
        assertEquals(0.178f, r3[1], 0.0001f)
    }

    @Test
    fun `stereo bypass leaves buffers untouched and count is respected`() {
        val left = floatArrayOf(1f, 0.5f, 0.9f)
        val right = floatArrayOf(-1f, 0.25f, 0.9f)
        val proc = StereoProcessor(StereoMode.MONO, bypass = true)
        proc.processStereoInPlace(left, right, 2)
        assertArrayEquals(floatArrayOf(1f, 0.5f, 0.9f), left, 0.0001f)

        proc.bypass = false
        proc.processStereoInPlace(left, right, 1)
        assertEquals(0f, left[0], 0.0001f)
        assertEquals(0.5f, left[1], 0.0001f)
    }

    @Test
    fun `reverb bypass leaves signal unchanged`() {
        val reverb = ReverbProcessor(8000)
        reverb.bypass = true
        val left = floatArrayOf(0.5f, -0.25f, 0.125f)
        val right = floatArrayOf(0.1f, 0.2f, 0.3f)
        reverb.processStereoInPlace(left, right, 3)
        assertArrayEquals(floatArrayOf(0.5f, -0.25f, 0.125f), left, 0.0001f)
        assertArrayEquals(floatArrayOf(0.1f, 0.2f, 0.3f), right, 0.0001f)
    }

    @Test
    fun `reverb produces a delayed finite wet tail`() {
        val reverb = ReverbProcessor(8000)
        reverb.bypass = false
        reverb.preset = ReverbPreset.STUDIO
        reverb.dryMix = 0f
        reverb.wetMix = 1f
        reverb.roomSize = 0.25f
        reverb.decay = 0.30f
        reverb.damping = 0.65f
        reverb.preDelayMs = 8f

        val n = 4096
        val left = FloatArray(n)
        val right = FloatArray(n)
        left[0] = 1f
        reverb.processStereoInPlace(left, right, n)

        // Pre-delay is 64 samples, and the shortest comb adds further delay.
        for (i in 0 until 64) {
            assertEquals(0f, left[i], 0.000001f)
            assertEquals(0f, right[i], 0.000001f)
        }
        var tailEnergy = 0f
        for (i in 200 until n) {
            tailEnergy += abs(left[i]) + abs(right[i])
        }
        assertTrue("Expected a non-silent wet tail", tailEnergy > 0.0001f)
        assertTrue(left.all { it.isFinite() && abs(it) < 4f })
        assertTrue(right.all { it.isFinite() && abs(it) < 4f })

        reverb.reset()
        val zerosL = FloatArray(512)
        val zerosR = FloatArray(512)
        reverb.processStereoInPlace(zerosL, zerosR, 512)
        assertTrue(zerosL.all { it == 0f })
        assertTrue(zerosR.all { it == 0f })
    }

    @Test
    fun `reverb preset setter loads documented controls`() {
        val reverb = ReverbProcessor(48000)
        reverb.preset = ReverbPreset.CATHEDRAL
        assertEquals(ReverbPreset.CATHEDRAL.mix, reverb.wetMix, 0.0001f)
        assertEquals(ReverbPreset.CATHEDRAL.roomSize, reverb.roomSize, 0.0001f)
        assertEquals(ReverbPreset.CATHEDRAL.decay, reverb.decay, 0.0001f)
        assertEquals(ReverbPreset.CATHEDRAL.damping, reverb.damping, 0.0001f)
        assertEquals(1f, reverb.dryMix, 0.0001f)
        reverb.wetDry = 0.4f
        assertEquals(0.4f, reverb.wetMix, 0.0001f)
    }

    @Test
    fun `reverb dry only wet zero is a no-op`() {
        val reverb = ReverbProcessor(8000)
        reverb.bypass = false
        reverb.wetMix = 0f
        reverb.dryMix = 1f
        val left = floatArrayOf(0.25f, -0.5f)
        val right = floatArrayOf(0.75f, 0.1f)
        reverb.processStereoInPlace(left, right, 2)
        assertArrayEquals(floatArrayOf(0.25f, -0.5f), left, 0.0001f)
        assertArrayEquals(floatArrayOf(0.75f, 0.1f), right, 0.0001f)
    }

    @Test
    fun `limiter bounds peaks and booster increases small signals`() {
        val n = 2048
        val quietL0 = FloatArray(n) { 0.05f }
        val quietR0 = FloatArray(n) { -0.05f }
        val quietL1 = quietL0.copyOf()
        val quietR1 = quietR0.copyOf()
        Limiter(48000).apply { enabled = true; gainDb = 0f }.processStereoInPlace(quietL0, quietR0, n)
        Limiter(48000).apply { enabled = true; gainDb = 6f }.processStereoInPlace(quietL1, quietR1, n)
        assertTrue(abs(quietL1[10]) > abs(quietL0[10]))

        val loudL = FloatArray(n) { 4f }
        val loudR = FloatArray(n) { -4f }
        Limiter(48000).apply { enabled = true; gainDb = 6f }.processStereoInPlace(loudL, loudR, n)
        assertTrue(loudL.all { it.isFinite() && abs(it) <= 1f })
        assertTrue(loudR.all { it.isFinite() && abs(it) <= 1f })
        assertTrue(loudL.last() < 1f)

        val rawL = floatArrayOf(2f, -3f)
        val rawR = floatArrayOf(-2f, 3f)
        Limiter(48000).apply { enabled = false; gainDb = 0f }.processStereoInPlace(rawL, rawR, 2)
        assertArrayEquals(floatArrayOf(1f, -1f), rawL, 0.0001f)
        assertArrayEquals(floatArrayOf(-1f, 1f), rawR, 0.0001f)
    }

    @Test
    fun `eq flat bypasses and boosts selected low frequency`() {
        val eq = EqProcessor(48000)
        val flatL = floatArrayOf(0.2f, -0.3f)
        val flatR = floatArrayOf(0.1f, 0.4f)
        eq.processStereoInPlace(flatL, flatR, 2)
        assertArrayEquals(floatArrayOf(0.2f, -0.3f), flatL, 0.0001f)
        assertArrayEquals(floatArrayOf(0.1f, 0.4f), flatR, 0.0001f)

        val bands = FloatArray(8)
        bands[2] = 9f // +9 dB around 250 Hz
        eq.setBands(bands)
        eq.reset()
        val sr = 48000
        val n = sr
        val sineL = FloatArray(n) { 0.2f * sin(2.0 * PI * 250.0 * it / sr).toFloat() }
        val sineR = sineL.copyOf()
        val before = rms(sineL, sr / 2, n)
        eq.processStereoInPlace(sineL, sineR, n)
        val after = rms(sineL, sr / 2, n)
        assertTrue("Expected 250 Hz boost: before=$before after=$after", after > before * 1.6f)
        assertTrue(sineL.all { it.isFinite() })
        assertArrayEquals(sineL, sineR, 0.00001f)
    }

    @Test
    fun `eq clamps bands and becomes flat again at zero`() {
        val eq = EqProcessor(48000)
        eq.setBands(floatArrayOf(100f, -100f, 0f, 0f, 0f, 0f, 0f, Float.NaN))
        assertEquals(12f, eq.bandsDb[0], 0.0001f)
        assertEquals(-12f, eq.bandsDb[1], 0.0001f)
        assertEquals(0f, eq.bandsDb[7], 0.0001f)
        eq.setBands(FloatArray(8))
        val left = floatArrayOf(0.3f, -0.2f)
        val right = floatArrayOf(0.1f, 0.4f)
        eq.processStereoInPlace(left, right, 2)
        assertArrayEquals(floatArrayOf(0.3f, -0.2f), left, 0.0001f)
    }

    @Test
    fun `dsp rack composes eq stereo reverb and limiter`() {
        val rack = DspRack(48000)
        rack.eq.setBands(FloatArray(8))
        rack.stereo.mode = StereoMode.MONO
        rack.stereo.bypass = false
        rack.reverb.bypass = true
        rack.limiter.enabled = false
        rack.limiter.gainDb = 0f
        val left = floatArrayOf(0.2f, 0.4f, -0.1f)
        val right = floatArrayOf(0.1f, 0.2f, 0.3f)
        rack.process(left, right)
        assertArrayEquals(left, right, 0.00001f)
        assertTrue(left.all { it.isFinite() && abs(it) <= 1f })
        assertFalse(left[0] == 0f && left[1] == 0f)
    }

    private fun rms(data: FloatArray, from: Int, to: Int): Float {
        var sum = 0.0
        for (i in from until to) sum += data[i].toDouble() * data[i].toDouble()
        return sqrt(sum / (to - from)).toFloat()
    }
}
