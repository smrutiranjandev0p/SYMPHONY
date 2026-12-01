package com.symphony.app.data.music

import android.app.Application
import com.google.common.truth.Truth.assertThat
import com.symphony.app.BuildConfig
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = Application::class)
class YouTubeStreamExtractorPlayStoreTest {

    @Test
    fun playStoreVariantDoesNotPackageTheApkOnlyExtractorOrStartupBridge() {
        if (!BuildConfig.PLAY_STORE_DISTRIBUTION) return

        val implementation = runCatching {
            Class.forName("com.symphony.app.data.music.ApkOnlyYouTubeStreamExtractor")
        }
        assertThat(implementation.exceptionOrNull()).isInstanceOf(ClassNotFoundException::class.java)

        val startupBridge = runCatching {
            Class.forName("com.symphony.app.ApkOnlyStartup")
        }
        assertThat(startupBridge.exceptionOrNull()).isInstanceOf(ClassNotFoundException::class.java)
    }
}
