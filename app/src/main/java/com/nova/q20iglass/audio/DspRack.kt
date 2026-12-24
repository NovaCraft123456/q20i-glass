package com.nova.q20iglass.audio

import kotlin.math.min

/**
 * Full local DSP chain: 8-band EQ -> stereo width -> reverb -> limiter.
 * Settings are pushed into this rack by the hidden Audio tab. It processes
 * buffers supplied by a caller; it does not intercept other apps' audio.
 */
class DspRack(val sampleRate: Int = 48000) {
    val eq = EqProcessor(sampleRate)
    val stereo = StereoProcessor()
    val reverb = ReverbProcessor(sampleRate)
    val limiter = Limiter(sampleRate)

    fun process(left: FloatArray, right: FloatArray, count: Int = min(left.size, right.size)) {
        val n = min(count, min(left.size, right.size))
        if (n <= 0) return
        eq.processStereoInPlace(left, right, n)
        stereo.processStereoInPlace(left, right, n)
        reverb.processStereoInPlace(left, right, n)
        limiter.processStereoInPlace(left, right, n)
    }

    fun reset() {
        eq.reset()
        reverb.reset()
        limiter.reset()
    }
}
