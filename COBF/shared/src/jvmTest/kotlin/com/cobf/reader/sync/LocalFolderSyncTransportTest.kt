package com.cobf.reader.sync

import com.cobf.reader.model.IgnoredThreadPref
import com.cobf.reader.model.LocalSyncState
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LocalFolderSyncTransportTest {

    @Test
    fun syncsTwoDevicesThroughSharedFolderAtomically() = runTest {
        val dir: File = createTempDirectory("cobf-sync-test").toFile()
        try {
            val deviceA = SyncEngine(LocalFolderSyncTransport(dir))
            val deviceB = SyncEngine(LocalFolderSyncTransport(dir))

            val stateA = LocalSyncState(
                ignoredThreads = mapOf("10" to IgnoredThreadPref("10", "Noise", updatedAt = 100L)),
            )
            val stateB = LocalSyncState(
                ignoredThreads = mapOf("20" to IgnoredThreadPref("20", "Spam", updatedAt = 200L)),
            )

            assertTrue(deviceA.sync(stateA).uploadedToRemote)
            val mergedB = deviceB.sync(stateB)
            assertTrue(mergedB.uploadedToRemote)
            assertEquals(setOf("10", "20"), mergedB.mergedState.ignoredThreads.keys)

            val syncedA = deviceA.sync(stateA)
            assertEquals(setOf("10", "20"), syncedA.mergedState.ignoredThreads.keys)
        } finally {
            dir.deleteRecursively()
        }
    }
}
