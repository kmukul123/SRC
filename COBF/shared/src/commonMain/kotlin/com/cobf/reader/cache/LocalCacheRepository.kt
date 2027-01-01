package com.cobf.reader.cache

import com.cobf.reader.model.ActivityItem
import com.cobf.reader.model.PostQuote
import com.cobf.reader.model.TopicPage
import com.cobf.reader.model.TopicPost
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Local-only offline cache repository backed by SQLDelight (`cobf_cache.db`).
 * Strictly separate from synced `cobf_state.json`.
 */
class LocalCacheRepository(
    private val database: CobfCacheDatabase,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    private val queries get() = database.cobfCacheQueries

    fun saveActivityItems(streamKey: String, items: List<ActivityItem>) {
        database.transaction {
            items.forEach { item ->
                queries.upsertActivityItem(
                    stream_key = streamKey,
                    comment_id = item.commentId,
                    topic_id = item.topicId,
                    title = item.title,
                    url = item.url,
                    unread_url = item.unreadUrl,
                    is_unread = if (item.isUnread) 1L else 0L,
                    author_name = item.authorName,
                    author_url = item.authorUrl,
                    author_id = item.authorId,
                    author_avatar_url = item.authorAvatarUrl,
                    forum_name = item.forumName,
                    forum_url = item.forumUrl,
                    snippet = item.snippet,
                    timestamp_unix = item.timestampUnix,
                    timestamp_iso = item.timestampIso,
                    reply_count = item.replyCount?.toLong(),
                    tags_csv = item.tags.joinToString(","),
                )
            }
        }
    }

    fun getActivityItems(streamKey: String, limit: Long = 100L): List<ActivityItem> =
        queries.selectActivityByStream(streamKey, limit)
            .executeAsList()
            .map { row ->
                ActivityItem(
                    commentId = row.comment_id,
                    topicId = row.topic_id,
                    title = row.title,
                    url = row.url,
                    unreadUrl = row.unread_url,
                    isUnread = row.is_unread != 0L,
                    authorName = row.author_name,
                    authorUrl = row.author_url,
                    authorId = row.author_id,
                    authorAvatarUrl = row.author_avatar_url,
                    forumName = row.forum_name,
                    forumUrl = row.forum_url,
                    snippet = row.snippet,
                    timestampUnix = row.timestamp_unix,
                    timestampIso = row.timestamp_iso,
                    replyCount = row.reply_count?.toInt(),
                    tags = row.tags_csv.split(",").filter { it.isNotBlank() },
                )
            }

    fun saveTopicPage(page: TopicPage, fetchedAtEpochMs: Long) {
        database.transaction {
            queries.upsertTopicPage(
                topic_id = page.topicId,
                title = page.title,
                current_page = page.currentPage.toLong(),
                total_pages = page.totalPages.toLong(),
                is_following = if (page.isFollowing) 1L else 0L,
                follow_id = page.followId,
                fetched_at_epoch_ms = fetchedAtEpochMs,
            )
            page.posts.forEachIndexed { idx, post ->
                queries.upsertTopicPost(
                    comment_id = post.commentId,
                    topic_id = page.topicId,
                    page_number = page.currentPage.toLong(),
                    author_name = post.authorName,
                    author_url = post.authorUrl,
                    author_avatar_url = post.authorAvatarUrl,
                    timestamp_iso = post.timestampIso,
                    permalink = post.permalink,
                    body_html = TextCompression.compressIfBeneficial(post.bodyHtml),
                    body_plain_text = post.bodyPlainText,
                    quotes_json = json.encodeToString(post.quotes),
                    position_index = idx.toLong(),
                )
            }
        }
    }

    fun getTopicPage(topicId: String, pageNumber: Int): TopicPage? {
        val header = queries.selectTopicPage(topicId).executeAsOneOrNull() ?: return null
        val posts = queries.selectPostsForTopicPage(topicId, pageNumber.toLong())
            .executeAsList()
            .map { row ->
                TopicPost(
                    commentId = row.comment_id,
                    authorName = row.author_name,
                    authorUrl = row.author_url,
                    authorAvatarUrl = row.author_avatar_url,
                    timestampIso = row.timestamp_iso,
                    permalink = row.permalink,
                    bodyHtml = TextCompression.decompressIfCompressed(row.body_html),
                    bodyPlainText = row.body_plain_text,
                    quotes = runCatching {
                        json.decodeFromString<List<PostQuote>>(row.quotes_json)
                    }.getOrDefault(emptyList()),
                )
            }
        return TopicPage(
            topicId = header.topic_id,
            title = header.title,
            currentPage = pageNumber,
            totalPages = header.total_pages.toInt(),
            isFollowing = header.is_following != 0L,
            followId = header.follow_id,
            posts = posts,
        )
    }

    /**
     * Loads the most recently cached page for [topicId] (e.g., page 36 of a 40-page thread),
     * instead of assuming page 1 is always what's cached.
     */
    fun getLatestCachedTopicPage(topicId: String): TopicPage? {
        val header = queries.selectTopicPage(topicId).executeAsOneOrNull() ?: return null
        return getTopicPage(topicId, header.current_page.toInt())
    }

    fun markCommentNotified(commentId: String, topicId: String, notifiedAtEpochMs: Long) {
        queries.markCommentNotified(commentId, topicId, notifiedAtEpochMs)
    }

    fun getNotifiedCommentIds(): Set<String> =
        queries.selectAllNotifiedCommentIds().executeAsList().toSet()

    fun setMeta(key: String, value: String) {
        queries.upsertMeta(key, value)
    }

    fun getMeta(key: String): String? =
        queries.selectMeta(key).executeAsOneOrNull()

    /**
     * Clears cached server data while preserving `notified_comments` so re-syncing
     * doesn't trigger duplicate alerts for already-seen posts.
     */
    fun clearContentCache() {
        database.transaction {
            queries.clearAllActivityItems()
            queries.clearAllTopicPages()
            queries.clearAllTopicPosts()
            queries.clearAllCacheMeta()
        }
    }
}
