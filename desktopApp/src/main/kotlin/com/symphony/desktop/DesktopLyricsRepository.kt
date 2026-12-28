package com.symphony.desktop

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class DesktopLyrics(
    val synced: Boolean,
    val lines: List<String>,
    val raw: String,
    val timestampsMs: List<Long> = emptyList(),
    val source: String = "Unknown",
    val wordTimings: List<DesktopLyricWord> = emptyList(),
)

class DesktopLyricsRepository(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(24, TimeUnit.SECONDS)
        .build(),
) {
    fun find(artist: String, title: String, album: String = "", durationMs: Long? = null): DesktopLyrics? {
        if (artist.isBlank() || title.isBlank()) return null
        val exact = findLrclibExact(artist, title)
        if (exact != null) return exact

        val candidates = findLrclibSearch(artist, title)
        candidates.asSequence()
            .sortedByDescending { scoreMatch(it, artist, title, album, durationMs) }
            .take(MAX_SEARCH_CANDIDATES)
            .forEach { candidate ->
                lyricsFromRecord(candidate)?.let { return it }
            }

        return findLyricsOvh(artist, title)
    }

    private fun findLrclibExact(artist: String, title: String): DesktopLyrics? {
        val url = "https://lrclib.net/api/get?artist_name=" + enc(artist) + "&track_name=" + enc(title)
        val payload = fetch(url) ?: return null
        return runCatching { lyricsFromRecord(JSONObject(payload)) }.getOrNull()
    }

    private fun findLrclibSearch(artist: String, title: String): List<JSONObject> {
        val query = enc("$title $artist")
        val payload = fetch("https://lrclib.net/api/search?q=$query") ?: return emptyList()
        return runCatching {
            val array = JSONArray(payload)
            buildList {
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun lyricsFromRecord(record: JSONObject): DesktopLyrics? {
        val synced = record.optString("syncedLyrics").takeUnless { it == "null" }.orEmpty()
        val plain = record.optString("plainLyrics").takeUnless { it == "null" }.orEmpty()
        if (synced.isNotBlank()) {
            DesktopLyricsParser.parseTtml(synced, "LRCLIB TTML")?.let { return it }
            DesktopLyricsParser.parseLrc(synced, "LRCLIB")?.let { return it }
        }
        return plain.takeIf(String::isNotBlank)?.let { DesktopLyricsParser.parsePlain(it, "LRCLIB") }
    }

    private fun findLyricsOvh(artist: String, title: String): DesktopLyrics? {
        val url = "https://api.lyrics.ovh/v1/" + enc(artist) + "/" + enc(title)
        val payload = fetch(url) ?: return null
        val lyrics = runCatching { JSONObject(payload).optString("lyrics") }.getOrNull().orEmpty()
        return lyrics.takeIf(String::isNotBlank)?.let { DesktopLyricsParser.parsePlain(it, "Lyrics.ovh") }
    }

    private fun fetch(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "SYMPHONY-Windows/3.5")
            .header("Accept", "application/json")
            .build()
        return runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.string()
            }
        }.getOrNull()
    }

    private fun scoreMatch(
        record: JSONObject,
        artist: String,
        title: String,
        album: String,
        durationMs: Long?,
    ): Int {
        fun normalized(value: String) = value.lowercase()
            .replace(Regex("""\([^)]*(feat|featuring)[^)]*\)"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val recordTitle = normalized(record.optString("trackName"))
        val recordArtist = normalized(record.optString("artistName"))
        val recordAlbum = normalized(record.optString("albumName"))
        val wantedTitle = normalized(title)
        val wantedArtist = normalized(artist)
        var score = 0
        if (recordTitle == wantedTitle) score += 8
        else if (recordTitle.contains(wantedTitle) || wantedTitle.contains(recordTitle)) score += 4
        if (recordArtist == wantedArtist) score += 6
        else if (recordArtist.contains(wantedArtist) || wantedArtist.contains(recordArtist)) score += 3
        if (album.isNotBlank() && recordAlbum == normalized(album)) score += 2
        val recordDuration = (record.optDouble("duration", Double.NaN) * 1_000.0).toLong()
        if (durationMs != null && durationMs > 0L && recordDuration > 0L) {
            val delta = kotlin.math.abs(durationMs - recordDuration)
            score += when {
                delta <= 2_000L -> 3
                delta <= 5_000L -> 2
                delta <= 10_000L -> 1
                else -> -2
            }
        }
        return score
    }

    private fun enc(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)

    companion object {
        private const val MAX_SEARCH_CANDIDATES = 5
    }
}
