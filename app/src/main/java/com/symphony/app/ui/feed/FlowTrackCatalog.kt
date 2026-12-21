package com.symphony.app.ui.feed

import com.symphony.app.data.feed.FeedData
import com.symphony.app.data.music.HomeShelfItem
import com.symphony.app.data.music.YouTubeMusicTrack

/**
 * Builds Flow's first-session catalogue.
 *
 * YouTube Music's chart response is already ordered by the selected regional
 * chart. Keep that order at the front of Flow, then blend in personal and
 * discovery shelves. A currently playing YouTube track is pinned first so
 * opening Flow never unexpectedly replaces the user's active song.
 */
internal fun buildFlowTrackCatalog(
    feedData: FeedData,
    currentTrack: YouTubeMusicTrack? = null,
): List<YouTubeMusicTrack> = buildList {
    currentTrack?.let(::add)
    addAll(feedData.charts)
    addAll(feedData.quickPicks)
    addAll(feedData.freshFinds)
    addAll(feedData.ytRecentSongs)
    addAll(feedData.ytLikedSongs)
    addAll(feedData.becauseYouListenTo?.items.orEmpty())
    addAll(
        feedData.nativeShelves.flatMap { shelf ->
            shelf.items.filterIsInstance<HomeShelfItem.Track>().map { it.track }
        },
    )
}.filter { it.videoId.isNotBlank() }
    .distinctBy(YouTubeMusicTrack::videoId)
