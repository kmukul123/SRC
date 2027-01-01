package com.cobf.reader.tts

import com.cobf.reader.model.TopicPost
import com.fleeksoft.ksoup.Ksoup

/**
 * Configurable pauses for Text-to-Speech read-aloud.
 */
data class TtsPauseSettings(
    val commaPauseMs: Int = 250,
    val sentencePauseMs: Int = 2000,
)

/**
 * Represents a single spoken phrase followed by an optional pause duration in milliseconds.
 */
data class SpeechSegment(
    val text: String,
    val pauseAfterMs: Int = 0,
)

/**
 * Formats forum posts into clean spoken text for Text-to-Speech (TTS) read-aloud:
 * speaks **author name + message body**, strips HTML & raw URLs, optionally
 * skips or announces quoted replies, and supports configurable comma & sentence pauses.
 */
object SpeechTextFormatter {

    private val urlRegex = Regex("""https?://\S+""")
    private val whitespaceRegex = Regex("""\s+""")
    private val boundaryRegex = Regex("""([^,.!?]+)([,.!?]+)""")

    fun formatForSpeech(
        post: TopicPost,
        includeQuotes: Boolean = false,
    ): String {
        val parts = mutableListOf<String>()
        parts.add("${post.authorName} wrote:")

        if (includeQuotes && post.quotes.isNotEmpty()) {
            for (quote in post.quotes) {
                val speaker = quote.username ?: "someone"
                val cleanQuote = cleanText(quote.bodyText)
                if (cleanQuote.isNotEmpty()) {
                    val ending = if (cleanQuote.last() in listOf('.', '!', '?')) "" else "."
                    parts.add("Quoting $speaker: $cleanQuote$ending End quote.")
                }
            }
        }

        val cleanBody = cleanText(
            post.bodyPlainText.ifBlank { extractTextWithoutQuotes(post.bodyHtml) }
        )
        if (cleanBody.isNotEmpty()) {
            parts.add(cleanBody)
        } else if (!includeQuotes || post.quotes.isEmpty()) {
            parts.add("No spoken text in this message.")
        }

        return parts.joinToString(" ")
    }

    /**
     * Splits [text] into ordered [SpeechSegment] chunks with [settings]-configured
     * pause durations after commas and sentence-ending punctuation (`.`, `!`, `?`).
     */
    fun toPauseSegments(
        text: String,
        settings: TtsPauseSettings = TtsPauseSettings(),
    ): List<SpeechSegment> {
        val cleaned = cleanText(text)
        if (cleaned.isEmpty()) return emptyList()

        val segments = mutableListOf<SpeechSegment>()
        var cursor = 0
        for (match in boundaryRegex.findAll(cleaned)) {
            if (match.range.first > cursor) {
                val prefix = cleaned.substring(cursor, match.range.first).trim()
                if (prefix.isNotEmpty()) {
                    segments.add(SpeechSegment(text = prefix, pauseAfterMs = 0))
                }
            }
            val chunkText = (match.groupValues[1] + match.groupValues[2]).trim()
            val punctuation = match.groupValues[2]
            val pauseMs = when {
                punctuation.any { it == '.' || it == '!' || it == '?' } -> settings.sentencePauseMs.coerceAtLeast(0)
                punctuation.contains(',') -> settings.commaPauseMs.coerceAtLeast(0)
                else -> 0
            }
            if (chunkText.isNotEmpty()) {
                segments.add(SpeechSegment(text = chunkText, pauseAfterMs = pauseMs))
            }
            cursor = match.range.last + 1
        }
        if (cursor < cleaned.length) {
            val tail = cleaned.substring(cursor).trim()
            if (tail.isNotEmpty()) {
                segments.add(SpeechSegment(text = tail, pauseAfterMs = 0))
            }
        }
        return segments
    }

    /**
     * Renders [text] as W3C SSML XML with `<break time="...ms"/>` pauses for Windows SAPI.
     */
    fun toSsml(
        text: String,
        settings: TtsPauseSettings = TtsPauseSettings(),
    ): String {
        val body = toPauseSegments(text, settings).joinToString(" ") { seg ->
            val escaped = escapeXml(seg.text)
            if (seg.pauseAfterMs > 0) {
                "$escaped<break time=\"${seg.pauseAfterMs}ms\"/>"
            } else {
                escaped
            }
        }
        return """<speak version="1.0" xmlns="http://www.w3.org/2001/10/synthesis" xml:lang="en-US">$body</speak>"""
    }

    fun cleanText(raw: String): String =
        raw
            .replace(urlRegex, "link")
            .replace(whitespaceRegex, " ")
            .trim()

    private fun escapeXml(input: String): String =
        input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun extractTextWithoutQuotes(html: String): String {
        if (html.isBlank()) return ""
        val doc = Ksoup.parseBodyFragment(html)
        doc.select("blockquote.ipsQuote").remove()
        return doc.text()
    }
}
