package com.symphony.desktop.playback

import java.io.File
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.DataLine
import javax.sound.sampled.FloatControl

/**
 * First JVM playback backend for SYMPHONY Desktop.
 *
 * This is deliberately a platform adapter, not a claim that Android's Oboe /
 * Media3 engine has been ported. It decodes supported files through Java Sound,
 * converts to signed 16-bit PCM where needed, and sends PCM to the desktop mixer.
 */
class DesktopPlaybackEngine : AutoCloseable {
    private var clip: Clip? = null
    private var currentFile: File? = null
    private var paused = false
    private var volume = 1.0f

    @Synchronized
    fun load(file: File) {
        require(file.isFile) { "Audio file does not exist: ${file.absolutePath}" }
        stopAndRelease()
        val source = AudioSystem.getAudioInputStream(file)
        val base = source.format
        val target = if (
            base.encoding == AudioFormat.Encoding.PCM_SIGNED &&
            base.sampleSizeInBits == 16
        ) base else AudioFormat(
            AudioFormat.Encoding.PCM_SIGNED,
            base.sampleRate,
            16,
            base.channels,
            base.channels * 2,
            base.sampleRate,
            false,
        )

        val pcm: AudioInputStream = if (base.matches(target)) {
            source
        } else {
            try {
                AudioSystem.getAudioInputStream(target, source)
            } catch (error: Exception) {
                source.close()
                throw IllegalArgumentException("Unsupported audio encoding: ${base.encoding}", error)
            }
        }

        try {
            val info = DataLine.Info(Clip::class.java, target)
            val opened = AudioSystem.getLine(info) as Clip
            pcm.use { opened.open(it) }
            clip = opened
            currentFile = file
            paused = false
            applyVolume()
        } catch (error: Exception) {
            pcm.close()
            throw error
        }
    }

    @Synchronized
    fun play() {
        val active = checkNotNull(clip) { "No track loaded" }
        if (active.microsecondPosition >= active.microsecondLength) active.microsecondPosition = 0
        active.start()
        paused = false
    }

    @Synchronized
    fun pause() {
        clip?.stop()
        paused = true
    }

    @Synchronized
    fun toggle() {
        if (isPlaying()) pause() else play()
    }

    @Synchronized
    fun stop() {
        clip?.let {
            it.stop()
            it.microsecondPosition = 0
        }
        paused = false
    }

    @Synchronized
    fun seekTo(positionMs: Long) {
        clip?.let { it.microsecondPosition = (positionMs * 1000).coerceIn(0, it.microsecondLength) }
    }

    @Synchronized
    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
        applyVolume()
    }

    @Synchronized
    fun isPlaying(): Boolean = clip?.isRunning == true && !paused

    /**
     * Best-effort playback level from the active Windows mixer line.
     * Some drivers do not expose a level meter; those correctly report zero.
     */
    @Synchronized
    fun audioLevel(): Float = runCatching {
        clip?.level?.takeIf { it.isFinite() && it >= 0f }?.coerceIn(0f, 1f) ?: 0f
    }.getOrDefault(0f)

    @Synchronized
    fun positionMs(): Long = (clip?.microsecondPosition ?: 0L) / 1000L

    @Synchronized
    fun durationMs(): Long = (clip?.microsecondLength ?: 0L) / 1000L

    @Synchronized
    fun currentTrack(): File? = currentFile

    @Synchronized
    private fun applyVolume() {
        val control = clip?.takeIf { it.isControlSupported(FloatControl.Type.MASTER_GAIN) }
            ?.getControl(FloatControl.Type.MASTER_GAIN) as? FloatControl ?: return
        val db = if (volume <= 0.0001f) control.minimum else (20.0 * kotlin.math.log10(volume.toDouble())).toFloat()
        control.value = db.coerceIn(control.minimum, control.maximum)
    }

    @Synchronized
    private fun stopAndRelease() {
        clip?.let {
            it.stop()
            it.close()
        }
        clip = null
        currentFile = null
        paused = false
    }

    override fun close() {
        synchronized(this) { stopAndRelease() }
    }
}
