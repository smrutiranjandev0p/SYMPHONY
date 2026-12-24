package com.symphony.app.playback

/**
 * Decides whether active playback should be stopped when the app task is
 * removed from Android Recents. The explicit preference can keep playback
 * alive; missing or already-idle sessions are always cleaned up.
 */
internal fun shouldStopPlaybackOnTaskRemoved(
    stopPlaybackOnTaskRemoved: Boolean,
    hasCurrentTrack: Boolean,
    isActivelyPlaying: Boolean,
): Boolean = stopPlaybackOnTaskRemoved || !hasCurrentTrack || !isActivelyPlaying
