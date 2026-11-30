package com.symphony.desktop.playback

import kotlinx.coroutines.runBlocking
import kotlin.math.abs

/**
 * Offline CI smoke checks for runtime-only extraction dependencies and the
 * deterministic playback components. This intentionally makes no network
 * requests and does not claim to validate live YouTube extraction or audio output.
 */
fun main() = runBlocking {
    val innerTubeX = InnerTubeXDesktopProvider()
    try {
        check(innerTubeX.id == "innertubex") { "Unexpected InnerTubeX provider id" }
        println("InnerTubeX JVM runtime construction: PASS")
    } finally {
        innerTubeX.close()
    }

    Class.forName("org.schabi.newpipe.extractor.services.youtube.YoutubeService")
    println("NewPipe YouTube extractor runtime classpath: PASS")

    verifyResolverFallbackAndCache()
    verifyDspPeakProtection()
    println("Desktop offline runtime verification: ALL CHECKS PASSED")
}

private suspend fun verifyResolverFallbackAndCache() {
    var primaryCalls = 0
    var fallbackCalls = 0

    val primary = object : AudioSourceProvider {
        override val id = "primary-test"
        override suspend fun resolve(track: SourceTrack): ResolvedAudioSource? {
            primaryCalls++
            return null
        }
    }
    val fallback = object : AudioSourceProvider {
        override val id = "fallback-test"
        override suspend fun resolve(track: SourceTrack): ResolvedAudioSource {
            fallbackCalls++
            return ResolvedAudioSource(
                trackId = track.id,
                title = track.title,
                streamUrl = "https://example.invalid/audio",
                mimeType = "audio/webm",
                bitrateBps = 160_000,
                durationMs = track.durationMs,
                provider = id,
                expiresAtEpochMs = System.currentTimeMillis() + 120_000L,
            )
        }
    }

    val resolver = AudioSourceResolver(primary, fallback)
    val track = SourceTrack(id = "test-video-id", title = "Resolver smoke test")
    val first = resolver.resolve(track)
    val second = resolver.resolve(track)

    check(first.provider == "fallback-test") { "Fallback provider was not selected" }
    check(second == first) { "Resolver cache did not return the resolved source" }
    check(primaryCalls == 1 && fallbackCalls == 1) {
        "Unexpected provider call counts: primary=$primaryCalls fallback=$fallbackCalls"
    }
    println("InnerTubeX-first / NewPipe-fallback coordinator and cache: PASS")
}

private fun verifyDspPeakProtection() {
    val dsp = DesktopDspProcessor().apply {
        equalizerEnabled = true
        peakProtectionEnabled = true
        setEqualizerGains(FloatArray(15) { 12f })
    }
    val pcm = ShortArray(4_096) { index ->
        if (index % 2 == 0) 30_000 else -30_000
    }
    dsp.process(pcm, sampleRate = 48_000, channels = 2, masterVolume = 1f, sourceLoudnessDb = null)

    val peak = pcm.maxOf { abs(it.toInt()) }
    check(peak <= 30_935) { "Peak protection exceeded the configured ceiling: $peak" }
    check(pcm.any { it.toInt() != 0 }) { "DSP unexpectedly muted the PCM buffer" }
    println("Desktop DSP processing and peak ceiling: PASS")
}
