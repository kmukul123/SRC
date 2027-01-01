package com.cobf.reader.domain

import com.cobf.reader.model.ActivityItem
import com.cobf.reader.model.StreamPage
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StreamCatchupSyncTest {

    private fun item(id: String, ts: Long) = ActivityItem(
        commentId = id,
        topicId = "100",
        title = "Topic",
        url = "https://thecobf.com/forum/topic/100-t/?do=findComment&comment=$id",
        authorName = "Alice",
        timestampUnix = ts,
    )

    @Test
    fun stopsAfterFirstPageWhenCachedIdIsSeen() = runTest {
        var olderCalls = 0
        val result = StreamCatchupSync.fetchWithCatchup(
            cachedIds = setOf("c2"),
            fetchFirstPage = {
                StreamPage(
                    items = listOf(item("c3", 300), item("c2", 200)),
                    hasMore = true,
                    csrfKey = "csrf",
                )
            },
            fetchOlderPage = { _, _ ->
                olderCalls++
                null
            },
        )

        assertEquals(0, olderCalls)
        assertEquals(1, result.pagesFetched)
        assertTrue(result.hitCached)
        assertEquals(listOf("c3", "c2"), result.items.map { it.commentId })
    }

    @Test
    fun pagesBackThroughBusyBurstAndDeduplicates() = runTest {
        val result = StreamCatchupSync.fetchWithCatchup(
            cachedIds = setOf("c1"),
            maxPages = 5,
            fetchFirstPage = {
                StreamPage(
                    items = listOf(item("c5", 500), item("c4", 400)),
                    hasMore = true,
                    csrfKey = "csrf",
                )
            },
            fetchOlderPage = { before, _ ->
                if (before == 400L) {
                    // Intentionally overlap c4 to verify deduplication.
                    StreamPage(
                        items = listOf(item("c4", 400), item("c3", 300), item("c1", 100)),
                        hasMore = true,
                    )
                } else {
                    null
                }
            },
        )

        assertEquals(2, result.pagesFetched)
        assertTrue(result.hitCached)
        assertEquals(listOf("c5", "c4", "c3", "c1"), result.items.map { it.commentId })
    }

    @Test
    fun respectsMaxPagesCapWhenCacheMisses() = runTest {
        val result = StreamCatchupSync.fetchWithCatchup(
            cachedIds = emptySet(),
            maxPages = 2,
            fetchFirstPage = {
                StreamPage(items = listOf(item("c10", 1000)), hasMore = true, csrfKey = "csrf")
            },
            fetchOlderPage = { before, _ ->
                StreamPage(items = listOf(item("c_${before - 1}", before - 1)), hasMore = true)
            },
        )

        assertEquals(2, result.pagesFetched)
        assertFalse(result.hitCached)
    }
}
