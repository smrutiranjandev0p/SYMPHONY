package com.symphony.app.data.music

import com.google.common.truth.Truth.assertThat
import com.symphony.app.data.local.SettingsPreferences
import com.symphony.app.data.ytmusic.YtMusicAuthManager
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class InnerTubeMusicMarketOverrideTest {

    private fun createApi(): InnerTubeMusicApi {
        val settings = mockk<SettingsPreferences>(relaxed = true)
        every { settings.readLanguageTagSync() } returns "en"
        return InnerTubeMusicApi(
            http = OkHttpClient(),
            streamExtractor = mockk(relaxed = true),
            innerTubeXExtractor = mockk(relaxed = true),
            ytAuth = mockk<YtMusicAuthManager>(relaxed = true),
            settingsPreferences = settings,
            appContext = mockk(relaxed = true),
        )
    }

    @Test
    fun chartRequestCanOverrideMarketWithoutChangingDefaultRegion() {
        val api = createApi()
        val savedRegion = api.getEffectiveHlGl().second

        val koreaContext = api.context(
            name = "WEB_REMIX",
            version = "1",
            visitorData = null,
            regionOverride = "KR",
        )
        val koreaClient = koreaContext.getValue("client").jsonObject

        assertThat(koreaClient.getValue("gl").jsonPrimitive.content).isEqualTo("KR")
        assertThat(api.getEffectiveHlGl().second).isEqualTo(savedRegion)
    }

    @Test
    fun invalidMarketOverrideFallsBackToSavedRegion() {
        val api = createApi()
        val savedRegion = api.getEffectiveHlGl().second

        val requestContext = api.context(
            name = "WEB_REMIX",
            version = "1",
            visitorData = null,
            regionOverride = "KOREA",
        )
        val client = requestContext.getValue("client").jsonObject

        assertThat(client.getValue("gl").jsonPrimitive.content).isEqualTo(savedRegion)
    }

    @Test
    fun cleanContextRetryPreservesExplicitChartMarket() {
        val api = createApi()
        val body = buildJsonObject {
            put(
                "context",
                api.context(
                    name = "WEB_REMIX",
                    version = "1",
                    visitorData = "visitor",
                    regionOverride = "KR",
                ),
            )
        }

        val cleanBody = with(api) { body.withCleanClientContext("KR") }
        val cleanClient = cleanBody.getValue("context").jsonObject.getValue("client").jsonObject

        assertThat(cleanClient.getValue("hl").jsonPrimitive.content).isEqualTo("en")
        assertThat(cleanClient.getValue("gl").jsonPrimitive.content).isEqualTo("KR")
        assertThat(cleanClient.containsKey("visitorData")).isFalse()
    }
}
