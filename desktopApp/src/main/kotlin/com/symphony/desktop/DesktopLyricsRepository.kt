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
    val timestampsMs: List<Long> = emptyList(),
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
        val url = "https://lrclib.net/api/get?artist_name=" + enc(artist) + "&track_name=" + enc(title)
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

        if (synced.isNotBlank()) {
            val timestampPattern = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
            val parsed = source.lineSequence().mapNotNull { rawLine ->
                val matches = timestampPattern.findAll(rawLine).toList()
                val text = rawLine.replace(timestampPattern, "").trim()
                if (matches.isEmpty() || text.isBlank()) return@mapNotNull null
                matches.map { match ->
                    val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                    val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                    val fractionText = match.groupValues[3]
                    val fractionMs = when (fractionText.length) {
                        1 -> (fractionText.toLongOrNull() ?: 0L) * 100L
                        2 -> (fractionText.toLongOrNull() ?: 0L) * 10L
                        3 -> fractionText.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                    (minutes * 60L + seconds) * 1_000L + fractionMs to text
                }
            }.flatten().sortedBy { it.first }.toList()
            if (parsed.isNotEmpty()) {
                return DesktopLyrics(
                    synced = true,
                    lines = parsed.map { it.second },
                    raw = source,
                    timestampsMs = parsed.map { it.first },
                )
            }
        }

        val lines = source.lines().map(String::trim).filter(String::isNotBlank)
        return lines.takeIf { it.isNotEmpty() }?.let { DesktopLyrics(false, it, source) }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)
}
