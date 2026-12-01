package com.symphony.app.data.music

import android.app.Application
import com.google.common.truth.Truth.assertThat
import com.symphony.app.BuildConfig
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = Application::class)
class YouTubeStreamExtractorPlayStoreTest {

    @Test
    fun playStoreVariantCannotResolveYoutubeAudioOrVideoStreams() = runTest {
        if (!BuildConfig.PLAY_STORE_DISTRIBUTION) return@runTest
        val extractor = YouTubeStreamExtractor(mockk<OkHttpClient>(relaxed = true))

        val audioFailure = runCatching { extractor.resolveAudioStream("abcdefghijk") }.exceptionOrNull()
        val videoFailure = runCatching { extractor.resolveVideoStreamBundle("abcdefghijk") }.exceptionOrNull()

        assertThat(audioFailure).isInstanceOf(IOException::class.java)
        assertThat(videoFailure).isInstanceOf(IOException::class.java)
        assertThat(extractor.getSignatureTimestamp("abcdefghijk")).isNull()
        assertThat(extractor.decipherStreamUrl("abcdefghijk", "url=https%3A%2F%2Fexample.com%2Faudio")).isNull()
        val originalUrl = "https://example.com/audio"
        assertThat(extractor.deobfuscateThrottlingParameter("abcdefghijk", originalUrl)).isEqualTo(originalUrl)
        extractor.preWarm()
    }
}
