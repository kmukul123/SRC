package com.cobf.reader.android

import android.content.Context
import com.cobf.reader.model.LocalSyncState
import com.cobf.reader.sync.SyncStateCodec
import java.io.File

/**
 * Local file persistence for synced `cobf_state.json` inside app-private storage.
 * Designed to plug into Google Drive `appDataFolder` via `SyncEngine`.
 */
class AndroidLocalStateStore(context: Context) {
    private val stateFile = File(context.filesDir, "cobf_state.json")

    fun load(): LocalSyncState = runCatching {
        if (!stateFile.exists()) LocalSyncState()
        else SyncStateCodec.decode(stateFile.readText(Charsets.UTF_8))
    }.getOrDefault(LocalSyncState())

    fun save(state: LocalSyncState) {
        stateFile.writeText(SyncStateCodec.encode(state), Charsets.UTF_8)
    }
}
