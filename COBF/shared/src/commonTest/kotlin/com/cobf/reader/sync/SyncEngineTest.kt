package com.cobf.reader.sync

import com.cobf.reader.model.FollowNotifyPref
import com.cobf.reader.model.IgnoredThreadPref
import com.cobf.reader.model.LocalSyncState
import com.cobf.reader.model.SavedPostEntry
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private class FakeSyncTransport(
    var remoteJson: String? = null,
) : SyncTransport {
    var uploadCount = 0

    override suspend fun downloadStateJson(): String? = remoteJson

    override suspend fun uploadStateJson(json: String) {
        uploadCount++
        remoteJson = json
    }
}

class SyncEngineTest {

    @Test
    fun uploadsLocalStateWhenRemoteDoesNotExist() = runTest {
        val transport = FakeSyncTransport(remoteJson = null)
        val engine = SyncEngine(transport)
        val local = LocalSyncState(
            ignoredThreads = mapOf(
                "100" to IgnoredThreadPref(topicId = "100", title = "Noise", updatedAt = 500L),
            ),
        )

        val result = engine.sync(local)

        assertTrue(result.uploadedToRemote)
        assertEquals(1, transport.uploadCount)
        assertNotNull(transport.remoteJson)
        assertEquals(local, result.mergedState)
    }

    @Test
    fun mergesLocalAndRemoteChangesAndUploadsMergedSnapshot() = runTest {
        val remote = LocalSyncState(
            savedPosts = mapOf(
                "720077" to SavedPostEntry(
                    commentId = "720077",
                    topicId = "14738",
                    title = "BOC",
                    authorName = "Alice",
                    excerpt = "Q3 notes",
                    url = "https://thecobf.com/forum/topic/14738-boc/?do=findComment&comment=720077",
                    savedAt = 100L,
                    updatedAt = 200L,
                ),
            ),
        )
        val local = LocalSyncState(
            followedMembers = mapOf(
                "42" to FollowNotifyPref(id = "42", displayName = "Alice", notify = true, updatedAt = 300L),
            ),
        )
        val transport = FakeSyncTransport(remoteJson = SyncStateCodec.encode(remote))
        val engine = SyncEngine(transport)

        val result = engine.sync(local)

        assertTrue(result.uploadedToRemote)
        assertEquals(1, transport.uploadCount)
        assertTrue("720077" in result.mergedState.savedPosts)
        assertTrue(result.mergedState.followedMembers["42"]!!.notify)
    }

    @Test
    fun skipsUploadWhenLocalAndRemoteAreAlreadyInSync() = runTest {
        val state = LocalSyncState(
            ignoredThreads = mapOf(
                "100" to IgnoredThreadPref(topicId = "100", title = "Noise", updatedAt = 500L),
            ),
        )
        val transport = FakeSyncTransport(remoteJson = SyncStateCodec.encode(state))
        val engine = SyncEngine(transport)

        val result = engine.sync(state)

        assertFalse(result.uploadedToRemote)
        assertEquals(0, transport.uploadCount)
        assertEquals(state, result.mergedState)
    }
}
