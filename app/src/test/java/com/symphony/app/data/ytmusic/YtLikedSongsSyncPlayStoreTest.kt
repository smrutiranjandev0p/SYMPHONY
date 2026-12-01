package com.symphony.app.data.ytmusic

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.symphony.app.BuildConfig
import com.symphony.app.data.music.InnerTubeMusicApi
import com.symphony.app.data.playlist.PlaylistRepository
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = Application::class)
class YtLikedSongsSyncPlayStoreTest {

    @Test
    fun playStoreVariantNeverStartsOrRunsRemoteLikedSongsSync() = runTest {
        if (!BuildConfig.PLAY_STORE_DISTRIBUTION) return@runTest

        val api = mockk<InnerTubeMusicApi>(relaxed = true)
        val sync = YtLikedSongsSync(
            dataStore = mockk<DataStore<Preferences>>(relaxed = true),
            playlists = mockk<PlaylistRepository>(relaxed = true),
            innerTube = api,
            auth = mockk<YtMusicAuthManager>(relaxed = true),
            applicationScope = backgroundScope,
        )

        sync.start()
        sync.syncNow()

        coVerify(exactly = 0) { api.fetchAccountInfo() }
        coVerify(exactly = 0) { api.setVideoLike(any(), any(), any()) }
        coVerify(exactly = 0) { api.fetchPlaylist("LM", any(), any(), any()) }
    }
}
