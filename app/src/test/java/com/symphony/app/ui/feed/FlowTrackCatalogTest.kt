package com.symphony.app.ui.feed

import com.google.common.truth.Truth.assertThat
import com.symphony.app.data.feed.FeedData
import com.symphony.app.data.music.YouTubeMusicTrack
import org.junit.Test

class FlowTrackCatalogTest {

    @Test
    fun regionalChartTracksLeadTheFirstFlowQueue() {
        val chartOne = YouTubeMusicTrack("chart-video-01", "Chart One", "Artist One")
        val chartTwo = YouTubeMusicTrack("chart-video-02", "Chart Two", "Artist Two")
        val personalPick = YouTubeMusicTrack("personal-video", "Personal Pick", "Artist Three")
        val freshFind = YouTubeMusicTrack("fresh-video", "Fresh Find", "Artist Four")

        val result = buildFlowTrackCatalog(
            FeedData(
                quickPicks = listOf(personalPick),
                charts = listOf(chartOne, chartTwo),
                freshFinds = listOf(freshFind),
            ),
        )

        assertThat(result.map { it.videoId }).containsExactly(
            "chart-video-01",
            "chart-video-02",
            "personal-video",
            "fresh-video",
        ).inOrder()
    }

    @Test
    fun currentSongStaysPinnedAndDuplicatesAreRemoved() {
        val current = YouTubeMusicTrack("chart-video-01", "Currently Playing", "Artist One")
        val chartOne = YouTubeMusicTrack("chart-video-01", "Chart One", "Artist One")
        val chartTwo = YouTubeMusicTrack("chart-video-02", "Chart Two", "Artist Two")
        val personalPick = YouTubeMusicTrack("chart-video-02", "Duplicate Pick", "Artist Two")

        val result = buildFlowTrackCatalog(
            FeedData(
                quickPicks = listOf(personalPick),
                charts = listOf(chartOne, chartTwo),
            ),
            currentTrack = current,
        )

        assertThat(result.map { it.videoId }).containsExactly(
            "chart-video-01",
            "chart-video-02",
        ).inOrder()
        assertThat(result.first().title).isEqualTo("Currently Playing")
    }

    @Test
    fun blankVideoIdsAreExcluded() {
        val blank = YouTubeMusicTrack("", "No playable id", "Artist")
        val valid = YouTubeMusicTrack("valid-video-01", "Valid", "Artist")

        val result = buildFlowTrackCatalog(
            FeedData(charts = listOf(blank, valid)),
        )

        assertThat(result).containsExactly(valid)
    }
}
