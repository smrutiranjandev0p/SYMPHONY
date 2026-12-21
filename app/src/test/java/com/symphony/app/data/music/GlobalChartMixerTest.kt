package com.symphony.app.data.music

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GlobalChartMixerTest {

    @Test
    fun interleavesMarketsByChartPosition() {
        val india = listOf(
            YouTubeMusicTrack("india-01", "Hindi hit", "India artist"),
            YouTubeMusicTrack("india-02", "Punjabi hit", "India artist 2"),
            YouTubeMusicTrack("shared-01", "Shared track", "Global artist"),
        )
        val korea = listOf(
            YouTubeMusicTrack("korea-01", "K-pop hit", "Korean artist"),
            YouTubeMusicTrack("shared-01", "Shared track", "Global artist"),
            YouTubeMusicTrack("korea-03", "Korean hit 2", "Korean artist 2"),
        )
        val global = listOf(
            YouTubeMusicTrack("global-01", "English hit", "Global artist"),
            YouTubeMusicTrack("global-02", "Latin hit", "Latin artist"),
        )

        val result = interleaveRegionalChartTracks(
            regionalCharts = listOf(india, korea, global),
            perMarketLimit = 3,
        )

        assertThat(result.map { it.videoId }).containsExactly(
            "india-01",
            "korea-01",
            "global-01",
            "india-02",
            "global-02",
            "shared-01",
            "korea-03",
        ).inOrder()
    }

    @Test
    fun dropsBlankIdsAndHonoursPerMarketLimit() {
        val result = interleaveRegionalChartTracks(
            regionalCharts = listOf(
                listOf(
                    YouTubeMusicTrack("", "Not playable", "Artist"),
                    YouTubeMusicTrack("india-02", "Second", "Artist"),
                    YouTubeMusicTrack("india-03", "Third", "Artist"),
                ),
                listOf(
                    YouTubeMusicTrack("korea-01", "First", "Artist"),
                    YouTubeMusicTrack("korea-02", "Second", "Artist"),
                ),
            ),
            perMarketLimit = 2,
        )

        assertThat(result.map { it.videoId }).containsExactly(
            "korea-01",
            "india-02",
            "korea-02",
        ).inOrder()
    }

    @Test
    fun nonPositiveLimitReturnsNoTracks() {
        assertThat(
            interleaveRegionalChartTracks(
                regionalCharts = listOf(listOf(YouTubeMusicTrack("india-01", "Hit", "Artist"))),
                perMarketLimit = 0,
            ),
        ).isEmpty()
    }
}
