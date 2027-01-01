package com.symphony.desktop.playback

import com.symphony.desktop.DesktopTrack
import com.symphony.desktop.DesktopLyricsParser
import com.symphony.desktop.DesktopDownloadManager
import com.symphony.desktop.DesktopSettingsStore
import com.symphony.desktop.DesktopBackupManager
import com.symphony.desktop.auth.WindowsCredentialVault
import com.symphony.desktop.automix.TrackAnalyzer
import com.symphony.desktop.interleaveDesktopCharts
import com.symphony.desktop.jam.JamEnvelope
import com.symphony.desktop.jam.JamProtocolConstants
import com.symphony.desktop.jam.PlaybackActionPayload
import com.symphony.desktop.jam.TrackInfoPayload
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.UUID
import java.util.prefs.Preferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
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

    verifyJamWireContract()
    verifyCrossMarketChartMix()
    verifyResolverFallbackAndCache()
    verifyDownloadRangeParsing()
    verifyDesktopBackupRoundTrip()
    verifyWindowsDpapiVault()
    verifyDesktopLyricsParsing()
    verifyAutoMixBeatGrid()
    verifyDspPeakProtection()
    println("Desktop offline runtime verification: ALL CHECKS PASSED")
}

private fun verifyAutoMixBeatGrid() {
    val sampleRate = 11_025
    val pcm = FloatArray(sampleRate * 12)
    val beatStride = sampleRate / 2
    for (beat in 0 until 24) {
        val start = beat * beatStride
        for (sample in 0 until 240) {
            val envelope = kotlin.math.exp(-sample / 55.0)
            pcm[start + sample] = (kotlin.math.sin(2.0 * Math.PI * 110.0 * sample / sampleRate) * envelope * 0.95).toFloat()
        }
    }
    val analysis = TrackAnalyzer.analyze(pcm, sampleRate, 0.0)
    check(analysis.grid != null) { "Synthetic 120 BPM pulse did not produce a beat grid" }
    check(analysis.grid!!.bpm in 110f..130f) { "Expected a 120 BPM estimate, got ${analysis.grid!!.bpm}" }
    println("Shared Android AutoMix PCM beat-grid analyser (synthetic 120 BPM): PASS")
}

private fun verifyWindowsDpapiVault() {
    if (!WindowsCredentialVault.isWindows()) return
    val folder = File(System.getProperty("java.io.tmpdir"), "symphony-dpapi-test-${UUID.randomUUID()}").apply { mkdirs() }
    val file = File(folder, "session.dpapi")
    val vault = WindowsCredentialVault(file)
    val secret = "firebase-refresh-token-test".toByteArray(Charsets.UTF_8)
    try {
        vault.save(secret)
        check(file.isFile && file.readBytes().isNotEmpty())
        val restored = vault.load() ?: error("DPAPI did not return a stored value")
        try {
            check(restored.contentEquals(secret))
        } finally {
            restored.fill(0)
        }
        vault.clear()
        check(!file.exists())
        println("Windows DPAPI credential-vault round-trip: PASS")
    } finally {
        secret.fill(0)
        folder.deleteRecursively()
    }
}

private fun verifyDesktopLyricsParsing() {
    val lrc = DesktopLyricsParser.parseLrc(
        "[ti:Range Test]\n[offset:150]\n[00:01.00][00:02.50]First line\n[00:04.250]Second line",
        "Offline fixture",
    ) ?: error("LRC parser returned no lyrics")
    check(lrc.synced)
    check(lrc.timestampsMs == listOf(1_150L, 2_650L, 4_400L))
    check(lrc.lines == listOf("First line", "First line", "Second line"))
    val ttml = """<?xml version="1.0"?><tt xmlns="http://www.w3.org/ns/ttml"><body><div><p begin="00:00:01.000" end="00:00:02.000"><span begin="00:00:01.000" end="00:00:01.500">Hello</span><span begin="00:00:01.500" end="00:00:02.000">world</span></p></div></body></tt>"""
    val timed = DesktopLyricsParser.parseTtml(ttml, "TTML fixture") ?: error("TTML parser returned no lyrics")
    check(timed.lines == listOf("Helloworld"))
    check(timed.wordTimings.map { it.text } == listOf("Hello", "world"))
    check(timed.wordTimings.map { it.timeMs } == listOf(1_000L, 1_500L))
    println("LRCLIB-style LRC offsets/repeated tags and secure TTML word timings: PASS")
}

