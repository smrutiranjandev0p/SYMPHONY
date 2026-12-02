package com.symphony.app.data.music

/**
 * Typed boundary between common playback orchestration and the APK-only
 * NewPipe implementation. The Play Store variant compiles this contract but
 * not the implementation, so no extractor implementation can enter its DEX.
 */
internal interface YouTubeStreamResolver {
    fun invalidateCache(videoId: String)

    fun invalidatePlayerState(videoId: String)

    suspend fun resolveVideoStreamBundle(videoId: String): SyncedVideoStreamBundle

    suspend fun resolveAudioStream(
        videoId: String,
        preferM4a: Boolean = false,
        preferOpus: Boolean = false,
        maxBitrateBps: Int? = null,
    ): YouTubeAudioStream

    fun probePlayableVideo(stream: YouTubeVideoStream): Boolean

    suspend fun getSignatureTimestamp(videoId: String): Int?

    fun decipherStreamUrl(videoId: String, signatureCipher: String): String?
}

/** Source compatibility for tests that mock the old concrete extractor type. */
internal typealias YouTubeStreamExtractor = YouTubeStreamResolver
