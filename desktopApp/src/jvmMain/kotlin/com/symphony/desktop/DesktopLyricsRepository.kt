package com.symphony.desktop

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class DesktopLyrics(
    val synced: Boolean,
    val lines: List<String>,
    val raw: String,
)

class DesktopLyricsRepository(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .build(),
) {
    fun find(artist: String, title: String): DesktopLyrics? {
        if (artist.isBlank() || title.isBlank()) return null
        val url = "https://lrclib.net/api/get?artist_name=${enc(artist)}&track_name=${enc(title)}"
        val request = Request.Builder().url(url).header("User-Agent", "SYMPHONY-Windows/1.0").build()
        val payload = http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            response.body?.string() ?: return null
        }
        val json = JSONObject(payload)
        val synced = json.optString("syncedLyrics")
        val plain = json.optString("plainLyrics")
        val source = synced.ifBlank { plain }
        if (source.isBlank()) return null
        val lines = if (synced.isNotBlank()) {
            source.lineSequence().map { it.replace(Regex("^\\[[0-9:.]+]"), "").trim() }.filter(String::isNotBlank).toList()
        } else source.lines().filter(String::isNotBlank)
        return DesktopLyrics(synced.isNotBlank(), lines, source)
    }

    private fun enc(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)
}
