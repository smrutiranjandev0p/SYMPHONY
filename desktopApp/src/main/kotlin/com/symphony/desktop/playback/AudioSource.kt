package com.symphony.desktop.playback

data class ResolvedAudioSource(
    val trackId: String, val title: String, val streamUrl: String,
    val mimeType: String?, val bitrateBps: Int?, val durationMs: Long?,
    val headers: Map<String, String> = emptyMap(),
    val expiresAtEpochMs: Long? = null, val provider: String, val loudnessDb: Double? = null,
)
interface AudioSourceProvider {
    val id: String
    suspend fun resolve(track: SourceTrack): ResolvedAudioSource?
}
data class SourceTrack(val id: String, val title: String, val artist: String? = null,
    val durationMs: Long? = null, val sourceUrl: String? = null)
class SourceResolutionException(message: String, cause: Throwable? = null) : Exception(message, cause)
