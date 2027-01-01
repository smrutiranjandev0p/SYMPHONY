package com.symphony.desktop.automix

import com.symphony.desktop.DesktopTrack
import org.bytedeco.ffmpeg.global.avutil.AV_SAMPLE_FMT_S16
import org.bytedeco.javacv.FFmpegFrameGrabber
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class DesktopAutoMixPlan(
    val overlapMs: Long,
    val incomingCueMs: Long,
    val waitForOutgoingBeatMs: Long,
    val outgoingBpm: Float? = null,
    val incomingBpm: Float? = null,
    val keyPair: String? = null,
    val beatPhraseCompatible: Boolean = false,
    val summary: String,
)

/**
 * Windows AutoMix analysis. The Android PCM beat/key analyzer is shared as
 * pure Kotlin; FFmpegFrameGrabber supplies local-file PCM on Windows.
 *
 * This does not apply tempo-stretch or per-deck EQ automation. It chooses
 * phrase-aware cue points and a conservative overlap when confidence is high.
 */
class DesktopAutoMixPlanner {
    private val cache = ConcurrentHashMap<String, WindowAnalysis>()

    fun plan(outgoing: DesktopTrack, incoming: DesktopTrack, outgoingPositionMs: Long): DesktopAutoMixPlan {
        val outgoingFile = outgoing.file?.takeIf(File::isFile)
        val incomingFile = incoming.file?.takeIf(File::isFile)
        if (outgoingFile == null || incomingFile == null) {
            return DesktopAutoMixPlan(6_000L, 0L, 0L,
                summary = "Safe crossfade · Online streams are not cached for offline beat analysis yet.")
        }

        val outAnalysis = cachedAnalysis(outgoingFile, outro = true)
        val inAnalysis = cachedAnalysis(incomingFile, outro = false)
        if (outAnalysis == null || inAnalysis == null) {
            return DesktopAutoMixPlan(6_000L, 0L, 0L,
                summary = "Safe crossfade · Not enough decoded PCM for a confident beat grid.")
        }

        val outGrid = outAnalysis.grid
        val inGrid = inAnalysis.grid
        val outBpm = outGrid?.bpm
        val inBpm = inGrid?.bpm
        val outKey = outAnalysis.camelotKey
        val inKey = inAnalysis.camelotKey
        val pair = if (outKey != null && inKey != null) "$outKey → $inKey" else null
        val harmonic = harmonicScore(outKey, inKey)
        val ratio = if (outBpm != null && inBpm != null && inBpm > 0f) outBpm / inBpm else null
        val tempoClose = ratio != null && ratio in 0.975f..1.025f
        val confident = outGrid != null && inGrid != null &&
            outGrid.confidence >= MIN_GRID_CONFIDENCE &&
            inGrid.confidence >= MIN_GRID_CONFIDENCE &&
            outGrid.barConfidence >= MIN_BAR_CONFIDENCE &&
            inGrid.barConfidence >= MIN_BAR_CONFIDENCE
        val phraseCompatible = confident && tempoClose && harmonic >= MIN_HARMONIC_SCORE

        val cueIn = if (phraseCompatible && inGrid != null) {
            inGrid.downbeatAtOrAfter((inAnalysis.audibleStartMs ?: 0L).toDouble()).toLong()
                .coerceIn(0L, MAX_CUE_IN_MS)
        } else (inAnalysis.audibleStartMs ?: 0L).coerceIn(0L, MAX_CUE_IN_MS)

        val wait = if (phraseCompatible && outGrid != null) {
            (outGrid.downbeatAtOrAfter(outgoingPositionMs.toDouble()).toLong() - outgoingPositionMs)
                .coerceIn(0L, MAX_WAIT_FOR_BEAT_MS)
        } else 0L
        val overlap = when {
            phraseCompatible -> 8_000L
            harmonic >= MIN_HARMONIC_SCORE -> 6_000L
            else -> 4_500L
        }
        val summary = when {
            phraseCompatible -> "Phrase-aware mix · ${outBpm!!.toInt()} BPM · ${pair ?: "unknown key"}"
            harmonic < MIN_HARMONIC_SCORE && pair != null -> "Short safe blend · Harmonic mismatch $pair"
            outBpm != null && inBpm != null -> "Crossfade · ${outBpm.toInt()} → ${inBpm.toInt()} BPM · conservative cue"
            else -> "Safe crossfade · Beat/key confidence is insufficient"
        }
        return DesktopAutoMixPlan(overlap, cueIn, wait, outBpm, inBpm, pair, phraseCompatible, summary)
    }

