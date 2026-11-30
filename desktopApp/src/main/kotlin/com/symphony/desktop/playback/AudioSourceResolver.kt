package com.symphony.desktop.playback

import kotlinx.coroutines.CancellationException
import java.util.concurrent.ConcurrentHashMap

/** InnerTubeX-first provider coordinator with NewPipe fallback and expiring cache. */
class AudioSourceResolver(
    private val innerTubeX: AudioSourceProvider,
    private val newPipe: AudioSourceProvider,
    private val expirySafetyMs: Long = 30_000L,
) {
    private val cache = ConcurrentHashMap<String, ResolvedAudioSource>()

    suspend fun resolve(track: SourceTrack): ResolvedAudioSource {
        require(track.id.isNotBlank()) { "Track id is required" }
        cache[track.id]?.let { cached ->
            if (cached.expiresAtEpochMs == null ||
                cached.expiresAtEpochMs - System.currentTimeMillis() > expirySafetyMs) return cached
            cache.remove(track.id, cached)
        }
        val primary = attempt(innerTubeX, track)
        val resolved = primary ?: attempt(newPipe, track)
            ?: throw SourceResolutionException("No provider could resolve ${track.title}")
        if (resolved.trackId != track.id) throw SourceResolutionException("Resolved track identity mismatch")
        cache[track.id] = resolved
        return resolved
    }

    private suspend fun attempt(provider: AudioSourceProvider, track: SourceTrack): ResolvedAudioSource? =
        try { provider.resolve(track) } catch (error: CancellationException) { throw error }
        catch (_: Exception) { null }

    fun invalidate(trackId: String) { cache.remove(trackId) }
    fun clear() { cache.clear() }
}
