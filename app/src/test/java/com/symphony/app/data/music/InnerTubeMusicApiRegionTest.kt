package com.symphony.app.data.music

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.google.common.truth.Truth.assertThat
import com.symphony.app.data.local.SettingsPreferences
import com.symphony.app.data.ytmusic.YtMusicAuthManager
import io.mockk.every
import io.mockk.mockk
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class InnerTubeMusicApiRegionTest {

    private val previousLocale = Locale.getDefault()
    private lateinit var api: InnerTubeMusicApi

    @Before
    fun setUp() {
        Locale.setDefault(Locale("en", "IN"))
        val settings = mockk<SettingsPreferences>(relaxed = true)
        every { settings.readLanguageTagSync() } returns "en"

        api = InnerTubeMusicApi(
            http = OkHttpClient(),
            streamExtractor = mockk(relaxed = true),
            innerTubeXExtractor = mockk(relaxed = true),
            ytAuth = mockk<YtMusicAuthManager>(relaxed = true),
            settingsPreferences = settings,
            appContext = mockk<Context>(relaxed = true),
        )
    }

    @After
    fun tearDown() {
        Locale.setDefault(previousLocale)
    }

    @Test
    fun englishInterfaceOnIndianDeviceUsesIndiaAsMusicMarket() {
        assertThat(api.getEffectiveHlGl()).isEqualTo("en" to "IN")
    }
}
