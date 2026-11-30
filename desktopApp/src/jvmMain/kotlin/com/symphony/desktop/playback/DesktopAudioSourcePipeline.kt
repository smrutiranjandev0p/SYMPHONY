package com.symphony.desktop.playback

import com.symphony.desktop.DesktopTrack

/**
 * Owns the desktop source providers and their expiring stream cache.
 * InnerTubeX is lazily initialized; if its optional runtime is unavailable or
 * its reflected API changes, NewPipe still remains available as fallback.
 */
class DesktopAudioSourcePipeline : AutoCloseable {
    private val innerTubeX = object : AudioSourceProvider, AutoCloseable {
        override val id: String = "innertubex"
        private val delegate by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
            runCatching { InnerTubeXDesktopProvider() }.getOrNull()
        }

        override suspend fun resolve(track: SourceTrack): ResolvedAudioSource? =
            delegate?.resolve(track)

        override fun close() {
            delegate?.close()
        }
    }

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
