package com.symphony.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jetbrains.skia.Image
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Shared display model for local and online tracks.
 * Local files are read through jaudiotagger; online artwork is fetched from
 * the track's public thumbnail URL and decoded by Skia for the Flow canvas.
 */
data class DesktopTrack(
    val file: File?,
    val title: String,
    val artist: String,
    val album: String,
    val artwork: ImageBitmap?,
    val videoId: String? = null,
    val sourceUrl: String? = null,
    val durationMs: Long? = null,
    val artworkUrl: String? = null,
) {
    val stableId: String get() = videoId ?: file?.absolutePath ?: title + "|" + artist
    val isOnline: Boolean get() = !videoId.isNullOrBlank()
}

object DesktopTrackMetadata {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    fun read(file: File): DesktopTrack {
        val fallback = DesktopTrack(
            file = file,
            title = file.nameWithoutExtension.ifBlank { file.name },
            artist = "Unknown artist",
            album = file.parentFile?.name ?: "Local library",
            artwork = null,
        )
        if (!file.isFile) return fallback

        return runCatching {
            val audio = AudioFileIO.read(file)
            val tag = audio.tag
            val image = tag?.firstArtwork?.binaryData
                ?.takeIf { it.isNotEmpty() }
                ?.let { bytes -> runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull() }
            DesktopTrack(
                file = file,
                title = tag?.getFirst(FieldKey.TITLE)?.takeIf(String::isNotBlank) ?: fallback.title,
                artist = tag?.getFirst(FieldKey.ARTIST)?.takeIf(String::isNotBlank) ?: fallback.artist,
                album = tag?.getFirst(FieldKey.ALBUM)?.takeIf(String::isNotBlank) ?: fallback.album,
                artwork = image,
            )
        }.getOrDefault(fallback)
    }

    fun online(
        videoId: String,
        title: String,
        artist: String,
        album: String,
        artworkUrl: String?,
        durationMs: Long?,
    ): DesktopTrack {
        val artwork = artworkUrl?.takeIf { it.startsWith("https://") }?.let { url ->
            runCatching {
                http.newCall(Request.Builder().url(url).header("User-Agent", "SYMPHONY/Windows").build())
                    .execute().use { response ->
                        if (!response.isSuccessful) null
                        else response.body?.bytes()?.let { Image.makeFromEncoded(it).toComposeImageBitmap() }
                    }
            }.getOrNull()
        }
        return DesktopTrack(
            file = null,
            title = title.ifBlank { "Unknown title" },
            artist = artist.ifBlank { "Unknown artist" },
            album = album,
            artwork = artwork,
            videoId = videoId,
            sourceUrl = "https://music.youtube.com/watch?v=$videoId",
            durationMs = durationMs,
            artworkUrl = artworkUrl,
        )
    }
}
