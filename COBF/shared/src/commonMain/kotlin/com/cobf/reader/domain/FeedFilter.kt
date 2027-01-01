package com.cobf.reader.domain

import com.cobf.reader.model.ActivityItem
import com.cobf.reader.model.LocalSyncState

/**
 * Filters activity items and determines which new items should trigger notifications.
 */
object FeedFilter {

    /**
     * Returns all items whose topic is NOT actively ignored in local sync state.
     */
    fun hideIgnored(items: List<ActivityItem>, state: LocalSyncState): List<ActivityItem> {
        val ignoredIds = activeIgnoredTopicIds(state)
        return items.filterNot { it.topicId in ignoredIds }
    }

    /**
     * Deduplicates an activity stream to **one card per topic (`topicId`)**,
     * keeping the newest activity item for each topic and marking it unread if
     * any reply in that topic is unread.
     */
    fun groupByTopic(items: List<ActivityItem>): List<ActivityItem> =
        items
            .groupBy { it.topicId }
            .values
            .map { topicItems ->
                val newest = topicItems.maxBy { it.timestampUnix }
                val anyUnread = topicItems.any { it.isUnread }
                if (anyUnread && !newest.isUnread) newest.copy(isUnread = true) else newest
            }
            .sortedByDescending { it.timestampUnix }

    /**
     * Returns items eligible for notifications:
     * - Must NOT be an ignored thread.
     * - Must be unread (if [requireUnread] is true).
     * - Either the author is in `followedMembers` with `enabledInApp && notify && !isDeleted`,
     *   OR the topic is in `followedTopics` with `enabledInApp && notify && !isDeleted`.
     */
    fun itemsToNotify(
        items: List<ActivityItem>,
        state: LocalSyncState,
        alreadyNotifiedCommentIds: Set<String> = emptySet(),
        requireUnread: Boolean = true,
    ): List<ActivityItem> {
        val ignoredIds = activeIgnoredTopicIds(state)
        return items.filter { item ->
            if (item.topicId in ignoredIds) return@filter false
            if (item.commentId in alreadyNotifiedCommentIds) return@filter false
            if (requireUnread && !item.isUnread) return@filter false

            val memberNotify = item.authorId?.let { id ->
                val pref = state.followedMembers[id]
                pref != null && !pref.isDeleted && pref.enabledInApp && pref.notify
            } ?: false

            val topicNotify = state.followedTopics[item.topicId]?.let { pref ->
                !pref.isDeleted && pref.enabledInApp && pref.notify
            } ?: false

            memberNotify || topicNotify
        }
    }

    /**
     * Determines whether an item should be considered unread considering both
     * server-side unread state and local `readWatermarks`.
     */
    fun isEffectivelyUnread(item: ActivityItem, state: LocalSyncState): Boolean {
        val watermark = state.readWatermarks[item.topicId]
        if (watermark != null) {
            if (watermark.hasManualUnread) return true
            if (item.timestampUnix <= watermark.lastReadTimestampUnix) return false
        }
        return item.isUnread
    }

    private fun activeIgnoredTopicIds(state: LocalSyncState): Set<String> =
        state.ignoredThreads.values
            .filterNot { it.isDeleted }
            .map { it.topicId }
            .toSet()
}
