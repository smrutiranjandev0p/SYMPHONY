package com.symphony.app.ui.playlist

import com.google.common.truth.Truth.assertThat
import com.symphony.app.playback.PlayableTrack
import org.junit.Test

class FlowPlaybackIdentityTest {

    @Test
    fun `plain path matches encoded file URI for same local audio file`() {
        val current = track(playbackUrl = "file:///storage/emulated/0/Music/Revenge%20Over%20Slowed.mp3")
        val selected = track(playbackUrl = "/storage/emulated/0/Music/Revenge Over Slowed.mp3")

        assertThat(sameFlowPlaybackItem(current, selected)).isTrue()
    }

    @Test
    fun `different local files are not mistaken for the same track`() {
        val current = track(playbackUrl = "/storage/emulated/0/Music/FolderA/song.mp3")
        val selected = track(playbackUrl = "/storage/emulated/0/Music/FolderB/song.mp3")

        assertThat(sameFlowPlaybackItem(current, selected)).isFalse()
    }

    @Test
    fun `metadata fallback recognizes active track when player omits local URI`() {
        val current = track(playbackUrl = null)
        val selected = track(playbackUrl = "content://media/external/audio/media/42")

        assertThat(sameFlowPlaybackItem(current, selected)).isTrue()
    }

    @Test
    fun `metadata fallback rejects another artist or album`() {
        val current = track(playbackUrl = null, artist = "1HXSX", album = "Revenge")
        val otherArtist = track(playbackUrl = "content://media/external/audio/media/42", artist = "Other")
        val otherAlbum = track(playbackUrl = "content://media/external/audio/media/42", album = "Different")

        assertThat(sameFlowPlaybackItem(current, otherArtist)).isFalse()
        assertThat(sameFlowPlaybackItem(current, otherAlbum)).isFalse()
    }

    @Test
    fun `video identity must match when either side has a video id`() {
        val current = track(playbackUrl = null, videoId = "abcdefghijk")
        val same = track(playbackUrl = null, videoId = "abcdefghijk")
        val different = track(playbackUrl = null, videoId = "lmnopqrstuv")

        assertThat(sameFlowPlaybackItem(current, same)).isTrue()
        assertThat(sameFlowPlaybackItem(current, different)).isFalse()
    }

    private fun track(
        playbackUrl: String?,
        artist: String = "1HXSX",
        album: String? = "Revenge",
        videoId: String? = null,
    ) = PlayableTrack(
        title = "Revenge (Over Slowed)",
        artist = artist,
        album = album,
        videoId = videoId,
        playbackUrl = playbackUrl,
    )
}
