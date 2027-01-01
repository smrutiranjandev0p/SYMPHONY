package com.symphony.desktop.playback

import java.io.File
import kotlin.math.roundToInt

/**
 * Two independent Windows output decks mixed by the system audio endpoint.
 * A transition starts the next decoded stream before fading the previous deck,
 * giving a real overlapping crossfade without dropping either PCM signal.
 */
class DesktopDualDeckEngine : AutoCloseable {
    private val decks = arrayOf(DesktopPlaybackEngine(), DesktopPlaybackEngine())
    @Volatile private var activeDeck = 0
    @Volatile private var masterVolume = 0.85f
    @Volatile private var activeGain = 1f
    @Volatile private var standbyGain = 0f
    @Volatile private var transitionThread: Thread? = null

    val dsp: DesktopDspProcessor get() = decks[activeDeck].dsp

    @Synchronized
    fun load(file: File) {
        cancelTransition()
        decks[0].stop()
        decks[1].stop()
        activeDeck = 0
        activeGain = 1f
        standbyGain = 0f
        decks[activeDeck].load(file)
        applyDeckVolumes()
    }

    @Synchronized
    fun load(source: ResolvedAudioSource) {
        cancelTransition()
        decks[0].stop()
        decks[1].stop()
        activeDeck = 0
        activeGain = 1f
        standbyGain = 0f
        decks[activeDeck].load(source)
        applyDeckVolumes()
    }

    @Synchronized
    fun crossfadeTo(file: File, durationMs: Long = 5_000L, incomingStartMs: Long = 0L) {
        val next = 1 - activeDeck
        decks[next].stop()
        decks[next].load(file)
        if (incomingStartMs > 0L) decks[next].seekTo(incomingStartMs)
        beginTransition(next, durationMs)
    }

    @Synchronized
    fun crossfadeTo(source: ResolvedAudioSource, durationMs: Long = 5_000L, incomingStartMs: Long = 0L) {
        val next = 1 - activeDeck
        decks[next].stop()
        decks[next].load(source)
        if (incomingStartMs > 0L) decks[next].seekTo(incomingStartMs)
        beginTransition(next, durationMs)
    }

    private fun beginTransition(next: Int, durationMs: Long) {
        cancelTransition()
        val previous = activeDeck
        val duration = durationMs.coerceIn(400L, 20_000L)
        if (!decks[previous].isPlaying()) {
            decks[previous].stop()
            activeDeck = next
            activeGain = 1f
            standbyGain = 0f
            applyDeckVolumes()
            decks[activeDeck].play()
            return
        }
        activeGain = 1f
        standbyGain = 0f
        applyDeckVolumes()
        decks[next].setVolume(0f)
        decks[next].play()
        transitionThread = Thread({
            val steps = (duration / 35L).coerceIn(12L, 240L).toInt()
            for (step in 0..steps) {
                if (Thread.currentThread().isInterrupted) return@Thread
                val progress = step.toFloat() / steps
                synchronized(this) {
                    if (activeDeck != previous) return@synchronized
                    activeGain = 1f - progress
                    standbyGain = progress
                    applyDeckVolumes()
                }
                try { Thread.sleep((duration / steps).coerceAtLeast(1L)) }
                catch (_: InterruptedException) { return@Thread }
            }
            synchronized(this) {
                if (activeDeck == previous) {
                    decks[previous].stop()
                    activeDeck = next
                    activeGain = 1f
                    standbyGain = 0f
                    applyDeckVolumes()
                }
                transitionThread = null
            }
        }, "SYMPHONY-Crossfade").apply { isDaemon = true; start() }
    }

    @Synchronized
    fun play() = decks[activeDeck].play()

    @Synchronized
    fun pause() {
        decks[0].pause()
        decks[1].pause()
    }

    @Synchronized
    fun toggle() {
        if (isPlaying()) pause() else play()
    }

    @Synchronized
    fun stop() {
        cancelTransition()
        decks.forEach { it.stop() }
        activeGain = 1f
        standbyGain = 0f
    }

    @Synchronized
    fun seekTo(positionMs: Long) = decks[activeDeck].seekTo(positionMs)

    @Synchronized
    fun setVolume(value: Float) {
        masterVolume = value.coerceIn(0f, 1f)
        applyDeckVolumes()
    }

    fun setEqualizer(gainsDb: FloatArray, enabled: Boolean) {
        decks.forEach { it.setEqualizer(gainsDb, enabled) }
    }

    fun setEffects(
        bassEnhancement: Boolean,
        normalization: Boolean,
        peakProtection: Boolean,
        studioClarity: Boolean,
        targetLoudnessDb: Float = -14f,
    ) {
        decks.forEach { deck ->
            deck.dsp.bassEnhancementEnabled = bassEnhancement
            deck.dsp.normalizationEnabled = normalization
            deck.dsp.peakProtectionEnabled = peakProtection
            deck.dsp.studioClarityEnabled = studioClarity
            deck.dsp.setTargetLoudnessDb(targetLoudnessDb)
        }
    }

    fun isPlaying(): Boolean = decks[activeDeck].isPlaying()

    fun isCrossfading(): Boolean = transitionThread?.isAlive == true

    fun audioLevel(): Float = maxOf(decks[0].audioLevel(), decks[1].audioLevel())

    fun positionMs(): Long = decks[activeDeck].positionMs()

    fun durationMs(): Long = decks[activeDeck].durationMs()

    fun currentTrack(): File? = decks[activeDeck].currentTrack()

    fun currentTitle(): String? = decks[activeDeck].currentTitle()

    fun errorMessage(): String? = decks[activeDeck].errorMessage()

    private fun applyDeckVolumes() {
        decks[0].setVolume(masterVolume * if (activeDeck == 0) activeGain else standbyGain)
        decks[1].setVolume(masterVolume * if (activeDeck == 1) activeGain else standbyGain)
    }

    @Synchronized
    private fun cancelTransition() {
        transitionThread?.let { thread ->
            thread.interrupt()
            if (thread !== Thread.currentThread()) runCatching { thread.join(250L) }
        }
        transitionThread = null
    }

    override fun close() {
        synchronized(this) {
            cancelTransition()
            decks.forEach { it.close() }
        }
    }
}
