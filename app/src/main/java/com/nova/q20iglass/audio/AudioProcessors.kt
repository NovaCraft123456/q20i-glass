package com.nova.q20iglass.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan
import kotlin.math.tanh

enum class StereoMode { MONO, STEREO, WIDEN_STEREO }

enum class ReverbPreset(
    val displayName: String,
    val mix: Float,
    val roomSize: Float,
    val decay: Float,
    val damping: Float,
    val preDelayMs: Float,
    val width: Float
) {
    STUDIO("Studio", 0.12f, 0.25f, 0.30f, 0.65f, 8f, 0.9f),
    SMALL_ROOM("Small Room", 0.18f, 0.35f, 0.40f, 0.60f, 12f, 1.0f),
    LARGE_ROOM("Living Room", 0.24f, 0.58f, 0.58f, 0.50f, 22f, 1.15f),
    HALL("Hall", 0.30f, 0.76f, 0.72f, 0.42f, 35f, 1.25f),
    CATHEDRAL("Cathedral", 0.36f, 0.92f, 0.86f, 0.35f, 52f, 1.35f),
    AMBIENT("Open Space", 0.42f, 0.96f, 0.92f, 0.28f, 65f, 1.4f)
}

/**
 * MONO folds to mid, STEREO is unity, WIDEN_STEREO scales the side signal.
 * Pure sample processing; no Android dependencies so it is JVM-testable.
 */
class StereoProcessor(var mode: StereoMode = StereoMode.STEREO, var bypass: Boolean = false) {
    fun processStereoInPlace(left: FloatArray, right: FloatArray, count: Int) {
        if (bypass) return
        val n = min(count, min(left.size, right.size))
        if (n <= 0) return
        when (mode) {
            StereoMode.MONO -> {
                for (i in 0 until n) {
                    val m = 0.5f * (left[i] + right[i])
                    left[i] = m
                    right[i] = m
                }
            }
            StereoMode.STEREO -> Unit
            StereoMode.WIDEN_STEREO -> {
                val width = 1.22f
                for (i in 0 until n) {
                    val mid = 0.5f * (left[i] + right[i])
                    val side = 0.5f * (left[i] - right[i]) * width
                    left[i] = mid + side
                    right[i] = mid - side
                }
            }
        }
    }
}

/**
 * Stereo algorithmic reverb built from a pre-delay, four damped comb filters
 * and two all-pass diffusers per channel. All buffers are allocated up front,
 * so processStereoInPlace() performs no allocation.
 */
class ReverbProcessor(private val sampleRate: Int = 48000) {
    var bypass: Boolean = true
    var preset: ReverbPreset = ReverbPreset.STUDIO
        set(value) {
            field = value
            loadPreset(value)
            reset()
        }
    var wetMix: Float = ReverbPreset.STUDIO.mix
    var dryMix: Float = 1f
    var roomSize: Float = ReverbPreset.STUDIO.roomSize
    var decay: Float = ReverbPreset.STUDIO.decay
    var damping: Float = ReverbPreset.STUDIO.damping
    var preDelayMs: Float = ReverbPreset.STUDIO.preDelayMs
    var width: Float = ReverbPreset.STUDIO.width

    /** Compatibility alias for callers written against the original wet/dry API. */
    var wetDry: Float
        get() = wetMix
        set(value) { wetMix = value }

    private val preDelaySize = max(8, (0.130f * sampleRate).toInt())
    private val preBufferL = FloatArray(preDelaySize)
    private val preBufferR = FloatArray(preDelaySize)
    private var preIndex = 0

    private val combBaseL = intArrayOf(1116, 1188, 1277, 1356).map { max(8, (it * rateScale()).toInt()) }
    private val combBaseR = intArrayOf(1139, 1211, 1300, 1379).map { max(8, (it * rateScale()).toInt()) }
    private val allpassBase = intArrayOf(556, 441).map { max(8, (it * rateScale()).toInt()) }

    private val combsL: Array<Comb> = Array(combBaseL.size) { Comb(max(8, (combBaseL[it] * MAX_ROOM_SCALE).toInt() + 2)) }
    private val combsR: Array<Comb> = Array(combBaseR.size) { Comb(max(8, (combBaseR[it] * MAX_ROOM_SCALE).toInt() + 2)) }
    private val allpassL: Array<Allpass> = Array(allpassBase.size) { Allpass(allpassBase[it] + 2) }
    private val allpassR: Array<Allpass> = Array(allpassBase.size) { Allpass(allpassBase[it] + 2) }

    fun applyPreset(p: ReverbPreset) {
        preset = p
    }

