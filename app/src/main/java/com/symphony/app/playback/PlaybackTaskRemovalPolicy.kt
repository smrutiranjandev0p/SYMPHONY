package com.symphony.app.playback

/**
 * Decides whether an active media session should be stopped after the user
 * removes the app task from Recents. Explicit opt-out is honored; an absent
 * track or an already-idle transport is always cleaned up.
 */
internal fun shouldStopPlaybackOnTaskRemoved(
    stopPlaybackOnTaskRemoved: Boolean,
    hasCurrentTrack: Boolean,
    isActivelyPlaying: Boolean,
): Boolean = stopPlaybackOnTaskRemoved || !hasCurrentTrack || !isActivelyPlaying