private fun verifyDownloadRangeParsing() {
    check(DesktopDownloadManager.parseContentRangeStart("bytes 128-255/1024") == 128L)
    check(DesktopDownloadManager.parseContentRangeTotal("bytes 128-255/1024") == 1_024L)
    check(DesktopDownloadManager.parseContentRangeTotal("bytes 128-255/*") == null)
    check(DesktopDownloadManager.parseUnsatisfiedContentRange("bytes */1024") == 1_024L)
    check(DesktopDownloadManager.parseContentRangeStart("invalid") == null)
    println("Resumable download Content-Range validation: PASS")
}

private fun verifyDesktopBackupRoundTrip() {
    val id = "symphony-desktop-backup-test-" + UUID.randomUUID()
    val preferences = Preferences.userRoot().node(id)
    val folder = File(System.getProperty("java.io.tmpdir"), id).apply { mkdirs() }
    val store = DesktopSettingsStore(preferences)
    try {
        store.profileDisplayName = "Desktop Backup Test"
        store.profileEmail = "desktop@example.invalid"
        store.jamDisplayName = "Test listener"
        store.jamServerUrl = "wss://example.invalid/ws"
        store.volume = 0.42f
        store.shuffle = true
        store.repeatMode = "all"
        store.equalizerEnabled = true
        store.equalizerGainsDb = FloatArray(15) { (it - 7).toFloat() }
        store.libraryPaths = listOf("C:/Music/one.flac", "C:/Music/two.mp3")
        store.favoritePaths = setOf("C:/Music/one.flac")
        store.incrementPlayCount("C:/Music/one.flac")

        val target = File(folder, "roundtrip.symphony-backup")
        DesktopBackupManager().export(store, target)
        val restored = DesktopBackupManager().restore(target)
        check(restored.profileDisplayName == "Desktop Backup Test")
        check(restored.profileEmail == "desktop@example.invalid")
        check(restored.jamServerUrl == "wss://example.invalid/ws")
        check(restored.volume in 0.419f..0.421f)
        check(restored.shuffle && restored.repeatMode == "all" && restored.equalizerEnabled)
        check(restored.equalizerGainsDb.size == 15)
        check(restored.libraryPaths.size == 2 && restored.favoritePaths == listOf("C:/Music/one.flac"))
        check(restored.totalPlays == 1)
        println("Validated Desktop backup export/restore round-trip: PASS")
    } finally {
        runCatching { preferences.removeNode() }
        folder.deleteRecursively()
    }
}

private fun verifyJamWireContract() {
    val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    val envelope = JamEnvelope(
        type = JamProtocolConstants.MSG_PLAYBACK_ACTION,
        payload = json.encodeToJsonElement(
            PlaybackActionPayload(
                action = JamProtocolConstants.ACTION_CHANGE_TRACK,
                track = TrackInfoPayload(
                    id = "desktop-jam-video",
                    title = "Jam protocol smoke test",
                    artist = "SYMPHONY",
                    durationMs = 180_000L,
                    source = "youtube_music",
                ),
                positionMs = 12_500L,
                isPlaying = true,
                revision = 7L,
            ),
        ),
    )
    val wire = json.encodeToString(envelope)
    val decoded = json.decodeFromString<JamEnvelope>(wire)
    val action = decoded.payload?.let { json.decodeFromJsonElement<PlaybackActionPayload>(it) }
    check(decoded.type == JamProtocolConstants.MSG_PLAYBACK_ACTION)
    check(action?.action == JamProtocolConstants.ACTION_CHANGE_TRACK)
    check(action?.track?.id == "desktop-jam-video")
    check(action?.positionMs == 12_500L && action.isPlaying && action.revision == 7L)
    println("Android-compatible SYMPHONY Jam wire payload round-trip: PASS")
}

private fun verifyCrossMarketChartMix() {
    fun track(id: String, title: String) = DesktopTrack(
        file = null,
        title = title,
        artist = "Chart artist",
        album = "Regional charts",
        artwork = null,
        videoId = id,
    )
    val india = listOf(track("IN-1", "India 1"), track("SHARED", "Shared"), track("IN-3", "India 3"))
    val us = listOf(track("US-1", "US 1"), track("SHARED", "Shared"), track("US-3", "US 3"))
    val mixed = interleaveDesktopCharts(listOf(india, us), perMarketLimit = 3)
    check(mixed.map { it.videoId } == listOf("IN-1", "US-1", "SHARED", "IN-3", "US-3")) {
        "Regional chart interleaving or duplicate suppression changed: ${mixed.map { it.videoId }}"
    }
    check(interleaveDesktopCharts(emptyList(), 8).isEmpty())
    check(interleaveDesktopCharts(listOf(india), 0).isEmpty())
    println("Android-compatible regional chart interleaver and duplicate suppression: PASS")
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
