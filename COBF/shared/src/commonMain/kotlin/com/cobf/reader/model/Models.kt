package com.cobf.reader.model

import kotlinx.serialization.Serializable

/**
 * Single item in an Invision Community Activity Stream
 * (`/forum/discover/`, `/forum/discover/followed-members/`, etc.).
 */
@Serializable
data class ActivityItem(
    val commentId: String,
    val topicId: String,
    val title: String,
    val url: String,
    val unreadUrl: String? = null,
    val isUnread: Boolean = false,
    val authorName: String,
    val authorUrl: String? = null,
    val authorId: String? = null,
    val authorAvatarUrl: String? = null,
    val forumName: String? = null,
    val forumUrl: String? = null,
    val snippet: String = "",
    val timestampUnix: Long,
    val timestampIso: String? = null,
    val replyCount: Int? = null,
    val tags: List<String> = emptyList(),
)

/**
 * Parsed activity stream page (either initial HTML or AJAX JSON fragment).
 */
@Serializable
data class StreamPage(
    val title: String = "",
    val items: List<ActivityItem>,
    val oldestTimestamp: Long? = items.minOfOrNull { it.timestampUnix },
    val newestTimestamp: Long? = items.maxOfOrNull { it.timestampUnix },
    val hasMore: Boolean = items.isNotEmpty(),
    val csrfKey: String? = null,
)

/**
 * Raw JSON envelope returned by IPS Activity Stream AJAX POST endpoints.
 */
@Serializable
data class IpsStreamJsonResponse(
    val title: String = "",
    val blurb: String = "",
    val config: String = "",
    val count: String = "0",
    val results: String = "",
    val id: String = "",
    val url: String = "",
)

/**
 * A member from `/forum/followed/?type=core_member`.
 */
@Serializable
data class FollowedMember(
    val memberId: String,
    val name: String,
    val profileUrl: String,
    val avatarUrl: String? = null,
    val notifyFrequency: String? = null,
    val followedAtIso: String? = null,
)

/**
 * A topic from `/forum/followed/?type=forums_topic`.
 */
@Serializable
data class FollowedTopic(
    val topicId: String,
    val title: String,
    val url: String,
    val notifyFrequency: String? = null,
    val followedAtIso: String? = null,
)

/**
 * Quoted block inside a forum post.
 */
@Serializable
data class PostQuote(
    val username: String? = null,
    val timestampUnix: Long? = null,
    val citationText: String? = null,
    val bodyText: String,
)

/**
 * Single post inside a topic/thread page.
 */
@Serializable
data class TopicPost(
    val commentId: String,
    val authorName: String,
    val authorUrl: String? = null,
    val authorAvatarUrl: String? = null,
    val timestampIso: String? = null,
    val permalink: String? = null,
    val bodyHtml: String,
    val bodyPlainText: String,
    val quotes: List<PostQuote> = emptyList(),
)

/**
 * Parsed topic/thread page.
 */
@Serializable
data class TopicPage(
    val topicId: String,
    val title: String,
    val currentPage: Int,
    val totalPages: Int,
    val isFollowing: Boolean = false,
    val followId: String? = null,
    val posts: List<TopicPost>,
    val csrfKey: String? = null,
)

/**
 * Local per-device preference entries that are synced via `cobf_state.json`.
 * Uses `updatedAt` (epoch millis) and `isDeleted` tombstones for conflict-free LWW merges.
 */
@Serializable
data class IgnoredThreadPref(
    val topicId: String,
    val title: String = "",
    val updatedAt: Long,
    val isDeleted: Boolean = false,
)

@Serializable
data class FollowNotifyPref(
    val id: String,
    val displayName: String = "",
    val enabledInApp: Boolean = true,
    val notify: Boolean = false,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
)

@Serializable
data class SavedPostEntry(
    val commentId: String,
    val topicId: String,
    val title: String,
    val authorName: String,
    val excerpt: String,
    val url: String,
    val note: String = "",
    val savedAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
)

@Serializable
data class ReadWatermark(
    val topicId: String,
    val lastReadCommentId: String? = null,
    val lastReadTimestampUnix: Long,
    val hasManualUnread: Boolean = false,
)

@Serializable
data class LocalSyncState(
    val schemaVersion: Int = 1,
    val ignoredThreads: Map<String, IgnoredThreadPref> = emptyMap(),
    val followedMembers: Map<String, FollowNotifyPref> = emptyMap(),
    val followedTopics: Map<String, FollowNotifyPref> = emptyMap(),
    val savedPosts: Map<String, SavedPostEntry> = emptyMap(),
    val readWatermarks: Map<String, ReadWatermark> = emptyMap(),
)
