package com.symphony.app.data.music

/**
 * Round-robins ordered chart results from multiple regions by chart position.
 * This keeps one country's catalogue from filling the whole discovery batch.
 */
internal fun interleaveRegionalChartTracks(
    regionalCharts: List<List<YouTubeMusicTrack>>,
    perMarketLimit: Int,
): List<YouTubeMusicTrack> {
    if (perMarketLimit <= 0 || regionalCharts.isEmpty()) return emptyList()

    val seenVideoIds = mutableSetOf<String>()
    return buildList {
        repeat(perMarketLimit) { chartPosition ->
            regionalCharts.forEach { chart ->
                chart.getOrNull(chartPosition)
                    ?.takeIf { it.videoId.isNotBlank() && seenVideoIds.add(it.videoId) }
                    ?.let(::add)
            }
        }
    }
}
