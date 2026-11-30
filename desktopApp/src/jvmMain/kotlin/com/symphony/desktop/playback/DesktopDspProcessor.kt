package com.symphony.desktop.playback

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Windows PCM DSP chain. Processing runs on decoded PCM before the Windows
 * audio device, so controls affect the actual output rather than UI state only.
 *
 * The 15 ISO-like EQ centres mirror SYMPHONY Android's DspProcessor. The
 * safety limiter, bass foundation and normalizer are host-side stages.
 */
class DesktopDspProcessor {
    companion object {
        val BAND_FREQUENCIES_HZ = doubleArrayOf(
            25.0, 40.0, 63.0, 100.0, 160.0,
            250.0, 400.0, 630.0, 1_000.0, 1_600.0,
            2_500.0, 4_000.0, 6_300.0, 10_000.0, 16_000.0,
        )
        private const val Q = 1.4142135623730951
        private const val CEILING = 0.944060876
    }

    @Volatile var equalizerEnabled: Boolean = false
    @Volatile var bassEnhancementEnabled: Boolean = false
    @Volatile var peakProtectionEnabled: Boolean = true
    @Volatile var normalizationEnabled: Boolean = false
    @Volatile var studioClarityEnabled: Boolean = false

    private var gainsDb = FloatArray(15)
    private var filters = Array(15) { Biquad() }
    private var bassFilter = Biquad()
    private var configuredRate = 0
    private var configuredSignature = ""
    private var bassGainDb = 3.0f
    private var targetLoudnessDb = -14.0f
    private var adaptiveNormalizerGain = 1.0

    @Synchronized
    fun setEqualizerGains(gains: FloatArray) {
        gainsDb = FloatArray(15) { index -> gains.getOrElse(index) { 0f }.coerceIn(-12f, 12f) }
        configuredRate = 0
    }

    @Synchronized
    fun setBassGainDb(value: Float) {
        bassGainDb = value.coerceIn(0f, 9f)
        configuredRate = 0
    }

    @Synchronized
    fun setTargetLoudnessDb(value: Float) {
        targetLoudnessDb = value.coerceIn(-20f, -9f)
    }

    @Synchronized
    fun process(
        pcm: ShortArray,
        sampleRate: Int,
        channels: Int,
        masterVolume: Float,
        sourceLoudnessDb: Double?,
    ) {
        if (pcm.isEmpty() || channels <= 0) return
        configure(sampleRate.coerceAtLeast(8_000))
        val volume = masterVolume.coerceIn(0f, 1f).toDouble()
        val normalizeGain = if (!normalizationEnabled) {
            adaptiveNormalizerGain = 1.0
            1.0
        } else if (sourceLoudnessDb != null && sourceLoudnessDb.isFinite()) {
            adaptiveNormalizerGain = 1.0
            10.0.pow(((targetLoudnessDb - sourceLoudnessDb).coerceIn(-12.0, 6.0)) / 20.0)
        } else {
            // Fallback for local files / providers without loudness tags.
            // Slow gain convergence avoids audible pumping between PCM blocks.
            var energy = 0.0
            for (sample in pcm) {
                val normalized = sample / 32768.0
                energy += normalized * normalized
            }
            val rms = kotlin.math.sqrt(energy / pcm.size).coerceAtLeast(0.025)
            val targetRms = 10.0.pow(targetLoudnessDb.toDouble() / 20.0).coerceIn(0.08, 0.28)
            val requested = (targetRms / rms).coerceIn(0.55, 2.8)
            adaptiveNormalizerGain += (requested - adaptiveNormalizerGain) * 0.045
            adaptiveNormalizerGain.coerceIn(0.55, 2.8)
        }
        val clarityGain = if (studioClarityEnabled) 1.04 else 1.0
        val totalGain = volume * normalizeGain * clarityGain
        var frame = 0
        while (frame + channels <= pcm.size) {
            for (channel in 0 until minOf(channels, 2)) {
                var sample = pcm[frame + channel].toDouble() / 32768.0
                if (equalizerEnabled) {
                    for (filter in filters) sample = filter.process(sample, channel)
                }
                if (bassEnhancementEnabled || studioClarityEnabled) {
                    sample = bassFilter.process(sample, channel)
                }
                sample *= totalGain
                if (peakProtectionEnabled) {
                    // Smooth soft-knee and hard ceiling prevent EQ/normalizer clipping.
                    val magnitude = abs(sample)
                    if (magnitude > 0.84) {
                        val excess = magnitude - 0.84
                        val limited = 0.84 + excess / (1.0 + excess * 8.0)
                        sample = (if (sample < 0) -1.0 else 1.0) * minOf(limited, CEILING)
                    }
                }
                sample = sample.coerceIn(-1.0, 0.999969482421875)
                pcm[frame + channel] = (sample * 32768.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            frame += channels
        }
    }

    private fun configure(sampleRate: Int) {
        val bass = if (studioClarityEnabled) 3.2f else if (bassEnhancementEnabled) bassGainDb else 0f
        val signature = "${sampleRate}|${equalizerEnabled}|${studioClarityEnabled}|${bassEnhancementEnabled}|" +
            gainsDb.joinToString(",")
        if (signature == configuredSignature) return
        configuredRate = sampleRate
        configuredSignature = signature
        filters = Array(15) { index ->
            Biquad.peaking(sampleRate.toDouble(), BAND_FREQUENCIES_HZ[index], Q, gainsDb[index].toDouble())
        }
        bassFilter = Biquad.peaking(sampleRate.toDouble(), 72.0, 0.80, bass.toDouble())
    }

    private class Biquad(
        private val b0: Double = 1.0,
        private val b1: Double = 0.0,
        private val b2: Double = 0.0,
        private val a1: Double = 0.0,
        private val a2: Double = 0.0,
    ) {
        private val z1 = DoubleArray(2)
        private val z2 = DoubleArray(2)

        fun process(input: Double, channel: Int): Double {
            val output = b0 * input + z1[channel]
            z1[channel] = b1 * input - a1 * output + z2[channel]
            z2[channel] = b2 * input - a2 * output
            if (!z1[channel].isFinite()) z1[channel] = 0.0
            if (!z2[channel].isFinite()) z2[channel] = 0.0
            return if (output.isFinite()) output else 0.0
        }

        companion object {
            fun peaking(sampleRate: Double, frequency: Double, q: Double, gainDb: Double): Biquad {
                if (abs(gainDb) < 0.0001) return Biquad()
                val safeFreq = frequency.coerceIn(1.0, sampleRate * 0.45)
                val a = 10.0.pow(gainDb / 40.0)
                val w = 2.0 * PI * safeFreq / sampleRate
                val alpha = sin(w) / (2.0 * q)
                val c = cos(w)
                val a0 = 1.0 + alpha / a
                return Biquad(
                    b0 = (1.0 + alpha * a) / a0,
                    b1 = (-2.0 * c) / a0,
                    b2 = (1.0 - alpha * a) / a0,
                    a1 = (-2.0 * c) / a0,
                    a2 = (1.0 - alpha / a) / a0,
                )
            }
        }
    }
}
