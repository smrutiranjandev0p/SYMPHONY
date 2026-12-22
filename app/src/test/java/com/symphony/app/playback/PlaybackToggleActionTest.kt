package com.symphony.app.playback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlaybackToggleActionTest {

    @Test
    fun `active player pauses even while recovery reports buffering`() {
        assertThat(
            playbackToggleAction(
                isCasting = false,
                stateIsPlaying = false,
                stateIsBuffering = true,
                playRequestActive = false,
                recoveryActive = true,
                playerTransportActive = true,
                usbTransportActive = false,
            ),
        ).isEqualTo(PlaybackToggleAction.PAUSE)
    }

    @Test
    fun `recovery retry is used only when transport is actually stopped`() {
        assertThat(
            playbackToggleAction(
                isCasting = false,
                stateIsPlaying = false,
                stateIsBuffering = true,
                playRequestActive = false,
                recoveryActive = true,
                playerTransportActive = false,
                usbTransportActive = false,
            ),
        ).isEqualTo(PlaybackToggleAction.RETRY_RECOVERY)
    }

    @Test
    fun `active USB transport pauses`() {
        assertThat(
            playbackToggleAction(
                isCasting = false,
                stateIsPlaying = false,
                stateIsBuffering = false,
                playRequestActive = false,
                recoveryActive = true,
                playerTransportActive = false,
                usbTransportActive = true,
            ),
        ).isEqualTo(PlaybackToggleAction.PAUSE)
    }

    @Test
    fun `buffering explicit request remains cancellable`() {
        assertThat(
            playbackToggleAction(
                isCasting = false,
                stateIsPlaying = false,
                stateIsBuffering = true,
                playRequestActive = true,
                recoveryActive = false,
                playerTransportActive = false,
                usbTransportActive = false,
            ),
        ).isEqualTo(PlaybackToggleAction.PAUSE)
    }

    @Test
    fun `normal paused transport resumes`() {
        assertThat(
            playbackToggleAction(
                isCasting = false,
                stateIsPlaying = false,
                stateIsBuffering = false,
                playRequestActive = false,
                recoveryActive = false,
                playerTransportActive = false,
                usbTransportActive = false,
            ),
        ).isEqualTo(PlaybackToggleAction.RESUME)
    }

    @Test
    fun `cast transport follows the cast playback state`() {
        assertThat(
            playbackToggleAction(
                isCasting = true,
                stateIsPlaying = true,
                stateIsBuffering = false,
                playRequestActive = false,
                recoveryActive = false,
                playerTransportActive = false,
                usbTransportActive = false,
            ),
        ).isEqualTo(PlaybackToggleAction.PAUSE)
    }
}
