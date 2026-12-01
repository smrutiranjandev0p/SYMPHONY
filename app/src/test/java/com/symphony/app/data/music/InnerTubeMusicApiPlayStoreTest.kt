package com.symphony.app.data.music

import android.app.Application
import com.google.common.truth.Truth.assertThat
import com.symphony.app.BuildConfig
import com.symphony.app.data.local.SettingsPreferences
import com.symphony.app.data.ytmusic.YtMusicAuthManager
import io.mockk.mockk
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = Application::class)
class InnerTubeMusicApiPlayStoreTest {
    private fun createApi() = InnerTubeMusicApi(
        http = OkHttpClient.Builder().build(),
        ytAuth = mockk<YtMusicAuthManager>(relaxed = true),
        settingsPreferences = mockk<SettingsPreferences>(relaxed = true),
        appContext = Application(),
    )

    @Test
    fun streamSearchAndDownloadApisFailClosed() = runBlocking {
        if (!BuildConfig.PLAY_STORE_DISTRIBUTION) return@runBlocking
        val api = createApi()
        assertThat(api.peekCachedStream("abcdefghijk")).isNull()
        assertThat(runCatching { api.resolveAudioStream("abcdefghijk") }.exceptionOrNull()).isInstanceOf(IOException::class.java)
        assertThat(runCatching { api.resolveDownloadStream("abcdefghijk") }.exceptionOrNull()).isInstanceOf(IOException::class.java)
        assertThat(api.resolveVideoStreamBundle("abcdefghijk")).isNull()
        assertThat(api.resolveVideoAudioForAlignment("abcdefghijk")).isNull()
        api.warmPlaybackCipher("abcdefghijk")
        api.preWarmPlayback()
        assertThat(api.findBestMatchOrNull("title", "artist")).isNull()
        assertThat(api.findDownloadCandidates("title", "artist")).isEmpty()
        assertThat(api.isPlayable("title", "artist")).isFalse()
        assertThat(runCatching { api.findBestMatch("title", "artist") }.exceptionOrNull()).isInstanceOf(IOException::class.java)
    }

    @Test
    fun innerTubeTransportRejectsRequestsBeforeNetworkAccess() {
        if (!BuildConfig.PLAY_STORE_DISTRIBUTION) return
        val api = createApi()
        val request = Request.Builder().url("https://music.youtube.com/youtubei/v1/player").build()
        assertThat(runCatching { api.innerTubeClient.newCall(request).execute() }.exceptionOrNull()).isInstanceOf(IOException::class.java)
    }
}
