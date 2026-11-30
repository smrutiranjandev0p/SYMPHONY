package com.symphony.desktop.playback

import org.bytedeco.ffmpeg.global.avutil.AV_SAMPLE_FMT_S16
import org.bytedeco.javacv.FFmpegFrameGrabber
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine
import kotlin.math.sqrt

/**
 * Windows audio transport: FFmpeg decodes local files and HTTPS media streams
 * into signed 16-bit PCM, DesktopDspProcessor processes that PCM, then the
 * Windows mixer receives it through SourceDataLine.
 *
 * This replaces Java Sound Clip, which preloads the whole file and cannot
 * reliably handle streaming media or long-form seekable audio.
 */
class DesktopPlaybackEngine : AutoCloseable {
    private data class Input(
        val url: String,
        val headers: Map<String, String>,
        val file: File?,
        val title: String,
        val loudnessDb: Double?,
        val durationHintMs: Long?,
    )

    val dsp = DesktopDspProcessor()

    @Volatile private var input: Input? = null
    @Volatile private var grabber: FFmpegFrameGrabber? = null
    @Volatile private var output: SourceDataLine? = null
    @Volatile private var worker: Thread? = null
    @Volatile private var requestedPlaying = false
    @Volatile private var stopRequested = false
    @Volatile private var currentPosition = 0L
    @Volatile private var currentDuration = 0L
    @Volatile private var currentLevel = 0f
    @Volatile private var seekOffsetMs = 0L
    @Volatile private var volume = 1.0f
    @Volatile private var failure: String? = null
    private val pauseMonitor = Object()

    @Synchronized
    fun load(file: File) {
        require(file.isFile) { "Audio file does not exist: ${file.absolutePath}" }
        stopWorker()
        input = Input(file.absolutePath, emptyMap(), file, file.nameWithoutExtension, null, null)
        seekOffsetMs = 0L
        currentPosition = 0L
        currentDuration = 0L
        failure = null
    }

    @Synchronized
    fun load(source: ResolvedAudioSource) {
        require(source.streamUrl.startsWith("https://")) { "Only HTTPS audio sources are accepted" }
        stopWorker()
        input = Input(
            url = source.streamUrl,
            headers = source.headers,
            file = null,
            title = source.title,
            loudnessDb = source.loudnessDb,
            durationHintMs = source.durationMs,
        )
        seekOffsetMs = 0L
        currentPosition = 0L
        currentDuration = source.durationMs ?: 0L
        failure = null
    }

    @Synchronized
    fun play() {
        val source = checkNotNull(input) { "No track loaded" }
        if (worker?.isAlive == true) {
            requestedPlaying = true
            output?.start()
            synchronized(pauseMonitor) { pauseMonitor.notifyAll() }
            return
        }
        stopRequested = false
        requestedPlaying = true
        worker = Thread({ playbackLoop(source, seekOffsetMs) }, "SYMPHONY-Windows-Audio").apply {
            isDaemon = true
            start()
        }
    }

    @Synchronized
    fun pause() {
        requestedPlaying = false
        output?.stop()
    }

    @Synchronized
    fun toggle() {
        if (isPlaying()) pause() else play()
    }

    @Synchronized
    fun stop() {
        requestedPlaying = false
        stopWorker()
        seekOffsetMs = 0L
        currentPosition = 0L
        currentLevel = 0f
    }

    @Synchronized
    fun seekTo(positionMs: Long) {
        val source = input ?: return
        val target = positionMs.coerceAtLeast(0L).let { if (currentDuration > 0) it.coerceAtMost(currentDuration) else it }
        val resume = requestedPlaying || isPlaying()
        stopWorker()
        seekOffsetMs = target
        currentPosition = target
        if (resume) play()
    }

