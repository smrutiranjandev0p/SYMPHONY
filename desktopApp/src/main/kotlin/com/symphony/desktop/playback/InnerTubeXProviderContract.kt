package com.symphony.desktop.playback

/**
 * JVM adapter boundary for the primary InnerTubeX provider.
 * Android's existing extractor depends on Android Context and Android auth/token
 * services, so it must be ported behind this interface rather than copied.
 */
interface InnerTubeXDesktopAdapter : AudioSourceProvider {
    override val id: String get() = "innertubex"
}