    private fun cachedAnalysis(file: File, outro: Boolean): WindowAnalysis? {
        val key = "${file.absolutePath}:${file.length()}:${file.lastModified()}:${if (outro) "tail" else "intro"}"
        cache[key]?.let { return it }
        val analysis = decodeAndAnalyze(file, outro) ?: return null
        cache[key] = analysis
        return analysis
    }

    private fun decodeAndAnalyze(file: File, outro: Boolean): WindowAnalysis? {
        val grabber = FFmpegFrameGrabber(file)
        return try {
            grabber.audioChannels = 1
            grabber.setSampleRate(TARGET_SAMPLE_RATE)
            grabber.sampleFormat = AV_SAMPLE_FMT_S16
            grabber.start()
            val sampleRate = grabber.sampleRate.takeIf { it > 0 } ?: TARGET_SAMPLE_RATE
            val durationMs = grabber.lengthInTime.takeIf { it > 0L }?.div(1_000L) ?: 0L
            if (durationMs < MIN_ANALYSIS_MS) return null
            val startMs = if (outro) (durationMs - WINDOW_MS).coerceAtLeast(0L) else 0L
            if (startMs > 0L) grabber.timestamp = startMs * 1_000L

            val samples = FloatArray(sampleRate * WINDOW_SECONDS)
            var written = 0
            while (written < samples.size) {
                val frame = grabber.grabSamples() ?: break
                val buffer = frame.samples?.firstOrNull() ?: continue
                written += appendMono(buffer, samples, written)
            }
            if (written < sampleRate * MIN_ANALYSIS_SECONDS) return null
            TrackAnalyzer.analyze(samples.copyOf(written), sampleRate, startMs.toDouble())
        } catch (_: Exception) {
            null
        } finally {
            runCatching { grabber.stop() }
            runCatching { grabber.release() }
        }
    }

    private fun appendMono(buffer: java.nio.Buffer, output: FloatArray, offset: Int): Int = when (buffer) {
        is ShortBuffer -> buffer.duplicate().let { source ->
            val count = minOf(source.remaining(), output.size - offset)
            repeat(count) { output[offset + it] = source.get().toFloat() / 32768f }
            count
        }
        is FloatBuffer -> buffer.duplicate().let { source ->
            val count = minOf(source.remaining(), output.size - offset)
            repeat(count) { output[offset + it] = source.get().coerceIn(-1f, 1f) }
            count
        }
        is ByteBuffer -> buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().let { source ->
            val count = minOf(source.remaining(), output.size - offset)
            repeat(count) { output[offset + it] = source.get().toFloat() / 32768f }
            count
        }
        else -> 0
    }

    private fun harmonicScore(outKey: String?, inKey: String?): Float {
        if (outKey == null || inKey == null) return UNKNOWN_KEY_SCORE
        val outNumber = outKey.dropLast(1).toIntOrNull() ?: return 0f
        val inNumber = inKey.dropLast(1).toIntOrNull() ?: return 0f
        val outMode = outKey.lastOrNull()
        val inMode = inKey.lastOrNull()
        val delta = abs(outNumber - inNumber)
        val distance = minOf(delta, 12 - delta)
        return when {
            outKey == inKey -> 1f
            outNumber == inNumber && outMode != inMode -> 0.95f
            outMode == inMode && distance == 1 -> 0.9f
            outMode == inMode && distance == 2 -> 0.8f
            outMode != inMode && distance == 3 -> 0.75f
            else -> 0.35f
        }
    }

    companion object {
        private const val TARGET_SAMPLE_RATE = 11_025
        private const val WINDOW_SECONDS = 30
        private const val WINDOW_MS = WINDOW_SECONDS * 1_000L
        private const val MIN_ANALYSIS_MS = 6_000L
        private const val MIN_ANALYSIS_SECONDS = 6
        private const val MIN_GRID_CONFIDENCE = 0.55f
        private const val MIN_BAR_CONFIDENCE = 0.2f
        private const val MIN_HARMONIC_SCORE = 0.7f
        private const val MAX_CUE_IN_MS = 12_000L
        private const val MAX_WAIT_FOR_BEAT_MS = 1_800L
        private const val UNKNOWN_KEY_SCORE = 0.6f
    }
}
