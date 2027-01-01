package com.cobf.reader.parser

import com.fleeksoft.ksoup.Ksoup

/**
 * Extracts inline content image URLs from a forum post's `bodyHtml`,
 * skipping quoted-post images, inline data URIs, and tiny tracking/emoji assets.
 */
object PostImagesHelper {
    private const val BASE_ORIGIN = "https://thecobf.com"

    fun extractImageUrls(bodyHtml: String): List<String> {
        if (bodyHtml.isBlank()) return emptyList()
        val doc = Ksoup.parseBodyFragment(bodyHtml)
        doc.select("blockquote.ipsQuote").remove()

        return doc.select("img")
            .mapNotNull { img ->
                // Skip IPS built-in emoticons/emojis
                if (img.hasClass("ipsEmoji")) return@mapNotNull null
                val raw = img.attr("data-src").ifBlank { img.attr("src") }.trim()
                if (raw.isBlank() || raw.startsWith("data:", ignoreCase = true)) return@mapNotNull null
                if (raw.contains("/emoticons/", ignoreCase = true)) return@mapNotNull null
                normalizeUrl(raw)
            }
            .distinct()
    }

    private fun normalizeUrl(url: String): String = when {
        url.startsWith("//") -> "https:$url"
        url.startsWith("/") -> "$BASE_ORIGIN$url"
        else -> url
    }
}
