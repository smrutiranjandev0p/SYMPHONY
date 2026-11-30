package com.symphony.desktop

import com.github.kwhat.jnativehook.GlobalScreen
import com.github.kwhat.jnativehook.NativeHookException
import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener
import java.util.logging.Level
import java.util.logging.Logger

/**
 * Windows global media-key bridge using the native keyboard hook.
 * Handlers are replaceable so Compose can provide the current player callbacks.
 */
object DesktopMediaKeyService {
    @Volatile private var playPause: (() -> Unit)? = null
    @Volatile private var next: (() -> Unit)? = null
    @Volatile private var previous: (() -> Unit)? = null
    @Volatile private var started = false

    private val listener = object : NativeKeyListener {
        override fun nativeKeyPressed(event: NativeKeyEvent) {
            when (event.keyCode) {
                NativeKeyEvent.VC_MEDIA_PLAY -> playPause?.invoke()
                NativeKeyEvent.VC_MEDIA_NEXT -> next?.invoke()
                NativeKeyEvent.VC_MEDIA_PREVIOUS -> previous?.invoke()
            }
        }
        override fun nativeKeyReleased(event: NativeKeyEvent) = Unit
        override fun nativeKeyTyped(event: NativeKeyEvent) = Unit
    }

    fun setHandlers(onPlayPause: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit) {
        playPause = onPlayPause
        next = onNext
        previous = onPrevious
    }

    @Synchronized
    fun start() {
        if (started) return
        runCatching {
            Logger.getLogger(GlobalScreen::class.java.packageName).level = Level.OFF
            GlobalScreen.registerNativeHook()
            GlobalScreen.addNativeKeyListener(listener)
            started = true
        }.onFailure { error ->
            if (error is NativeHookException) {
                // The application remains fully usable through its on-screen controls.
            }
        }
    }

    @Synchronized
    fun stop() {
        if (!started) return
        runCatching { GlobalScreen.removeNativeKeyListener(listener) }
        runCatching { GlobalScreen.unregisterNativeHook() }
        started = false
        playPause = null
        next = null
        previous = null
    }
}
