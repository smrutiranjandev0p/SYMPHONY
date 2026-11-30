package com.symphony.desktop.playback

import com.symphony.desktop.DesktopTrack

/**
 * Owns the desktop source providers and their expiring stream cache.
 * Primary is the real InnerTubeX JVM extractor; NewPipe is the fallback.
 */
class DesktopAudioSourcePipeline : AutoCloseable {
    private val innerTubeX = InnerTubeXDesktopProvider()
    private val newPipe = NewPipeAudioSourceProvider()
    private val resolver = AudioSourceResolver(innerTubeX, newPipe)

    suspend fun resolve(track: DesktopTrack): ResolvedAudioSource {
        val videoId = track.videoId ?: throw SourceResolutionException("This track is not an online source")
        return resolver.resolve(
            SourceTrack(
                id = videoId,
                title = track.title,
                artist = track.artist,
                durationMs = track.durationMs,
                sourceUrl = track.sourceUrl,
            ),
        )
    }

    fun invalidate(videoId: String) = resolver.invalidate(videoId)

    override fun close() {
        resolver.clear()
        innerTubeX.close()
    }
}
