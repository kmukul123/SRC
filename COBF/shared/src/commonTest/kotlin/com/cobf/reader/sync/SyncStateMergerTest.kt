package com.cobf.reader.sync

import com.cobf.reader.model.FollowNotifyPref
import com.cobf.reader.model.IgnoredThreadPref
import com.cobf.reader.model.LocalSyncState
import com.cobf.reader.model.ReadWatermark
import com.cobf.reader.model.SavedPostEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncStateMergerTest {

    @Test
    fun mergesUsingLastWriteWinsAndTombstones() {
        val local = LocalSyncState(
            ignoredThreads = mapOf(
                "1" to IgnoredThreadPref(topicId = "1", title = "Noise", updatedAt = 100L, isDeleted = false),
                "2" to IgnoredThreadPref(topicId = "2", title = "Old Ignore", updatedAt = 200L, isDeleted = false),
            ),
            followedMembers = mapOf(
                "42" to FollowNotifyPref(id = "42", displayName = "Alice", notify = true, updatedAt = 300L),
            ),
            savedPosts = mapOf(
                "900" to SavedPostEntry(
                    commentId = "900",
                    topicId = "14738",
                    title = "BOC",
                    authorName = "Alice",
                    excerpt = "Great post",
                    url = "https://thecobf.com/forum/topic/14738-boc/?do=findComment&comment=900",
                    savedAt = 100L,
                    updatedAt = 100L,
                ),
            ),
            readWatermarks = mapOf(
                "14738" to ReadWatermark(topicId = "14738", lastReadCommentId = "700", lastReadTimestampUnix = 1000L),
            ),
        )

        val remote = LocalSyncState(
            ignoredThreads = mapOf(
                // Newer tombstone un-ignores topic 1
                "1" to IgnoredThreadPref(topicId = "1", title = "Noise", updatedAt = 150L, isDeleted = true),
                // Older remote change should NOT overwrite local
                "2" to IgnoredThreadPref(topicId = "2", title = "Old Ignore", updatedAt = 100L, isDeleted = true),
                // New remote ignore
                "3" to IgnoredThreadPref(topicId = "3", title = "Politics", updatedAt = 50L, isDeleted = false),
            ),
            followedMembers = mapOf(
                "42" to FollowNotifyPref(id = "42", displayName = "Alice", notify = false, updatedAt = 400L),
            ),
            readWatermarks = mapOf(
                "14738" to ReadWatermark(topicId = "14738", lastReadCommentId = "750", lastReadTimestampUnix = 1500L),
            ),
        )

        val merged = SyncStateMerger.merge(local, remote)

        assertTrue(merged.ignoredThreads["1"]!!.isDeleted)
        assertFalse(merged.ignoredThreads["2"]!!.isDeleted)
        assertFalse(merged.ignoredThreads["3"]!!.isDeleted)
        assertFalse(merged.followedMembers["42"]!!.notify)
        assertEquals(1, merged.savedPosts.size)
        assertEquals("750", merged.readWatermarks["14738"]!!.lastReadCommentId)
        assertEquals(1500L, merged.readWatermarks["14738"]!!.lastReadTimestampUnix)
    }
}
