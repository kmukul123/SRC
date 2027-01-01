package com.cobf.reader.tts

import com.cobf.reader.model.TopicPost
import com.fleeksoft.ksoup.Ksoup

/**
 * Formats forum posts into clean spoken text for Text-to-Speech (TTS) read-aloud:
 * speaks **author name + message body**, strips HTML & raw URLs, and optionally
 * skips or announces quoted replies.
 */
object SpeechTextFormatter {

    private val urlRegex = Regex("""https?://\S+""")
    private val whitespaceRegex = Regex("""\s+""")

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

    fun cleanText(raw: String): String =
        raw
            .replace(urlRegex, "link")
            .replace(whitespaceRegex, " ")
            .trim()

    private fun extractTextWithoutQuotes(html: String): String {
        if (html.isBlank()) return ""
        val doc = Ksoup.parseBodyFragment(html)
        doc.select("blockquote.ipsQuote").remove()
        return doc.text()
    }
}
