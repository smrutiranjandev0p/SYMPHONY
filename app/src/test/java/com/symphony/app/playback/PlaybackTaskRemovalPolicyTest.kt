package com.symphony.app.playback

import com.google.common.truth.Truth.assertThat
import com.symphony.app.data.local.DEFAULT_STOP_PLAYBACK_ON_TASK_REMOVED
import org.junit.Test

class PlaybackTaskRemovalPolicyTest {

    @Test
    fun `new installs stop playback when removed from Recents`() {
        assertThat(DEFAULT_STOP_PLAYBACK_ON_TASK_REMOVED).isTrue()
        assertThat(
            shouldStopPlaybackOnTaskRemoved(
                stopPlaybackOnTaskRemoved = DEFAULT_STOP_PLAYBACK_ON_TASK_REMOVED,
                hasCurrentTrack = true,
                isActivelyPlaying = true,
            ),
        ).isTrue()
    }

    @Test
    fun `explicit opt out keeps active background playback`() {
        assertThat(
            shouldStopPlaybackOnTaskRemoved(
                stopPlaybackOnTaskRemoved = false,
                hasCurrentTrack = true,
                isActivelyPlaying = true,
            ),
        ).isFalse()
    }

    @Test
    fun `missing or idle track is always cleaned up`() {
        assertThat(shouldStopPlaybackOnTaskRemoved(false, false, false)).isTrue()
        assertThat(shouldStopPlaybackOnTaskRemoved(false, true, false)).isTrue()
    }
}
