package com.symphony.app.playback

/** User intent selected by the play/pause transport button. */
internal enum class PlaybackToggleAction {
    PAUSE,
    RESUME,
    RETRY_RECOVERY,
}

/**
 * Resolves a transport-button tap without allowing a recovery retry to
 * override a currently active audio transport.
 */
internal fun playbackToggleAction(
    isCasting: Boolean,
    stateIsPlaying: Boolean,
    stateIsBuffering: Boolean,
    playRequestActive: Boolean,
    recoveryActive: Boolean,
    playerTransportActive: Boolean,
    usbTransportActive: Boolean,
): PlaybackToggleAction {
    if (isCasting) {
        return if (stateIsPlaying || stateIsBuffering) {
            PlaybackToggleAction.PAUSE
        } else {
            PlaybackToggleAction.RESUME
        }
    }

    // A not-yet-resolved explicit play request is intentionally cancellable.
    if (playRequestActive && stateIsBuffering) {
        return PlaybackToggleAction.PAUSE
    }

    // A real transport or a live player state always wins over recovery.
    if (stateIsPlaying || playerTransportActive || usbTransportActive) {
        return PlaybackToggleAction.PAUSE
    }

    // Only a truly stopped player gets the recovery-loop nudge.
    if (recoveryActive && stateIsBuffering) {
        return PlaybackToggleAction.RETRY_RECOVERY
    }

    return PlaybackToggleAction.RESUME
}
