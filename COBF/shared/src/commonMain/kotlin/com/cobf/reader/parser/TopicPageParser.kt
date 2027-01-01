package com.cobf.reader.parser

import com.cobf.reader.model.PostQuote
import com.cobf.reader.model.TopicPage
import com.cobf.reader.model.TopicPost
import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element

/**
 * Parses Invision Community topic/thread pages (`/forum/topic/<id>-<slug>/page/<N>/`).
 */
class TopicPageParser {

    fun parseTopicPage(html: String, topicUrl: String? = null): TopicPage {
        val doc = Ksoup.parse(html)
        val title = doc.selectFirst("h1.ipsType_pageTitle")?.text()?.trim().orEmpty()
            .ifEmpty { doc.selectFirst("h1")?.text()?.trim().orEmpty() }

        val followContainer = doc.selectFirst(
            """[data-controller="core.front.core.followButton"][data-followapp="forums"][data-followarea="topic"]"""
        )
        val followId = followContainer?.attr("data-followid")?.ifBlank { null }
        val isFollowing = followContainer
            ?.selectFirst("""div.ipsFollow[data-role="followButton"]""")
            ?.attr("data-following") == "true"

        val topicId = followId
            ?: UrlIds.extractTopicId(topicUrl)
            ?: doc.selectFirst("""link[rel="canonical"]""")?.attr("href")?.let(UrlIds::extractTopicId)
            ?: ""

        val currentPage = doc.selectFirst("ul.ipsPagination li.ipsPagination_active a")
            ?.attr("data-page")
            ?.toIntOrNull()
            ?: doc.selectFirst("ul.ipsPagination li.ipsPagination_active a")
                ?.text()?.trim()?.toIntOrNull()
            ?: 1

        val totalPages = doc.select("ul.ipsPagination a[data-page]")
            .mapNotNull { it.attr("data-page").toIntOrNull() }
            .maxOrNull()
            ?: currentPage

        val posts = doc.select("""article.cPost.ipsComment[id^="elComment_"]""")
            .mapNotNull(::parsePost)

        return TopicPage(
            topicId = topicId,
            title = title,
            currentPage = currentPage,
            totalPages = totalPages,
            isFollowing = isFollowing,
            followId = followId,
            posts = posts,
            csrfKey = UrlIds.extractCsrfKey(html),
        )
    }

    private fun parsePost(article: Element): TopicPost? {
        val commentWrap = article.selectFirst("""div[id^="comment-"][data-controller="core.front.core.comment"]""")
        val commentId = commentWrap?.attr("data-commentid")?.ifBlank { null }
            ?: article.id().removePrefix("elComment_").ifBlank { null }
            ?: return null

        val authorLink = article.selectFirst("aside.cAuthorPane h3.cAuthorPane_author a")
        val authorName = authorLink?.text()?.trim().orEmpty()
            .ifEmpty { article.selectFirst("aside.cAuthorPane h3.cAuthorPane_author")?.text()?.trim().orEmpty() }
            .ifEmpty { "Unknown" }
        val authorUrl = authorLink?.attr("href")?.ifBlank { null }
        val avatarUrl = article.selectFirst("""aside.cAuthorPane li[data-role="photo"] a.ipsUserPhoto img""")
            ?.attr("src")
            ?.ifBlank { null }

        val timeLink = article.selectFirst(""".ipsComment_meta a[href*="#findComment-"] time""")
        val timestampIso = timeLink?.attr("datetime")?.ifBlank { null }
        val permalink = timeLink?.parent()?.attr("href")?.ifBlank { null }

        val bodyElement = article.selectFirst(""".cPost_contentWrap div[data-role="commentContent"]""")
        val bodyHtml = bodyElement?.html().orEmpty()

        val quotes = bodyElement?.select("blockquote.ipsQuote")?.map { bq ->
            PostQuote(
                username = bq.attr("data-ipsquote-username").ifBlank { null },
                timestampUnix = bq.attr("data-ipsquote-timestamp").toLongOrNull(),
                citationText = bq.selectFirst(".ipsQuote_citation")?.text()?.trim()?.ifBlank { null },
                bodyText = bq.selectFirst(".ipsQuote_contents")?.text()?.trim().orEmpty(),
            )
        }.orEmpty()

        val bodyClone = bodyElement?.clone()
        bodyClone?.select("blockquote.ipsQuote")?.remove()
        val bodyPlainText = bodyClone?.text()?.trim().orEmpty()

        return TopicPost(
            commentId = commentId,
            authorName = authorName,
            authorUrl = authorUrl,
            authorAvatarUrl = avatarUrl,
            timestampIso = timestampIso,
            permalink = permalink,
            bodyHtml = bodyHtml,
            bodyPlainText = bodyPlainText,
            quotes = quotes,
        )
    }
}
