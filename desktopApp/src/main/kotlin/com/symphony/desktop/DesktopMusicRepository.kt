package com.symphony.desktop

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.withLock

/**
 * Signed-out YouTube Music WEB_REMIX search client.
 *
 * API key and client version are discovered from the live music.youtube.com
 * bootstrap page; no account cookie, credential, or embedded secret is stored.
 * This is for discovery metadata only. Playback URL resolution is delegated to
 * InnerTubeX first and NewPipe second.
 */
class DesktopMusicRepository(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build(),
) {
    @Volatile private var bootstrap: Bootstrap? = null
    private val chartsMutex = kotlinx.coroutines.sync.Mutex()
    @Volatile private var regionalChartsCache: Triple<String, Long, List<DesktopTrack>>? = null

    suspend fun search(query: String, limit: Int = 30): List<DesktopTrack> =
        searchInMarket(query, limit, market = "IN")

    /**
     * Mirrors Android v3.5's public cross-market chart discovery:
     * request the native FEmusic_charts browse for each market, then
     * round-robin the chart positions so one region cannot dominate.
     */
    suspend fun searchRegionalCharts(
        preferredMarket: String = "IN",
        perMarketLimit: Int = 16,
    ): List<DesktopTrack> = chartsMutex.withLock {
        val now = System.currentTimeMillis()
        val cacheKey = preferredMarket.uppercase()
        regionalChartsCache?.let { (cachedMarket, fetchedAt, tracks) ->
            if (cachedMarket == cacheKey && now - fetchedAt < CHARTS_CACHE_TTL_MS) return@withLock tracks
        }
        val markets = (listOf(preferredMarket) + CROSS_MARKET_REGIONS)
            .map { it.uppercase() }
            .distinct()
            .take(MAX_CHART_MARKETS)
        val regionalCharts = coroutineScope {
            markets.map { market ->
                async(Dispatchers.IO) {
                    runCatching { browseChartTracks(market).take(perMarketLimit.coerceIn(1, 40)) }
                        .getOrDefault(emptyList())
                }
            }.awaitAll()
        }
        val mixed = interleaveDesktopCharts(regionalCharts, perMarketLimit.coerceIn(1, 40))
        if (mixed.isNotEmpty()) regionalChartsCache = Triple(cacheKey, now, mixed)
        mixed
    }

    private suspend fun searchInMarket(query: String, limit: Int, market: String): List<DesktopTrack> {
        val normalized = query.trim()
        require(normalized.isNotEmpty()) { "Enter a song, artist or album to search" }
        val config = bootstrap ?: fetchBootstrap().also { bootstrap = it }
        val body = JSONObject()
            .put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "WEB_REMIX")
                        .put("clientVersion", config.clientVersion)
                        .put("hl", "en")
                        .put("gl", market),
                ),
            )
            .put("query", normalized)
            .toString()

        val request = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/search?key=${config.apiKey}&prettyPrint=false")
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", config.userAgent)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", config.clientVersion)
            .build()

        val responseText = http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 401 || response.code == 403) bootstrap = null
                throw IOException("YouTube Music search returned HTTP ${response.code}")
            }
            response.body?.string() ?: throw IOException("YouTube Music returned an empty search response")
        }
        val root = JSONObject(responseText)
        val renderers = mutableListOf<JSONObject>()
        collectObjects(root, "musicResponsiveListItemRenderer", renderers)
        return renderers.asSequence()
            .mapNotNull(::toTrack)
            .distinctBy { it.videoId }
            .take(limit.coerceIn(1, 100))
            .toList()
    }

    private fun browseChartTracks(market: String): List<DesktopTrack> {
        val config = bootstrap ?: fetchBootstrap().also { bootstrap = it }
        val body = JSONObject()
            .put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "WEB_REMIX")
                        .put("clientVersion", config.clientVersion)
                        .put("hl", "en")
                        .put("gl", market),
                ),
            )
            .put("browseId", CHARTS_BROWSE_ID)
            .toString()
        val request = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/browse?key=${config.apiKey}&prettyPrint=false")
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", config.userAgent)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", config.clientVersion)
            .build()
        val responseText = http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 401 || response.code == 403) bootstrap = null
                throw IOException("YouTube Music charts for $market returned HTTP ${response.code}")
            }
            response.body?.string() ?: throw IOException("YouTube Music returned an empty chart response")
        }
        val root = JSONObject(responseText)
        val renderers = mutableListOf<JSONObject>()
        collectObjects(root, "musicResponsiveListItemRenderer", renderers)
        return renderers.asSequence()
            .mapNotNull(::toTrack)
            .distinctBy { it.videoId }
            .toList()
    }

    private fun fetchBootstrap(): Bootstrap {
        val request = Request.Builder()
            .url("https://music.youtube.com/")
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()
        val html = http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Unable to initialize YouTube Music search (HTTP ${response.code})")
            response.body?.string() ?: throw IOException("YouTube Music bootstrap page is empty")
        }
        val key = Regex("""["']INNERTUBE_API_KEY["']\s*:\s*["']([^"']+)["']""")
            .find(html)?.groupValues?.getOrNull(1)
            ?: throw IOException("YouTube Music API key was not found in the bootstrap page")
        val version = Regex("""["']INNERTUBE_CLIENT_VERSION["']\s*:\s*["']([^"']+)["']""")
            .find(html)?.groupValues?.getOrNull(1)
            ?: throw IOException("YouTube Music client version was not found in the bootstrap page")
        return Bootstrap(key, version, USER_AGENT)
    }

    private fun toTrack(renderer: JSONObject): DesktopTrack? {
        val videoId = findString(renderer, "videoId")?.takeIf { VIDEO_ID.matches(it) } ?: return null
        val columns = renderer.optJSONArray("flexColumns") ?: return null
        val title = columns.optJSONObject(0)?.let(::renderedText).orEmpty()
        val subtitle = columns.optJSONObject(1)?.let(::renderedText).orEmpty()
        if (title.isBlank()) return null
        val parts = subtitle.split(" • ").map(String::trim).filter(String::isNotBlank)
        val artist = parts.firstOrNull().orEmpty()
        val album = parts.drop(1).lastOrNull().orEmpty()
        val duration = columns.optJSONObject(2)?.let(::renderedText)?.let(::parseDuration)
        val artworkUrl = findThumbnail(renderer)
        return DesktopTrackMetadata.online(videoId, title, artist, album, artworkUrl, duration)
    }

    private fun renderedText(column: JSONObject): String {
        val text = findObject(column, "text") ?: return ""
        val simple = text.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = text.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
    }

    private fun parseDuration(value: String): Long? {
        val pieces = value.trim().split(':').mapNotNull(String::toLongOrNull)
        if (pieces.isEmpty() || pieces.size > 3) return null
        return pieces.fold(0L) { total, part -> total * 60L + part }.times(1_000L)
    }

    private fun findThumbnail(root: JSONObject): String? {
        fun find(value: Any?): String? = when (value) {
            is JSONObject -> {
                val thumbnails = value.optJSONArray("thumbnails")
                val fromArray = thumbnails?.let { array ->
                    (0 until array.length()).mapNotNull { index ->
                        array.optJSONObject(index)?.optString("url")?.takeIf(String::isNotBlank)
                    }.lastOrNull()
                }
                fromArray ?: run {
                    val keys = value.keys()
                    var found: String? = null
                    while (keys.hasNext() && found == null) found = find(value.opt(keys.next()))
                    found
                }
            }
            is JSONArray -> {
                var found: String? = null
                for (index in 0 until value.length()) {
                    if (found != null) break
                    found = find(value.opt(index))
                }
                found
            }
            else -> null
        }
        return find(root)
            ?.replace("w60-h60", "w544-h544")
            ?.replace("w120-h120", "w544-h544")
    }

    private fun findString(root: JSONObject, key: String): String? {
        if (root.has(key) && root.opt(key) is String) return root.optString(key)
        val keys = root.keys()
        while (keys.hasNext()) {
            val value = root.opt(keys.next())
            when (value) {
                is JSONObject -> findString(value, key)?.let { return it }
                is JSONArray -> for (i in 0 until value.length()) {
                    value.optJSONObject(i)?.let { nested -> findString(nested, key)?.let { return it } }
                }
            }
        }
        return null
    }

    private fun findObject(root: JSONObject, key: String): JSONObject? {
        if (root.opt(key) is JSONObject) return root.optJSONObject(key)
        val keys = root.keys()
        while (keys.hasNext()) {
            when (val value = root.opt(keys.next())) {
                is JSONObject -> findObject(value, key)?.let { return it }
                is JSONArray -> for (i in 0 until value.length()) {
                    value.optJSONObject(i)?.let { nested -> findObject(nested, key)?.let { return it } }
                }
            }
        }
        return null
    }

    private fun collectObjects(root: JSONObject, key: String, output: MutableList<JSONObject>) {
        if (root.opt(key) is JSONObject) output += root.getJSONObject(key)
        val keys = root.keys()
        while (keys.hasNext()) {
            when (val value = root.opt(keys.next())) {
                is JSONObject -> collectObjects(value, key, output)
                is JSONArray -> for (i in 0 until value.length()) {
                    value.optJSONObject(i)?.let { collectObjects(it, key, output) }
                }
            }
        }
    }

    private data class Bootstrap(val apiKey: String, val clientVersion: String, val userAgent: String)

    private companion object {
        const val CHARTS_BROWSE_ID = "FEmusic_charts"
        const val CHARTS_CACHE_TTL_MS = 10 * 60 * 1_000L
        const val MAX_CHART_MARKETS = 8
        val CROSS_MARKET_REGIONS = listOf("IN", "US", "GB", "KR", "JP", "BR", "ID", "MX")
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        val VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
    }
}

/** Mirrors Android's GlobalChartMixer: one item per market position per round. */
internal fun interleaveDesktopCharts(
    regionalCharts: List<List<DesktopTrack>>,
    perMarketLimit: Int,
): List<DesktopTrack> {
    if (perMarketLimit <= 0 || regionalCharts.isEmpty()) return emptyList()
    val seenVideoIds = mutableSetOf<String>()
    return buildList {
        repeat(perMarketLimit) { chartPosition ->
            regionalCharts.forEach { chart ->
                chart.getOrNull(chartPosition)
                    ?.takeIf { !it.videoId.isNullOrBlank() && seenVideoIds.add(it.videoId) }
                    ?.let(::add)
            }
        }
    }
}
