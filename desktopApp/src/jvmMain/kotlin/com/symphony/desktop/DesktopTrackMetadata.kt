package com.symphony.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.io.File

/**
 * Desktop-side metadata model. The Android app reads the same tags through
 * Android media providers; Windows reads the embedded tags directly.
 */
data class DesktopTrack(
    val file: File,
    val title: String,
    val artist: String,
    val album: String,
    val artwork: ImageBitmap?,
) {
    val stableId: String get() = file.absolutePath
}

object DesktopTrackMetadata {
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
}
