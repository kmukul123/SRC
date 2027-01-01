package com.cobf.reader.parser

/**
 * Extracts numeric IDs from Invision Community (COBF) URLs.
 */
object UrlIds {
    private val topicIdRegex = Regex("""/forum/topic/(\d+)-""")
    private val commentQueryRegex = Regex("""[?&]comment=(\d+)""")
    private val commentHashRegex = Regex("""#(?:findComment|comment)-(\d+)""")
    private val memberIdRegex = Regex("""/forum/profile/(\d+)-""")
    private val csrfKeyRegex = Regex("""[?&]csrfKey=([A-Za-z0-9]+)""")
    private val csrfKeyJsRegex = Regex("""["']csrfKey["']\s*[:=]\s*["']([A-Za-z0-9]+)["']""")

    fun extractTopicId(url: String?): String? =
        url?.let { topicIdRegex.find(it)?.groupValues?.get(1) }

    fun extractCommentId(url: String?): String? {
        if (url == null) return null
        return commentQueryRegex.find(url)?.groupValues?.get(1)
            ?: commentHashRegex.find(url)?.groupValues?.get(1)
    }

    fun extractMemberId(url: String?): String? =
        url?.let { memberIdRegex.find(it)?.groupValues?.get(1) }

    fun extractCsrfKey(html: String): String? =
        csrfKeyJsRegex.find(html)?.groupValues?.get(1)
            ?: csrfKeyRegex.find(html)?.groupValues?.get(1)
}
