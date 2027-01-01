package com.cobf.reader.domain

import com.cobf.reader.model.ActivityItem
import com.cobf.reader.model.StreamPage

data class CatchupSyncResult(
    val items: List<ActivityItem>,
    val pagesFetched: Int,
    val hitCached: Boolean,
    val csrfKey: String?,
)

/**
 * Shared catch-up pagination helper used by both foreground refresh and background `CobfPollWorker`.
 * Stops after 1 request on a quiet poll once an already-cached `commentId` is seen, or keeps paging
 * (up to [maxPages]) when >25 new items arrive between polls.
 */
object StreamCatchupSync {

    suspend fun fetchWithCatchup(
        cachedIds: Set<String>,
        maxPages: Int = 5,
        fetchFirstPage: suspend () -> StreamPage,
        fetchOlderPage: suspend (beforeTimestamp: Long, csrfKey: String) -> StreamPage?,
        onBeforeNextPage: suspend () -> Unit = {},
    ): CatchupSyncResult {
        val first = fetchFirstPage()
        val seen = linkedMapOf<String, ActivityItem>()
        first.items.forEach { seen[it.commentId] = it }

        var hitCached = cachedIds.isNotEmpty() && first.items.any { it.commentId in cachedIds }
        var oldest = first.oldestTimestamp
        val csrfKey = first.csrfKey
        var pagesFetched = 1
        var hasMore = first.hasMore

        while (!hitCached && csrfKey != null && oldest != null && hasMore && pagesFetched < maxPages) {
            onBeforeNextPage()
            val next = fetchOlderPage(oldest, csrfKey) ?: break
            if (next.items.isEmpty()) break

            var addedAny = false
            for (item in next.items) {
                if (seen.putIfAbsent(item.commentId, item) == null) {
                    addedAny = true
                }
            }
            pagesFetched++
            if (cachedIds.isNotEmpty() && next.items.any { it.commentId in cachedIds }) {
                hitCached = true
            }
            oldest = next.oldestTimestamp
            hasMore = next.hasMore
            if (!addedAny) break
        }

        return CatchupSyncResult(
            items = seen.values.toList(),
            pagesFetched = pagesFetched,
            hitCached = hitCached,
            csrfKey = csrfKey,
        )
    }
}
