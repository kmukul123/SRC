package com.cobf.reader.parser

data class TextLinkRange(
    val start: Int,
    val endExclusive: Int,
    val url: String,
)

/**
 * Finds clickable HTTP/HTTPS URLs inside plain post text (trimming trailing sentence punctuation).
 */
object LinkifyHelper {
    private val urlRegex = Regex("""https?://[^\s<>"]+""")
    private val trailingPunctuation = setOf('.', ',', '!', '?', ')', ']', ';', ':')

    fun findLinks(text: String): List<TextLinkRange> =
        urlRegex.findAll(text).mapNotNull { match ->
            var end = match.range.last + 1
            while (end > match.range.first && text[end - 1] in trailingPunctuation) {
                end--
            }
            if (end <= match.range.first) null
            else TextLinkRange(
                start = match.range.first,
                endExclusive = end,
                url = text.substring(match.range.first, end),
            )
        }.toList()
}
