package com.cobf.reader.domain

import com.cobf.reader.model.ActivityItem
import com.cobf.reader.model.FollowNotifyPref
import com.cobf.reader.model.IgnoredThreadPref
import com.cobf.reader.model.LocalSyncState
import com.cobf.reader.model.ReadWatermark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeedFilterTest {

    private fun item(
        commentId: String,
        topicId: String,
        authorId: String,
        isUnread: Boolean = true,
        timestampUnix: Long = 1000L,
    ) = ActivityItem(
        commentId = commentId,
        topicId = topicId,
        title = "Topic $topicId",
        url = "https://thecobf.com/forum/topic/$topicId-test/?do=findComment&comment=$commentId",
        isUnread = isUnread,
        authorName = "Member $authorId",
        authorId = authorId,
        timestampUnix = timestampUnix,
    )

    @Test
    fun hidesIgnoredThreadsAndRespectsPerFollowNotifyFlag() {
        val state = LocalSyncState(
            ignoredThreads = mapOf(
                "100" to IgnoredThreadPref(topicId = "100", updatedAt = 10L, isDeleted = false),
                "101" to IgnoredThreadPref(topicId = "101", updatedAt = 10L, isDeleted = true),
            ),
            followedMembers = mapOf(
                "1" to FollowNotifyPref(id = "1", enabledInApp = true, notify = true, updatedAt = 10L),
                "2" to FollowNotifyPref(id = "2", enabledInApp = true, notify = false, updatedAt = 10L),
            ),
            followedTopics = mapOf(
                "200" to FollowNotifyPref(id = "200", enabledInApp = true, notify = true, updatedAt = 10L),
            ),
        )

        val items = listOf(
            // Ignored thread authored by a notify=true member -> MUST stay hidden & NEVER notify
            item("c1", topicId = "100", authorId = "1"),
            // Un-ignored thread authored by notify=true member -> visible & notifies
            item("c2", topicId = "101", authorId = "1"),
            // Notify=false member -> visible & does NOT notify
            item("c3", topicId = "102", authorId = "2"),
            // Followed topic with notify=true -> visible & notifies
            item("c4", topicId = "200", authorId = "99"),
            // Already read -> does NOT notify
            item("c5", topicId = "200", authorId = "99", isUnread = false),
        )

        val visible = FeedFilter.hideIgnored(items, state)
        assertEquals(listOf("c2", "c3", "c4", "c5"), visible.map { it.commentId })

        val notify = FeedFilter.itemsToNotify(items, state)
        assertEquals(listOf("c2", "c4"), notify.map { it.commentId })
    }

    @Test
    fun respectsReadWatermarks() {
        val state = LocalSyncState(
            readWatermarks = mapOf("14738" to ReadWatermark("14738", "700", lastReadTimestampUnix = 5000L))
        )
        assertFalse(FeedFilter.isEffectivelyUnread(item("c1", "14738", "1", isUnread = true, timestampUnix = 5000L), state))
        assertTrue(FeedFilter.isEffectivelyUnread(item("c2", "14738", "1", isUnread = true, timestampUnix = 5001L), state))

        val manualUnreadState = LocalSyncState(
            readWatermarks = mapOf("14738" to ReadWatermark("14738", "600", lastReadTimestampUnix = 0L, hasManualUnread = true))
        )
        assertTrue(FeedFilter.isEffectivelyUnread(item("c3", "14738", "1", isUnread = false, timestampUnix = 4000L), manualUnreadState))
    }

    @Test
    fun groupByTopicShowsOneNewestCardPerTopicAndPreservesUnread() {
        val olderUnread = item("c1", topicId = "TSLA", authorId = "1", isUnread = true, timestampUnix = 1000L)
        val newerRead = item("c2", topicId = "TSLA", authorId = "2", isUnread = false, timestampUnix = 2000L)
        val other = item("c3", topicId = "BRK", authorId = "3", isUnread = false, timestampUnix = 1500L)

        val grouped = FeedFilter.groupByTopic(listOf(olderUnread, newerRead, other))
        assertEquals(listOf("TSLA", "BRK"), grouped.map { it.topicId })
        assertEquals("c2", grouped[0].commentId)
        assertTrue(grouped[0].isUnread)
    }
}