    @Synchronized
    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
    }

    fun setEqualizer(gainsDb: FloatArray, enabled: Boolean) {
        dsp.setEqualizerGains(gainsDb)
        dsp.equalizerEnabled = enabled
    }

    @Synchronized
    fun isPlaying(): Boolean = requestedPlaying && output?.isRunning == true

    fun audioLevel(): Float = currentLevel

    fun positionMs(): Long = currentPosition

    fun durationMs(): Long = currentDuration

    fun currentTrack(): File? = input?.file

    fun currentTitle(): String? = input?.title

    fun errorMessage(): String? = failure

    private fun playbackLoop(source: Input, startAtMs: Long) {
        var localGrabber: FFmpegFrameGrabber? = null
        var localOutput: SourceDataLine? = null
        try {
            val decoder = FFmpegFrameGrabber(source.url)
            localGrabber = decoder
            decoder.audioChannels = 2
            decoder.sampleFormat = AV_SAMPLE_FMT_S16
            decoder.setOption("rw_timeout", "20000000")
            decoder.setOption("reconnect", "1")
            decoder.setOption("reconnect_streamed", "1")
            decoder.setOption("reconnect_delay_max", "3")
            if (source.headers.isNotEmpty()) {
                decoder.setOption(
                    "headers",
                    source.headers.entries.joinToString(separator = "\r\n", postfix = "\r\n") { "${it.key}: ${it.value}" },
                )
            }
            decoder.start()
            if (startAtMs > 0L) decoder.timestamp = startAtMs * 1_000L

            val sampleRate = decoder.sampleRate.takeIf { it > 0 } ?: 48_000
            val channels = decoder.audioChannels.takeIf { it in 1..2 } ?: 2
            currentDuration = decoder.lengthInTime.takeIf { it > 0L }?.div(1_000L)
                ?: source.durationHintMs ?: 0L
            val format = AudioFormat(sampleRate.toFloat(), 16, channels, true, false)
            val lineInfo = DataLine.Info(SourceDataLine::class.java, format)
            val line = AudioSystem.getLine(lineInfo) as SourceDataLine
            localOutput = line
            line.open(format, sampleRate * channels * 2 / 2)
            line.start()
            output = line
            grabber = decoder

            while (!stopRequested) {
                awaitPlaybackPermission()
                if (stopRequested) break
                line.start()
                val frame = decoder.grabSamples() ?: break
                val samples = frame.samples ?: continue
                val pcm = toInterleavedShorts(samples, channels)
                if (pcm.isEmpty()) continue
                dsp.process(pcm, sampleRate, channels, volume, source.loudnessDb)
                currentLevel = rms(pcm)
                val bytes = shortsToBytes(pcm)
                var offset = 0
                while (offset < bytes.size && !stopRequested) {
                    awaitPlaybackPermission()
                    if (stopRequested) break
                    val written = line.write(bytes, offset, bytes.size - offset)
                    if (written <= 0) break
                    offset += written
                }
                currentPosition = startAtMs + (decoder.timestamp / 1_000L - startAtMs).coerceAtLeast(0L)
            }

            if (!stopRequested) {
                line.drain()
                currentPosition = currentDuration.takeIf { it > 0L } ?: currentPosition
            }
        } catch (error: LinkageError) {
            if (!stopRequested) {
                failure = "Windows FFmpeg runtime could not load: " + (error.message ?: error.javaClass.simpleName)
                requestedPlaying = false
            }
        } catch (error: Exception) {
            if (!stopRequested) {
                failure = error.message ?: error.javaClass.simpleName
                requestedPlaying = false
            }
        } finally {
            currentLevel = 0f
            runCatching { localOutput?.stop() }
            runCatching { localOutput?.flush() }
            runCatching { localOutput?.close() }
            runCatching { localGrabber?.stop() }
            runCatching { localGrabber?.release() }
            if (output === localOutput) output = null
            if (grabber === localGrabber) grabber = null
            if (worker === Thread.currentThread()) worker = null
            requestedPlaying = false
        }
    }

    private fun awaitPlaybackPermission() {
        synchronized(pauseMonitor) {
            while (!requestedPlaying && !stopRequested) {
                try {
                    pauseMonitor.wait(250L)
                } catch (_: InterruptedException) {
                    if (stopRequested) return
                }
            }
        }
    }

    private fun toInterleavedShorts(buffers: Array<java.nio.Buffer>, channels: Int): ShortArray {
        if (buffers.isEmpty()) return ShortArray(0)
        val shortBuffers = buffers.mapNotNull { buffer -> (buffer as? ShortBuffer)?.duplicate() }
        if (shortBuffers.size == 1) {
            val src = shortBuffers.first()
            return ShortArray(src.remaining()).also(src::get)
        }
        if (shortBuffers.size >= channels) {
            val frames = shortBuffers.take(channels).minOf { it.remaining() }
            val result = ShortArray(frames * channels)
            for (frame in 0 until frames) {
                for (channel in 0 until channels) result[frame * channels + channel] = shortBuffers[channel].get()
            }
            return result
        }
        val byteBuffer = (buffers.firstOrNull() as? ByteBuffer)?.duplicate()?.order(ByteOrder.LITTLE_ENDIAN)
        if (byteBuffer != null) {
            val src = byteBuffer.asShortBuffer()
            return ShortArray(src.remaining()).also(src::get)
        }
        val floatBuffer = (buffers.firstOrNull() as? FloatBuffer)?.duplicate()
        if (floatBuffer != null) {
            return ShortArray(floatBuffer.remaining()) {
                (floatBuffer.get().coerceIn(-1f, 0.9999695f) * 32768f).toInt().toShort()
            }
        }
        throw IllegalStateException("Unsupported FFmpeg PCM buffer type: ${buffers.first().javaClass.simpleName}")
    }

    private fun shortsToBytes(samples: ShortArray): ByteArray {
        val bytes = ByteArray(samples.size * 2)
        var index = 0
        for (sample in samples) {
            bytes[index++] = sample.toByte()
            bytes[index++] = (sample.toInt() shr 8).toByte()
        }
        return bytes
    }

    private fun rms(samples: ShortArray): Float {
        if (samples.isEmpty()) return 0f
        var sum = 0.0
        for (sample in samples) {
            val value = sample / 32768.0
            sum += value * value
        }
        return sqrt(sum / samples.size).toFloat().coerceIn(0f, 1f)
    }

    @Synchronized
    private fun stopWorker() {
        stopRequested = true
        requestedPlaying = false
        synchronized(pauseMonitor) { pauseMonitor.notifyAll() }
        runCatching { output?.stop() }
        runCatching { grabber?.stop() }
        worker?.takeIf { it !== Thread.currentThread() }?.let { thread ->
            thread.interrupt()
            runCatching { thread.join(1_500L) }
        }
        runCatching { output?.close() }
        output = null
        grabber = null
        worker = null
    }

    override fun close() {
        synchronized(this) {
            stopRequested = true
            stopWorker()
            input = null
        }
    }
}