    fun reset() {
        preBufferL.fill(0f)
        preBufferR.fill(0f)
        preIndex = 0
        combsL.forEach { it.reset() }
        combsR.forEach { it.reset() }
        allpassL.forEach { it.reset() }
        allpassR.forEach { it.reset() }
    }

    fun processStereoInPlace(left: FloatArray, right: FloatArray, count: Int) {
        if (bypass) return
        val n = min(count, min(left.size, right.size))
        if (n <= 0) return
        val wet = wetMix.coerceIn(0f, 1f)
        val dry = dryMix.coerceIn(0f, 1f)
        if (wet <= 0.0001f && dry >= 0.9999f) return

        val room = roomSize.coerceIn(0f, 1f)
        val fb = (0.55f + 0.43f * decay.coerceIn(0f, 1f)).coerceIn(0f, 0.97f)
        val damp = (damping.coerceIn(0f, 1f) * 0.85f).coerceIn(0f, 0.9f)
        val widthScale = width.coerceIn(0f, 2f)
        val preSamples = min(
            preDelaySize - 1,
            (preDelayMs.coerceIn(0f, 120f) * 0.001f * sampleRate).toInt()
        )
        val combDelaysL = IntArray(combBaseL.size) { combDelay(combBaseL[it], room, combsL[it].size) }
        val combDelaysR = IntArray(combBaseR.size) { combDelay(combBaseR[it], room, combsR[it].size) }
        val allpassDelays = IntArray(allpassBase.size) { min(allpassBase[it], allpassL[it].size - 1) }

        for (i in 0 until n) {
            val inL = sanitize(left[i])
            val inR = sanitize(right[i])

            val preL: Float
            val preR: Float
            if (preSamples <= 0) {
                preL = inL
                preR = inR
            } else {
                preL = preBufferL[(preIndex - preSamples + preDelaySize) % preDelaySize]
                preR = preBufferR[(preIndex - preSamples + preDelaySize) % preDelaySize]
            }
            preBufferL[preIndex] = inL
            preBufferR[preIndex] = inR
            preIndex = (preIndex + 1) % preDelaySize

            var wetL = 0f
            var wetR = 0f
            for (k in combsL.indices) {
                wetL += combsL[k].process(preL, combDelaysL[k], fb, damp)
                wetR += combsR[k].process(preR, combDelaysR[k], fb, damp)
            }
            wetL *= 0.30f
            wetR *= 0.30f
            for (k in allpassL.indices) {
                wetL = allpassL[k].process(wetL, allpassDelays[k])
                wetR = allpassR[k].process(wetR, allpassDelays[k])
            }

            val mid = 0.5f * (wetL + wetR)
            val side = 0.5f * (wetL - wetR) * widthScale
            left[i] = dry * inL + wet * (mid + side)
            right[i] = dry * inR + wet * (mid - side)
        }
    }

    private fun loadPreset(p: ReverbPreset) {
        wetMix = p.mix
        dryMix = 1f
        roomSize = p.roomSize
        decay = p.decay
        damping = p.damping
        preDelayMs = p.preDelayMs
        width = p.width
    }

    private fun rateScale(): Float = sampleRate / 48000f

    private fun combDelay(base: Int, room: Float, bufferSize: Int): Int {
        val scaled = (base * (0.55f + 0.85f * room)).toInt()
        return scaled.coerceIn(4, bufferSize - 1)
    }

    private fun sanitize(x: Float): Float = if (x.isFinite()) x.coerceIn(-8f, 8f) else 0f

    private class Comb(val size: Int) {
        val buffer = FloatArray(size)
        var index = 0
        var filterStore = 0f

        fun process(input: Float, delay: Int, feedback: Float, damp: Float): Float {
            val readIndex = index - delay
            val read = if (readIndex >= 0) readIndex else readIndex + buffer.size
            val output = buffer[read]
            filterStore = output * (1f - damp) + filterStore * damp
            buffer[index] = input + filterStore * feedback
            index++
            if (index >= buffer.size) index = 0
            return output
        }

        fun reset() {
            buffer.fill(0f)
            index = 0
            filterStore = 0f
        }
    }

    private class Allpass(val size: Int) {
        val buffer = FloatArray(size)
        var index = 0

        fun process(input: Float, delay: Int): Float {
            val readIndex = index - delay
            val read = if (readIndex >= 0) readIndex else readIndex + buffer.size
            val delayed = buffer[read]
            val output = -input + delayed
            buffer[index] = input + delayed * 0.5f
            index++
            if (index >= buffer.size) index = 0
            return output
        }

        fun reset() {
            buffer.fill(0f)
            index = 0
        }
    }

    private companion object {
        const val MAX_ROOM_SCALE = 1.45f
    }
}

