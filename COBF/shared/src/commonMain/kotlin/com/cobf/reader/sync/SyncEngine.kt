package com.cobf.reader.sync

import com.cobf.reader.model.LocalSyncState

/**
 * Pluggable transport for syncing the tiny `cobf_state.json` file across devices
 * without running a custom server.
 *
 * Primary backend: Google Drive `appDataFolder` (adapted from `references/feed-flow/feedSync/googledrive/`).
 * Optional backend: Syncthing-shared local file.
 */
interface SyncTransport {
    suspend fun downloadStateJson(): String?
    suspend fun uploadStateJson(json: String)
}

data class SyncResult(
    val mergedState: LocalSyncState,
    val uploadedToRemote: Boolean,
)

/**
 * Coordinates conflict-free two-way sync of [LocalSyncState] using [SyncStateMerger].
 *
 * Flow:
 * 1. Download remote `cobf_state.json` (if any).
 * 2. Merge with local state via [SyncStateMerger.merge] (LWW + tombstones + max read watermarks).
 * 3. Upload merged JSON only when it differs from the remote snapshot.
 */
class SyncEngine(
    private val transport: SyncTransport,
) {
    suspend fun sync(localState: LocalSyncState): SyncResult {
        val remoteJson = transport.downloadStateJson()
        if (remoteJson == null) {
            val encoded = SyncStateCodec.encode(localState)
            transport.uploadStateJson(encoded)
            return SyncResult(mergedState = localState, uploadedToRemote = true)
        }

        val remoteState = SyncStateCodec.decode(remoteJson)
        val merged = SyncStateMerger.merge(localState, remoteState)
        val needsUpload = merged != remoteState
        if (needsUpload) {
            transport.uploadStateJson(SyncStateCodec.encode(merged))
        }
        return SyncResult(mergedState = merged, uploadedToRemote = needsUpload)
    }
}
