package com.cobf.reader.parser

import com.cobf.reader.model.ActivityItem
import com.cobf.reader.model.IpsStreamJsonResponse
import com.cobf.reader.model.StreamPage
import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element
import kotlinx.serialization.json.Json

/**
 * Parses Invision Community Activity Streams (`All Activity`, `Members I Follow`, etc.)
 * using the selectors verified on `https://thecobf.com/forum/discover/`.
 */
class ActivityStreamParser(
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    /**
     * Parses a full HTML page (initial GET load).
     */
    fun parseFullPage(html: String): StreamPage {
        val doc = Ksoup.parse(html)
        val title = doc.selectFirst("h1")?.text()?.trim().orEmpty()
            .ifEmpty { doc.title().substringBefore(" - ").trim() }
        val items = doc.select("""ol.ipsStream li[data-role="activityItem"]""")
            .mapNotNull(::parseItemElement)
        val hasMore = doc.selectFirst("""[data-role="loadMoreContainer"] [data-action="loadMore"]""") != null
        val csrfKey = UrlIds.extractCsrfKey(html)

        return StreamPage(
            title = title,
            items = items,
            hasMore = hasMore,
            csrfKey = csrfKey,
        )
    }

    /**
     * Parses an AJAX JSON response returned by `POST /forum/discover/`
     * with `before=<timestamp>` or `after=<timestamp>`.
     */
    fun parseAjaxJson(jsonBody: String): StreamPage {
        val envelope = json.decodeFromString(IpsStreamJsonResponse.serializer(), jsonBody)
        val doc = Ksoup.parseBodyFragment(envelope.results)
        // Note: AJAX-loaded batches can be wrapped in an extra <div> inside <ol.ipsStream>.
        val items = doc.select("""li[data-role="activityItem"]""")
            .mapNotNull(::parseItemElement)
        val expectedCount = envelope.count.toIntOrNull() ?: items.size

        return StreamPage(
            title = envelope.title,
            items = items,
            hasMore = expectedCount >= DEFAULT_PAGE_SIZE,
            csrfKey = null,
        )
    }

    private fun parseItemElement(li: Element): ActivityItem? {
        val timestampUnix = li.attr("data-timestamp").toLongOrNull() ?: return null

        val titleLink = li.selectFirst("""h2.ipsStreamItem_title span.ipsType_break.ipsContained a[data-linktype="link"]""")
            ?: li.selectFirst("""h2.ipsStreamItem_title a[data-linktype="link"]""")
            ?: return null

        val postUrl = titleLink.attr("href").trim()
        val title = titleLink.text().trim()
        val topicId = UrlIds.extractTopicId(postUrl) ?: return null

        val unreadLink = li.selectFirst("""h2.ipsStreamItem_title a[data-linktype="star"][href*="getNewComment"]""")
        val isUnread = li.selectFirst("div.ipsStreamItem_unread") != null || unreadLink != null

        val metaTimeLink = li.selectFirst("""ul.ipsStreamItem_meta li a.ipsType_blendLinks time""")
        val timestampIso = metaTimeLink?.attr("datetime")?.ifBlank { null }
        val permalink = metaTimeLink?.parent()?.attr("href")?.ifBlank { null }

        val commentId = UrlIds.extractCommentId(postUrl)
            ?: UrlIds.extractCommentId(permalink)
            ?: "${topicId}_$timestampUnix"

        val authorLink = li.selectFirst("""p.ipsStreamItem_status a.ipsType_break[href*="/forum/profile/"]""")
        val authorName = authorLink?.text()?.trim().orEmpty().ifEmpty { "Unknown" }
        val authorUrl = authorLink?.attr("href")?.ifBlank { null }
        val authorId = UrlIds.extractMemberId(authorUrl)

        val avatarUrl = li.selectFirst("""a.ipsUserPhoto img""")?.attr("src")?.ifBlank { null }

        val forumLink = li.select("""p.ipsStreamItem_status a[href*="/forum/"]""")
            .firstOrNull { !it.attr("href").contains("/profile/") }
        val forumName = forumLink?.text()?.trim()?.ifBlank { null }
        val forumUrl = forumLink?.attr("href")?.ifBlank { null }

        val snippet = li.selectFirst("""div.ipsStreamItem_snippet div[data-ipstruncate]""")
            ?.text()
            ?.trim()
            ?: li.selectFirst("""div.ipsStreamItem_snippet""")?.text()?.trim().orEmpty()

        val replyCount = li.select("""ul.ipsStreamItem_meta li a""")
            .firstOrNull { it.selectFirst("i.fa-comment") != null }
            ?.text()
            ?.let { text -> Regex("""(\d+)""").find(text)?.groupValues?.get(1)?.toIntOrNull() }

        val tags = li.select("""ul.ipsTags li a.ipsTag[data-tag-label]""")
            .mapNotNull { it.attr("data-tag-label").trim().ifBlank { null } }

        return ActivityItem(
            commentId = commentId,
            topicId = topicId,
            title = title,
            url = postUrl,
            unreadUrl = unreadLink?.attr("href")?.ifBlank { null },
            isUnread = isUnread,
            authorName = authorName,
            authorUrl = authorUrl,
            authorId = authorId,
            authorAvatarUrl = avatarUrl,
            forumName = forumName,
            forumUrl = forumUrl,
            snippet = snippet,
            timestampUnix = timestampUnix,
            timestampIso = timestampIso,
            replyCount = replyCount,
            tags = tags,
        )
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 25
    }
}
