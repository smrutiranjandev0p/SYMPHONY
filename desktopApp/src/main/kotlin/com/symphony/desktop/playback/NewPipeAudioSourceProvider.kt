package com.symphony.desktop.playback

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request as OkHttpRequest
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.services.youtube.YoutubeService
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.IOException
import java.util.concurrent.TimeUnit

/** JVM NewPipe fallback that resolves a playable audio stream descriptor. */
class NewPipeAudioSourceProvider(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS).build(),
) : AudioSourceProvider {
    override val id = "newpipe"
    @Volatile private var initialized = false

    override suspend fun resolve(track: SourceTrack): ResolvedAudioSource? = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(track.sourceUrl ?: track.id)
        if (videoId.isBlank()) return@withContext null
        initialize()
        val info = try {
            StreamInfo.getInfo(YoutubeService(0), "https://www.youtube.com/watch?v=$videoId")
        } catch (error: Exception) {
            throw IOException("NewPipe resolution failed", error)
        }
        val stream = info.audioStreams
            .filter { !it.content.isNullOrBlank() }
            .sortedWith(compareBy<org.schabi.newpipe.extractor.stream.AudioStream> {
                val mime = it.format?.mimeType.orEmpty()
                if (mime.contains("webm", true) || it.codec?.contains("opus", true) == true) 0 else 1
            }.thenByDescending { maxOf(it.averageBitrate, it.bitrate) })
            .firstOrNull() ?: return@withContext null
        val url = stream.content
        if (!url.startsWith("https://")) return@withContext null
        ResolvedAudioSource(
            trackId = track.id, title = info.name ?: track.title, streamUrl = url,
            mimeType = stream.format?.mimeType,
            bitrateBps = maxOf(stream.averageBitrate, stream.bitrate).let { if (it < 10_000) it * 1_000 else it },
            durationMs = info.duration.takeIf { it > 0 }?.times(1_000L),
            headers = mapOf("User-Agent" to "Mozilla/5.0", "Referer" to "https://www.youtube.com/"),
            expiresAtEpochMs = url.substringAfter("expire=", "").substringBefore('&').toLongOrNull()?.times(1_000L),
            provider = id,
        )
    }

    private fun initialize() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            NewPipe.init(JvmNewPipeDownloader(http))
            initialized = true
        }
    }

    private fun extractVideoId(value: String): String {
        val uri = runCatching { java.net.URI(value) }.getOrNull() ?: return value
        return when {
            uri.host?.contains("youtu.be", true) == true -> uri.path.trim('/')
            uri.rawQuery != null -> uri.rawQuery.split('&').firstOrNull { it.startsWith("v=") }?.substringAfter('=')
            else -> value
        }.orEmpty()
    }
}

private class JvmNewPipeDownloader(private val http: OkHttpClient) : Downloader() {
    override fun execute(request: Request): Response {
        val builder = OkHttpRequest.Builder().url(request.url())
            .method(request.httpMethod(), request.dataToSend()?.let { okhttp3.RequestBody.create(null, it) })
        request.headers().forEach { (name, values) -> values.forEach { builder.addHeader(name, it) } }
        if (request.headers().keys.none { it.equals("User-Agent", true) }) builder.header("User-Agent", "Mozilla/5.0")
        http.newCall(builder.build()).execute().use { response ->
            return Response(response.code, response.message, response.headers.toMultimap(),
                response.body?.string().orEmpty(), response.request.url.toString())
        }
    }
}
