package com.symphony.desktop

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class DesktopLyricWord(
    val timeMs: Long,
    val durationMs: Long,
    val text: String,
    val isBackground: Boolean = false,
)

object DesktopLyricsParser {
    private val lrcTimestamp = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val lrcOffset = Regex("""^\[offset\s*:\s*(-?\d+)]$""", RegexOption.IGNORE_CASE)

    fun parseLrc(payload: String, source: String): DesktopLyrics? {
        if (payload.isBlank()) return null
        var offsetMs = 0L
        val lines = mutableListOf<Pair<Long, String>>()
        payload.lineSequence().forEach { raw ->
            val line = raw.trim()
            val offset = lrcOffset.matchEntire(line)
            if (offset != null) {
                offsetMs = offset.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }
            val timestamps = lrcTimestamp.findAll(line).toList()
            if (timestamps.isEmpty()) return@forEach
            val text = line.replace(lrcTimestamp, "").trim()
            if (text.isBlank() || text.startsWith("[")) return@forEach
            timestamps.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@forEach
                val seconds = match.groupValues[2].toLongOrNull() ?: return@forEach
                if (seconds >= 60L) return@forEach
                val fraction = match.groupValues[3]
                val fractionMs = when (fraction.length) {
                    1 -> (fraction.toLongOrNull() ?: 0L) * 100L
                    2 -> (fraction.toLongOrNull() ?: 0L) * 10L
                    3 -> fraction.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val timestamp = (minutes * 60L + seconds) * 1_000L + fractionMs + offsetMs
                lines += timestamp.coerceAtLeast(0L) to text
            }
        }
        val sorted = lines.sortedBy { it.first }
        if (sorted.isEmpty()) return null
        return DesktopLyrics(
            synced = true,
            lines = sorted.map { it.second },
            raw = payload,
            timestampsMs = sorted.map { it.first },
            source = source,
        )
    }

    fun parsePlain(payload: String, source: String): DesktopLyrics? {
        val lines = payload.lineSequence().map(String::trim).filter(String::isNotBlank).toList()
        if (lines.isEmpty()) return null
        return DesktopLyrics(false, lines, payload, source = source)
    }

    /**
     * Secure TTML parser for line and nested word timings. External entities,
     * DTDs and external schema access are disabled before parsing untrusted XML.
     */
    fun parseTtml(payload: String, source: String): DesktopLyrics? {
        if (payload.isBlank() || "<" !in payload) return null
        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                isXIncludeAware = false
                isExpandEntityReferences = false
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                setFeature("http://xml.org/sax/features/external-general-entities", false)
                setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
                setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
            }
            val document = factory.newDocumentBuilder().parse(InputSource(StringReader(payload)))
            val paragraphs = document.getElementsByTagName("*")
            val lines = mutableListOf<Pair<Long, Pair<String, List<DesktopLyricWord>>>>()
            for (index in 0 until paragraphs.length) {
                val paragraph = paragraphs.item(index) as? Element ?: continue
                if (paragraph.tagName.substringAfter(':') != "p") continue
                val words = mutableListOf<DesktopLyricWord>()
                collectWords(paragraph, words)
                val paragraphStart = parseTime(attribute(paragraph, "begin"))
                    ?: words.firstOrNull()?.timeMs
                    ?: continue
                val text = paragraph.textContent.orEmpty().replace(Regex("""\s+"""), " ").trim()
                if (text.isBlank()) continue
                lines += paragraphStart to (text to words.sortedBy { it.timeMs })
            }
            val sorted = lines.sortedBy { it.first }
            if (sorted.isEmpty()) return@runCatching null
            DesktopLyrics(
                synced = true,
                lines = sorted.map { it.second.first },
                raw = payload,
                timestampsMs = sorted.map { it.first },
                source = source,
                wordTimings = sorted.flatMap { it.second.second },
            )
        }.getOrNull()
    }

    private fun collectWords(element: Element, output: MutableList<DesktopLyricWord>) {
        val children = element.childNodes
        for (index in 0 until children.length) {
            val child = children.item(index)
            if (child !is Element || child.tagName.substringAfter(':') != "span") continue
            val text = child.textContent.orEmpty().replace(Regex("""\s+"""), " ").trim()
            val begin = parseTime(attribute(child, "begin"))
            val end = parseTime(attribute(child, "end"))
            val duration = parseTime(attribute(child, "dur"))
            if (text.isNotBlank() && begin != null) {
                val endTime = end ?: duration?.let { begin + it } ?: begin
                if (endTime >= begin) {
                    output += DesktopLyricWord(begin, endTime - begin, text)
                }
            } else {
                collectWords(child, output)
            }
        }
    }

    private fun attribute(element: Element, localName: String): String? {
        val attrs = element.attributes
        for (index in 0 until attrs.length) {
            val attr = attrs.item(index)
            if (attr.nodeName.substringAfter(':') == localName) return attr.nodeValue
        }
        return null
    }

    fun parseTime(value: String?): Long? {
        val raw = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
        if (raw.endsWith("ms", ignoreCase = true)) return raw.dropLast(2).toDoubleOrNull()?.toLong()
        val normalized = if (raw.endsWith("s", ignoreCase = true) && ':' !in raw) raw.dropLast(1) else raw
        val parts = normalized.split(':')
        val seconds = when (parts.size) {
            1 -> parts[0].toDoubleOrNull()
            2 -> parts[0].toDoubleOrNull()?.let { minutes -> parts[1].toDoubleOrNull()?.let { minutes * 60.0 + it } }
            3 -> parts[0].toDoubleOrNull()?.let { hours ->
                parts[1].toDoubleOrNull()?.let { minutes ->
                    parts[2].toDoubleOrNull()?.let { hours * 3600.0 + minutes * 60.0 + it }
                }
            }
            else -> null
        } ?: return null
        return (seconds * 1_000.0).takeIf(Double::isFinite)?.toLong()?.takeIf { it >= 0L }
    }
}
