package com.cobf.reader.sync

import com.cobf.reader.model.FollowNotifyPref
import com.cobf.reader.model.IgnoredThreadPref
import com.cobf.reader.model.LocalSyncState
import com.cobf.reader.model.ReadWatermark
import com.cobf.reader.model.SavedPostEntry

/**
 * Conflict-free merger for `cobf_state.json` synced via Google Drive `appDataFolder`.
 *
 * Rules:
 * - Preferences & saved posts: Last-Write-Wins (LWW) by `updatedAt` epoch millis (preserving `isDeleted` tombstones).
 * - Read watermarks: take the newer `lastReadTimestampUnix` (`max(local, remote)`).
 */
object SyncStateMerger {

    fun merge(local: LocalSyncState, remote: LocalSyncState): LocalSyncState = LocalSyncState(
        schemaVersion = maxOf(local.schemaVersion, remote.schemaVersion),
        ignoredThreads = mergeMap(local.ignoredThreads, remote.ignoredThreads, IgnoredThreadPref::updatedAt),
        followedMembers = mergeMap(local.followedMembers, remote.followedMembers, FollowNotifyPref::updatedAt),
        followedTopics = mergeMap(local.followedTopics, remote.followedTopics, FollowNotifyPref::updatedAt),
        savedPosts = mergeMap(local.savedPosts, remote.savedPosts, SavedPostEntry::updatedAt),
        readWatermarks = mergeWatermarks(local.readWatermarks, remote.readWatermarks),
    )

    private fun <T> mergeMap(
        local: Map<String, T>,
        remote: Map<String, T>,
        updatedAt: (T) -> Long,
    ): Map<String, T> {
        val result = local.toMutableMap()
        for ((key, remoteValue) in remote) {
            val localValue = result[key]
            if (localValue == null || updatedAt(remoteValue) > updatedAt(localValue)) {
                result[key] = remoteValue
            }
        }
        return result
    }

    private fun mergeWatermarks(
        local: Map<String, ReadWatermark>,
        remote: Map<String, ReadWatermark>,
    ): Map<String, ReadWatermark> {
        val result = local.toMutableMap()
        for ((topicId, remoteWm) in remote) {
            val localWm = result[topicId]
            if (localWm == null || remoteWm.lastReadTimestampUnix > localWm.lastReadTimestampUnix) {
                result[topicId] = remoteWm
            }
        }
        return result
    }
}
