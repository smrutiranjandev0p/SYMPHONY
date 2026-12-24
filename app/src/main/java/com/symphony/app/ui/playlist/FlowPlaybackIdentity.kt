package com.symphony.app.ui.playlist

import com.symphony.app.data.generate.LocalAudioFormats
import com.symphony.app.data.generate.normalizeTrackText
import com.symphony.app.playback.PlayableTrack
import java.net.URLDecoder

/**
 * Identifies the item represented by the local Flow page and the active
 * Media3 transport. File paths can be exposed as plain paths or file:// URIs;
 * if one side lacks a URI, use conservative track metadata as a fallback.
 *
 * When both sides have local URIs, the URI identity is authoritative. This
 * prevents two distinct local files with identical tags from being confused.
 */
internal fun sameFlowPlaybackItem(
    current: PlayableTrack?,
    selected: PlayableTrack,
): Boolean {
    val active = current ?: return false
    val activeLocal = normalizedLocalPlaybackUrl(active.playbackUrl)
    val selectedLocal = normalizedLocalPlaybackUrl(selected.playbackUrl)

    if (activeLocal != null && selectedLocal != null) {
        return activeLocal == selectedLocal
    }

    val activeVideoId = active.videoId?.takeIf(String::isNotBlank)
    val selectedVideoId = selected.videoId?.takeIf(String::isNotBlank)
    if (activeVideoId != null || selectedVideoId != null) {
        return activeVideoId != null && activeVideoId == selectedVideoId
    }

    val sameTitle = active.title.normalizeTrackText()
        .equals(selected.title.normalizeTrackText(), ignoreCase = true)
    val sameArtist = active.artist.normalizeTrackText()
        .equals(selected.artist.normalizeTrackText(), ignoreCase = true)
    if (!sameTitle || !sameArtist || active.title.isBlank() || active.artist.isBlank()) return false

    val activeAlbum = active.album?.normalizeTrackText().orEmpty()
    val selectedAlbum = selected.album?.normalizeTrackText().orEmpty()
    if (activeAlbum.isNotBlank() && selectedAlbum.isNotBlank() &&
        !activeAlbum.equals(selectedAlbum, ignoreCase = true)
    ) return false

    return true
}

private fun normalizedLocalPlaybackUrl(value: String?): String? {
    val local = LocalAudioFormats.importedPathOrNull(value) ?: return null
    if (local.startsWith("content://")) return local
    // URLDecoder treats '+' as a space, but '+' is a valid file-name character.
    return runCatching {
        URLDecoder.decode(local.replace("+", "%2B"), "UTF-8")
    }.getOrDefault(local)
}