/** Soft-knee look-ahead-free peak limiter with a tanh safety ceiling. */
class Limiter(private val sampleRate: Int = 48000) {
    var enabled: Boolean = true
    var gainDb: Float = 0f
    private var env = 0f
    private val attackCoeff = exp(-1.0 / (sampleRate * 0.002)).toFloat()
    private val releaseCoeff = exp(-1.0 / (sampleRate * 0.06)).toFloat()

    fun reset() {
        env = 0f
    }

    fun processStereoInPlace(left: FloatArray, right: FloatArray, count: Int) {
        val n = min(count, min(left.size, right.size))
        if (n <= 0) return
        val gain = 10.0.pow(gainDb.coerceIn(-12f, 6f) / 20.0).toFloat()
        for (i in 0 until n) {
            val l = left[i] * gain
            val r = right[i] * gain
            if (!enabled) {
                left[i] = l.coerceIn(-1f, 1f)
                right[i] = r.coerceIn(-1f, 1f)
                continue
            }
            val peak = max(abs(l), abs(r))
            env = if (peak > env) {
                attackCoeff * env + (1f - attackCoeff) * peak
            } else {
                releaseCoeff * env + (1f - releaseCoeff) * peak
            }
            val ceiling = 0.96f
            val scale = if (env > ceiling) ceiling / env else 1f
            left[i] = tanh((l * scale).toDouble()).toFloat()
            right[i] = tanh((r * scale).toDouble()).toFloat()
        }
    }
}

/**
 * Local eight-band peaking equalizer. This is part of Q20i Glass's own DSP
 * preview rack; it is not a claim about the Q20i's internal equalizer.
 */
class EqProcessor(private val sampleRate: Int = 48000) {
    var enabled: Boolean = true
    var bandsDb: FloatArray = FloatArray(BAND_COUNT)
        private set

    private val b0 = FloatArray(BAND_COUNT) { 1f }
    private val b1 = FloatArray(BAND_COUNT)
    private val b2 = FloatArray(BAND_COUNT)
    private val a1 = FloatArray(BAND_COUNT)
    private val a2 = FloatArray(BAND_COUNT)
    private val z1L = FloatArray(BAND_COUNT)
    private val z2L = FloatArray(BAND_COUNT)
    private val z1R = FloatArray(BAND_COUNT)
    private val z2R = FloatArray(BAND_COUNT)
    private var flat = true

    init {
        setBands(FloatArray(BAND_COUNT))
    }

    fun setBands(db: FloatArray) {
        var allZero = true
        for (k in 0 until BAND_COUNT) {
            val gain = (if (k < db.size) db[k] else 0f).let { if (it.isFinite()) it else 0f }.coerceIn(-12f, 12f)
            bandsDb[k] = gain
            if (abs(gain) > 0.001f) allZero = false
            val freq = min(FREQUENCIES[k].toDouble(), sampleRate * 0.45)
            val a = 10.0.pow(gain / 40.0)
            val w0 = 2.0 * PI * freq / sampleRate
            val alpha = sin(w0) / (2.0 * Q)
            val cosW0 = cos(w0)
            val a0 = 1.0 + alpha / a
            b0[k] = ((1.0 + alpha * a) / a0).toFloat()
            b1[k] = (-2.0 * cosW0 / a0).toFloat()
            b2[k] = ((1.0 - alpha * a) / a0).toFloat()
            a1[k] = (-2.0 * cosW0 / a0).toFloat()
            a2[k] = ((1.0 - alpha / a) / a0).toFloat()
        }
        flat = allZero
    }

    fun reset() {
        z1L.fill(0f)
        z2L.fill(0f)
        z1R.fill(0f)
        z2R.fill(0f)
    }

    fun processStereoInPlace(left: FloatArray, right: FloatArray, count: Int) {
        if (!enabled || flat) return
        val n = min(count, min(left.size, right.size))
        if (n <= 0) return
        for (i in 0 until n) {
            var l = left[i]
            var r = right[i]
            for (k in 0 until BAND_COUNT) {
                val yl = b0[k] * l + z1L[k]
                z1L[k] = b1[k] * l - a1[k] * yl + z2L[k]
                z2L[k] = b2[k] * l - a2[k] * yl
                l = yl
                val yr = b0[k] * r + z1R[k]
                z1R[k] = b1[k] * r - a1[k] * yr + z2R[k]
                z2R[k] = b2[k] * r - a2[k] * yr
                r = yr
            }
            left[i] = l
            right[i] = r
        }
    }

    companion object {
        const val BAND_COUNT = 8
        val FREQUENCIES = floatArrayOf(60f, 120f, 250f, 500f, 1000f, 2000f, 4000f, 8000f)
        const val Q = 1.1f
    }
}
